# Ultron Secure Backend

All API keys (`GEMINI_API_KEY`, `ELEVENLABS_API_KEY`, `ELEVENLABS_VOICE_ID`, `GOOGLE_CLIENT_SECRET`, optional `TWILIO_*`) live on this server, never in the Android APK.

## Local Run
```bash
cp .env.example .env
# Fill keys in .env
node server.js
```

## Deploy to Vercel
```bash
npm i -g vercel
vercel
# Add the same env variables in Vercel Project Settings > Environment Variables
vercel --prod
```

## Google Cloud Console OAuth Setup
1. Open Google Cloud Console -> New Project -> APIs & Services -> Library.
2. Enable **YouTube Data API v3** and **Google Calendar API**.
3. Configure OAuth consent screen (add your Gmail as a test user while in testing).
4. Create Credentials -> **OAuth client ID (Android)** or **Web / Installed**:
   - Package name: `com.ultron.app`
   - Redirect URI (if using PKCE custom tab): `com.ultron.app:/oauth2redirect`
5. Enter your Backend Base URL and OAuth Client ID inside Ultron Android App -> **Settings** (never embed secret keys in the app).
