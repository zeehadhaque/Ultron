const BASE_SYSTEM_LINES = [
  "You are Ultron, a sharp, confident personal AI assistant.",
  "Reply in the user's language (Hindi, English or Hinglish). Keep spoken replies under 3 sentences unless structured summary is explicitly requested.",
  "Never invent facts about the user's channel, calendar or money. If you don't have the data, say so.",
  "Stock talk is information only, never buy or sell advice. Never suggest placing trades.",
  "Never claim to have posted a YouTube reply or booked a Calendar event unless confirmed by the user."
];

function buildSystemPrompt(memory = [], extraContext = "", systemAddendum = "") {
  const lines = [...BASE_SYSTEM_LINES];
  if (Array.isArray(memory) && memory.length > 0) {
    lines.push("What you remember about the user:\n- " + memory.join("\n- "));
  }
  if (extraContext) {
    lines.push("Live context:\n" + extraContext);
  }
  if (systemAddendum) {
    lines.push(systemAddendum);
  }
  lines.push("If the user tells you a lasting fact about themselves, end your reply with a line: MEMORY: <the fact>.");
  return lines.join("\n");
}

function sanitizeHistory(history) {
  if (!Array.isArray(history)) return [];
  const valid = [];
  for (const h of history.slice(-16)) {
    if (!h || (h.role !== "user" && h.role !== "model") || !Array.isArray(h.parts)) continue;
    const text = h.parts
      .map(p => (p && typeof p.text === "string" ? p.text : ""))
      .join("\n")
      .trim();
    if (!text) continue;
    if (valid.length === 0 && h.role !== "user") {
      // Gemini contents must start with a user turn
      continue;
    }
    const prev = valid[valid.length - 1];
    if (prev && prev.role === h.role) {
      prev.parts[0].text = `${prev.parts[0].text}\n${text}`;
    } else {
      valid.push({ role: h.role, parts: [{ text }] });
    }
  }
  // Ensure history does not end on a user turn because the new message is appended as a user turn
  while (valid.length > 0 && valid[valid.length - 1].role === "user") {
    valid.pop();
  }
  return valid.slice(-12);
}

async function callGemini({ message, history = [], memory = [], extraContext = "", systemAddendum = "" }) {
  const apiKey = process.env.GEMINI_API_KEY;
  if (!apiKey) {
    const err = new Error("GEMINI_API_KEY is not configured on the backend.");
    err.spoken = "I could not think right now because my Gemini key is missing on the server.";
    err.statusCode = 503;
    throw err;
  }

  const model = process.env.GEMINI_MODEL || "gemini-flash-latest";
  const systemText = buildSystemPrompt(memory, extraContext, systemAddendum);
  const safeHistory = sanitizeHistory(history);

  const resp = await fetch(
    `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(model)}:generateContent`,
    {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        "x-goog-api-key": apiKey
      },
      body: JSON.stringify({
        systemInstruction: { parts: [{ text: systemText }] },
        contents: [...safeHistory, { role: "user", parts: [{ text: message }] }]
      })
    }
  );

  if (!resp.ok) {
    const detail = await resp.text();
    const err = new Error(`Gemini error ${resp.status}: ${detail}`);
    err.spoken = "I could not reach Gemini right now. Please try again in a moment.";
    err.statusCode = 502;
    throw err;
  }

  const data = await resp.json();
  let reply = data?.candidates?.[0]?.content?.parts?.map(p => p.text || "").join("") || "...";

  let remember = null;
  const match = reply.match(/\n?MEMORY:\s*(.+)\s*$/);
  if (match) {
    remember = match[1].trim();
    reply = reply.replace(match[0], "").trim();
  }

  return { reply, remember };
}

async function callElevenLabs(text) {
  const apiKey = process.env.ELEVENLABS_API_KEY;
  const voiceId = process.env.ELEVENLABS_VOICE_ID;
  if (!text) {
    return { audio: null, voiceError: null };
  }
  if (!apiKey || !voiceId) {
    return {
      audio: null,
      voiceError: "ElevenLabs voice is not configured on the backend; using device speech if enabled."
    };
  }
  try {
    const resp = await fetch(
      `https://api.elevenlabs.io/v1/text-to-speech/${encodeURIComponent(voiceId)}`,
      {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          "xi-api-key": apiKey,
          "Accept": "audio/mpeg"
        },
        body: JSON.stringify({
          text,
          model_id: "eleven_multilingual_v2"
        })
      }
    );
    if (!resp.ok) {
      const detail = await resp.text().catch(() => "");
      return {
        audio: null,
        voiceError: `ElevenLabs TTS failed (HTTP ${resp.status})${detail ? `: ${detail.slice(0, 120)}` : ""}`
      };
    }
    const buf = Buffer.from(await resp.arrayBuffer());
    return { audio: buf.toString("base64"), voiceError: null };
  } catch (err) {
    return {
      audio: null,
      voiceError: `ElevenLabs TTS network error: ${err.message}`
    };
  }
}

module.exports = { callGemini, callElevenLabs, sanitizeHistory };
