const http = require("http");
const fs = require("fs");
const path = require("path");

// Lightweight .env loader (no external deps required)
const envPath = path.join(__dirname, ".env");
if (fs.existsSync(envPath)) {
  for (const line of fs.readFileSync(envPath, "utf8").split(/\r?\n/)) {
    const trimmed = line.trim();
    if (!trimmed || trimmed.startsWith("#")) continue;
    const eq = trimmed.indexOf("=");
    if (eq > 0) {
      const k = trimmed.slice(0, eq).trim();
      const v = trimmed.slice(eq + 1).trim();
      if (!(k in process.env)) process.env[k] = v;
    }
  }
}

const routes = {
  "/api/ultron": require("./api/ultron"),
  "/api/youtube": require("./api/youtube"),
  "/api/calendar": require("./api/calendar"),
  "/api/stocks": require("./api/stocks"),
  "/api/call-notes": require("./api/call-notes"),
  "/api/oauth": require("./api/oauth"),
  "/api/twilio": require("./api/twilio")
};

function wrapRes(res) {
  res.status = code => {
    res.statusCode = code;
    return res;
  };
  res.json = obj => {
    if (!res.headersSent) {
      res.setHeader("Content-Type", "application/json; charset=utf-8");
    }
    res.end(JSON.stringify(obj));
    return res;
  };
  res.send = body => {
    res.end(body);
    return res;
  };
  return res;
}

const server = http.createServer(async (req, res) => {
  const urlObj = new URL(req.url, `http://${req.headers.host || "localhost"}`);
  req.query = Object.fromEntries(urlObj.searchParams.entries());

  if (urlObj.pathname === "/health") {
    return wrapRes(res).status(200).json({ ok: true, service: "ultron-backend" });
  }

  const handler = routes[urlObj.pathname];
  if (!handler) {
    return wrapRes(res).status(404).json({ error: "Not found" });
  }

  let raw = "";
  req.on("data", chunk => { raw += chunk; });
  req.on("end", async () => {
    if (raw) {
      try {
        req.body = JSON.parse(raw);
      } catch {
        req.body = {};
      }
    } else {
      req.body = {};
    }
    try {
      await handler(req, wrapRes(res));
    } catch (err) {
      wrapRes(res).status(500).json({ error: err.message });
    }
  });
});

const port = Number(process.env.PORT || 3000);
server.listen(port, "0.0.0.0", () => {
  console.log(`Ultron backend listening on http://0.0.0.0:${port}`);
});
