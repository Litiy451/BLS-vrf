#!/usr/bin/env python3
import argparse
import asyncio
import csv
import json
import math
import time
import urllib.error
import urllib.request
from pathlib import Path


def percentile(sorted_values, p):
    if not sorted_values:
        return 0.0
    idx = math.ceil((p / 100.0) * len(sorted_values)) - 1
    idx = max(0, min(idx, len(sorted_values) - 1))
    return float(sorted_values[idx])


def to_int(value, default=0):
    try:
        return int(value)
    except (TypeError, ValueError):
        return default


def call_vrf(url, payload, timeout_s):
    body = json.dumps(payload).encode("utf-8")
    req = urllib.request.Request(
        url,
        data=body,
        headers={"Content-Type": "application/json"},
        method="POST",
    )

    started = time.perf_counter()
    try:
        with urllib.request.urlopen(req, timeout=timeout_s) as response:
            response_body = response.read().decode("utf-8")
            latency_ms = int((time.perf_counter() - started) * 1000)
            data = json.loads(response_body) if response_body else {}
            return data, latency_ms, None
    except urllib.error.HTTPError as e:
        latency_ms = int((time.perf_counter() - started) * 1000)
        raw = e.read().decode("utf-8", errors="ignore")
        msg = f"http_{e.code}"
        try:
            parsed = json.loads(raw) if raw else {}
            msg = parsed.get("errorType") or parsed.get("error") or msg
        except json.JSONDecodeError:
            pass
        return None, latency_ms, msg
    except Exception as e:
        latency_ms = int((time.perf_counter() - started) * 1000)
        message = str(e).lower()
        if "timed out" in message or "timeout" in message:
            return None, latency_ms, "timeout"
        return None, latency_ms, "connection_error"


def api_json(url, method="GET", payload=None, timeout_s=5.0):
    data = None if payload is None else json.dumps(payload).encode("utf-8")
    req = urllib.request.Request(
        url,
        data=data,
        headers={"Content-Type": "application/json"},
        method=method,
    )
    with urllib.request.urlopen(req, timeout=timeout_s) as response:
        body = response.read().decode("utf-8")
        return json.loads(body) if body else {}


def coordinator_base_url(vrf_url):
    suffix = "/api/vrf"
    return vrf_url[:-len(suffix)] if vrf_url.endswith(suffix) else vrf_url.rstrip("/")


def configure_experiment(args):
    base_url = coordinator_base_url(args.url)

    if args.threshold is not None:
        settings = api_json(f"{base_url}/api/coordinator/settings")
        settings["threshold"] = args.threshold
        api_json(f"{base_url}/api/coordinator/settings", method="POST", payload=settings)

    nodes = api_json(f"{base_url}/api/nodes")
    for node in nodes:
        node_id = node["nodeId"]
        api_json(f"{base_url}/api/nodes/{node_id}/recover", method="POST", payload={})
        api_json(f"{base_url}/api/nodes/{node_id}/malicious/disable", method="POST", payload={})

    failed = max(0, min(args.failed_nodes, len(nodes)))
    malicious = max(0, min(args.malicious_nodes, len(nodes) - failed))

    for node in nodes[:failed]:
        api_json(f"{base_url}/api/nodes/{node['nodeId']}/fail", method="POST", payload={})

    for node in nodes[failed:failed + malicious]:
        api_json(
            f"{base_url}/api/nodes/{node['nodeId']}/malicious/config",
            method="POST",
            payload={
                "attackType": args.attack_type,
                "probability": args.attack_probability,
            },
        )


async def run_experiment(args):
    total = args.requests
    concurrency = max(1, min(args.concurrency, total))
    timeout_s = args.timeout_ms / 1000.0

    semaphore = asyncio.Semaphore(concurrency)
    results = [None] * total

    async def worker(i):
        async with semaphore:
            payload = {
                "input": f"request-{i + 1}",
                "mode": args.mode,
            }
            data, latency_ms, err = await asyncio.to_thread(call_vrf, args.url, payload, timeout_s)

            if data is not None:
                success = bool(data.get("success", False))
                result = {
                    "request_id": i + 1,
                    "mode": args.mode,
                    "scheme": data.get("scheme") or "",
                    "threshold": to_int(data.get("threshold", 0), 0),
                    "status": "success" if success else "error",
                    "latency_ms": to_int(data.get("latencyMs", latency_ms), latency_ms),
                    "node_id": data.get("nodeId") or "",
                    "generation_time_ms": to_int(data.get("generationTimeMs", 0), 0),
                    "assembly_time_ms": to_int(data.get("assemblyTimeMs", 0), 0),
                    "verification_time_ms": to_int(data.get("verificationTimeMs", 0), 0),
                    "generation_complexity_ms": to_int(data.get("generationComplexityMs", 0), 0),
                    "assembly_complexity_ms": to_int(data.get("assemblyComplexityMs", 0), 0),
                    "verification_complexity_ms": to_int(data.get("verificationComplexityMs", 0), 0),
                    "share_verification_complexity_ms": to_int(data.get("shareVerificationComplexityMs", 0), 0),
                    "aggregate_verification_complexity_ms": to_int(data.get("aggregateVerificationComplexityMs", 0), 0),
                    "crypto_complexity_ms": to_int(data.get("cryptoComplexityMs", 0), 0),
                    "generation_operation_count": to_int(data.get("generationOperationCount", 0), 0),
                    "share_verification_operation_count": to_int(data.get("shareVerificationOperationCount", 0), 0),
                    "assembly_operation_count": to_int(data.get("assemblyOperationCount", 0), 0),
                    "aggregate_verification_operation_count": to_int(data.get("aggregateVerificationOperationCount", 0), 0),
                    "crypto_operation_count": to_int(data.get("cryptoOperationCount", 0), 0),
                    "individual_proof_bytes": to_int(data.get("individualProofBytes", 0), 0),
                    "aggregate_proof_bytes": to_int(data.get("aggregateProofBytes", 0), 0),
                    "verification_strategy": data.get("verificationStrategy") or "",
                    "retry_count": to_int(data.get("retryCount", 0), 0),
                    "nodes_contacted": to_int(data.get("nodesContacted", 0), 0),
                    "shares_collected": to_int(data.get("sharesCollected", 0), 0),
                    "transferred_bytes": to_int(data.get("transferredBytes", 0), 0),
                    "proof_size_bytes": to_int(data.get("proofSizeBytes", 0), 0),
                    "error": data.get("errorType") or "",
                }
                if not success and not result["error"]:
                    result["error"] = "request_failed"
            else:
                result = {
                    "request_id": i + 1,
                    "mode": args.mode,
                    "scheme": "",
                    "threshold": args.threshold or 0,
                    "status": "error",
                    "latency_ms": latency_ms,
                    "node_id": "",
                    "generation_time_ms": 0,
                    "assembly_time_ms": 0,
                    "verification_time_ms": 0,
                    "generation_complexity_ms": 0,
                    "assembly_complexity_ms": 0,
                    "verification_complexity_ms": 0,
                    "share_verification_complexity_ms": 0,
                    "aggregate_verification_complexity_ms": 0,
                    "crypto_complexity_ms": 0,
                    "generation_operation_count": 0,
                    "share_verification_operation_count": 0,
                    "assembly_operation_count": 0,
                    "aggregate_verification_operation_count": 0,
                    "crypto_operation_count": 0,
                    "individual_proof_bytes": 0,
                    "aggregate_proof_bytes": 0,
                    "verification_strategy": "",
                    "retry_count": 0,
                    "nodes_contacted": 0,
                    "shares_collected": 0,
                    "transferred_bytes": 0,
                    "proof_size_bytes": 0,
                    "error": err or "unknown_error",
                }

            results[i] = result

    start = time.perf_counter()
    await asyncio.gather(*(worker(i) for i in range(total)))
    duration_s = max(time.perf_counter() - start, 1e-9)

    return results, duration_s


def write_csv(path, rows):
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("w", newline="", encoding="utf-8") as f:
        writer = csv.DictWriter(
            f,
            fieldnames=[
                "request_id",
                "mode",
                "scheme",
                "threshold",
                "status",
                "latency_ms",
                "node_id",
                "generation_time_ms",
                "assembly_time_ms",
                "verification_time_ms",
                "generation_complexity_ms",
                "assembly_complexity_ms",
                "verification_complexity_ms",
                "share_verification_complexity_ms",
                "aggregate_verification_complexity_ms",
                "crypto_complexity_ms",
                "generation_operation_count",
                "share_verification_operation_count",
                "assembly_operation_count",
                "aggregate_verification_operation_count",
                "crypto_operation_count",
                "individual_proof_bytes",
                "aggregate_proof_bytes",
                "verification_strategy",
                "retry_count",
                "nodes_contacted",
                "shares_collected",
                "transferred_bytes",
                "proof_size_bytes",
                "error",
            ],
        )
        writer.writeheader()
        writer.writerows(rows)


def summarize(rows, duration_s):
    total = len(rows)
    successful = sum(1 for r in rows if r["status"] == "success")
    failed = total - successful

    latencies = sorted(int(r["latency_ms"]) for r in rows)
    retries = [int(r["retry_count"]) for r in rows]
    contacted = [int(r["nodes_contacted"]) for r in rows]
    shares = [int(r["shares_collected"]) for r in rows]
    transferred = [int(r["transferred_bytes"]) for r in rows]
    generation_complexity = [int(r["generation_complexity_ms"]) for r in rows]
    assembly_complexity = [int(r["assembly_complexity_ms"]) for r in rows]
    verification_complexity = [int(r["verification_complexity_ms"]) for r in rows]
    crypto_complexity = [int(r["crypto_complexity_ms"]) for r in rows]
    crypto_operations = [int(r["crypto_operation_count"]) for r in rows]
    individual_proof_bytes = [int(r["individual_proof_bytes"]) for r in rows]
    aggregate_proof_bytes = [int(r["aggregate_proof_bytes"]) for r in rows]

    avg_latency = sum(latencies) / total if total else 0.0
    throughput = total / duration_s if duration_s > 0 else 0.0

    return {
        "total_requests": total,
        "successful_requests": successful,
        "failed_requests": failed,
        "success_rate": (successful * 100.0 / total) if total else 0.0,
        "error_rate": (failed * 100.0 / total) if total else 0.0,
        "average_latency_ms": avg_latency,
        "p95_latency_ms": percentile(latencies, 95),
        "p99_latency_ms": percentile(latencies, 99),
        "min_latency_ms": float(latencies[0]) if latencies else 0.0,
        "max_latency_ms": float(latencies[-1]) if latencies else 0.0,
        "throughput_rps": throughput,
        "average_retries": (sum(retries) / total) if total else 0.0,
        "average_nodes_contacted": (sum(contacted) / total) if total else 0.0,
        "average_shares_collected": (sum(shares) / total) if total else 0.0,
        "average_transferred_bytes": (sum(transferred) / total) if total else 0.0,
        "average_generation_complexity_ms": (sum(generation_complexity) / total) if total else 0.0,
        "average_assembly_complexity_ms": (sum(assembly_complexity) / total) if total else 0.0,
        "average_verification_complexity_ms": (sum(verification_complexity) / total) if total else 0.0,
        "average_crypto_complexity_ms": (sum(crypto_complexity) / total) if total else 0.0,
        "average_crypto_operation_count": (sum(crypto_operations) / total) if total else 0.0,
        "average_individual_proof_bytes": (sum(individual_proof_bytes) / total) if total else 0.0,
        "average_aggregate_proof_bytes": (sum(aggregate_proof_bytes) / total) if total else 0.0,
    }


def print_summary(summary, output):
    print("\n=== Experiment Summary ===")
    print(f"Output CSV: {output}")
    print(f"Total requests: {summary['total_requests']}")
    print(f"Successful requests: {summary['successful_requests']}")
    print(f"Failed requests: {summary['failed_requests']}")
    print(f"Success rate: {summary['success_rate']:.2f}%")
    print(f"Error rate: {summary['error_rate']:.2f}%")
    print(f"Average latency: {summary['average_latency_ms']:.2f} ms")
    print(f"P95 latency: {summary['p95_latency_ms']:.2f} ms")
    print(f"P99 latency: {summary['p99_latency_ms']:.2f} ms")
    print(f"Min latency: {summary['min_latency_ms']:.2f} ms")
    print(f"Max latency: {summary['max_latency_ms']:.2f} ms")
    print(f"Throughput: {summary['throughput_rps']:.2f} req/s")
    print(f"Average retries: {summary['average_retries']:.2f}")
    print(f"Average nodes contacted: {summary['average_nodes_contacted']:.2f}")
    print(f"Average shares collected: {summary['average_shares_collected']:.2f}")
    print(f"Average transferred bytes: {summary['average_transferred_bytes']:.2f}")
    print(f"Average crypto complexity: {summary['average_crypto_complexity_ms']:.2f} ms")
    print(f"Average crypto operation count: {summary['average_crypto_operation_count']:.2f}")
    print(f"Average individual proof bytes: {summary['average_individual_proof_bytes']:.2f}")
    print(f"Average aggregate proof bytes: {summary['average_aggregate_proof_bytes']:.2f}")


def parse_args():
    parser = argparse.ArgumentParser(description="Simple load tester for distributed VRF coordinator")
    parser.add_argument("--url", required=True, help="Coordinator VRF endpoint, e.g. http://localhost:8080/api/vrf")
    parser.add_argument("--requests", type=int, required=True, help="Total number of requests")
    parser.add_argument("--concurrency", type=int, required=True, help="Concurrency level")
    parser.add_argument("--mode", required=True, choices=["NORMAL", "RETRY", "PARALLEL"], help="Coordinator mode")
    parser.add_argument("--output", required=True, help="Output CSV path")
    parser.add_argument("--timeout-ms", type=int, default=1500, help="Per-request timeout in milliseconds")
    parser.add_argument("--threshold", type=int, default=None, help="Set coordinator threshold before the run")
    parser.add_argument("--failed-nodes", type=int, default=0, help="Number of nodes to fail before the run")
    parser.add_argument("--malicious-nodes", type=int, default=0, help="Number of non-failed nodes to mark as malicious before the run")
    parser.add_argument(
        "--attack-type",
        default="INVALID_SHARE_ATTACK",
        choices=["INVALID_SHARE_ATTACK", "WITHHOLD_SHARE_ATTACK"],
        help="Active malicious node model",
    )
    parser.add_argument("--attack-probability", type=float, default=1.0, help="Attack probability for malicious nodes")
    return parser.parse_args()


def main():
    args = parse_args()
    if args.requests <= 0:
        raise SystemExit("--requests must be > 0")
    if args.concurrency <= 0:
        raise SystemExit("--concurrency must be > 0")
    if args.threshold is not None and args.threshold <= 0:
        raise SystemExit("--threshold must be > 0")
    if args.failed_nodes < 0 or args.malicious_nodes < 0:
        raise SystemExit("--failed-nodes and --malicious-nodes must be >= 0")
    if args.attack_probability < 0.0 or args.attack_probability > 1.0:
        raise SystemExit("--attack-probability must be between 0.0 and 1.0")

    configure_experiment(args)
    rows, duration_s = asyncio.run(run_experiment(args))
    output_path = Path(args.output)
    write_csv(output_path, rows)

    summary = summarize(rows, duration_s)
    print_summary(summary, output_path)


if __name__ == "__main__":
    main()
