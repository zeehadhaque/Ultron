module.exports = async function handler(req, res) {
  if (req.method !== "POST") {
    return res.status(405).json({ error: "POST only" });
  }
  const { grantType = "authorization_code", code, codeVerifier, redirectUri, refreshToken } = req.body || {};
  const clientId = process.env.GOOGLE_CLIENT_ID;
  const clientSecret = process.env.GOOGLE_CLIENT_SECRET || "";

  if (!clientId) {
    return res.status(503).json({
      error: "GOOGLE_CLIENT_ID is not configured on backend.",
      spokenError: "Google OAuth client ID is not configured on the server."
    });
  }

  const params = new URLSearchParams();
  params.set("client_id", clientId);
  if (clientSecret) params.set("client_secret", clientSecret);

  if (grantType === "refresh_token") {
    if (!refreshToken) return res.status(400).json({ error: "refreshToken required" });
    params.set("grant_type", "refresh_token");
    params.set("refresh_token", refreshToken);
  } else {
    if (!code) return res.status(400).json({ error: "code required" });
    params.set("grant_type", "authorization_code");
    params.set("code", code);
    params.set("redirect_uri", redirectUri || process.env.GOOGLE_REDIRECT_URI || "com.ultron.app:/oauth2redirect");
    if (codeVerifier) params.set("code_verifier", codeVerifier);
  }

  try {
    const r = await fetch("https://oauth2.googleapis.com/token", {
      method: "POST",
      headers: { "Content-Type": "application/x-www-form-urlencoded" },
      body: params.toString()
    });
    const data = await r.json();
    return res.status(r.status).json(data);
  } catch (err) {
    return res.status(502).json({ error: err.message });
  }
};
