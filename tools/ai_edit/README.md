# FLUX AI Edit skill adaptation and bootstrap data

This directory contains a small, human-authored seed corpus for a future local AI editing model.

## What was adapted

- From kmilo93sd/agent-video-editor: the editorial workflow (brief → story/hook → assembly → rhythm → graphics/captions → audio → color → review), motivated cuts, readable captions, speech-first mixing, intentional punch-ins, and licensing checks. Its public repository lists MIT for code/text and CC0-1.0 for its own bundled sound and graphics assets.
- From remotion-dev/skills: preserve independent timeline items as independently editable objects; group content by track/role; keep timing attached to the item; use captions aligned to speech.
- From agenticluke/claude-skill-video-editing-plus: inspect source media and metadata, keep originals untouched, produce a reviewable edit decision list, and verify an export.

These are FLUX-authored summaries of general editing practices. No upstream source video, soundtrack, meme image, proprietary plugin, or packaged asset is copied into this seed corpus. No creator's distinctive edit is claimed as a reproduced training target.

## Files

- seed.jsonl: 16 hand-authored bootstrap examples covering gaming, AMV/velocity, music video, cinematic, vlog, short-form, tutorial, podcast/interview, documentary, travel, product, sports, comedy/meme, aesthetic, dynamic and mixed styles.
- validate_dataset.py: standard-library JSONL and schema validator.

Run:

    python3 tools/ai_edit/validate_dataset.py

## Training status and limits

This is a bootstrap dataset, not model weights and not fine-tuning. The currently integrated Android AI Edit assistant remains deterministic and rule-based. A real ChatGPT-like offline conversation requires a local language model, inference runtime, memory/context policy, and a tested model package for Android and desktop.

Future examples should be collected only from original edits, licensed footage, or written creator permissions. A public video URL is not permission to retain the media or train on it. Store timing/technique annotations separately from source media, keep provenance and rights on every asset, and split evaluation by source video/project rather than neighboring frames. Never use copyrighted plugin binaries or presets as training material; implement original FLUX effects from documented behavior.

The CC0 sound and graphics catalog in the upstream Agent Video Editor project may be assessed for a later licensed asset pack. Do not silently import those binary assets: copy only individually verified files, retain their catalog metadata and license evidence, and run a hash/license audit before packaging.
