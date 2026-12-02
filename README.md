# MediaHub

A learning project. The purpose is to learn **Kotlin Multiplatform (KMP)**, **Kotlin's latest tooling**, and **native iOS development with SwiftUI**, by building an app with a real product shape. The full plan is below in [Project Plan](#kmp-media-hub-project-plan). To get started, follow [docs/START_PLAN.md](docs/START_PLAN.md). The UI mockup is in [docs/images/ui-showcase.png](docs/images/ui-showcase.png).

## Current state

Days 1–3 of [docs/START_PLAN.md](docs/START_PLAN.md) are done:
- The wizard modules were replaced by layered `:shared:*` modules, and iOS links one `Shared` framework.
- The shared code has the domain model, use cases, `LibraryViewModel`, and an in-memory `DefaultMediaRepository` with seed data.
- **Android** has Compose UI for every screen in the mockup:
  - **Library, Home and Media Detail** show real data from the repository.
  - **Downloads, Nearby, Transfer and Settings** use sample data until their features exist.
  - **The camera preview and the maps** are empty placeholder boxes.
  - **The lock screen** is UI only for now.
- **iOS** still shows the wizard's `Greeting`.

**Plan order:** features first, then SwiftUI. Days 4–7 build Koin and navigation, Room persistence, PIN and secure storage, and biometrics and auto-lock (shared code + Android). Days 8–10 build the SwiftUI app and the iOS implementations. Each day has a guide in [docs/days/](docs/days).

```
androidApp ──► :shared:ui ──► :shared:presentation ──► :shared:domain ◄── :shared:data
iosApp (SwiftUI) ──► Shared.framework ◄── :shared (umbrella, exports presentation + domain; data is linked in but not exported)
```

Presentation never depends on data. ViewModels take use cases, and use cases take repository interfaces from domain. The app's composition root connects the interfaces to data's implementations: `androidApp/AppGraph.kt` today, replaced by Koin on Day 4. From Day 4, all Koin bindings live in one `:shared:di` module used by both apps. Data keeps its implementations `internal` and exposes factory functions that return domain interfaces, so domain, data and presentation never depend on Koin.

* [/shared/domain](./shared/domain/src): pure business logic shared by Android and iOS: models, `MediaRepository`, use cases, and (from Day 4) the platform interfaces Swift will implement. Only [commonMain](./shared/domain/src/commonMain/kotlin), with no platform code. Its only dependency is `kotlinx-coroutines-core`.
* [/shared/presentation](./shared/presentation/src): screen logic shared by both apps (`LibraryViewModel`, UI state and events, `formatByteSize`), with no UI toolkit.
* [/shared/data](./shared/data/src): repository implementations of domain's interfaces (`DefaultMediaRepository`, in memory with seed data until Room 3 arrives on Day 5). Not exported to Swift.
* [/shared/ui](./shared/ui/src): the Android app's Compose UI, **Android only** (iOS uses SwiftUI). It contains:
  * the theme, the 5-tab shell and a temporary hand-written navigator
  * one package per screen, each with `@Preview`s
  * strings and icons as Compose resources
* [/shared](./shared/build.gradle.kts): the iOS-only umbrella module. It builds the single `Shared` framework, exporting domain and presentation to Swift.
* [/androidApp](./androidApp/src): the Android application shell and composition root (`AppGraph.kt`).
* [/iosApp](./iosApp/iosApp): the SwiftUI Xcode project. It does `import Shared`, and its build phase runs `./gradlew :shared:embedAndSignAppleFrameworkForXcode`.

### Running the apps

- Android app: `./gradlew :androidApp:assembleDebug`
- iOS app: open the [/iosApp](./iosApp) directory in Xcode and run it from there.
- iOS framework only: `./gradlew :shared:linkDebugFrameworkIosSimulatorArm64`. The output is `shared/build/bin/iosSimulatorArm64/debugFramework/Shared.framework`.

Gradle needs a JDK, and Xcode builds need one installed system-wide (Xcode ignores your shell's `JAVA_HOME`):
`brew install --cask zulu@21`, then check that `/usr/libexec/java_home` prints a path.

### Running tests

- Android tests: `./gradlew :shared:domain:testAndroidHostTest :shared:data:testAndroidHostTest :shared:presentation:testAndroidHostTest :shared:ui:testAndroidHostTest`
- iOS tests: `./gradlew :shared:domain:iosSimulatorArm64Test :shared:data:iosSimulatorArm64Test :shared:presentation:iosSimulatorArm64Test`
- All shared layers, every target: `./gradlew :shared:domain:allTests :shared:data:allTests :shared:presentation:allTests`
- Every target of one module: `./gradlew :shared:presentation:allTests`
- Single test: add `--tests "com.horux.mediahub.SharedLogicCommonTest.example"` to a test task

---

# KMP Media Hub: Project Plan

*Working title · Prepared for Abdullah · December 1, 2026 · Draft v1*

## 1. Overview

**Product definition (one sentence):** a Kotlin Multiplatform app, with Compose on Android and SwiftUI on iOS, that brings media into a personal library from URLs, HLS streams, the camera and nearby devices, and shares it back out over Wi-Fi, Bluetooth and QR codes, with optional geotagged discovery.

The project started as a file downloader and grew to cover background execution, media capture, device-to-device transfer, location and a backend. It is a learning project with a real product shape. The aim is to exercise notifications, storage, navigation, SwiftUI, native iOS code, sensors and device features, and mobile security in one codebase.

The minimum viable slice is Phases 0 to 4 (section 8). Everything after that is optional growth, and some of it is explicitly experimental.

## 2. Goals and non-goals

### Goals

- Use KMP for domain logic, data, networking and ViewModels, with native UI on both platforms.
- Write real SwiftUI and real native iOS code (Swift classes implementing Kotlin interfaces).
- Build reliable background downloads on both platforms, which work very differently.
- Support HLS (m3u8) downloads by planning and downloading segments, then merging.
- Capture photos, video and audio in-app and record rich metadata at capture time.
- Share files between devices over the same Wi-Fi network and Bluetooth, with QR-based pairing.
- Treat security and privacy as design inputs: pairing, key storage, SSRF defense, location privacy.
- Produce publishable write-ups along the way.
- Add app-side login with the Android AccountManager, Android Keystore and the iOS Keychain, designed so it can move to the backend later.

### Non-goals

- Handling DRM-protected streams (FairPlay, Widevine). These are detected and reported as unsupported.
- Relying on Wi-Fi Aware as a dependency. It is an experiment.
- Streaming video over Bluetooth as a real feature. It is only measured.
- Opening public hosting before a report and takedown flow exists.

## 3. Feature inventory

Priority tags: **Core** (needed for the minimum slice), **Optional**, **Experimental**.

### A. Core downloader

- Background downloads with pause, resume and retry (Core)
- Download queue, progress and a library of downloaded files (Core)
- Notifications for progress and completion (Core)
- Open and share finished files (Core)
- iOS Share Extension and Android share target for sending a URL from a browser (Core)
- Wi-Fi-only setting, disk space checks, retries with backoff (Core)

### B. HLS support

- Playlist parser for master and media playlists, variant selection (Core)
- Segment planning, background segment downloads, merge into one file (Core)
- AES-128 encrypted segments (Optional)
- DRM detection with an "unsupported" message (Core)

### C. Capture

- In-app camera for photo and video, and audio recording (Core)
- Metadata written at capture: time, GPS with accuracy, altitude, compass heading, device and lens info (Core)
- Structured copy of the metadata stored in the app database (Core)

### D. Location and discovery

- Current location and per-item location (Core)
- Map of your own media (Core)
- City search and public discovery by location (Optional, requires backend)
- Per-item visibility: hidden, area or exact (Optional)

### E. Sharing between devices

- Same-network Wi-Fi transfer with mDNS discovery and pinned TLS (Core)
- QR pairing that carries the connection details and certificate fingerprint (Core)
- Hotspot handoff when there is no shared network (Optional)
- Bluetooth Low Energy discovery, pairing and small payloads (Optional)
- Wi-Fi Aware cross-platform transfer (Experimental)
- Live video streaming over Wi-Fi (Experimental)

### F. Backend

- Submit a URL and the server downloads it, with a push notification when ready (Optional)
- Share links with tokens, expiry and download limits, shown as QR codes (Optional)
- Geo queries and a coarse public location index (Optional)
- Abuse reporting and takedown (Optional, required before anything is public)

### G. Accounts and login

- Local account with app lock: create a profile and unlock with a PIN or passphrase and optional biometrics (Core)
- Secure credential storage in Android Keystore and the iOS Keychain (Core)
- Android system account through AccountManager with a custom account type (Core, Android only)
- Session and token handling behind one interface, so login can move to the backend later (Core)
- Backend login with short-lived access tokens and rotating refresh tokens (Optional, Phase 6)

## 4. Architecture

### 4.1 Principle

Shared logic, native UI, native platform integrations. Business rules, state and data live in the shared module. Anything that needs deep OS behavior (background transfers, camera, Bluetooth) sits behind an interface that each platform implements natively.

### 4.2 Module layout

- `shared:domain`: models, use cases and repository interfaces.
- `shared:data`: Room 3 persistence, repositories, Ktor client, Multiplatform Settings.
- `shared:auth`: account and session models, AuthRepository, the local provider now and the remote provider later.
- `shared:presentation`: ViewModels, UI state and navigation state.
- `shared:hls`: the m3u8 parser and segment planner. Pure Kotlin, so it is easy to test with fixture playlists.
- `shared:transfer`: the Transport abstraction and the pairing handshake protocol.
- `androidApp`: Compose UI, Navigation Compose and Kotlin implementations of platform interfaces, including the AccountManager authenticator and Keystore storage.
- `iosApp`: SwiftUI UI, NavigationStack and Swift implementations of platform interfaces, including Keychain storage and LocalAuthentication.
- `backend`: a Spring Boot service, added in a later phase.

### 4.3 Libraries

Koin for dependency injection on both platforms, Room 3 for persistence, Multiplatform Settings for preferences, Ktor client for networking and Coil 3 for image loading. To consume Kotlin Flow from SwiftUI, use either SKIE or KMP-NativeCoroutines. Check which one supports your Kotlin version before committing.

### 4.4 Platform integration pattern

Interfaces are defined in commonMain. Android implements them in Kotlin. iOS implements the complex ones in Swift and injects them into Koin at app start. Simple Apple APIs, such as Core Motion, can be called directly from Kotlin/Native. Use both approaches so you learn the trade-off.

### 4.5 Navigation

The shared ViewModel exposes the current screen or route state. Each platform renders it with its native navigation: Navigation Compose on Android and NavigationStack on iOS.

### 4.6 Key interfaces

- **DownloadEngine**: enqueue, pause, resume, cancel and observe tasks.
- **SegmentPlanner**: turns a parsed playlist into a list of segment tasks.
- **CaptureSession**: camera and audio capture.
- **MetadataWriter**: writes metadata into photo, video and audio files.
- **LocationProvider**: a Flow of locations with accuracy and a mock-location flag.
- **PermissionGate**: just-in-time permission requests.
- **Transport**: discovery, handshake and a byte channel, with declared capabilities.
- **SecureKeyStore**: Android Keystore and iOS Keychain access for certificates and keys.
- **CredentialStore**: saves and loads tokens and secrets, backed by Keystore-encrypted storage on Android and the Keychain on iOS.
- **BiometricAuth**: BiometricPrompt on Android and LocalAuthentication on iOS.
- **AuthRepository**: sign up, sign in, sign out and the current session as a Flow, with a local provider now and a remote provider later.

## 5. Data model

- **MediaItem**: id, type (file, video, audio, photo), file path, size, created time, source (url, hls, capture, transfer) and optional GeoInfo.
- **DownloadTask**: id, source URL, state, bytes done, total bytes, retry count, network policy and the resulting MediaItem id.
- **SegmentTask**: id, parent task, index, URL, byte range, state and temp file path. Segment progress rolls up into the parent task's progress.
- **GeoInfo**: precise coordinates (owner-only), accuracy, altitude, heading, mock-location flag, public grid cell, place label (country, region, city) and visibility.
- **TransferSession**: peer id, transport type, direction, state and bytes transferred.
- **ShareLink**: token, expiry, download limit and the item it points to (backend phase).
- **Account**: id, display name, provider (local or remote), created time and the linked backend account id once one exists. Tokens and secrets are not stored in Room. They live in the credential store.

## 6. Platform specifics

### 6.1 Background downloads

- **Android:** your process does the work, kept alive with WorkManager and a foreground service. Resume uses HTTP Range requests that you manage. For Android 14 and later, check the docs for user-initiated data transfer jobs.
- **iOS:** the OS does the work, using a background URLSession. The app can be suspended or killed during the transfer. On completion the system relaunches the app so the delegate can handle it, and the temporary file must be moved out immediately. Resume uses the resume data from the session. Implement this engine in Swift.

### 6.2 HLS

- The parser handles master and media playlists, variants from EXT-X-STREAM-INF, relative URL resolution, EXT-X-MAP init segments, EXT-X-BYTERANGE and EXT-X-KEY for AES-128.
- On iOS you cannot run your own logic between segments while the app is suspended. Plan the full segment list up front, enqueue every segment as a background task, then merge when all are done.
- Merging produces a .ts file, and converting to .mp4 needs a remux step. Test early how well MediaMuxer (Android) and AVFoundation (iOS) handle .ts input.
- AVAssetDownloadURLSession is a native iOS alternative, but as far as I know it stores an opaque package that is hard to export. Compare it with the DIY route.
- Detect DRM from the key information in the playlist and report "unsupported".

### 6.3 Capture and metadata

- EXIF covers images only. Video uses QuickTime/MP4 metadata atoms and audio uses other tag formats. Store location and sensor data as structured fields in your database at capture time and write them into the file as a convenience for other apps.
- Camera: CameraX on Android and AVCaptureSession on iOS, with a SwiftUI wrapper around AVCaptureVideoPreviewLayer.
- Audio: AAC in M4A on both platforms. iOS needs AVAudioSession handling for interruptions. Background recording needs a microphone foreground service on Android and the audio background mode on iOS, so add it only if needed.
- GPS: as far as I know iOS capture APIs do not add GPS to photos by themselves, so pass in Core Location data and write it with ImageIO. On Android, CameraX can attach location and ExifInterface writes the rest. For video, Android's MediaRecorder can set location and iOS needs AVAssetWriter metadata. Verify each.
- Formats: iOS defaults to HEIC and HEVC. For cross-platform and browser sharing, consider JPEG and H.264.
- Sensors as metadata: compass heading, barometric altitude and orientation come from device sensors.

### 6.4 Location

- Providers: Fused Location Provider on Android (needs Play Services, so keep a LocationManager fallback) and CLLocationManager on iOS.
- Approximate grants: users can grant approximate location only on Android 12+ and iOS 14+. Approximate is enough for "near me" searches. For tagging media, store the accuracy and show it.
- Mock locations: both platforms can indicate simulated locations. Verify the APIs. Use the flag to mark confidence, not as proof.
- City search: needs forward geocoding. Options are the platform geocoders, Photon or Pelias, or a paid API. Check the usage policy of whichever you pick, since public Nominatim is strict about app traffic. Add autocomplete with country and region to disambiguate names.
- Stored place data: at creation time, save coordinates plus a place hierarchy from reverse geocoding, so city search is an indexed lookup or radius query.
- Server queries: PostGIS with ST_DWithin on an indexed geography column, queried by bounding box.
- Map UI: MapKit in SwiftUI on iOS. On Android, check the currently maintained options, such as Maps Compose or MapLibre.

### 6.5 Wi-Fi and Bluetooth

- **Same network (start here):** discover with mDNS (NsdManager on Android, Network framework on iOS), then transfer over HTTP or WebSocket secured with TLS. Use a self-signed certificate and put its fingerprint in the QR code so the receiver can pin it. iOS needs the local network permission and Bonjour entries in Info.plist. As far as I know Ktor's server does not run on Kotlin/Native, so an iOS sender may need a Swift NWListener. Verify this.
- **Hotspot handoff:** Android can host a local-only hotspot, and iOS can join with NEHotspotConfiguration but cannot create a hotspot. Check the entitlement requirements.
- **Wi-Fi Aware:** iOS 26 added an API for third-party apps, and the standard is open, so iPhone-to-Android is theoretically possible. Developer reports from the 2025 betas described pairing and discovery problems between Android and iOS, and I found nothing newer confirming a working path. Test on real devices and treat it as an experiment.
- **Same-platform fast paths:** Wi-Fi Direct (Android) and Multipeer Connectivity (Apple) are optional extras.
- **Bluetooth:** iOS apps cannot use Bluetooth Classic file transfer, so cross-platform means BLE. BLE throughput is low and varies a lot by device. Plain GATT is slow and L2CAP channels are faster, so check API levels and measure on real hardware. iOS limits BLE advertising in the background, so treat BLE transfers as foreground only. Use BLE for discovery, authentication and small payloads, and hand large files off to Wi-Fi.

### 6.6 Live streaming

- Over BLE this is only possible at very low quality with stutter and latency, and it is a measurement exercise, not a feature.
- Over Wi-Fi the options are WebRTC (peer-to-peer, low latency, adaptive bitrate), fMP4 or MPEG-TS over WebSocket or TCP (simpler), and local HLS (reuses your parser but adds several seconds of latency).
- Encoding uses hardware H.264 through MediaCodec on Android and VideoToolbox on iOS. Check which WebRTC wrappers for KMP or native are currently maintained.

### 6.7 Accounts and credentials

Local login gates the app and ties your data to a profile, but it is not real authentication until a backend exists. Design it as an app lock first, and as the foundation for backend login second.

- **What local login really protects:** a UI-only check can be bypassed by anyone who controls the device. The protection comes from a key held in Android Keystore or the iOS Keychain that is released only after the user authenticates, and that encrypts owner-only data such as precise location. Treat the login screen as the way to unlock that key.
- **No readable passwords:** prefer a PIN or passphrase that unlocks a key through a slow key-derivation function, plus optional biometrics. If you keep a password verifier, store a salted slow hash (Argon2id, scrypt or PBKDF2), never the password itself.
- **Android Keystore:** generate a non-exportable key, hardware-backed and StrongBox-backed where the device supports it as far as I know, and use it to encrypt tokens kept in DataStore or Room. As far as I know the Jetpack security-crypto library is deprecated, so check current guidance before using EncryptedSharedPreferences.
- **Android AccountManager:** register a custom account type with an AbstractAccountAuthenticator and a bound authenticator service. You get the account in system Settings, token caching with getAuthToken and invalidateAuthToken, and support for several accounts. The costs are boilerplate and that it is Android-only, so hide it behind AuthRepository. Keep tokens in it, not raw passwords, and verify the behavior on current Android versions.
- **iOS Keychain:** store items with the SecItem APIs and an accessibility class such as kSecAttrAccessibleWhenUnlockedThisDeviceOnly so secrets do not sync or move to another device. Use SecAccessControl for items that need biometrics or the passcode. Use a keychain access group so the Share Extension can read the session. Keychain items can survive app deletion, as far as I know, so keep a first-launch marker and clear stale items on a fresh install.
- **Biometrics:** BiometricPrompt on Android and LocalAuthentication on iOS. A key bound to the current biometric set becomes invalid when the user enrolls a new fingerprint or face, so decide how recovery works and always offer the PIN fallback.
- **Session model:** one AccountSession type in shared code (account id, state, token expiry) exposed as a Flow. Once the backend exists, the Ktor Auth plugin with bearer configuration loads and refreshes tokens through CredentialStore.
- **Moving to the backend (Phase 6):** add a RemoteAuthProvider behind the same AuthRepository. Sign-in returns a short-lived access token and a rotating refresh token, both kept in the credential store. The server then handles password hashing, rate limiting, lockout, email verification and token revocation, and the app stops verifying passwords. Link the existing local account to the new backend account so the user keeps their library. Use either first-party email and password through Spring Security, or OAuth2 with PKCE through the system browser (ASWebAuthenticationSession on iOS, Custom Tabs on Android). Passkeys can come later.

## 7. Security and privacy

- **Pairing trust:** the QR code carries the peer's public key or certificate fingerprint, which authenticates the Wi-Fi or BLE connection and prevents impersonation by someone nearby.
- **Transport security:** TLS with pinning for local transfers. Never plain HTTP on a shared network.
- **Key storage:** certificates and keys in Android Keystore and iOS Keychain through SecureKeyStore.
- **SSRF defense on the backend:** block private and internal IP ranges, re-check after redirects and against DNS rebinding, enforce size and time limits, authenticate and rate-limit users, and run workers in a sandbox.
- **Share links:** unguessable tokens, expiry and download limits. The QR code holds only the URL, never a long-lived secret.
- **Metadata:** keep rich metadata owner-only and publish a stripped copy with only a coarse location.
- **Location privacy attacks:** exact distances in results allow triangulation, so return coarse buckets or none. Random jitter can be averaged out by repeated queries, so snap public locations to a fixed grid cell (for example around 1 km) on the server.
- **Visibility:** per-item setting of hidden, area or exact, defaulting to area or hidden.
- **Spoofing:** client-supplied location and EXIF data can be faked. Treat it as unverified.
- **Legal and terms:** respect the terms of service of sites you download from. Hosting user-submitted public content carries responsibility for illegal or infringing material, so build report and takedown first and decide whether public hosting is worth it.
- **Local login limits:** the app lock gates the UI and releases a hardware-backed key. It does not stop an attacker who controls the device, so do not describe it as account security.
- **Token lifecycle:** short-lived access tokens, rotating refresh tokens, revocation on sign-out, and tokens kept only in the credential store, never in logs, Room or plain preferences.
- **Reinstall behavior:** iOS Keychain items can persist after the app is deleted, so clear stale credentials on a fresh install.

## 8. Roadmap

Each phase has a definition of done. Phases 0 to 4 form the minimum slice.

### Phase 0: Scaffold and local account

KMP project, Koin on both platforms, Room 3 setup, navigation shell, and one screen driven by a shared ViewModel in SwiftUI and Compose with the Flow bridge in place. Add the local account: sign-up, PIN or passphrase unlock, optional biometrics, CredentialStore on Keystore and the Keychain, the Android AccountManager account type, and the keychain access group the Share Extension will need later.

**Done when:** a list screen backed by a shared ViewModel works on both platforms, a new user can create a local account and unlock the app with a PIN and biometrics on both platforms, the app locks again after being backgrounded, and stored credentials survive a restart and are cleared on sign-out.

### Phase 1: Core downloader

DownloadEngine interface, Android engine (WorkManager and foreground service), Swift engine (background URLSession), queue and persistence, pause, resume and retry, notifications, library list, open and share, iOS Share Extension (using an App Group) and Android share target.

**Done when:** a large download survives the app being suspended or killed on both platforms, completes with a notification, appears in the library, and resumes after a network loss.

### Phase 2: HLS

Parser with fixture tests, segment planning, background segment downloads, merge and remux, DRM detection. Use only test streams you have the right to download.

**Done when:** a clear (non-DRM) HLS stream downloads to a single playable file on both platforms, and a DRM playlist is reported as unsupported.

### Phase 3: Capture and local map

Photo, video and audio capture, just-in-time permissions, LocationProvider, MetadataWriter, structured geo data in Room, and a map of your own media.

**Done when:** a photo captured with GPS on each platform shows its location in another app's EXIF viewer, video and audio location is stored in the database, the map shows all items, and an approximate-only location grant is handled gracefully.

### Phase 4: LAN transfer and QR pairing

Transport abstraction, mDNS discovery, TLS with a pinned self-signed certificate, QR pairing, transfer UI with progress and cancel, and optionally hotspot handoff.

**Done when:** a 500 MB file transfers between an Android phone and an iPhone on the same Wi-Fi, paired by QR, with the certificate pinned.

### Phase 5: Bluetooth (optional)

BLE discovery, handshake bootstrapped from the QR, L2CAP transfer for small files, foreground only, and throughput measurement.

**Done when:** a small file moves between phones without Wi-Fi, and the measured throughput is documented.

### Phase 6: Backend and QR server sharing (optional)

Spring Boot service with accounts and token-based login (the app's local login moves here through a remote provider, with access and refresh tokens and a link to the existing local account), job queue, URL submission with SSRF defenses, sandboxed workers, push notifications, share links with tokens and expiry, QR generation and scanning, and App Links and Universal Links.

**Done when:** a user can sign in with a backend account, the session refreshes after the access token expires, submitting a URL in the app produces a push notification and a downloadable file, scanning a QR code fetches a shared file on another device, and an SSRF test suite covering private ranges, redirects and DNS rebinding passes.

### Phase 7: Public discovery (optional)

PostGIS index, grid-cell snapping, city search with a chosen geocoder, bounding-box map queries, visibility settings, stripped public copies, and report and takedown.

**Done when:** public items appear by area and city, no exact coordinates or exact distances leave the server, and reports can remove content.

### Phase 8: Experiments

Wi-Fi Aware between Android and iOS, live streaming over Wi-Fi (WebRTC versus segmented formats), and BLE video throughput measurement.

**Done when:** each experiment has a short write-up of what worked, what did not, and the measurements, whatever the outcome.

## 9. Testing strategy

- Unit test the HLS parser and segment planner in commonMain with fixture playlists, including malformed ones.
- Test queue state and rollup logic against fake DownloadEngine implementations.
- Test SSRF defenses with a dedicated suite of hostile URLs.
- Use physical devices for Bluetooth, Wi-Fi transfer, camera and location. The iOS Simulator has very limited sensor support, and the Android emulator only fakes values.
- Keep at least one iPhone and one Android phone for cross-platform tests.
- Test background behavior by actually killing and suspending the app, not only by pausing in the debugger.
- Test the login flow against a fake backend, including token expiry, refresh failure and sign-out, and test Keystore and Keychain behavior on real devices, since emulator and simulator support differs.

## 10. Risks and open questions

Items to verify before depending on them:

- Whether Ktor's server can run on iOS, or whether the iOS sender needs Swift.
- How well MediaMuxer and AVFoundation remux .ts segments, and whether the native iOS HLS download route is worth using.
- Whether Wi-Fi Aware works between Android and iPhone in current releases.
- Which Flow bridge (SKIE or KMP-NativeCoroutines) matches your Kotlin version.
- Which KMP-friendly QR library and WebRTC wrapper are currently maintained.
- Exact GPS-writing APIs for photos and video on each platform.
- Android user-initiated data transfer job requirements.
- Geocoder usage policies and costs.
- BLE L2CAP throughput on your actual devices.
- Whether the Android AccountManager is worth its boilerplate for a single-app account, or whether Keystore-encrypted storage alone is enough.
- Current Android guidance for encrypted storage, since Jetpack security-crypto is, as far as I know, deprecated.
- iOS Keychain persistence after app deletion, and keychain access group setup for the Share Extension.
- How biometric key invalidation behaves when users change their enrolled biometrics, and what the recovery path is.

Bigger risks:

- **Scope.** The project now spans several products. Finishing Phases 0 to 4 well is worth more than starting everything.
- **Background execution** is the hardest area and carries the most surprises.
- **Moderation and legal exposure** if public content is ever enabled.

## 11. What you will learn

- **KMP architecture:** deciding what to share, the Swift-implements-Kotlin-interface pattern, bridging Flow to SwiftUI, and designing a transport abstraction.
- **Android and iOS depth:** background execution on both models, AVFoundation, Core Location, ImageIO, Core Bluetooth, the Network framework, WidgetKit-style extensions, CameraX, MediaRecorder, Fused Location and BLE.
- **Networking and media:** range requests, resumable transfers, HLS internals, local servers, mDNS, TLS pinning, encoding, remuxing and real-time streaming trade-offs.
- **Security and privacy engineering:** authenticated pairing, key storage, SSRF defense, location privacy attacks and mitigations, metadata stripping and threat modeling.
- **Backend and data:** Room 3 schemas, PostGIS and spatial indexing behind Spring Boot, push notifications and job queues.
- **Accounts and credentials:** Android Keystore and AccountManager, the iOS Keychain and access groups, biometric authentication, token lifecycle, and migrating from local to backend login.

## 12. Article ideas

- Background downloads on Android versus iOS: two different execution models.
- Designing an HLS downloader that survives iOS suspension.
- Swift implementing Kotlin interfaces: a practical KMP pattern.
- Pairing two phones securely with a QR code and a pinned certificate.
- Location privacy for a map app: triangulation, jitter and grid snapping.
- Defending a URL-fetching backend against SSRF.

## 13. Requirements

- A Mac with Xcode for the iOS side.
- A physical iPhone and a physical Android phone, ideally recent enough to support the APIs above.
- Android Studio with a KMP setup and a stable Kotlin version.
- Test streams and test files you have the right to use.
- For the backend phases: a place to run Spring Boot and Postgres with PostGIS, plus push notification credentials for both platforms.
