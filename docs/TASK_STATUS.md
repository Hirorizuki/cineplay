# TASK_STATUS — CinePlay

## Selesai (Fase 1)
- [x] Root Gradle config (`settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `.gitignore`)
- [x] Version catalog (`gradle/libs.versions.toml`)
- [x] Module config (`app/build.gradle.kts` dengan Firebase kondisional + `BuildConfig` TMDB override, `proguard-rules.pro`)
- [x] Manifest, resources dark theme, adaptive icon, `CinePlayApp`, placeholder `MainActivity`
- [x] GitHub Actions workflow `.github/workflows/build-apk.yml`

## Belum Dijalankan (Verification)
- [ ] Build APK pertama di GitHub Actions (menunggu user push file ke repo)

## Berikutnya (Fase 2)
- [ ] Porting `jtgflix.mjs` ke Kotlin: `HtmlUtils`, `HttpClient`, `TmdbClient`, `LiveConfigManager`
- [ ] Data models (`MediaModels`, `DetailModels`, `WatchModels`, `CatalogModels`, `UserModels`)
- [ ] `JtgFlixHtmlParser` & `JtgFlixRepository`
- [ ] Unit test (`JtgFlixHtmlParserTest`, `WatchUrlBuilderTest`)