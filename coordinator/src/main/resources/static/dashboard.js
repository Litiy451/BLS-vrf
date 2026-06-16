const nodesTableBody = document.querySelector("#nodesTable tbody");
const recentTableBody = document.querySelector("#recentTable tbody");

const nodesMessage = document.getElementById("nodesMessage");
const recentMessage = document.getElementById("recentMessage");
const singleResponse = document.getElementById("singleResponse");
const experimentProgress = document.getElementById("experimentProgress");
const experimentSummary = document.getElementById("experimentSummary");
const settingsMessage = document.getElementById("settingsMessage");
const summaryOutput = document.getElementById("summaryOutput");
const summaryMessage = document.getElementById("summaryMessage");
let lastRecentSignature = "";
let lastSummarySignature = "";

function setTextIfExists(element, text) {
  if (element) {
    element.textContent = text;
  }
}

async function api(url, options = {}) {
  const response = await fetch(url, { cache: "no-store", ...options });
  const text = await response.text();
  let data = null;
  if (text) {
    try {
      data = JSON.parse(text);
    } catch (e) {
      throw new Error(`Invalid JSON response from ${url}`);
    }
  }
  if (!response.ok) {
    const msg = data?.message || response.statusText;
    throw new Error(msg);
  }
  return data;
}

function formatJson(value) {
  return JSON.stringify(value, null, 2);
}

function createActionButton(label, onClick, className = "btn") {
  const button = document.createElement("button");
  button.textContent = label;
  button.className = className;
  button.addEventListener("click", onClick);
  return button;
}

async function loadNodes() {
  try {
    const nodes = await api("/api/nodes");
    nodesTableBody.innerHTML = "";

    nodes.forEach((node) => {
      const tr = document.createElement("tr");
      tr.innerHTML = `
        <td>${node.nodeId}</td>
        <td>${node.url}</td>
        <td>${node.scheme ?? "-"}</td>
        <td>${node.status}</td>
        <td>${node.failed}</td>
        <td>${node.delayMs}</td>
        <td>${node.malicious}</td>
        <td>${node.attackType ?? "-"}</td>
        <td>${node.attackProbability ?? 0}</td>
        <td><div class="actions"></div></td>
      `;

      const actions = tr.querySelector(".actions");
      actions.appendChild(createActionButton("Fail", () => performNodeAction(node.nodeId, "fail")));
      actions.appendChild(createActionButton("Recover", () => performNodeAction(node.nodeId, "recover")));
      actions.appendChild(createActionButton("Set delay", () => setNodeDelay(node.nodeId)));
      actions.appendChild(createActionButton("Clear delay", () => performNodeAction(node.nodeId, "delay/clear")));
      actions.appendChild(createActionButton("Attack config", () => configureAttack(node.nodeId)));
      actions.appendChild(createActionButton("Attack off", () => performNodeAction(node.nodeId, "malicious/disable")));

      nodesTableBody.appendChild(tr);
    });

    nodesMessage.textContent = `Loaded ${nodes.length} node(s)`;
  } catch (error) {
    nodesMessage.textContent = `Node loading error: ${error.message}`;
  }
}

async function performNodeAction(nodeId, action) {
  try {
    await api(`/api/nodes/${encodeURIComponent(nodeId)}/${action}`, { method: "POST" });
    await loadNodes();
    await loadRecent();
    await loadSummary();
  } catch (error) {
    nodesMessage.textContent = `Action failed for ${nodeId}: ${error.message}`;
  }
}

async function setNodeDelay(nodeId) {
  const value = window.prompt("Enter delayMs (>= 0):", "500");
  if (value === null) {
    return;
  }

  const delayMs = Number(value);
  if (!Number.isFinite(delayMs) || delayMs < 0) {
    nodesMessage.textContent = "Invalid delay value";
    return;
  }

  try {
    await api(`/api/nodes/${encodeURIComponent(nodeId)}/delay`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ delayMs })
    });
    await loadNodes();
  } catch (error) {
    nodesMessage.textContent = `Delay update failed: ${error.message}`;
  }
}

async function configureAttack(nodeId) {
  const attackType = window.prompt(
    "Attack type: INVALID_SHARE_ATTACK or WITHHOLD_SHARE_ATTACK",
    "INVALID_SHARE_ATTACK"
  );
  if (attackType === null) {
    return;
  }

  const normalizedType = attackType.trim().toUpperCase();
  if (!["INVALID_SHARE_ATTACK", "WITHHOLD_SHARE_ATTACK"].includes(normalizedType)) {
    nodesMessage.textContent = "Invalid attack type";
    return;
  }

  const value = window.prompt("Attack probability (0.0 - 1.0):", "0.3");
  if (value === null) {
    return;
  }

  const probability = Number(value);
  if (!Number.isFinite(probability) || probability < 0 || probability > 1) {
    nodesMessage.textContent = "Invalid attack probability";
    return;
  }

  try {
    await api(`/api/nodes/${encodeURIComponent(nodeId)}/malicious/config`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ attackType: normalizedType, probability })
    });
    await loadNodes();
  } catch (error) {
    nodesMessage.textContent = `Attack config failed: ${error.message}`;
  }
}

async function sendSingleRequest(event) {
  event.preventDefault();
  const input = document.getElementById("singleInput").value.trim();
  const mode = document.getElementById("singleMode").value;

  try {
    const result = await api("/api/vrf", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ input, mode })
    });

    singleResponse.textContent = formatJson(result);
    await loadRecent();
    await loadSummary();
  } catch (error) {
    singleResponse.textContent = formatJson({ success: false, message: error.message });
  }
}

async function runExperiment(event) {
  event.preventDefault();

  const requestsCount = Number(document.getElementById("expRequests").value);
  const concurrency = Number(document.getElementById("expConcurrency").value);
  const mode = document.getElementById("expMode").value;

  if (requestsCount <= 0 || concurrency <= 0) {
    experimentProgress.textContent = "requestsCount and concurrency must be > 0";
    return;
  }

  experimentProgress.textContent = "Running experiment...";
  experimentSummary.textContent = "";

  let done = 0;

  async function worker(workerId) {
    while (true) {
      const current = done;
      if (current >= requestsCount) {
        return;
      }
      done += 1;
      const index = done;

      const payload = {
        input: `exp-${Date.now()}-${workerId}-${index}`,
        mode
      };

      try {
        await api("/api/vrf", {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify(payload)
        });
      } catch (_) {
      }

      if (index % 10 === 0 || index === requestsCount) {
        experimentProgress.textContent = `Progress: ${index}/${requestsCount}`;
      }
    }
  }

  const workerCount = Math.min(concurrency, requestsCount);
  const workers = Array.from({ length: workerCount }, (_, i) => worker(i + 1));
  await Promise.all(workers);

  const summary = await api(`/api/metrics/summary?_ts=${Date.now()}`);
  experimentProgress.textContent = `Completed: ${requestsCount} requests`;
  experimentSummary.textContent = formatJson(summary);

  await loadRecent();
  await loadSummary();
}

function readNumericInput(id) {
  return Number(document.getElementById(id).value);
}

function fillSettings(settings) {
  document.getElementById("threshold").value = settings.threshold;
  document.getElementById("requestDelayMs").value = settings.requestDelayMs;
  document.getElementById("requestJitterMs").value = settings.requestJitterMs;
  document.getElementById("networkDelayMs").value = settings.networkDelayMs;
  document.getElementById("networkJitterMs").value = settings.networkJitterMs;
  document.getElementById("perNodeOverheadMs").value = settings.perNodeOverheadMs;
  document.getElementById("hashToCurveCostMs").value = settings.hashToCurveCostMs;
  document.getElementById("scalarMultiplicationCostMs").value = settings.scalarMultiplicationCostMs;
  document.getElementById("pairingCostMs").value = settings.pairingCostMs;
  document.getElementById("g1AddCostMs").value = settings.g1AddCostMs;
  document.getElementById("interpolationCostMs").value = settings.interpolationCostMs;
  document.getElementById("verificationStrategy").value = settings.verificationStrategy;
  document.getElementById("retryFailureProbability").value = settings.retryFailureProbability;
}

async function loadSettings() {
  try {
    const settings = await api(`/api/coordinator/settings?_ts=${Date.now()}`);
    fillSettings(settings);
    setTextIfExists(settingsMessage, `Settings loaded at ${new Date().toLocaleTimeString()}`);
  } catch (error) {
    setTextIfExists(settingsMessage, `Settings load error: ${error.message}`);
  }
}

async function applySettings(event) {
  event.preventDefault();
  const settings = {
    threshold: readNumericInput("threshold"),
    requestDelayMs: readNumericInput("requestDelayMs"),
    requestJitterMs: readNumericInput("requestJitterMs"),
    networkDelayMs: readNumericInput("networkDelayMs"),
    networkJitterMs: readNumericInput("networkJitterMs"),
    perNodeOverheadMs: readNumericInput("perNodeOverheadMs"),
    hashToCurveCostMs: readNumericInput("hashToCurveCostMs"),
    scalarMultiplicationCostMs: readNumericInput("scalarMultiplicationCostMs"),
    pairingCostMs: readNumericInput("pairingCostMs"),
    g1AddCostMs: readNumericInput("g1AddCostMs"),
    interpolationCostMs: readNumericInput("interpolationCostMs"),
    verificationStrategy: document.getElementById("verificationStrategy").value,
    retryFailureProbability: readNumericInput("retryFailureProbability")
  };

  try {
    const updated = await api("/api/coordinator/settings", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(settings)
    });
    fillSettings(updated);
    setTextIfExists(settingsMessage, `Settings applied at ${new Date().toLocaleTimeString()}`);
  } catch (error) {
    setTextIfExists(settingsMessage, `Settings apply error: ${error.message}`);
  }
}

async function resetMetrics() {
  const ok = window.confirm("Reset all collected metrics? This clears recent requests and summary.");
  if (!ok) {
    return;
  }

  try {
    await api("/api/metrics/reset", { method: "POST" });
    lastRecentSignature = "";
    lastSummarySignature = "";
    recentTableBody.innerHTML = "";
    summaryOutput.textContent = formatJson({
      totalRequests: 0,
      successfulRequests: 0,
      failedRequests: 0,
      successRate: 0,
      errorRate: 0,
      averageLatencyMs: 0,
      averageGenerationComplexityMs: 0,
      averageAssemblyComplexityMs: 0,
      averageVerificationComplexityMs: 0,
      averageShareVerificationComplexityMs: 0,
      averageAggregateVerificationComplexityMs: 0,
      averageCryptoComplexityMs: 0,
      averageCryptoOperationCount: 0,
      averageIndividualProofBytes: 0,
      averageAggregateProofBytes: 0,
      p95LatencyMs: 0,
      p99LatencyMs: 0,
      minLatencyMs: 0,
      maxLatencyMs: 0,
      throughputRps: 0,
      averageRetries: 0,
      averageNodesContacted: 0,
      averageSharesCollected: 0,
      averageTransferredBytes: 0
    });
    setTextIfExists(recentMessage, `Metrics reset at ${new Date().toLocaleTimeString()}`);
    setTextIfExists(summaryMessage, `Metrics reset at ${new Date().toLocaleTimeString()}`);
    await loadRecent();
    await loadSummary();
  } catch (error) {
    setTextIfExists(recentMessage, `Metrics reset error: ${error.message}`);
  }
}

async function loadRecent() {
  try {
    const recentResponse = await api(`/api/metrics/recent?limit=20&_ts=${Date.now()}`);
    const recent = Array.isArray(recentResponse) ? recentResponse : (recentResponse?.value ?? []);
    if (!Array.isArray(recent)) {
      throw new Error("Unexpected recent metrics format");
    }
    recentTableBody.innerHTML = "";

    recent.forEach((item) => {
      const tr = document.createElement("tr");
      tr.innerHTML = `
        <td>${item.timestamp}</td>
        <td>${item.mode}</td>
        <td>${item.input}</td>
        <td>${item.success}</td>
        <td>${item.successfulNode ?? "-"}</td>
        <td>${item.latencyMs}</td>
        <td>${item.cryptoComplexityMs ?? 0}</td>
        <td>${item.cryptoOperationCount ?? 0}</td>
        <td>${item.verificationStrategy ?? "-"}</td>
        <td>${item.threshold}</td>
        <td>${item.sharesCollected}</td>
        <td>${item.nodesContacted}</td>
        <td>${item.transferredBytes}</td>
        <td>${item.individualProofBytes ?? 0}</td>
        <td>${item.aggregateProofBytes ?? 0}</td>
        <td>${item.errorType ?? "-"}</td>
      `;
      recentTableBody.appendChild(tr);
    });
    const currentSignature = JSON.stringify(recent.map((r) => r.requestId));
    const changed = lastRecentSignature !== "" && currentSignature !== lastRecentSignature;
    lastRecentSignature = currentSignature;
    nodesMessage.textContent = `Recent updated: ${recent.length} row(s)`;
    setTextIfExists(
      recentMessage,
      changed
        ? `Recent changed at ${new Date().toLocaleTimeString()}`
        : `Recent unchanged at ${new Date().toLocaleTimeString()}`
    );
  } catch (error) {
    recentTableBody.innerHTML = "";
    nodesMessage.textContent = `Recent refresh error: ${error.message}`;
    setTextIfExists(recentMessage, `Recent refresh error: ${error.message}`);
  }
}

async function loadSummary() {
  try {
    const summary = await api(`/api/metrics/summary?_ts=${Date.now()}`);
    summaryOutput.textContent = formatJson(summary);
    const currentSignature = JSON.stringify(summary);
    const changed = lastSummarySignature !== "" && currentSignature !== lastSummarySignature;
    lastSummarySignature = currentSignature;
    setTextIfExists(
      summaryMessage,
      changed
        ? `Summary changed at ${new Date().toLocaleTimeString()}`
        : `Summary unchanged at ${new Date().toLocaleTimeString()}`
    );
  } catch (error) {
    summaryOutput.textContent = formatJson({ message: error.message });
    setTextIfExists(summaryMessage, `Summary refresh error: ${error.message}`);
  }
}

document.getElementById("refreshNodesBtn").addEventListener("click", loadNodes);
document.getElementById("reloadSettingsBtn").addEventListener("click", loadSettings);
document.getElementById("settingsForm").addEventListener("submit", applySettings);
document.getElementById("resetMetricsBtn").addEventListener("click", resetMetrics);
document.getElementById("singleRequestForm").addEventListener("submit", sendSingleRequest);
document.getElementById("experimentForm").addEventListener("submit", runExperiment);

loadNodes();
loadSettings();
loadRecent();
loadSummary();
