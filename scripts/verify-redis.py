#!/usr/bin/env python3
"""End-to-end assertions using two Store JVMs and disposable PostgreSQL and Redis containers."""
import contextlib
from concurrent.futures import ThreadPoolExecutor
import http.cookiejar
import json
import os
from pathlib import Path
import re
import subprocess
import tempfile
import time
import urllib.error
import urllib.request

ROOT = Path(__file__).resolve().parents[1]
JAR = ROOT / "store-app/target/store-app-0.0.1-SNAPSHOT.jar"
JAVA = str(Path(os.environ["JAVA_HOME"]) / "bin/java") if "JAVA_HOME" in os.environ else "java"


def output(*args):
    return subprocess.check_output(args, text=True).strip()


def container(stack, image, port, *options, command=()):
    cid = output("docker", "run", "-d", "-p", f"127.0.0.1::{port}", *options, image, *command)
    stack.callback(subprocess.run, ["docker", "rm", "-fv", cid], stdout=subprocess.DEVNULL, check=False)
    host_port = output("docker", "port", cid, f"{port}/tcp").split(":")[-1]
    return cid, host_port


def start_store(stack, directory, name, db_port, redis_port):
    log = directory / f"{name}.log"
    stream = stack.enter_context(log.open("w"))
    process = subprocess.Popen([JAVA, "-Xmx320m", "-jar", str(JAR), "--server.port=0", "--management.server.port=-1",
            "--store.processing.enabled=false", "--store.delivery-tracking.enabled=false", "--spring.rabbitmq.dynamic=false"],
            env={**os.environ, "STORE_DB_PORT": db_port, "REDIS_PORT": redis_port,
                 "STORE_CATALOG_CACHE_ENABLED": "true", "STORE_LIMITS_ENABLED": "true"},
            stdout=stream, stderr=subprocess.STDOUT)

    def stop():
        if process.poll() is None:
            process.terminate()
            process.wait(timeout=20)
    stack.callback(stop)
    for _ in range(150):
        content = log.read_text()
        bound = re.search(r"Tomcat started on port (\d+)", content)
        if bound and "Started StoreApplication" in content:
            return "http://127.0.0.1:" + bound.group(1)
        if process.poll() is not None:
            raise RuntimeError(content[-6000:])
        time.sleep(.4)
    raise TimeoutError(log.read_text()[-2000:])


def client():
    return urllib.request.build_opener(urllib.request.HTTPCookieProcessor(http.cookiejar.CookieJar()))


def request(opener, url, expected=200, *, method="GET", body=None, headers=None):
    payload = json.dumps(body).encode() if body is not None else None
    req = urllib.request.Request(url, method=method, data=payload, headers={"Content-Type": "application/json", **(headers or {})})
    try:
        response = opener.open(req, timeout=10)
    except urllib.error.HTTPError as error:
        response = error
    with response:
        raw = response.read()
        assert response.status == expected, (url, expected, response.status, raw[:400])
        if expected == 429:
            assert int(response.headers["Retry-After"]) > 0
        return json.loads(raw) if raw else None


def csrf(opener, base):
    data = request(opener, base + "/api/auth/csrf")
    return {data["headerName"]: data["token"]}


def login(opener, base, name):
    request(opener, base + "/api/auth/login", method="POST",
            body={"username": name, "password": "COMP5348"}, headers=csrf(opener, base))


def main():
    with contextlib.ExitStack() as stack:
        directory = Path(stack.enter_context(tempfile.TemporaryDirectory()))
        db, db_port = container(stack, "postgres:16", 5432, "-e", "POSTGRES_USER=store",
                                "-e", "POSTGRES_PASSWORD=store", "-e", "POSTGRES_DB=store_db",
                                command=("-c", "shared_preload_libraries=pg_stat_statements"))
        redis, redis_port = container(stack, "redis:7-alpine", 6379)
        def rc(*args):
            return output("docker", "exec", redis, "redis-cli", "--raw", *args)
        def sql(query):
            return output("docker", "exec", db, "psql", "-v", "ON_ERROR_STOP=1", "-U", "store", "-d", "store_db", "-Atc", query)

        for _ in range(60):
            if subprocess.run(["docker", "exec", db, "pg_isready", "-h", "127.0.0.1", "-U", "store"],
                              stdout=subprocess.DEVNULL).returncode == 0:
                break
            time.sleep(.5)
        a = start_store(stack, directory, "first", db_port, redis_port)
        b = start_store(stack, directory, "second", db_port, redis_port)
        public, user, admin = client(), client(), client()
        sql("create extension pg_stat_statements")
        prefix = "montclaire:product:v1:"
        watch = request(public, a + "/api/products")[0]
        path = "/api/products/" + str(watch["id"])
        detail = prefix + "detail:" + str(watch["id"])
        assert request(public, b + path) == watch
        assert 0 < int(rc("TTL", detail)) <= 360
        for instance in (a, b):
            request(public, instance + "/api/products/999999", 404)
        missing = prefix + "detail:999999"
        assert rc("GET", missing) == "[]" and 0 < int(rc("TTL", missing)) <= 30
        def product_selects():
            return int(sql("select coalesce(sum(calls),0) from pg_stat_statements "
                           "where query ilike 'select %from product %'"))

        before = product_selects()
        request(public, a + "/api/products/999999", 404)
        assert product_selects() == before
        rc("DEL", detail)
        with ThreadPoolExecutor(max_workers=8) as pool:
            reads = list(pool.map(lambda _: request(client(), a + path), range(8)))
        assert all(row == watch for row in reads)
        assert product_selects() == before + 1
        print("PASS shared catalogue, TTL, negative cache and one DB metadata load for eight cold readers", flush=True)

        sql("insert into app_user(username,password_hash,email,catalog_admin) "
            "select 'fixture-admin',password_hash,'fixture@example.test',true from app_user where username='customer'")
        login(user, a, "customer")
        assert request(user, b + "/api/auth/me")["username"] == "customer"
        price_path = "/api/admin/products/" + str(watch["id"]) + "/price"
        request(user, b + price_path, 403, method="PUT", body={"price": 99}, headers=csrf(user, a))
        login(admin, b, "fixture-admin")
        request(admin, a + price_path, 400, method="PUT", body={"price": -1}, headers=csrf(admin, b))
        assert rc("EXISTS", detail) == "1"
        # Simulate a second JVM that read the old DB value but has not published it yet.
        lease = detail + ":loading"
        rc("SET", lease, "paused-reader", "EX", "5")
        request(admin, a + price_path, 204, method="PUT", body={"price": 299}, headers=csrf(admin, b))
        assert rc("EXISTS", detail, prefix+"list", lease) == "0"
        publish = (ROOT / "store-app/src/main/resources/publish-catalog.lua").read_text()
        assert rc("EVAL", publish, "2", lease, detail, "paused-reader", "300", "old") == "0"
        assert request(public, b + path)["price"] == 299
        assert request(public, b + "/api/products")[0]["price"] == 299
        print("PASS cross-instance login and CSRF, role check, post-commit invalidation, revoked stale fill", flush=True)

        order = {"productId": watch["id"], "quantity": 1, "deliveryAddress": "1 Integration Test Street"}
        # A deliberately stale display price must never drive checkout in the transaction.
        rc("SET", detail, json.dumps([{"id": watch["id"], "price": 1, "name": watch["name"]}]), "EX", "20")
        assert request(public, a + path)["price"] == 1
        token = csrf(user, b)
        created = request(user, b + "/api/orders", 201, method="POST", body=order, headers=token)
        assert created["totalAmount"] == 299
        assert request(public, a + path)["availableQuantity"] == watch["availableQuantity"] - 1
        for instance in (a, b, a, b):
            request(user, instance + "/api/orders", 400, method="POST", body=dict(order, quantity=0), headers=token)
        request(user, a + "/api/orders", 429, method="POST", body=order, headers=token)
        request(user, a + "/api/auth/logout", 204, method="POST", headers=token)
        request(user, b + "/api/auth/me", 401)
        print("PASS DB checkout price, live reserved stock, shared per-user order quota, logout", flush=True)

        # Two successful logins above consumed two of the ten slots for this loopback IP.
        guest = client()
        login_token = csrf(guest, a)
        for count in range(9):
            request(guest, (a if count % 2 else b) + "/api/auth/login", 400 if count < 8 else 429,
                    method="POST", body={}, headers=login_token)
        print("PASS shared login quota across Store instances", flush=True)

        # Allow a new browse window; all 31 requests use the same loopback IP.
        time.sleep(1.05)
        def browse(i):
            try:
                with urllib.request.urlopen((a if i % 2 else b) + path, timeout=10) as response:
                    return response.status
            except urllib.error.HTTPError as exc:
                return exc.code
        with ThreadPoolExecutor(max_workers=16) as pool:
            codes = list(pool.map(browse, range(31)))
        assert codes.count(200) == 30 and codes.count(429) == 1, codes
        time.sleep(1.05)
        request(public, a + path)
        output("docker", "stop", "-t", "1", redis)
        assert request(public, b + path)["price"] == 299
        print("PASS shared IP limit, expiry recovery and anonymous DB fallback with Redis stopped", flush=True)


if __name__ == "__main__":
    main()
