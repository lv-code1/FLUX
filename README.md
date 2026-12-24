# FLUX
Native Android video editor project built with Kotlin + Jetpack Compose. No WebView.

## Build and test
GitHub Actions builds a debug APK on pushes to `main` and on manual dispatch. Only a successful run with a published `FLUX-debug-APK` artifact is an installable test build.

## Current implementation
- First-launch animated FLUX welcome screen; completion is persisted.
- Liquid Glass / Classic appearance preference is persisted.
- Native video picker and Media3 ExoPlayer preview.
- Audio file picker.
- Media3 Transformer H.264 MP4 export, published to Movies/FLUX in the device gallery on Android 10+.
- Timeline editing model with video/overlay/text/audio track types, clip add/remove/move/split/trim, transform properties, and undo/redo history.
- Tracking Boxes algorithm and OpenCV overlay renderer.
- GlitchSync offline audio analysis, MediaCodec PCM decoder, and Bitmap frame processor.

## Current limitations
The project is still under active development and must not be described as a finished CapCut replacement. The selected audio is imported but is not yet mixed into the exported video. The timeline model is not yet connected to the visual timeline controls or export composition. Tracking Boxes and GlitchSync processing cores are not yet connected end-to-end to decoded video frames, live preview, and MP4 export. Keyframe animation, multi-clip composition, transition rendering, and project persistence remain to be integrated. Every code change is checked through the Android Gradle build workflow; a successful build and device test are required before claiming a working APK.

## Device target
minSdk 26; compile/target SDK 35. Test target includes Android 14 devices such as HONOR X7c.
