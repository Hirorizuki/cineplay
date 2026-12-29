# PROJECT_CONTEXT — CinePlay

- **Nama App:** CinePlay
- **Package / Application ID:** `com.cineplay.app`
- **Platform:** Android Native (Kotlin + Jetpack Compose + Material 3)
- **Min / Target / Compile SDK:** 24 / 35 / 35
- **JDK:** 17
- **Arsitektur:** Single-module, layered (UI -> ViewModel -> Repository -> Data Sources)
- **Sumber Data Katalog:** Porting `jtgflix.mjs` (SSR `https://jtgflix.xyz` + TMDB API `https://api.themoviedb.org/3` + auto-refresh `TMDB_API_KEY` & 12 embed server dari chunk JS Next.js)
- **Playback:** WebView embed player pihak ketiga + 3 lapis popup blocker (bukan ExoPlayer)
- **Auth & Cloud Storage:** Full Firebase (Firebase Auth + Credential Manager Google Login + Firestore)
- **Mode Akses:** Guest mode bisa browse & nonton; login Google wajib hanya untuk sync Watch History & Bookmark di Firestore
- **CI/CD:** GitHub Actions (`.github/workflows/build-apk.yml`) di runner `ubuntu-latest`