# FLUX Android AI: local-model integration status

## Product direction
The Android AI workspace uses a purple-first visual language and a conversational assistant surface. It remains free of paid inference APIs and must work offline after the optional model download.

## Current editing chat
The chat is a UI around FLUX's offline editing planner. It recognizes the supported editing genres and follow-up pacing requests, then proposes timings for unlocked timeline layers. The animated mascot and typing treatment are presentation only; they do not imply that a language model is currently generating the answer.

## Training artifact
The Colab workflow trains a LoRA adapter for `Qwen/Qwen3-0.6B`. The output is adapter-only; it is not a full base-model checkpoint and is not an Android LiteRT-LM package. A matching base model is required. The adapter must be inspected for archive integrity, expected adapter files, compatible tensor names/dimensions, and training summary before any conversion.

## Required validation before Android runtime integration
1. Inspect `adapter_config.json`, `adapter_model.safetensors`, tokenizer files and `training-summary.json` from the archive.
2. Confirm base model revision, license, tokenizer revision and LoRA target layers.
3. Run held-out evaluation against the bilingual evaluation corpus; validate JSON schema and style correctness. Treat the current small corpus as a pipeline smoke test, not production quality.
4. Merge the adapter into the matching base weights using a supported exporter, then convert/quantize to the exact Android runtime format.
5. Test the converted model on Android 14 devices for load time, peak RAM, sustained latency, thermal throttling and battery impact.
6. Keep the existing deterministic planner as fallback. Model responses must pass schema validation and be previewed; never silently change the timeline or source media.

## Packaging and privacy
The model is optional and downloaded to app-private storage with progress, checksum verification, pause/retry and deletion controls. Do not put a several-hundred-megabyte model in the base APK. No user footage is sent to a server. No paid API or account is required.

## Base model integrity
The Android downloader verifies SHA-256 before making the model visible to the runtime. The current pinned public no-think file has SHA-256 `2df6821ec12702dafd33915e7a1a1adc7c4b053f3672fd9555dfaf3a114c4139`. The app uses the CPU backend for the first compatibility pass; performance and memory use on the target HONOR device still require physical-device testing.
