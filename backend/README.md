# Ultron Secure Backend

All API keys (`GEMINI_API_KEY`, `ELEVENLABS_API_KEY`, `ELEVENLABS_VOICE_ID`, optional `GOOGLE_CLIENT_SECRET`, optional `TWILIO_*`) live on this server, never in the Android APK.

## Local Run
```bash
cd backend
cp .env.example .env
# Fill keys in .env
node server.js
```

## Deploy to Vercel
Deploy the `backend/` folder (either run `vercel` inside `backend/` or set **Root Directory** to `backend` in Vercel Project Settings):
```bash
cd backend
npm i -g vercel
vercel
# Add the same env variables in Vercel Project Settings > Environment Variables
vercel --prod
```
`vercel.json` rewrites `/health` to `/api/health` so the Android app's health check works identically on Vercel and local Node.

## Google Cloud Console OAuth Setup (Native Android)
1. Open Google Cloud Console -> New Project -> APIs & Services -> Library.
2. Enable **YouTube Data API v3** and **Google Calendar API**.
3. Configure OAuth consent screen (External -> add your Gmail as a test user while in testing).
4. Create Credentials -> **OAuth client ID -> Android** (do **not** use a Web Application client ID, because Google blocks custom URI scheme redirects like `com.ultron.app:/oauth2redirect` on Web clients):
   - Package name: `com.ultron.app`
   - SHA-1 signing certificate fingerprint (from your debug/release keystore)
   - Under **Advanced settings**, enable **Custom URI scheme** so `com.ultron.app:/oauth2redirect` is permitted.
5. Put the same Android OAuth Client ID in `backend/.env` (`GOOGLE_CLIENT_ID`) and in the Ultron Android App -> **Settings** (never embed secret keys in the app).
