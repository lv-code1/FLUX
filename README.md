# FLUX
Native Android video editor prototype (Kotlin + Jetpack Compose). No WebView.

## Build
GitHub Actions is configured to build a debug APK on pushes to `main` and on manual dispatch. Open **Actions → Android Debug APK → Artifacts** to download a successful build.

## Implemented effect-engine modules in this revision
- **Tracking Boxes core:** OpenCV Lucas–Kanade optical-flow point tracking, up to 15 points, 50 px box geometry, redetection every 30 frames, 1–3 second lifetimes, feature detection using quality 0.3 / min distance 8 / block size 7, labels HELP / ME / PLEASE / ?, and randomized connector geometry.
- **GlitchSync analysis core:** offline PCM analysis per video frame, RMS loudness plus bass/high-frequency Goertzel bands, automatic combined effect decisions for frame shuffle, RGB shift, pixelation and block glitch. Produces a frame-indexed plan to preserve sync independently of playback speed.
- Compose UI scaffold, persistent Liquid Glass / Classic theme toggle, and Android video picker.

## Important integration status
These are effect-analysis/tracking modules, not yet a complete video-rendering pipeline. The app UI does not yet decode the selected clip/audio into these modules, draw Tracking Boxes onto frames, apply GlitchSync pixel operations in the Media3 export pipeline, or provide finished preview/export parity. The editor timeline, keyframes and project persistence are also still in progress. Do not treat the current APK as a finished CapCut replacement.

## Device target
minSdk 26; compile/target SDK 35. Test target includes Android 14 devices.
