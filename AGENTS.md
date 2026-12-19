# Phone Backup Ultra

This repository contains a native Android app and a separate static Netlify help page. The web project does not host the Android app, a transfer relay, billing, telemetry, or user data.

- `app/src/main/java/com/example/phonebackuppro/` contains Kotlin, Jetpack Compose and Android platform code. `Flow.kt` owns navigation and permission handoffs; `MainActivity.kt` also contains legacy screens. `AppLanguage.kt` and `PageGuide.kt` keep language and tutorial preferences on-device. Wizard and guide steps advance only when the user chooses to continue.
- `P2P.kt` owns one local transfer session at a time. The receiver listens; the sender initiates the connection. Keep pairing codes out of radar advertisements and logs. `ReceiverRadar.kt` discovers sessions on shared Wi-Fi; CameraX/ZXing and Bluetooth provide alternate entry points. Show success only after the receiver confirms the batch.
- `PickScreen.kt`, `Library.kt` and `DeepUi.kt` own selection, scan state and indexing. Use lazy layouts, perform disk I/O and large list transformations off the main thread, and throttle observable progress updates.
- Keep the production application ID and Cafe Bazaar SKUs stable. `PlanManager.kt` and `BillingManager.kt` remain the entitlement source. Standard transfer is free; Pro gates deep search, duplicate handling and full-file backup. The `premium` flavor is an unlocked debug/demo variant, not a store build.
- `site/` is static RTL HTML/CSS and provides the release source archive from `site/downloads/`. `netlify.toml` confines publication to that directory. The archive excludes nested archives and build outputs. Android packages and publication are separate; see `README.md`, `.github/workflows/`, and `store/`.

Follow nearby Kotlin/Compose style and provide both Persian and English copy in the main flows. Prefer changes to the current flow over duplicated behavior in legacy screens. Avoid storing phone data or pairing details on Netlify.
