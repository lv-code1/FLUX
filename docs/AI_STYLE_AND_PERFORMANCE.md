# FLUX: AI style data and render performance

## Status

The current on-device effect composer is a deterministic offline baseline. It maps a prompt to reviewed SKSL recipes, builds a FLUX effect JSON file, passes it through the normal added-effect parser and shows the engine preview before installation. It is not a trained language model yet.

The first useful training milestone is a clean, licensed dataset of prompt → effect JSON/SKSL and reference edit → timeline annotations. Model training comes after enough validated examples exist.

## Effect knowledge sources

Use official documentation and legally usable examples to learn effect behavior and parameter meaning:

- After Effects / Sapphire reference: https://borisfx.com/documentation/sapphire/ae/general-info/
- Sapphire motion blur reference: https://borisfx.com/documentation/sapphire/ae/blurmotion/
- VEGAS Pro video effects: https://help.magix-hub.com/video/vegas/en/content/topics/applying_effects.htm
- VEGAS Pro scripting: https://help.magix-hub.com/video/vegas/en/content/topics/scripting_in_vegas.htm

Translate effect families into original FLUX shaders: shake/wiggle, directional and zoom motion blur, glow/bloom, displacement, channel split, glitch slices, film grain, scanlines, flash, and transitions. VEGAS scripting can inform project/timeline automation, but it is not a way to load VEGAS plug-ins inside Android.

Do not copy proprietary plug-in binaries, decompile commercial code, scrape paid preset packs, or ship vendor presets without permission. The model learns documented behavior and independently authored implementations, not the plug-in itself.

## Reference-edit annotation

The likely creator reference is the public channel https://www.youtube.com/@oblome. Its public profile identifies it as a Russian-language gaming/CS2 channel. That identifies the broad content domain, not the exact edit grammar of a particular video. Until specific reference clips are selected and manually reviewed, do not label any generated result as an accurate reproduction of that creator's edit.

For each permitted reference, annotate only reusable editing decisions:

- Hook and pacing: opening hook, sentence/scene boundaries, cut density, pause length.
- Motion: punch-in zooms, scale/position ramps, shake intensity and decay.
- Emphasis: captions, highlighted words, callouts, overlays, reaction holds.
- Transitions: cut, short dissolve, whip/pan, flash, glitch, speed ramp.
- Audio: speech boundaries, beat markers, SFX onset, music ducking and accent timing.
- Context: clip length, frame rate, aspect ratio, source/license and annotation confidence.

Do not store or redistribute the source video/audio as training material unless its licence or the rights holder permits that use. A public YouTube URL is a reference, not a licence.

## Dataset record shape

Each training example should contain:

- Stable example ID and dataset version.
- Prompt and normalized intent tags.
- Source URL or asset ID, provenance, licence/permission and whether media bytes may be retained.
- For effects: FLUX JSON, SKSL source, parameter names/ranges/defaults, target layer type and parser/engine-preview result.
- For edits: ordered cut boundaries, clip durations, scale/position keyframes, transition IDs, caption cues and audio/beat events.
- Validation results: JSON parse, parameter bounds, shader compilation, preview render and manual quality rating.

Keep the training split by source video/project, not by adjacent frames, so nearly identical clips do not leak between train and validation sets.

## Training and deployment stages

1. Curate a small hand-checked set of original shake, glow, glitch, RGB split, blur, VHS and grading recipes.
2. Collect edit annotations from videos with permission or use manually recorded high-level observations without copying the footage.
3. Validate every generated JSON with the added-effect parser; compile/preview every SKSL recipe with the FLUX engine.
4. Train or fine-tune an open model on the structured examples off-device, then quantize it for optional download to Android.
5. Keep a deterministic fallback so core effects and AI Edit remain usable without a model download, network access, account or paid API.

A downloaded model is optional and its size, RAM use, licence and device latency must be disclosed before installation.

## Performance work: measure before tuning

The Android export path already prefers a direct encoder-surface/swapchain route when the device and renderer support it, and falls back to buffer/ImageWriter paths when required. It also logs total frame time, drawing time and copy/wait time. DeviceCapabilities probes supported MediaCodec encoders; PreviewCache has a memory-class-based budget; ThermalMonitor applies safety pauses when the device is hot.

Do not remove the compatibility fallbacks or reduce export quality blindly. Profile the two distinct workloads separately:

**Editor responsiveness**
- Capture Perfetto traces while opening a project, scrubbing, playing, scrolling the timeline and manipulating effects.
- Separate UI thread, RenderThread, GPU wait, bitmap upload, layout and garbage-collection time.
- Track preview frame-time p50/p95 and missed 16.67 ms frame deadlines at 60 Hz.
- Test with small, medium and large projects, including blur/glow stacks and video layers.

**Video export**
- Record device, resolution, FPS, codec, hardware/software encoder, thermal state, render-path (surface vs buffers), draw ms/frame, copy/wait ms/frame and total export time.
- Compare identical projects at identical settings; report speed relative to real time.
- Preserve output quality and audio/video sync while testing buffer reuse, allocation reduction, shader caching and GPU-path selection.
- Test thermal behavior over longer exports, not only a short benchmark.

Android profiling references: https://developer.android.com/topic/performance/rendering/inspect-gpu-rendering and https://developer.android.com/studio/profile/system-trace.

Sapphire's own documentation notes that increasing motion-blur samples improves smoothness but costs render time. FLUX should therefore expose quality/performance choices and device-aware defaults rather than making every effect use maximum sampling.
