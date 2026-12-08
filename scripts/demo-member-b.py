#!/usr/bin/env python3
"""Exercise real services using only Python's standard library. Creates real orders; never resets data."""
import argparse
import http.cookiejar
import json
import time
import urllib.error
import urllib.request
from decimal import Decimal


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("scenario", choices=["happy", "bank-outage", "bank-response-loss", "delivery-response-loss", "cancel"])
    parser.add_argument("--store", default="http://localhost:8080")
    parser.add_argument("--bank", default="http://localhost:8081")
    parser.add_argument("--delivery", default="http://localhost:8082")
    parser.add_argument("--product", default="The Summit")
    parser.add_argument("--quantity", type=int, default=1)
    parser.add_argument("--timeout", type=int, default=120)
    args = parser.parse_args()
    opener = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(http.cookiejar.CookieJar()))

    def request(url, body=None, headers=None):
        headers = dict(headers or {})
        if body is not None:
            body = json.dumps(body).encode()
            headers["Content-Type"] = "application/json"
        req = urllib.request.Request(url, data=body, headers=headers)
        try:
            with opener.open(req, timeout=10) as response:
                text = response.read().decode()
                return json.loads(text) if text else None
        except urllib.error.HTTPError as ex:
            raise RuntimeError(f"{req.method} {url}: HTTP {ex.code}: {ex.read().decode()}") from ex

    def mode(base, value):
        return request(base + "/simulation/mode", {"mode": value})

    def csrf():
        token = request(args.store + "/api/auth/csrf")
        return {token["headerName"]: token["token"]}

    def balance():
        rows = request(args.bank + "/simulation/accounts")
        return Decimal(str(next(a["balance"] for a in rows if a["accountId"] == "customer-1")))

    def wait_for(message, action, condition):
        deadline = time.monotonic() + args.timeout
        last = None
        while time.monotonic() < deadline:
            last = action()
            if condition(last):
                return last
            time.sleep(0.25)
        raise RuntimeError(f"Timed out: {message}. Last response: {last}")

    request(args.store + "/api/auth/login", {"username": "customer", "password": "COMP5348"}, csrf())
    products = request(args.store + "/api/products")
    product = next((p for p in products if p["name"] == args.product), None)
    if product is None:
        available_names = ", ".join(p["name"] for p in products)
        raise RuntimeError(f"Unknown product {args.product!r}. Available products: {available_names}")
    if args.quantity < 1 or product["availableQuantity"] < args.quantity:
        raise RuntimeError(
            f"Not enough {product['name']} stock ({product['availableQuantity']} available); "
            "choose a smaller --quantity or populate additional test data."
        )
    cost = Decimal(str(product["price"])) * args.quantity
    before = balance()
    if before < cost:
        raise RuntimeError(f"Customer balance {before} cannot cover {cost}; replenish test data before running this demo.")
    # Fault controls are local mock configuration. Always restore our changes, including after an assertion fails.
    try:
        if args.scenario == "bank-outage":
            mode(args.bank, "UNAVAILABLE")
        elif args.scenario == "bank-response-loss":
            mode(args.bank, "LOSE_RESPONSE_ONCE")
        elif args.scenario == "delivery-response-loss":
            mode(args.delivery, "LOSE_RESPONSE_ONCE")
        order = request(args.store + "/api/orders", {
            "productId": product["id"], "quantity": args.quantity, "deliveryAddress": "1 Demo Street, Sydney NSW"
        }, csrf())
        order_id = order["id"]
        url = args.store + f"/api/orders/{order_id}"
        print(f"Created order {order_id}; amount={cost}; warehouses={len(order['allocations'])}", flush=True)
        if args.scenario == "bank-outage":
            failure = wait_for("bank retry recorded", lambda: request(url + "/processing"),
                               lambda r: r["task"] is not None and r["task"]["lastError"] is not None)
            state = request(url)
            assert state["status"] == "PAYMENT_PENDING" and state["stockStatus"] == "RESERVED", state
            assert balance() == before, "Outage unexpectedly moved money"
            print("PASS outage: payment pending, stock reserved, balance unchanged.", flush=True)
            print(json.dumps(failure, indent=2), flush=True)
            mode(args.bank, "NORMAL")
        elif args.scenario == "cancel":
            wait_for("payment confirmed before dispatch", lambda: request(url), lambda r: r["status"] == "PAYMENT_CONFIRMED")
            request(url + "/cancel", {}, csrf())
            final = wait_for("refund complete", lambda: request(url), lambda r: r["status"] == "REFUNDED")
            assert balance() == before, "Refund did not restore the balance"
            assert final["stockStatus"] == "RELEASED", final
            assert not any(j["orderId"] == order_id for j in request(args.delivery + "/simulation/deliveries")), "Cancelled order was dispatched"
            print("PASS cancellation: refund confirmed, reservation released, no delivery.", flush=True)
            print(json.dumps(final, indent=2), flush=True)
            return
        final = wait_for("dispatch complete", lambda: request(url), lambda r: r["status"] == "DISPATCHED")
        transfers = [r for r in request(args.bank + "/simulation/transfers") if r["orderId"] == order_id]
        deliveries = [r for r in request(args.delivery + "/simulation/deliveries") if r["orderId"] == order_id]
        assert len(transfers) == 1, f"Expected one financial receipt: {transfers}"
        assert len(deliveries) == 1, f"Expected one delivery: {deliveries}"
        assert balance() == before - cost, "Unexpected balance; payment was not applied exactly once"
        assert final["stockStatus"] == "FINALISED", final
        processing = request(url + "/processing")
        if args.scenario in {"bank-outage", "bank-response-loss", "delivery-response-loss"}:
            assert processing["task"]["attempts"] >= 3, "Expected at least one failed attempt plus payment/dispatch"
        print(f"PASS {args.scenario}: one debit, one delivery, finalised stock.", flush=True)
        print(json.dumps({"order": final, "processing": processing}, indent=2), flush=True)
    finally:
        if args.scenario in {"bank-outage", "bank-response-loss"}:
            mode(args.bank, "NORMAL")
        if args.scenario == "delivery-response-loss":
            mode(args.delivery, "NORMAL")
        request(args.store + "/api/auth/logout", {}, csrf())


if __name__ == "__main__":
    main()
