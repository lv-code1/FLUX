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
| [EffectCraft](https://github.com/storytold/effectcraft) | MIT OR Apache-2.0; 306 AE-like effects; dedicated effects crate (117 Rust source files at audit time) | Primary research/port candidate. Select individual algorithms and parameter semantics; preserve applicable notices and check bundled third-party assets separately. |
| [zzzFX](https://github.com/zzzEffects/zzzFX) | GPL-3.0-or-later; shared effect library with AE/Premiere and OpenFX builds (VEGAS-compatible hosts) | Feature/behaviour reference only for FLUX's current licensing plan. No code copy unless FLUX deliberately changes licensing and satisfies GPL obligations. |
| [frei0r](https://github.com/dyne/frei0r) | GPL collection; 100+ portable effects | Feature catalogue and algorithm reference; no direct GPL code import into the current FLUX app. |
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

## Additional VEGAS / OpenFX sources (audited 2026-12-28)

| Project | License / inventory | FLUX port decision |
|---|---|---|
| [purzOS OFX](https://github.com/purzbeats/purzos-ofx) | MIT; 64 native OFX effects covering CRT/VHS, analog, pixel art, glitch/datamosh, grades and optical warps | High-priority port source. Start with deterministic, frame-local effects (scanlines, channel delay, wave shear, halftone, posterize); preserve seed/frame determinism and test on FLUX's Skia frame pipeline. |
| [FilmLook OFX](https://github.com/AgitationSkeleton/filmlook-ofx) | MIT; Film Projector, Film Grain and Typewriter Text; keyframable controls | High-priority reference for film grain/projector and typewriter timing. Reimplement against FLUX's renderer; its Typewriter uses Windows GDI, so that part needs a cross-platform text implementation. |
| [OpenFX SDK](https://github.com/AcademySoftwareFoundation/openfx) | BSD-3-Clause standard/API | Useful interoperability reference, but native OFX binaries are not Android plugins. FLUX should port effect algorithms into its own runtime rather than load desktop OFX binaries. |
| [zzzFX](https://github.com/zzzEffects/zzzFX) | GPL-3.0-or-later; AE/Premiere and OpenFX support | Use as a breadth checklist, not a source-code donor under current FLUX licensing. |

### First port shortlist from VEGAS / OFX collections

1. **Analog / film:** Film Grain, Film Projector, halation, vignette, flicker, gate weave.
2. **CRT / VHS:** scanlines, phosphor triads, chroma bleed, tape dropout, line jitter, ghosting, signal noise.
3. **Glitch:** channel delay, block displacement, bit crush, line stutter, wave shear, deterministic datamosh-style smearing.
4. **Pixel / print:** posterize, ordered/error-diffusion dither, mosaic, halftone, crosshatch, glyph blocks.
5. **Typography:** typewriter reveal, cursor, per-character timing and keyframed start delay.

These are target behaviours, not claims that they have already been ported. Each item must be checked against the existing FLUX catalog and renderer before implementation to avoid duplicates.

## Source-code intake rules

- Prefer MIT, BSD-2/3-Clause, Apache-2.0 sources compatible with FLUX; record exact repository revision and license in a provenance manifest.
- Treat GPL sources as reference-only unless the project explicitly chooses a GPL-compatible distribution strategy.
- Do not copy commercial AE/VEGAS plugin binaries, proprietary shaders, presets, icons or reverse-engineered code.
- Desktop AE/OFX plugins are not directly loadable by Android FLUX. Port their image-processing algorithms and parameter behaviour to the FLUX frame/render APIs.
- Keep a clean separation between upstream code, FLUX adaptations and independently written implementations.