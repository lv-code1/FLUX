# FLUX
Native Android video editor prototype (Kotlin + Jetpack Compose). No WebView.

## Build
GitHub Actions builds a debug APK on pushes to main and manual dispatch.
Open **Actions → Android Debug APK → Artifacts** to download it.

## Current prototype
- Native Compose interface and persistent Liquid Glass / Classic toggle.
- Native Android video picker.
- Editor/timeline and effect-library UI scaffolding.
- Target device baseline: Android 8+; test target Android 14.

## Planned engine work
- Tracking Boxes: port the supplied Python/OpenCV Lucas–Kanade optical-flow algorithm (up to 15 trackers, 50 px boxes, 30-frame redetection, 1–3 s lifetime, HELP/ME/PLEASE/? labels and white connector lines).
- GlitchSync: pre-analyze audio and automatically combine frame slicing/shuffle, RGB/color distortion, pixelation and block distortion.
- Real multitrack editing, keyframes, preview parity and MP4 export.

**Important:** this commit is a prototype scaffold, not a finished editor. Tracking Boxes and GlitchSync are specified but not yet implemented. APK build status must be confirmed in Actions before installation.
