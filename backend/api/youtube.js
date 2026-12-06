const { callGemini, callElevenLabs } = require("./_lib/ultronCore");

function extractBearer(req) {
  const auth = req.headers?.authorization || "";
  return auth.startsWith("Bearer ") ? auth.slice(7).trim() : "";
}

function buildFallbackCommentSummary(comments, warning) {
  if (comments.length > 0) {
    return `${comments.length} recent comment${comments.length === 1 ? "" : "s"} fetched. ${warning}`;
  }
  return `Channel stats loaded. ${warning}`;
}

module.exports = async function handler(req, res) {
  const token = extractBearer(req) || req.body?.accessToken || "";
  if (!token) {
    return res.status(401).json({
      error: "Google OAuth token required",
      spokenError: "I couldn't reach YouTube, check your login."
    });
  }

  const action = (req.query?.action || req.body?.action || "summary").toString();

  if (action === "reply") {
    const { confirmed, parentId, textOriginal } = req.body || {};
    if (confirmed !== true) {
      return res.status(400).json({
        error: "Explicit user confirmation required before posting any YouTube reply.",
        spokenError: "I will not post that reply until you confirm it."
      });
    }
    if (!parentId || !textOriginal) {
      return res.status(400).json({ error: "parentId and textOriginal are required" });
    }
    try {
      const r = await fetch("https://www.googleapis.com/youtube/v3/comments?part=snippet", {
        method: "POST",
        headers: {
          "Authorization": `Bearer ${token}`,
          "Content-Type": "application/json"
        },
        body: JSON.stringify({
          snippet: { parentId, textOriginal }
        })
      });
      if (!r.ok) {
        const detail = await r.text();
        return res.status(r.status).json({
          error: detail,
          spokenError: "Your YouTube login is read-only or lacks reply permission, so I did not post it."
        });
      }
      const created = await r.json();
      return res.status(200).json({ posted: true, comment: created });
    } catch (err) {
      return res.status(502).json({
        error: err.message,
        spokenError: "I couldn't reach YouTube, check your login."
      });
    }
  }

  try {
    const chResp = await fetch(
      "https://www.googleapis.com/youtube/v3/channels?part=snippet,statistics,contentDetails&mine=true",
      { headers: { Authorization: `Bearer ${token}` } }
    );
    if (!chResp.ok) {
      return res.status(chResp.status).json({
        error: await chResp.text(),
        spokenError: "I couldn't reach YouTube, check your login."
      });
    }
    const chData = await chResp.json();
    const channel = chData.items?.[0];
    if (!channel) {
      return res.status(404).json({
        error: "No YouTube channel found for this Google account.",
        spokenError: "I couldn't find a YouTube channel on that Google account."
      });
    }

    const uploadsId = channel.contentDetails?.relatedPlaylists?.uploads;
    let videos = [];
    if (uploadsId) {
      const plResp = await fetch(
        `https://www.googleapis.com/youtube/v3/playlistItems?part=contentDetails&maxResults=6&playlistId=${encodeURIComponent(uploadsId)}`,
        { headers: { Authorization: `Bearer ${token}` } }
      );
      if (plResp.ok) {
        const plData = await plResp.json();
        const ids = (plData.items || []).map(i => i.contentDetails?.videoId).filter(Boolean);
        if (ids.length > 0) {
          const vResp = await fetch(
            `https://www.googleapis.com/youtube/v3/videos?part=snippet,statistics&id=${encodeURIComponent(ids.join(","))}`,
            { headers: { Authorization: `Bearer ${token}` } }
          );
          if (vResp.ok) {
            const vData = await vResp.json();
            videos = (vData.items || []).map(v => ({
              id: v.id,
              title: v.snippet?.title || "",
              publishedAt: v.snippet?.publishedAt || "",
              views: Number(v.statistics?.viewCount || 0),
              likes: Number(v.statistics?.likeCount || 0),
              comments: Number(v.statistics?.commentCount || 0)
            }));
          }
        }
      }
    }

    let comments = [];
    for (const v of videos.slice(0, 3)) {
      const cResp = await fetch(
        `https://www.googleapis.com/youtube/v3/commentThreads?part=snippet&maxResults=5&order=time&videoId=${encodeURIComponent(v.id)}`,
        { headers: { Authorization: `Bearer ${token}` } }
      );
      if (cResp.ok) {
        const cData = await cResp.json();
        for (const item of cData.items || []) {
          const top = item.snippet?.topLevelComment;
          if (top) {
            comments.push({
              commentId: top.id,
              videoId: v.id,
              videoTitle: v.title,
              author: top.snippet?.authorDisplayName || "Viewer",
              text: top.snippet?.textDisplay || ""
            });
          }
        }
      }
    }

    let aiInsights = {
      commentSummary: "No recent comments found.",
      replyDrafts: [],
      videoIdeas: []
    };
    let insightsWarning = null;

    if (!process.env.GEMINI_API_KEY) {
      insightsWarning = "GEMINI_API_KEY is missing on the server; AI comment summaries, reply drafts, and video ideas are unavailable.";
      aiInsights.commentSummary = buildFallbackCommentSummary(comments, insightsWarning);
    } else if (videos.length > 0 || comments.length > 0) {
      const prompt = [
        "Analyze these real YouTube channel stats and comments. Return ONLY valid JSON with keys:",
        '{"commentSummary": string, "replyDrafts": [{"commentId": string, "author": string, "draft": string}], "videoIdeas": [string, string, string, string, string]}',
        "Videos: " + JSON.stringify(videos),
        "Comments: " + JSON.stringify(comments.slice(0, 10))
      ].join("\n");
      try {
        const { reply } = await callGemini({
          message: prompt,
          systemAddendum: "Return strictly raw JSON without markdown fences."
        });
        const cleaned = reply.replace(/^```json\s*/i, "").replace(/```$/i, "").trim();
        aiInsights = JSON.parse(cleaned);
      } catch (err) {
        insightsWarning = `AI insights unavailable (${err.message}). Showing raw YouTube data.`;
        aiInsights.commentSummary = buildFallbackCommentSummary(comments, insightsWarning);
      }
    }

    const spokenSummary = `Channel ${channel.snippet?.title} has ${channel.statistics?.subscriberCount || 0} subscribers. ${aiInsights.commentSummary}`;
    const { audio, voiceError } = await callElevenLabs(spokenSummary);

    return res.status(200).json({
      channel: {
        id: channel.id,
        title: channel.snippet?.title || "",
        subscribers: Number(channel.statistics?.subscriberCount || 0),
        totalViews: Number(channel.statistics?.viewCount || 0),
        videoCount: Number(channel.statistics?.videoCount || 0)
      },
      videos,
      comments,
      aiInsights,
      insightsWarning,
      spokenSummary,
      audio,
      voiceError
    });
  } catch (err) {
    return res.status(502).json({
      error: err.message,
      spokenError: "I couldn't reach YouTube, check your login."
    });
  }
};
