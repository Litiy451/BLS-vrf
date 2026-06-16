# Threshold BLS VRF Experimental Stand

Experimental distributed stand for studying threshold collection, failures, malicious shares, and performance tradeoffs of a selected existing VRF scheme profile: `BLS_VRF`.

The project is an execution model, not a production cryptographic library. It models the protocol roles, proof/share sizes, BLS operation counts, threshold assembly, and aggregate verification stage of a threshold BLS VRF scheme. JDK Ed25519 signatures are used only as an asymmetric stand-in so the coordinator verifies shares with public keys instead of recomputing secret-key material.

## Components

- `vrf-node` (Spring Boot): participant node that returns a modeled threshold BLS VRF share.
- `coordinator` (Spring Boot): abstract collector that queries nodes, assembles threshold shares, verifies the aggregate proof, records metrics, and exposes a dashboard.
- `load-tester` (Python): reproducible load experiments and CSV export.
- `docker-compose.yml`: four-node deployment for experiments.

## Model Assumptions

- The system has `n` participant nodes.
- A request succeeds after collecting at least `threshold` valid shares.
- The coordinator is an experimental collector abstraction, not a trusted production role.
- Crypto complexity is derived from counted BLS-style operations, not from arbitrary stage sleeps: `complexityMs = sum(operationCount_i * operationCost_i)`.
- Share generation is modeled as `hash_to_curve + scalar_mul`.
- Individual share verification is modeled as `hash_to_curve + 2 * pairing` per checked share.
- Threshold assembly is modeled as `threshold * interpolation + threshold * scalar_mul + (threshold - 1) * g1_add`.
- Aggregate proof verification is modeled as `hash_to_curve + 2 * pairing` per aggregate check.
- Network delay can still use jitter, but cryptographic complexity is deterministic from operation counts and configured unit operation prices.
- Nodes sign shares with a local secret seed and publish a public key; the coordinator verifies the signature/proof relation and does not recompute a node share from `nodeId` and `input`.
- Malicious behavior has two active models: corrupting a share as a whole, or selectively withholding a share for a request.
- The client receives a random value only after threshold assembly and aggregate proof verification.

## Modes

- `NORMAL`: queries exactly the threshold-sized committee selected by round-robin order.
- `RETRY`: sequentially queries additional nodes when failures or invalid shares prevent threshold assembly.
- `PARALLEL`: queries all configured nodes concurrently and assembles from any threshold-sized valid subset.

## Run Locally

### 1. Run VRF nodes

Open separate terminals:

```powershell
cd C:\Users\shaur\vrf-k\vrf-node
$env:NODE_ID='node-1'; $env:SERVER_PORT='8081'; mvn spring-boot:run
```

```powershell
cd C:\Users\shaur\vrf-k\vrf-node
$env:NODE_ID='node-2'; $env:SERVER_PORT='8082'; mvn spring-boot:run
```

```powershell
cd C:\Users\shaur\vrf-k\vrf-node
$env:NODE_ID='node-3'; $env:SERVER_PORT='8083'; mvn spring-boot:run
```

```powershell
cd C:\Users\shaur\vrf-k\vrf-node
$env:NODE_ID='node-4'; $env:SERVER_PORT='8084'; mvn spring-boot:run
```

### 2. Run coordinator

```powershell
cd C:\Users\shaur\vrf-k\coordinator
$env:VRF_NODES='http://localhost:8081,http://localhost:8082,http://localhost:8083,http://localhost:8084'
$env:VRF_THRESHOLD='3'
$env:SERVER_PORT='8080'
mvn spring-boot:run
```

### 3. Open dashboard

- [http://localhost:8080/dashboard.html](http://localhost:8080/dashboard.html)

## Run With Docker Compose

From project root:

```powershell
cd C:\Users\shaur\vrf-k
docker compose up --build
```

Services:

- coordinator: `http://localhost:8080`
- node-1: `http://localhost:8081`
- node-2: `http://localhost:8082`
- node-3: `http://localhost:8083`
- node-4: `http://localhost:8084`

Stop:

```powershell
docker compose down
```

## Quick Checks

Single request:

```powershell
Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/vrf" -ContentType "application/json" -Body '{"input":"some-data","mode":"NORMAL"}'
```

Configure threshold and modeled costs:

```powershell
Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/coordinator/settings" -ContentType "application/json" -Body '{"threshold":3,"requestDelayMs":0,"requestJitterMs":0,"networkDelayMs":0,"networkJitterMs":0,"perNodeOverheadMs":0,"hashToCurveCostMs":3,"scalarMultiplicationCostMs":7,"pairingCostMs":12,"g1AddCostMs":1,"interpolationCostMs":1,"verificationStrategy":"COMPARE","retryFailureProbability":0.0}'
```

Disable / recover node:

```powershell
Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/nodes/node-2/fail"
Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/nodes/node-2/recover"
```

Configure malicious share:

```powershell
Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/nodes/node-2/malicious/config" -ContentType "application/json" -Body '{"attackType":"INVALID_SHARE_ATTACK","probability":1.0}'
Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/nodes/node-2/malicious/disable"
```

Configure malicious withholding:

```powershell
Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/nodes/node-2/malicious/config" -ContentType "application/json" -Body '{"attackType":"WITHHOLD_SHARE_ATTACK","probability":1.0}'
```

Metrics:

```powershell
Invoke-RestMethod -Method Get -Uri "http://localhost:8080/api/metrics/recent?limit=20"
Invoke-RestMethod -Method Get -Uri "http://localhost:8080/api/metrics/summary"
```

## Load Tester

```powershell
cd C:\Users\shaur\vrf-k\load-tester
python run_experiment.py --url http://localhost:8080/api/vrf --requests 1000 --concurrency 10 --mode RETRY --threshold 3 --failed-nodes 1 --output results/retry_t3_f1.csv
```

Useful curve inputs:

- vary `--mode` across `NORMAL`, `RETRY`, and `PARALLEL`;
- vary `--threshold`;
- vary `--failed-nodes`;
- vary `--malicious-nodes`;
- vary network delays, unit operation costs, and `verificationStrategy` through `/api/coordinator/settings`.

## Collected Metrics

Per request:

- `mode`, `input`, `scheme`, `threshold`
- `success`, `errorType`
- `latencyMs`, `generationTimeMs`, `assemblyTimeMs`, `verificationTimeMs`
- `generationComplexityMs`, `assemblyComplexityMs`, `verificationComplexityMs`, `cryptoComplexityMs`
- `shareVerificationComplexityMs`, `aggregateVerificationComplexityMs`
- `generationOperationCount`, `shareVerificationOperationCount`, `assemblyOperationCount`, `aggregateVerificationOperationCount`, `cryptoOperationCount`
- `individualProofBytes`, `aggregateProofBytes`, `verificationStrategy`
- `retryCount`, `nodesContacted`, `sharesCollected`
- `transferredBytes`, `proofSizeBytes`

Aggregated:

- request counts and success/error rates
- average, p95, p99, min, max latency
- throughput
- average retries
- average nodes contacted
- average shares collected
- average transferred bytes
- average generation, assembly, verification, and total crypto complexity
- average crypto operation count
- average individual proof bytes and aggregate proof bytes
