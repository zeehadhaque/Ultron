const { callGemini, callElevenLabs } = require("./_lib/ultronCore");

module.exports = async function handler(req, res) {
  if (req.method !== "POST") {
    return res.status(405).json({ error: "POST only" });
  }
  const { transcript, memory = [] } = req.body || {};
  if (!transcript || typeof transcript !== "string") {
    return res.status(400).json({
      error: "transcript is required",
      spokenError: "Please record or paste a call transcript first."
    });
  }

  try {
    const prompt = [
      "Summarize this speakerphone call transcript and extract concrete action items.",
      "Return ONLY valid JSON: {\"summary\": string, \"actionItems\": [string], \"spokenReply\": string}",
      "Transcript:\n" + transcript
    ].join("\n");

    const { reply } = await callGemini({
      message: prompt,
      memory,
      systemAddendum: "Return strictly raw JSON without markdown fences."
    });

    let parsed;
    try {
      const cleaned = reply.replace(/^```json\s*/i, "").replace(/```$/i, "").trim();
      parsed = JSON.parse(cleaned);
    } catch {
      parsed = {
        summary: reply,
        actionItems: [],
        spokenReply: reply
      };
    }

    const { audio, voiceError } = await callElevenLabs(parsed.spokenReply || parsed.summary);
    return res.status(200).json({ ...parsed, audio, voiceError });
  } catch (err) {
    return res.status(err.statusCode || 500).json({
      error: err.message,
      spokenError: err.spoken || "I couldn't summarize that call transcript right now."
    });
  }
};
