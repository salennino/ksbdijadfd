# Regieren AI

Monochrome liquid-glass AI workspace with Chat, Regieren Code, Image Studio, persistent sessions, and an installable Android shell.

## Android app

- **Package:** `com.regieren.ai`
- **Name:** `Regieren AI`
- **Native project:** [`android/`](android/)
- **GitHub Actions workflow:** [`.github/workflows/build-android.yml`](.github/workflows/build-android.yml)
- **Brand source:** [`public/regieren-crown.svg`](public/regieren-crown.svg)

### Compile on GitHub

1. Push this project to GitHub.
2. Add the repository Actions variable `REGIEREN_SERVER_URL`, pointing to your deployed HTTPS Next.js workspace.
3. Open **Actions → Build Regieren AI Android → Run workflow**.
4. Download the **Regieren-AI-debug-apk** artifact.

For a release APK and Play Store AAB, enable **Also build release APK and AAB** when running the workflow. Optional signing secrets are documented in [`android/README.md`](android/README.md). AI credentials stay on the Next.js backend and are never included in the APK.

### Compile locally

Set `regierenServerUrl` in `android/local.properties`, then run:

```bash
cd android
./gradlew :app:assembleDebug
```

The Android shell supports attachments, native downloads, external links, pull-to-refresh, hardware back, offline retry, and WebView state restoration. It requires Android 7.0 (API 24) or newer.

## Web application

```bash
npm install
npx drizzle-kit push
npm run build
npm start
```

The root `.env` contains server-only database and AI gateway configuration. Do not expose those variables with a `NEXT_PUBLIC_` prefix.
