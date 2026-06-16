# Coordinator

Spring Boot coordinator for the threshold BLS VRF execution model. It acts as an experimental collector: selects nodes, gathers shares, assembles an aggregate proof after the threshold is reached, verifies the aggregate, and records metrics.

## Env Variables

- `SERVER_PORT` (default `8080`)
- `VRF_NODES` (default `http://localhost:8081`)
- `VRF_SCHEME_NAME` (default `BLS_VRF`)
- `VRF_THRESHOLD` (default `3`)
- `HTTP_TIMEOUT_MS` (default `1000`)
- `REQUEST_DELAY_MS`, `REQUEST_JITTER_MS`
- `NETWORK_DELAY_MS`, `NETWORK_JITTER_MS`
- `PER_NODE_OVERHEAD_MS`
- `HASH_TO_CURVE_COST_MS`
- `SCALAR_MULTIPLICATION_COST_MS`
- `PAIRING_COST_MS`
- `G1_ADD_COST_MS`
- `INTERPOLATION_COST_MS`
- `VERIFICATION_STRATEGY` (`INDIVIDUAL`, `AGGREGATE`, or `COMPARE`)
- `RETRY_FAILURE_PROBABILITY`

## Run

```powershell
cd C:\Users\shaur\vrf-k\coordinator
$env:VRF_NODES='http://localhost:8081,http://localhost:8082,http://localhost:8083,http://localhost:8084'
$env:VRF_THRESHOLD='3'
$env:HTTP_TIMEOUT_MS='1000'
mvn spring-boot:run
```

## Dashboard

Open:

- `http://localhost:8080/dashboard.html`

Dashboard blocks:

- node table and actions;
- single threshold VRF request;
- mini experiment;
- model settings;
- recent requests;
- metrics summary.

## API Checks

```powershell
Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/vrf" -ContentType "application/json" -Body '{"input":"req-1","mode":"NORMAL"}'
Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/vrf" -ContentType "application/json" -Body '{"input":"req-2","mode":"RETRY"}'
Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/vrf" -ContentType "application/json" -Body '{"input":"req-3","mode":"PARALLEL"}'
```

```powershell
Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/coordinator/settings" -ContentType "application/json" -Body '{"threshold":3,"requestDelayMs":0,"requestJitterMs":0,"networkDelayMs":0,"networkJitterMs":0,"perNodeOverheadMs":0,"hashToCurveCostMs":3,"scalarMultiplicationCostMs":7,"pairingCostMs":12,"g1AddCostMs":1,"interpolationCostMs":1,"verificationStrategy":"COMPARE","retryFailureProbability":0.0}'
```

```powershell
Invoke-RestMethod -Method Get -Uri "http://localhost:8080/api/nodes"
Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/nodes/node-2/fail"
Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/nodes/node-2/recover"
Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/nodes/node-2/malicious/config" -ContentType "application/json" -Body '{"attackType":"INVALID_SHARE_ATTACK","probability":1.0}'
Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/nodes/node-2/malicious/config" -ContentType "application/json" -Body '{"attackType":"WITHHOLD_SHARE_ATTACK","probability":1.0}'
```

```powershell
Invoke-RestMethod -Method Get -Uri "http://localhost:8080/api/metrics/recent?limit=20"
Invoke-RestMethod -Method Get -Uri "http://localhost:8080/api/metrics/summary"
```
