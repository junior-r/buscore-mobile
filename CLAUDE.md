# buscore-mobile — CLAUDE.md

Native Android app of **BusCore**, a multimodal study platform ("Second Brain") for Advanced
Computer Electronics. It records lectures, imports audio, uploads resiliently, browses the
knowledge base offline, answers voice questions, runs offline study reviews, and updates itself
from BusCore's private APK portal (no Google Play Store).

This is a **self-contained repository** (`buscore-mobile`). When checked out inside
`~/dev/bus-core/`, see `../CLAUDE.md` and `../PROJECT_PROPOSAL.md` (v3) for cross-repo context;
§x.y references point to that proposal.

---

## 1. Non-Negotiable Rules

1. **The BusCore backend is the only server.** HTTPS to the BusCore host only (network security
   config). Never call Avra, OpenRouter or any AI/transcription service directly; never embed
   their URLs or keys.
2. **No secrets in the APK or repo.** The release keystore and its passwords stay outside git
   (local `keystore.properties` / CI secrets). Tokens live only in Keystore-encrypted storage.
3. **Free-first, $0.** Only free/open-source libraries; no paid SDKs, analytics or crash services.
4. **Offline-first.** Room is the source of truth for the UI; the network syncs it.
5. **Generated DTOs are read-only.** They come from the backend's `contracts/openapi.json`.

---

## 2. Stack

| Concern | Choice |
|---|---|
| Language / UI | Kotlin 2.x, **Jetpack Compose** (Material 3), type-safe Navigation Compose |
| DI | **Koin** (`koin-android`, `koin-androidx-compose`, `koin-androidx-workmanager`) |
| Architecture | **Strict MVVM** + Clean Architecture; `StateFlow<UiState>`, intents/events |
| Persistence | Room (cache + outbox), DataStore (preferences) |
| Background | WorkManager (`CoroutineWorker`, expedited/foreground for big uploads) |
| Networking | Retrofit + OkHttp + kotlinx.serialization; **tus-java-client** for uploads |
| Audio | `MediaRecorder` in a foreground service (`foregroundServiceType="microphone"`); Media3 ExoPlayer |
| Diagrams | WebView with bundled `mermaid` / `wavedrom` assets (offline) or backend SVG |
| Voice fallback | Android `TextToSpeech`; **Vosk** (Apache-2.0) offline STT |
| Security | Android Keystore AES key + DataStore for the refresh token |
| Quality | Konsist (architecture tests, `:konsist` module), ktlint (Gradle plugin), Android lint. detekt deferred: stable 1.23.x does not support Kotlin 2.4 |
| Tests | JUnit 5, MockK, Turbine, Robolectric, Compose UI tests, Room in-memory |
| SDK | minSdk 29 (D-10 open); compileSdk 37.2 (AndroidX/Compose 1.13 requires 37.1+), targetSdk 37; AGP 9.5 (built-in Kotlin), Kotlin 2.4, Gradle 9.9, JDK 21 |

---

## 3. Module Structure and Layer Rules

```
mobile/
├── app/                     # Application, MainActivity, NavHost, startKoin, flavors
├── build-logic/convention/  # Gradle convention plugins
├── gradle/libs.versions.toml
├── core/
│   ├── common/   model/   domain/        # domain = pure Kotlin use cases + repository interfaces
│   ├── data/                             # repository impls, sync engine, mappers
│   ├── database/                         # Room DB, entities, DAOs, migrations
│   ├── network/                          # Retrofit APIs, generated DTOs, auth interceptor/authenticator
│   ├── upload/                           # own tus client (OkHttp), UploadEngine, UploadWorker
│   ├── audio/                            # RecorderService, import (SAF + share target), player
│   ├── voice/                            # SttEngine port (backend / Vosk), TtsEngine port (backend / system)
│   ├── security/   designsystem/   testing/
└── feature/
    ├── auth/  library/  record/  session/  knowledge/ (search + concepts)  voice/  study/  settings/
    └── <feature>/{di, presentation (Screen, ViewModel, UiState), navigation}
```

Rules (Konsist tests enforce them):

- `feature → core:domain (+ core:designsystem)`. Features never import `core:data`,
  `core:database` or `core:network`.
- `core:data → core:domain, core:database, core:network`. `core:domain` has **no Android imports**.
- Composables are stateless; ViewModels expose `StateFlow<UiState>` and take intents; no Android
  `Context` in ViewModels.
- Room schema changes bump the DB version and ship a migration (`autoMigrations` or `Migration`);
  never `fallbackToDestructiveMigration` (pending recordings must survive app updates). Commit the
  exported `core/database/schemas/*.json`.
- Each feature has its own Koin module (`viewModel { … }`, `factory { UseCase(…) }`); repositories
  are `single<Interface> { Impl(…) }`; workers via `workerOf(::UploadWorker)`.

---

## 3.1 Design System (`core:designsystem`)

- `BusCoreTheme`: fixed brand colour schemes shared with the web tokens (teal on paper / deep
  sea-glass; no dynamic colour, never violet), tuned typography and shapes; status colours
  (`BusCore.status.warn`, `.info`, `.fresh` …) for what Material 3 has no slot for.
- Components: `BcCard` (press-scale when tappable), `BcListRow`, `StatusPill` (pulsing dot for
  work in progress), `Notice`, `EmptyState`, `ScreenHeader`, `SectionHeader`, `IconBadge`,
  `GradientProgress`, `BcRefreshBox` (pull to refresh), `BrandMark`.
- Icons: `BcIcons`, Lucide outlines (ISC) as `ImageVector`s, the same set as the web app. No
  `android.R.drawable` icons in UI.
- Theme choice (Claro / Oscuro / Sistema) lives in "Cuenta": `SettingsRepository` (core:domain)
  → `DataStoreSettingsRepository` (DataStore `settings`, device-local, survives sign-out);
  `MainActivity` waits for it before the first frame and matches the system-bar icons.
- Screens follow the theme: no hard-coded colours in features; waiting states (Avra offline, AI
  quota) use `Tone.Warn` and read as normal waiting, never as errors.

## 3.2 Languages and Messages

- UI in **Spanish (default, `values/`) and English (`values-en/`)**: Spanish is the fallback for
  any other phone language. Every module keeps its own `strings.xml` pair; Android lint
  (`MissingTranslation`) fails the build if a key is missing in English.
- Per-app language: `locales_config.xml` (Android 13+ system settings) + AppCompat
  (`MainActivity` is an `AppCompatActivity`, `autoStoreLocales` service) before 13.
  `LanguageRepository` (core:domain) → `AppCompatLanguageRepository` (app); the selector
  (Automático / Español / English) lives in "Cuenta". Saved per device.
- No user-facing literals in Kotlin. ViewModels and helpers return `UiText` (core:designsystem:
  `Res`, `Plural`, `Raw` for server content) or `@StringRes`, resolved in composables
  (`asString()`); tests assert ids, not wording.
- Errors and confirmations go through `UserMessages` (app-wide Koin single) → `BcMessageHost` in
  `AppRoot`: X to dismiss, paused while touched, max 3, above the bottom bar / keyboard, duration
  `clamp(4 s, 1.5 s + 60 ms × chars, 10 s)`, errors ≥ 6 s, none with an action (same rule as web).
  Copy is chosen by backend code: screen-specific mapping first, then `errorText(code)`.
  Inline `Notice` stays for states (offline, waiting), not for errors of an action.

## 4. Offline-First Recording and Upload

- **Crash-safe recording:** AAC in **ADTS** or **OGG/Opus** (no trailing index), segment rotation
  every 15 minutes; never MPEG-4 for live recording.
- **Import:** Storage Access Framework (`ACTION_OPEN_DOCUMENT`, persistable permission) and a
  share target ("Share to BusCore"); copy into app-private storage.
- **Transaction:** `LocalRecordingEntity` + `UploadTaskEntity` written together; the
  `clientUploadId` (UUIDv7) is the server idempotency key.
- **Upload state machine:** `RECORDING → PENDING_UPLOAD → HASHING → CREATING → UPLOADING →
  UPLOADED → SERVER_PROCESSING → SYNCED` (+ `FAILED` for permanent 4xx).
  - Persist `tusUploadUrl` **before** the first PATCH; resume from the server offset (`HEAD`).
  - `HEAD` 404 (server purged stale upload) → back to `CREATING`.
  - 8 MB chunks; unique work per upload (`ExistingWorkPolicy.KEEP`); constraints `CONNECTED`
    (or `UNMETERED` per setting) + battery not low; exponential backoff; foreground worker
    (`dataSync`) for large files.
  - Check `GET /api/health` before each attempt; back off when the backend is down.
- **tus client:** our own small OkHttp implementation in `core:network` (`TusClient`), not
  tus-android-client: it shares the authed OkHttp client (bearer + single refresh) and lets the
  engine persist the upload URL before the first PATCH. Tus metadata `source` is
  `MOBILE_RECORDING` or `MOBILE_IMPORT`.
- **Offline start:** with a stored refresh token and no network, the app opens with the cached
  profile (`ProfileCache`) and Room content; a revoked token wipes tokens and profile.
- **Server-side waiting is normal:** a job in `WAITING_TRANSCRIPTION_API` means Avra is offline;
  show "will resume automatically", never an error.
- **Search and concepts (`feature:knowledge`, Room v3):** concepts list + detail JSON cached in
  Room (`KnowledgeDao`), refreshed on open; search is online-first and the last 30 answers are
  cached by normalized query, so a repeated search works offline (`SearchResult.fromCache`).
  Snippet highlights (U+E000/U+E001) become `AnnotatedString` spans, never HTML.
- **Study (`feature:study`, Room v4):** the server queue (due + next 72 h) is cached in
  `study_cards`; a review is written to the `pending_reviews` outbox (UUIDv7) together with a local
  next due ("Otra vez" +1 min, else +1 day) and `ReviewSyncWorker` (core:upload, unique work,
  `CONNECTED`, backoff) sends batches; the server rebuilds FSRS from the logs, then the queue is
  refreshed. Pending reviews survive sign-out.
- **Photos (`feature:photos`, Room v5):** CameraX 1.6.2 (Apache-2.0) captures straight into
  MediaStore `Pictures/BusCore` (shared gallery, survives uninstall, no storage permission on API
  29+); camera errors show a state, never crash. The system photo picker imports an image by
  copying it into the same folder (`PhotoImporter`). Room `photos` keeps name, tags (normalized by
  `PhotoRules`), topic link and the analysis JSON. Nothing is uploaded unless the user taps
  "Análisis rápido/detallado": `PhotoAnalysisWorker` (unique per photo, `CONNECTED`, backoff)
  re-encodes ≤ 2048 px JPEG with `ImageDecoder` (no EXIF) and calls `POST /api/v1/photos/analyze`
  (200 s read timeout). `AI_UNAVAILABLE`/network/5xx → WAITING (retried, shown as normal waiting);
  other codes, and any failure on the worker's last attempt, → FAILED. WAITING keeps the analyze
  buttons enabled: asking again replaces the queued retry. Entry: camera icon in the Record header.
- **Session visuals (`feature:session`, online):** tabs Transcripción / Visuales / Mapa under the
  player. `VisualsRepository` (core:domain) → `VisualsRepositoryImpl` (`VisualsApi`): diagrams and
  study visuals (`/sessions/:id/schematics`, typed fields `mindMap`/`diagnosticFlow`/`timeline`/
  `components`), AI suggestions and the concept map. Mermaid renders offline in a WebView with
  the bundled `assets/mermaid/mermaid.min.js` (MIT, same version as web; `securityLevel: strict`,
  network loads blocked, source passed through `jsString`); `FullscreenDiagram` = pinch-zoom
  WebView. Key components draw schematic symbols as `ImageVector`s (`componentSymbol`, same paths
  as web); timeline rows and component quotes seek the player. The concept map is Mermaid built
  by `conceptMapMermaid` (core:domain). Owners/admins (`UserProfile.canRequestVisuals`, permission
  `system:read`) get the picker sheet (every kind with what/example + focus) and suggestions.
  Circuit graphs (`SessionVisual.graph`, `CircuitGraph`) draw in the offline circuit viewer
  (`CircuitView`, `assets/circuit`: `circuit.js` + bundled three.js 0.188 and dagre 3.1.3, both MIT,
  same versions as web): the card shows the schematic with real symbols (MOSFET, coil, capacitor…,
  net tags, chips; old visuals without `symbol` get one guessed from the name); "Ver circuito"
  opens `CircuitDialog` with Esquema | Placa 3D (packages on a PCB, copper traces) and a tapped
  piece opens its part in 3D (rotate, explode, X-ray, what each part is; callouts with leader lines).
  On the board a piece can be dragged (body or label; orbit pauses) and turned 90°, traces follow;
  labels never overlap. Geometries are shared and repeated shapes instanced (same as web). Key components get
  "Ver en 3D". Shapes come from the backend's `contracts/parts.v1.json` (pulled with the contract,
  written as `assets/circuit/parts.js`). Data goes in as JSON (`jsString`), texts are set as
  `textContent`; the page gets its height from Compose (`vh` is 0 in a WebView measured late).
  Generator: `package` is mapped to `pkg` (`nameMappings`, Kotlin keyword) and free-form objects to
  `JsonElement`.
  Kinds a newer backend adds (e.g. `SIMULATION`) are listed with their title and status plus a
  "open it in the web app" notice (`SessionVisual.kind == null`); their suggestions are skipped.
  Generated enums use `enumUnknownDefaultCase` (`additionalProperties`; `configOptions` ignores
  it), so unknown values decode as `UNKNOWN_DEFAULT_OPEN_API` instead of failing the response.
  Job progress (`SessionTimeline.job`: percent, place in the upload queue, GPU queue, step hint)
  shows in `JobProgressCard`; the ViewModel polls every 5–10 s only while something is in progress.
- **Ask (`feature:knowledge` AskScreen):** one big voice button (idle → listening → thinking →
  speaking). `ClipRecorder` records OGG/Opus 16 kHz mono (stops after a pause, 6 s of silence or
  15 s) → `POST /voice/ask`. `LIVE_ENGINE_UNAVAILABLE` → the phone's `SpeechRecognizer` (on-device
  first, default service as fallback; partial words shown) → `/qa/ask`. A spoken question is
  answered out loud automatically. Speech reads the **whole** answer: `speechParts` (citation
  markers and markdown removed, short first part, ≤ 320-char sentence parts) → `/voice/speak` per
  part while the previous plays (`AnswerVoice`: ExoPlayer, authed data source). No server audio →
  device `TextToSpeech` with the best installed voice (quality, then the phone's country). The
  server voice (Piper `es_MX-claude-high`) is Spanish: other app languages use the device voice.
- **First run:** `PermissionsIntro` (app) lists mic, camera, notifications (13+) and "install
  updates" with reasons and asks the runtime ones at once; shown once
  (`SettingsRepository.permissionsIntroDone`). Features still check their own permission.
- **Biometric lock (opt-in, "Cuenta" → "Bloquear con huella o rostro"):** a local app lock, not a
  server login. `SettingsRepository.biometricLock` (DataStore, per device); rules in
  `AppLock` (core:domain): locked on cold start, again after 30 s in the background, never right
  after turning it on or after a password sign-in. `AppLockGate` (app) hides the signed-in UI
  (saved navigation state comes back on unlock); background uploads and review sync keep running,
  tokens are not bound to the prompt. `rememberDeviceUnlock` (core:designsystem,
  `androidx.biometric` 1.4.0, Apache-2.0): `BIOMETRIC_STRONG | DEVICE_CREDENTIAL` (API 30+),
  `BIOMETRIC_WEAK | DEVICE_CREDENTIAL` on API 29; turning it on requires one successful prompt; no
  screen lock on the phone → the switch is disabled and an enabled lock opens without a check.
  Android passkeys (Credential Manager) were not used: they need Google Password Manager and
  `assetlinks.json`. Emulator QA: `adb shell locksettings set-pin 1234`, then type the PIN.
- **Bottom bar:** the tab that owns the top screen is selected (Photos/Camera → Grabar);
  re-tapping it pops to its root (`AppRoot`).

---

## 5. Voice

- Push-to-talk records ≤ 15 s Opus → `POST /api/v1/voice/ask` → returns transcript, answer,
  citations, audio URL. Show citations; tap to play the lecture at that second.
- Fallbacks: backend/Avra unavailable → the phone's `SpeechRecognizer` (Vosk not bundled yet) and
  send text; no TTS audio → system `TextToSpeech`; no AI answer (quota) → read the best excerpt.

---

## 6. In-App Updates from the Private Portal (no Play Store)

1. Check `GET /api/v1/apk/latest?channel=stable&versionCode=<current>` (on start and daily).
2. Download via the returned short-lived link (resumable, `Range`).
3. **Verify SHA-256** against the response before installing.
4. Install with a `PackageInstaller` session (`REQUEST_INSTALL_PACKAGES`). Android itself rejects
   APKs signed with a different key.
5. If `currentVersionCode < min_supported_version_code`, block usage until updated.

Release builds are signed with the owner's keystore locally or in CI, then uploaded through the
admin portal. The backend accepts only APKs with the pinned signing-cert SHA-256.

- Signing: `keystore.properties` (git-ignored: `storeFile`, `storePassword`, `keyAlias`,
  `keyPassword`); without it `assembleRelease` is unsigned. Version from `gradle.properties`
  (`buscore.versionCode`, `buscore.versionName`) or `-P` overrides.
- CI release (`.github/workflows/release.yml`): on push to `main` only. The keystore comes from the
  `BUSCORE_KEYSTORE_BASE64` secret, decoded into `$RUNNER_TEMP` (never the workspace or `.dev/`),
  mounted read-only; passwords/alias as `BUSCORE_SIGNING_*` env vars (they win over
  `keystore.properties`). versionCode = `BUSCORE_VERSION_CODE_BASE` (1000) + run × 10 + attempt
  (strictly increasing). Publishes with `Authorization: Deploy <BUSCORE_DEPLOY_TOKEN>` to
  `/api/v1/admin/apk-releases`; the backend keeps the newest 3 per channel. No GitHub Release and no
  workflow artifact: downloads only through the portal. Without the secrets the job is skipped.
- Local QA only: `scripts/dev-keystore.sh` creates a throwaway keystore in `.dev/` (never the
  owner's key) and writes its cert SHA-256 for the dev backend pin.
- Emulator QA: `docker/android-emulator.Dockerfile` (headless, KVM, `--network host`; the debug
  build calls `http://10.0.2.2:3001/`).

---

## 7. Security

- Access JWT in memory; refresh token encrypted with a Keystore key in DataStore; OkHttp
  `Authenticator` refreshes once and signs out on reuse detection.
- `network_security_config`: HTTPS only, BusCore host only; no cleartext except debug builds.
- No logging of tokens, transcripts or audio paths in release builds.

---

## 8. Working Rules for Claude Code

- Read the module and its Konsist rules before adding code; place code in the correct layer.
- After a backend contract change: `scripts/pull-contracts.sh` (copies the contract, rewrites
  `contracts.lock`), rebuild (DTOs regenerate), fix mappers. The generator reads a 3.1 → 3.0
  normalized copy (`build-logic` `NormalizeOpenApiTask`: real nullable types instead of wrapper
  classes); uuid → `String`, number → `Double`. `core/network` `GeneratedDtoTest` decodes real JSON
  shapes: extend it when you start using a new DTO.
- **SOLID** and **Boy Scout Rule**: improve what you touch, within scope; flag larger refactors.
- New dependency must be free/open-source; state its license.
- Dependency verification is on (`gradle/verification-metadata.xml`, SHA-256): after adding or
  bumping a dependency or plugin, run
  `./gradlew --write-verification-metadata sha256 check assembleDebug assembleRelease --no-configuration-cache`
  and review the new entries in the diff. The wrapper is pinned by `distributionSha256Sum`.
- CI caches: the Gradle home (`actions/cache`) and the toolchain image layers (buildx `type=gha`)
  are written only by `ci.yml` on pushes to `main`; pull requests and `release.yml` only read them.
- Run `./gradlew check assembleDebug` (ktlint, lint, unit and Konsist tests) before declaring a change
  done. Without a local JDK/SDK, use the container in `docker/android-build.Dockerfile` (see README).
- Do not commit or push unless asked.
