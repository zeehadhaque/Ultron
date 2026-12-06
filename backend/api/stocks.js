const { callGemini, callElevenLabs } = require("./_lib/ultronCore");

const DISCLAIMER = "Information only — not financial advice. No trading actions.";

module.exports = async function handler(req, res) {
  const query = (req.query?.symbol || req.body?.symbol || "").toString().trim();
  if (!query) {
    return res.status(400).json({
      error: "symbol is required",
      spokenError: "Please tell me a stock name or ticker symbol."
    });
  }

  try {
    const searchResp = await fetch(
      `https://query1.finance.yahoo.com/v1/finance/search?q=${encodeURIComponent(query)}&quotesCount=3&newsCount=5`,
      { headers: { "User-Agent": "UltronNative/1.0" } }
    );
    const searchData = searchResp.ok ? await searchResp.json() : {};
    const resolvedSymbol = searchData.quotes?.[0]?.symbol || query.toUpperCase();

    const chartResp = await fetch(
      `https://query1.finance.yahoo.com/v8/finance/chart/${encodeURIComponent(resolvedSymbol)}?range=5d&interval=1d`,
      { headers: { "User-Agent": "UltronNative/1.0" } }
    );
    if (!chartResp.ok) {
      return res.status(404).json({
        error: `Could not fetch quote for ${resolvedSymbol}`,
        spokenError: `I couldn't find market data for ${query}.`
      });
    }
    const chartData = await chartResp.json();
    const meta = chartData.chart?.result?.[0]?.meta;
    if (!meta) {
      return res.status(404).json({
        error: `No market metadata for ${resolvedSymbol}`,
        spokenError: `I couldn't find market data for ${query}.`
      });
    }

    const price = meta.regularMarketPrice ?? null;
    const prevClose = meta.chartPreviousClose ?? meta.previousClose ?? null;
    const changePct = price != null && prevClose ? (((price - prevClose) / prevClose) * 100) : null;
    const news = (searchData.news || []).slice(0, 4).map(n => ({
      title: n.title || "",
      publisher: n.publisher || "",
      link: n.link || ""
    }));

    let explanation = `${resolvedSymbol} is trading at ${price} ${meta.currency || ""}. ${DISCLAIMER}`;
    let explanationWarning = null;
    if (!process.env.GEMINI_API_KEY) {
      explanationWarning = "GEMINI_API_KEY is missing on the server; showing raw price without AI explanation.";
    } else {
      try {
        const prompt = [
          `Explain what is happening with stock ${resolvedSymbol} (${meta.shortName || resolvedSymbol}) in simple words under 3 sentences.`,
          `Price: ${price} ${meta.currency || ""}, Change%: ${changePct != null ? changePct.toFixed(2) : "N/A"}%`,
          `Recent news: ${JSON.stringify(news)}`,
          `End with: "${DISCLAIMER}"`
        ].join("\n");
        const { reply } = await callGemini({ message: prompt });
        explanation = reply;
      } catch (err) {
        explanationWarning = `AI stock explanation unavailable (${err.message}).`;
      }
    }

    const { audio, voiceError } = await callElevenLabs(explanation);
    return res.status(200).json({
      symbol: resolvedSymbol,
      name: meta.shortName || meta.longName || resolvedSymbol,
      currency: meta.currency || "USD",
      price,
      previousClose: prevClose,
      changePercent: changePct,
      news,
      explanation,
      explanationWarning,
      disclaimer: DISCLAIMER,
      audio,
      voiceError
    });
  } catch (err) {
    return res.status(502).json({
      error: err.message,
      spokenError: `I couldn't fetch stock news for ${query} right now.`
    });
  }
};
