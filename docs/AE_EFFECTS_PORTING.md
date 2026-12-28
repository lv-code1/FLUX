# FLUX unified effects engine: After Effects parity plan

## Goal

Build one FLUX-native effect system and one in-app Effects panel. The deliverable is not an Adobe After Effects binary plugin: AE plugins use host-specific native APIs and cannot be loaded by the Android app. We port effect behaviour, controls, animation semantics and rendering algorithms into FLUX's own runtime.

## Repository baseline (audited 2026-12-28)

- FLUX is Apache-2.0 licensed.
- `shared/assets/effects/index.json` registers **253 effect IDs**.
- Each effect has a JSON definition under `shared/assets/effects/`; the repository also contains effect thumbnails and effect-focused tests.
- `EffectCatalog.kt` loads definitions and exposes catalog/search/category behaviour.
- A catalog entry is not proof of a complete renderer. Every ID must be audited separately for UI schema, CPU/GPU render implementation, keyframe support, export parity and tests.
- The first milestone is an implementation-coverage report, not adding duplicate catalog entries.

## Reference projects and licensing

| Project | License / value | FLUX policy |
|---|---|---|
| EffectCraft | Apache-2.0; its published effects documentation describes a large AE-like registry and CPU/GPU renderer | Candidate for detailed algorithm/parameter research. Verify source files and per-file notices before copying or adapting code. |
| zzzFX | GPL-3.0; real AE/Premiere/OpenFX plugin with shared effect implementations | Do not copy or link its implementation into the Apache-2.0 FLUX app without a deliberate compatible relicensing decision. Use only as a feature/reference catalogue. |
| frei0r | GPL-2.0 collection and C plugin API | Do not bundle GPL implementation code in FLUX. Public API/algorithm concepts can inform clean-room implementations; review each license before reuse. |
| Natron / OpenFX ecosystem | GPL-2.0 host plus independently licensed plugins | Audit each plugin's own license; never infer plugin license from host license. |

## FLUX-native architecture

1. **Registry** — stable effect ID, category, display name, version, parameter schema, defaults, ranges, units, localization keys and capability flags.
2. **Runtime contract** — input/output frame format, premultiplied-alpha rule, colour space, frame timestamp, resolution, cancellation and memory budget.
3. **Render backends** — CPU reference implementation first; GPU implementation where it materially improves preview/export. CPU and GPU outputs must be compared.
4. **Animation** — all animatable parameters use FLUX keyframes/easing; deterministic seed and frame-time behaviour for procedural effects.
5. **UI** — one Effects panel with search, categories, favourites, presets, per-effect controls and keyframe access.
6. **Validation** — golden-frame tests, parameter boundary tests, alpha/colour-space tests, CPU/GPU parity, export-vs-preview parity, and performance tests on representative Android hardware.

## Porting order

### Wave 1 — high-value foundations
Colour: Exposure, Levels, Curves, Hue/Saturation, Color Balance, Temperature/Tint, Channel Mixer, LUT.
Blur/sharpen: Gaussian, Box, Directional, Radial, Zoom, Motion Blur, Sharpen, Unsharp Mask.
Compositing: Blend modes, Drop Shadow, Inner/Outer Glow, Chroma Key, Luma Key, Matte Choker, Feather.
Stylize: Glow, Film Grain, Vignette, Posterize, Mosaic, Halftone, RGB Split, Scanlines, VHS.

### Wave 2 — motion and distortion
Displacement Map, Turbulent Displace, Wave Warp, Bulge, Twirl, Ripple, Kaleidoscope, Echo, Time Posterize, Time Displacement, Pixel Sort, Datamosh-style original effect.

### Wave 3 — generators and advanced effects
Fractal Noise, Gradient Ramp, Lightning, Lens Flare, Particles, Audio Spectrum, 3D primitives, advanced matte/track-assisted effects.

## Definition of done for each effect

- One stable FLUX ID; no duplicate alias unless compatibility requires it.
- Accurate, documented parameters and defaults.
- Real frame processing (not a decorative tile or preset-only stub).
- Keyframe and export support.
- CPU reference tests plus GPU parity test when a GPU path exists.
- Memory/performance budget measured on Android.
- Source and asset provenance recorded with license and attribution.

## Immediate next engineering task

Generate a 253-entry implementation matrix by tracing every effect ID from JSON definition through renderer dispatch, parameter controls and tests. Mark each effect as: fully implemented, partial, metadata-only, missing, or unverified. Port the first gaps in Wave 1 into the existing runtime before expanding the visible catalog.
