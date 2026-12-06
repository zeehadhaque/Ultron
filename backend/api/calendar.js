const { callElevenLabs } = require("./_lib/ultronCore");

function extractBearer(req) {
  const auth = req.headers?.authorization || "";
  return auth.startsWith("Bearer ") ? auth.slice(7).trim() : "";
}

function formatSpokenTime(isoOrDate, timeZone) {
  if (!isoOrDate) return "";
  if (/^\d{4}-\d{2}-\d{2}$/.test(isoOrDate)) {
    return `${isoOrDate} (all day)`;
  }
  const ms = Date.parse(isoOrDate);
  if (Number.isNaN(ms)) return isoOrDate;
  try {
    return new Intl.DateTimeFormat("en-IN", {
      timeZone: timeZone || "UTC",
      weekday: "short",
      month: "short",
      day: "numeric",
      hour: "numeric",
      minute: "2-digit"
    }).format(new Date(ms));
  } catch {
    return isoOrDate;
  }
}

function computeDateWindow(timeMinParam, timeMaxParam, timeZone) {
  if (timeMinParam && timeMaxParam && !Number.isNaN(Date.parse(timeMinParam)) && !Number.isNaN(Date.parse(timeMaxParam))) {
    return {
      timeMin: new Date(timeMinParam).toISOString(),
      timeMax: new Date(timeMaxParam).toISOString()
    };
  }
  // Fallback: compute today & tomorrow in requested IANA timeZone (defaults to UTC)
  const tz = timeZone || "UTC";
  try {
    const now = new Date();
    const parts = new Intl.DateTimeFormat("en-CA", {
      timeZone: tz,
      year: "numeric",
      month: "2-digit",
      day: "2-digit"
    }).formatToParts(now);
    const y = Number(parts.find(p => p.type === "year").value);
    const m = Number(parts.find(p => p.type === "month").value);
    const d = Number(parts.find(p => p.type === "day").value);

    // Determine offset between UTC and target timezone at current instant
    const tzDateStr = now.toLocaleString("en-US", { timeZone: tz });
    const utcDateStr = now.toLocaleString("en-US", { timeZone: "UTC" });
    const offsetMs = new Date(tzDateStr).getTime() - new Date(utcDateStr).getTime();

    const startUtcMs = Date.UTC(y, m - 1, d, 0, 0, 0) - offsetMs;
    const endUtcMs = Date.UTC(y, m - 1, d + 2, 0, 0, 0) - offsetMs;
    return {
      timeMin: new Date(startUtcMs).toISOString(),
      timeMax: new Date(endUtcMs).toISOString()
    };
  } catch {
    const now = new Date();
    const startOfToday = new Date(Date.UTC(now.getUTCFullYear(), now.getUTCMonth(), now.getUTCDate(), 0, 0, 0));
    const endOfTomorrow = new Date(Date.UTC(now.getUTCFullYear(), now.getUTCMonth(), now.getUTCDate() + 2, 0, 0, 0));
    return {
      timeMin: startOfToday.toISOString(),
      timeMax: endOfTomorrow.toISOString()
    };
  }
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

  if (action === "create" || (req.method === "POST" && req.body?.action === "create")) {
    const { confirmed, summary, startIso, endIso, description = "", timeZone } = req.body || {};
    if (confirmed !== true) {
      return res.status(400).json({
        error: "Explicit confirmation required before creating any Calendar event.",
        spokenError: "Please confirm the event details before I book it."
      });
    }
    if (!summary || !startIso || !endIso) {
      return res.status(400).json({
        error: "summary, startIso, and endIso are required",
        spokenError: "I need an event title, start time, and end time before booking."
      });
    }
    try {
      const startObj = timeZone ? { dateTime: startIso, timeZone } : { dateTime: startIso };
      const endObj = timeZone ? { dateTime: endIso, timeZone } : { dateTime: endIso };

      const r = await fetch("https://www.googleapis.com/calendar/v3/calendars/primary/events", {
        method: "POST",
        headers: {
          "Authorization": `Bearer ${token}`,
          "Content-Type": "application/json"
        },
        body: JSON.stringify({
          summary,
          description,
          start: startObj,
          end: endObj
        })
      });
      if (!r.ok) {
        return res.status(r.status).json({
          error: await r.text(),
          spokenError: "I couldn't create that Calendar event. Check your Calendar permissions."
        });
      }
      const created = await r.json();
      const spokenTime = formatSpokenTime(created.start?.dateTime || startIso, timeZone);
      const spoken = `Booked ${created.summary}${spokenTime ? ` for ${spokenTime}` : ""}.`;
      const { audio, voiceError } = await callElevenLabs(spoken);
      return res.status(200).json({ created: true, event: created, spokenSummary: spoken, audio, voiceError });
    } catch (err) {
      return res.status(502).json({
        error: err.message,
        spokenError: "I couldn't reach Google Calendar right now."
      });
    }
  }

  try {
    const timeZone = (req.query?.timeZone || req.body?.timeZone || "UTC").toString();
    const { timeMin, timeMax } = computeDateWindow(req.query?.timeMin, req.query?.timeMax, timeZone);

    const url = new URL("https://www.googleapis.com/calendar/v3/calendars/primary/events");
    url.searchParams.set("timeMin", timeMin);
    url.searchParams.set("timeMax", timeMax);
    url.searchParams.set("singleEvents", "true");
    url.searchParams.set("orderBy", "startTime");
    if (timeZone) {
      url.searchParams.set("timeZone", timeZone);
    }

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

    const nowMs = Date.now();
    const upcoming = events.find(ev => {
      const t = Date.parse(ev.start);
      return !Number.isNaN(t) && t >= nowMs;
    }) || events[0] || null;

    const spokenSummary = upcoming
      ? `Your next event is ${upcoming.summary} on ${formatSpokenTime(upcoming.start, timeZone)}.`
      : "You have no events scheduled for today or tomorrow.";
    const { audio, voiceError } = await callElevenLabs(spokenSummary);

    return res.status(200).json({ events, nextEvent: upcoming, spokenSummary, audio, voiceError });
  } catch (err) {
    return res.status(502).json({
      error: err.message,
      spokenError: "I couldn't reach Google Calendar, check your login."
    });
  }
};
