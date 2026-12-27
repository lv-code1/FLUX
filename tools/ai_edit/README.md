# FLUX AI Edit skill adaptation and offline fine-tuning

## What the sources contribute

- Agent Video Editor: brief → hook/story → assembly → pacing → graphics/captions → audio → color → review. Its repository declares MIT for code/text and separately records CC0 licensing for bundled sound/graphics.
- Remotion Skills: preserve independent timeline objects as independently editable items; keep timing attached to the item; align captions with speech.
- Video Editing Plus: inspect source media and metadata, preserve originals, produce reviewable edit decisions and validate exports.

FLUX contains human-authored summaries of general editing principles, not copied footage, creator-specific edits, paid presets or proprietary plug-ins.

## Current corpus

- seed.jsonl: 48 bootstrap training examples covering 16 genres in English and Russian, including mixed-style edits.
- eval.jsonl: 32 separately authored bilingual holdout examples; prompt IDs do not overlap training IDs.
- validate_dataset.py: validates both files, schema, provenance and split isolation.
- response_schema.json: strict output contract that the Android client can validate before creating timeline changes.

The seed set is small and intentionally marked as bootstrap data. It is not sufficient to claim high-quality production fine-tuning by itself. Add more reviewed examples from FLUX-authored edits, licensed footage or explicit creator permissions.

## Fine-tuning recipe

The initial target is Qwen/Qwen3-0.6B, an Apache-2.0 model. Fine-tune a LoRA adapter locally; no hosted inference API is used by this pipeline. Model weights are downloaded from Hugging Face when the training machine runs the script.

Install a GPU-enabled PyTorch build for your machine first, then:

    python3 -m venv .venv
    . .venv/bin/activate
    pip install -r tools/ai_edit/requirements-training.txt
    python3 tools/ai_edit/validate_dataset.py
    python3 tools/ai_edit/train_lora.py --output build/ai-edit-qwen3-lora
    python3 tools/ai_edit/evaluate_adapter.py --adapter build/ai-edit-qwen3-lora/adapter

For a slow CPU smoke run only, pass --allow-cpu. It is not recommended for a full training run. The scripts save adapter weights and a training summary locally; they do not upload prompts, footage, weights or account data.

## Android deployment is a separate step

The output here is a Transformers/PEFT adapter, not an Android-ready model package. After a successful training run, review held-out metrics and generated JSON, merge the adapter with the base model, convert/quantize using a runtime supported by FLUX Android, and benchmark RAM, latency, temperature and battery on target devices. Do not replace the rule-based fallback until the Android runtime has passed these tests.

## Rights and safety

- A public TikTok or YouTube URL is not permission to retain media or use it for training.
- Keep video/audio bytes out of the seed corpus. Store source/permission metadata for any future licensed reference.
- Do not copy After Effects, VEGAS, Sapphire or other commercial plug-in binaries, source code, or paid presets. Reimplement documented visual principles as original FLUX effects.
- Every generated plan remains a proposal. Preview before applying, preserve locked layers, and never render or publish without user approval.
