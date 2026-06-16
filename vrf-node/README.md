# VRF Node

Spring Boot participant node for the threshold BLS VRF execution model. The node returns one modeled share for the configured scheme profile and can be placed into failure, delay, or malicious-share modes for experiments.

## Requirements

- Java 17+
- Maven 3.9+

## Configuration

- `SERVER_PORT` (default `8081`)
- `NODE_ID` (default `node-1`)
- `VRF_SCHEME_NAME` (default `BLS_VRF`)
- `VRF_SECRET_SEED` (default derived from `NODE_ID` for local demos)
- `HASH_TO_CURVE_COST_MS` (default `3`)
- `SCALAR_MULTIPLICATION_COST_MS` (default `7`)

## Run

```powershell
cd C:\Users\shaur\vrf-k\vrf-node
mvn spring-boot:run
```

Run with custom env vars:

```powershell
$env:NODE_ID='node-2'
$env:SERVER_PORT='8082'
$env:VRF_SECRET_SEED='demo-secret-share-node-2'
$env:HASH_TO_CURVE_COST_MS='3'
$env:SCALAR_MULTIPLICATION_COST_MS='7'
mvn spring-boot:run
```

## API Checks

### Evaluate Share

```powershell
Invoke-RestMethod -Method Post -Uri "http://localhost:8081/vrf/evaluate" -ContentType "application/json" -Body '{"input":"request-123"}'
```

### Health

```powershell
Invoke-RestMethod -Method Get -Uri "http://localhost:8081/health"
```

### Fail and Recover

```powershell
Invoke-RestMethod -Method Post -Uri "http://localhost:8081/admin/fail"
Invoke-RestMethod -Method Post -Uri "http://localhost:8081/admin/recover"
```

### Set and Clear Delay

```powershell
Invoke-RestMethod -Method Post -Uri "http://localhost:8081/admin/delay" -ContentType "application/json" -Body '{"delayMs":500}'
Invoke-RestMethod -Method Post -Uri "http://localhost:8081/admin/delay/clear"
```

### Malicious Share Corruption

```powershell
Invoke-RestMethod -Method Post -Uri "http://localhost:8081/admin/malicious/config" -ContentType "application/json" -Body '{"attackType":"INVALID_SHARE_ATTACK","probability":1.0}'
Invoke-RestMethod -Method Post -Uri "http://localhost:8081/admin/malicious/disable"
```

### Malicious Share Withholding

```powershell
Invoke-RestMethod -Method Post -Uri "http://localhost:8081/admin/malicious/config" -ContentType "application/json" -Body '{"attackType":"WITHHOLD_SHARE_ATTACK","probability":1.0}'
```
