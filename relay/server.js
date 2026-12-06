const crypto = require("crypto");
const http = require("http");
const { URL } = require("url");
const { WebSocketServer, WebSocket } = require("ws");

const PORT = Number(process.env.PORT || 8080);
const AUTH_TOKEN = process.env.AUTH_TOKEN || "";

if (!AUTH_TOKEN) {
  console.warn(
    "[WARN] AUTH_TOKEN is not set. Set AUTH_TOKEN in your environment before deploying."
  );
}

/**
 * Constant-time string comparison to avoid timing leaks on Bearer token checks.
 */
function isAuthorized(candidate) {
  if (!AUTH_TOKEN || typeof candidate !== "string") return false;
  const a = Buffer.from(candidate);
  const b = Buffer.from(AUTH_TOKEN);
  if (a.length !== b.length) return false;
  return crypto.timingSafeEqual(a, b);
}

function extractBearerToken(req, parsedUrl) {
  const authHeader = req.headers.authorization || "";
  if (authHeader.startsWith("Bearer ")) {
    return authHeader.slice(7).trim();
  }
  const queryToken = parsedUrl.searchParams.get("token");
  return queryToken ? queryToken.trim() : "";
}

function sendJson(res, statusCode, payload) {
  const body = JSON.stringify(payload);
  res.writeHead(statusCode, {
    "Content-Type": "application/json",
    "Content-Length": Buffer.byteLength(body),
  });
  res.end(body);
}

function readJsonBody(req, maxBytes = 4096) {
  return new Promise((resolve, reject) => {
    let size = 0;
    const chunks = [];
    req.on("data", (chunk) => {
      size += chunk.length;
      if (size > maxBytes) {
        reject(new Error("Payload too large"));
        req.destroy();
        return;
      }
      chunks.push(chunk);
    });
    req.on("end", () => {
      try {
        const raw = Buffer.concat(chunks).toString("utf8");
        resolve(raw ? JSON.parse(raw) : {});
      } catch {
        reject(new Error("Invalid JSON"));
      }
    });
    req.on("error", reject);
  });
}

const server = http.createServer(async (req, res) => {
  const parsedUrl = new URL(req.url || "/", `http://${req.headers.host || "localhost"}`);

  if (req.method === "GET" && parsedUrl.pathname === "/health") {
    return sendJson(res, 200, {
      status: "ok",
      connectedAgents: wss.clients.size,
      serverTime: Date.now(),
    });
  }

  if (req.method === "POST" && parsedUrl.pathname === "/trigger") {
    const token = extractBearerToken(req, parsedUrl);
    if (!isAuthorized(token)) {
      return sendJson(res, 401, { error: "Unauthorized" });
    }

    let body;
    try {
      body = await readJsonBody(req);
    } catch (err) {
      return sendJson(res, 400, { error: err.message });
    }

    const action = body.action;
    if (action !== "kill" && action !== "hide") {
      return sendJson(res, 400, { error: "action must be 'kill' or 'hide'" });
    }

    const command = {
      type: "command",
      id: typeof body.id === "string" && body.id ? body.id : crypto.randomUUID(),
      action,
      timestamp: typeof body.timestamp === "number" ? body.timestamp : Date.now(),
    };

    const encoded = JSON.stringify(command);
    let deliveredTo = 0;
    for (const client of wss.clients) {
      if (client.readyState === WebSocket.OPEN) {
        client.send(encoded);
        deliveredTo += 1;
      }
    }

    console.log(
      `[TRIGGER] action=${command.action} id=${command.id} deliveredTo=${deliveredTo}`
    );
    return sendJson(res, 200, {
      ok: true,
      id: command.id,
      action: command.action,
      deliveredTo,
    });
  }

  sendJson(res, 404, { error: "Not found" });
});

const wss = new WebSocketServer({ noServer: true });

server.on("upgrade", (req, socket, head) => {
  const parsedUrl = new URL(req.url || "/", `http://${req.headers.host || "localhost"}`);
  if (parsedUrl.pathname !== "/ws" && parsedUrl.pathname !== "/") {
    socket.write("HTTP/1.1 404 Not Found\r\n\r\n");
    socket.destroy();
    return;
  }

  const token = extractBearerToken(req, parsedUrl);
  if (!isAuthorized(token)) {
    socket.write("HTTP/1.1 401 Unauthorized\r\n\r\n");
    socket.destroy();
    return;
  }

  wss.handleUpgrade(req, socket, head, (ws) => {
    wss.emit("connection", ws, req);
  });
});

wss.on("connection", (ws) => {
  ws.isAlive = true;
  ws.on("pong", () => {
    ws.isAlive = true;
  });

  ws.send(JSON.stringify({ type: "welcome", serverTime: Date.now() }));
  console.log(`[WS] Agent connected (total=${wss.clients.size})`);

  ws.on("close", () => {
    console.log(`[WS] Agent disconnected (total=${wss.clients.size})`);
  });
});

// Periodically prune dead sockets left behind by sudden network drops.
const heartbeatInterval = setInterval(() => {
  for (const ws of wss.clients) {
    if (!ws.isAlive) {
      ws.terminate();
      continue;
    }
    ws.isAlive = false;
    ws.ping();
  }
}, 30000);

wss.on("close", () => clearInterval(heartbeatInterval));

server.listen(PORT, "0.0.0.0", () => {
  console.log(`MacPanic relay listening on port ${PORT}`);
});
