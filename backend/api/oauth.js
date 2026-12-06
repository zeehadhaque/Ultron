module.exports = async function handler(req, res) {
  if (req.method !== "POST") {
    return res.status(405).json({ error: "POST only" });
  }
  const { grantType = "authorization_code", code, codeVerifier, redirectUri, refreshToken, clientId: bodyClientId } = req.body || {};
  const clientId = (process.env.GOOGLE_CLIENT_ID || bodyClientId || "").trim();
  const clientSecret = (process.env.GOOGLE_CLIENT_SECRET || "").trim();

  if (!clientId) {
    return res.status(503).json({
      error: "GOOGLE_CLIENT_ID is not configured on backend.",
      spokenError: "Google OAuth client ID is not configured on the server."
    });
  }

  const effectiveRedirectUri = redirectUri || process.env.GOOGLE_REDIRECT_URI || "com.ultron.app:/oauth2redirect";
  if (effectiveRedirectUri.startsWith("http://localhost") || effectiveRedirectUri.startsWith("https://")) {
    return res.status(400).json({
      error: "Incompatible Web redirect URI for native Android PKCE flow. Use custom scheme com.ultron.app:/oauth2redirect.",
      spokenError: "Google OAuth redirect URI must use the native Android scheme com.ultron.app:/oauth2redirect."
    });
  }

  const params = new URLSearchParams();
  params.set("client_id", clientId);
  if (clientSecret) params.set("client_secret", clientSecret);

  if (grantType === "refresh_token") {
    if (!refreshToken) {
      return res.status(400).json({
        error: "refreshToken required",
        spokenError: "Your Google refresh token is missing. Please sign in again in Settings."
      });
    }
    params.set("grant_type", "refresh_token");
    params.set("refresh_token", refreshToken);
  } else {
    if (!code) {
      return res.status(400).json({
        error: "code required",
        spokenError: "Google sign-in did not return an authorization code."
      });
    }
    params.set("grant_type", "authorization_code");
    params.set("code", code);
    params.set("redirect_uri", effectiveRedirectUri);
    if (codeVerifier) params.set("code_verifier", codeVerifier);
  }

  try {
    const r = await fetch("https://oauth2.googleapis.com/token", {
      method: "POST",
      headers: { "Content-Type": "application/x-www-form-urlencoded" },
      body: params.toString()
    });
    const data = await r.json();
    if (!r.ok) {
      const detail = data?.error_description || data?.error || `HTTP ${r.status}`;
      return res.status(r.status).json({
        ...data,
        error: detail,
        spokenError: `Google sign-in failed: ${detail}. Check that you used an Android OAuth client ID with custom URI scheme enabled.`
      });
    }
    return res.status(200).json(data);
  } catch (err) {
    return res.status(502).json({
      error: err.message,
      spokenError: "I couldn't reach Google OAuth right now. Please try again."
    });
  }
};
