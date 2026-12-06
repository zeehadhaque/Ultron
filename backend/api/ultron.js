const { callGemini, callElevenLabs } = require("./_lib/ultronCore");

module.exports = async function handler(req, res) {
  if (req.method !== "POST") {
    return res.status(405).json({ error: "POST only" });
  }

  const { message, history = [], memory = [], context = "" } = req.body || {};
  if (!message || typeof message !== "string") {
    return res.status(400).json({ error: "message is required" });
  }

  try {
    const { reply, remember } = await callGemini({
      message,
      history,
      memory,
      extraContext: context
    });
    const { audio, voiceError } = await callElevenLabs(reply);
    return res.status(200).json({ reply, audio, voiceError, remember });
  } catch (err) {
    return res.status(err.statusCode || 500).json({
      error: err.message,
      spokenError: err.spoken || "Something went wrong reaching my brain."
    });
  }
};
