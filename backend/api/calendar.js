const { callElevenLabs } = require("./_lib/ultronCore");

function extractBearer(req) {
  const auth = req.headers?.authorization || "";
  return auth.startsWith("Bearer ") ? auth.slice(7).trim() : "";
}

module.exports = async function handler(req, res) {
  const token = extractBearer(req) || req.body?.accessToken || "";
  if (!token) {
    return res.status(401).json({
      error: "Google OAuth token required",
      spokenError: "I couldn't reach your Google Calendar, check your login."
    });
  }

  const action = (req.query?.action || req.body?.action || "events").toString();

  if (action === "create" || req.method === "POST" && req.body?.action === "create") {
    const { confirmed, summary, startIso, endIso, description = "" } = req.body || {};
    if (confirmed !== true) {
      return res.status(400).json({
        error: "Explicit confirmation required before creating any Calendar event.",
        spokenError: "Please confirm the event details before I book it."
      });
    }
    if (!summary || !startIso || !endIso) {
      return res.status(400).json({ error: "summary, startIso, and endIso are required" });
    }
    try {
      const r = await fetch("https://www.googleapis.com/calendar/v3/calendars/primary/events", {
        method: "POST",
        headers: {
          "Authorization": `Bearer ${token}`,
          "Content-Type": "application/json"
        },
        body: JSON.stringify({
          summary,
          description,
          start: { dateTime: startIso },
          end: { dateTime: endIso }
        })
      });
      if (!r.ok) {
        return res.status(r.status).json({
          error: await r.text(),
          spokenError: "I couldn't create that Calendar event. Check your Calendar permissions."
        });
      }
      const created = await r.json();
      const spoken = `Booked ${created.summary}.`;
      const audio = await callElevenLabs(spoken);
      return res.status(200).json({ created: true, event: created, spokenSummary: spoken, audio });
    } catch (err) {
      return res.status(502).json({
        error: err.message,
        spokenError: "I couldn't reach Google Calendar right now."
      });
    }
  }

  try {
    const now = new Date();
    const startOfToday = new Date(now.getFullYear(), now.getMonth(), now.getDate(), 0, 0, 0);
    const endOfTomorrow = new Date(now.getFullYear(), now.getMonth(), now.getDate() + 2, 0, 0, 0);

    const url = new URL("https://www.googleapis.com/calendar/v3/calendars/primary/events");
    url.searchParams.set("timeMin", startOfToday.toISOString());
    url.searchParams.set("timeMax", endOfTomorrow.toISOString());
    url.searchParams.set("singleEvents", "true");
    url.searchParams.set("orderBy", "startTime");

    const r = await fetch(url.toString(), {
      headers: { Authorization: `Bearer ${token}` }
    });
    if (!r.ok) {
      return res.status(r.status).json({
        error: await r.text(),
        spokenError: "I couldn't reach Google Calendar, check your login."
      });
    }
    const data = await r.json();
    const events = (data.items || []).map(ev => ({
      id: ev.id,
      summary: ev.summary || "(Untitled)",
      start: ev.start?.dateTime || ev.start?.date || "",
      end: ev.end?.dateTime || ev.end?.date || "",
      location: ev.location || "",
      description: ev.description || ""
    }));

    const upcoming = events.find(ev => {
      const t = Date.parse(ev.start);
      return !Number.isNaN(t) && t >= now.getTime();
    }) || events[0] || null;

    const spokenSummary = upcoming
      ? `Your next event is ${upcoming.summary} at ${upcoming.start}.`
      : "You have no events scheduled for today or tomorrow.";
    const audio = await callElevenLabs(spokenSummary);

    return res.status(200).json({ events, nextEvent: upcoming, spokenSummary, audio });
  } catch (err) {
    return res.status(502).json({
      error: err.message,
      spokenError: "I couldn't reach Google Calendar, check your login."
    });
  }
};
