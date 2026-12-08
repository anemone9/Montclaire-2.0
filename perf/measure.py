"""Measure an already-running store against an isolated benchmark database."""
import argparse
import csv
import json
import math
import os
from pathlib import Path
from collections import Counter
import subprocess
import urllib.request

parser = argparse.ArgumentParser()
parser.add_argument("variant")
parser.add_argument("port", type=int)
parser.add_argument("output", type=Path)
parser.add_argument("--users", nargs="+", type=int, default=[50, 100, 500])
parser.add_argument("--seconds", type=int, default=60)
args = parser.parse_args()
args.output.mkdir(parents=True, exist_ok=True)

def sql_count():
    query = """select coalesce(sum(calls),0) from pg_stat_statements
               where query ilike 'select %' and (query ilike '%from product %'
               or query ilike '%from warehouse_stock %')"""
    return int(subprocess.check_output(["docker", "exec", os.environ["DB_CONTAINER"],
        "psql", "-At", "-U", "store", "-d", "store_db", "-c", query], text=True))

def hits():
    if "METRICS_URL" not in os.environ:
        return {}
    with urllib.request.urlopen(os.environ["METRICS_URL"]) as response:
        lines = response.read().decode().splitlines()
    return {k: sum(float(line.split()[-1]) for line in lines if line.startswith("montclaire_cache_reads_total{")
               and f'result="{k}"' in line) for k in ("hit", "miss")}

for users in args.users:
    stem = args.output / f"{args.variant}-{users}"
    cmd = [os.environ.get("JMETER", "jmeter"), "-n", "-t", str(Path(__file__).with_name("catalog.jmx")),
           f"-Jusers={users}", f"-Jport={args.port}"]
    subprocess.run(cmd + ["-Jseconds=10", "-j", str(stem)+".warm.log"], check=True, stdout=subprocess.DEVNULL)
    before, cache_before = sql_count(), hits()
    subprocess.run(cmd + [f"-Jseconds={args.seconds}", "-l", str(stem)+".jtl", "-j", str(stem)+".log"], check=True)
    after, cache_after = sql_count(), hits()
    latencies = Counter()
    requests = failures = elapsed_total = 0
    start, end = math.inf, 0
    with open(str(stem)+".jtl") as f:
        for row in csv.DictReader(f):
            stamp, elapsed = int(row["timeStamp"]), int(row["elapsed"])
            latencies[elapsed] += 1
            requests += 1
            failures += row["success"] != "true"
            elapsed_total += elapsed
            start, end = min(start, stamp), max(end, stamp + elapsed)
    if requests == 0:
        raise RuntimeError(f"No samples in {stem}.jtl")
    cumulative = 0
    for p95 in sorted(latencies):
        cumulative += latencies[p95]
        if cumulative >= math.ceil(.95 * requests):
            break
    result = dict(variant=args.variant, users=users, samples=requests, avg_ms=round(elapsed_total/requests,2),
        p95_ms=p95, qps=round(requests*1000/(end-start),2), errors=failures, sql=after-before)
    if cache_after:
        result["cache"] = {k: int(cache_after[k]-cache_before[k]) for k in cache_after}
    Path(str(stem)+".json").write_text(json.dumps(result,indent=2))
