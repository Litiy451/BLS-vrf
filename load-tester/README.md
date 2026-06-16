# Load Tester

Python load tester for coordinator `/api/vrf`. It can also prepare an experimental point by setting the coordinator threshold and marking nodes as failed or malicious before the run.

## Features

- Sends `N` requests with configurable concurrency.
- Supports modes: `NORMAL`, `RETRY`, `PARALLEL`.
- Writes per-request CSV rows with threshold, shares, phase timings, stochastic crypto complexity, and transferred bytes.
- Prints aggregated metrics.
- Supports parameter sweeps by repeating runs with different `--threshold`, `--failed-nodes`, and `--malicious-nodes` values.

## Run

```powershell
cd C:\Users\shaur\vrf-k\load-tester
python run_experiment.py --url http://localhost:8080/api/vrf --requests 1000 --concurrency 10 --mode NORMAL --threshold 3 --output results/normal_t3.csv
```

Retry mode with one failed node:

```powershell
python run_experiment.py --url http://localhost:8080/api/vrf --requests 1000 --concurrency 10 --mode RETRY --threshold 3 --failed-nodes 1 --output results/retry_t3_f1.csv
```

Parallel mode with one malicious share:

```powershell
python run_experiment.py --url http://localhost:8080/api/vrf --requests 1000 --concurrency 10 --mode PARALLEL --threshold 3 --malicious-nodes 1 --attack-probability 1.0 --output results/parallel_t3_m1.csv
```

Retry mode with one node withholding shares:

```powershell
python run_experiment.py --url http://localhost:8080/api/vrf --requests 1000 --concurrency 10 --mode RETRY --threshold 3 --malicious-nodes 1 --attack-type WITHHOLD_SHARE_ATTACK --attack-probability 1.0 --output results/retry_t3_withhold1.csv
```

Optional timeout override:

```powershell
python run_experiment.py --url http://localhost:8080/api/vrf --requests 500 --concurrency 20 --mode NORMAL --threshold 2 --output results/normal_tuned.csv --timeout-ms 2000
```

## CSV Format

- `request_id`
- `mode`
- `scheme`
- `threshold`
- `status`
- `latency_ms`
- `node_id`
- `generation_time_ms`
- `assembly_time_ms`
- `verification_time_ms`
- `generation_complexity_ms`
- `assembly_complexity_ms`
- `verification_complexity_ms`
- `share_verification_complexity_ms`
- `aggregate_verification_complexity_ms`
- `crypto_complexity_ms`
- `generation_operation_count`
- `share_verification_operation_count`
- `assembly_operation_count`
- `aggregate_verification_operation_count`
- `crypto_operation_count`
- `individual_proof_bytes`
- `aggregate_proof_bytes`
- `verification_strategy`
- `retry_count`
- `nodes_contacted`
- `shares_collected`
- `transferred_bytes`
- `proof_size_bytes`
- `error`

## Summary Metrics

- total requests
- successful requests
- failed requests
- success rate
- error rate
- average latency
- p95 latency
- p99 latency
- min latency
- max latency
- throughput
- average retries
- average nodes contacted
- average shares collected
- average transferred bytes
- average crypto complexity
- average crypto operation count
- average individual proof bytes
- average aggregate proof bytes
