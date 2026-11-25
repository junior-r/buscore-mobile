# buscore-mobile

Kotlin + Jetpack Compose + Koin + strict MVVM, offline-first (Room/WorkManager from Phase 2).
Rules: `CLAUDE.md`.

```
app/                     Application (startKoin), MainActivity, NavHost, network security config
build-logic/convention/  buscore.android.application / .library / .feature, buscore.jvm.library
core/model, core/domain  pure Kotlin (use cases + repository ports)
core/network             Retrofit/OkHttp; DTOs generated from contracts/openapi.json (openapi-generator)
core/data                repository implementations
core/designsystem        Material 3 theme
feature/home             first vertical slice: backend health (ViewModel + StateFlow<UiState>)
konsist/                 architecture tests (layer rules, no secrets/AI endpoints in the app)
docker/                  containerized JDK 21 + Android SDK build (no local toolchain needed)
```

## Build

With Android Studio / a local JDK 21 + SDK: `./gradlew check assembleDebug`.

Without a local toolchain (free, Docker only):

```bash
docker build -t buscore-android-build -f docker/android-build.Dockerfile docker
docker run --rm -u "$(id -u):$(id -g)" -v "$PWD":/workspace -v buscore-gradle:/gradle \
  buscore-android-build ./gradlew check assembleDebug
```

The builder image accepts the Android SDK license during its build.

## Contracts

`contracts/openapi.json` is a pinned copy of the backend contract (`contracts.lock`: tag + sha256).
Update: `scripts/pull-contracts.sh` (copies the backend contract and rewrites `contracts.lock`), then
rebuild (DTOs regenerate on `preBuild`).
Generated DTOs live in `core/network/build/generated/openapi` and are never edited.

Debug builds call `http://10.0.2.2:3010/` (emulator → host backend); release builds call
`buscore.baseUrl` from `gradle.properties` over HTTPS only.
