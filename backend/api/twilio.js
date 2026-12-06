// Optional Twilio Voice webhook add-on (paid Twilio account required for real phone call answering)
module.exports = async function handler(req, res) {
  const configured = Boolean(
    process.env.TWILIO_ACCOUNT_SID && process.env.TWILIO_AUTH_TOKEN && process.env.TWILIO_PHONE_NUMBER
  );
  if (req.method === "GET") {
    return res.status(200).json({
      optionalAddOn: true,
      configured,
      note: "Real phone call answering requires a paid Twilio number pointing its Voice webhook to POST /api/twilio."
    });
  }

  res.setHeader("Content-Type", "text/xml");
  return res.status(200).send(
    `<?xml version="1.0" encoding="UTF-8"?>\n<Response><Say voice="Polly.Aditi">Ultron personal assistant is online. Please leave a brief message after the beep.</Say><Record maxLength="60" /></Response>`
  );
};
