# Offline LoRA fine-tuning workflow

## Target

The experimental baseline is Qwen/Qwen3-0.6B under Apache-2.0. It is a small general chat model, not a video-understanding model. FLUX fine-tuning teaches it to produce structured editing proposals; it does not add visual understanding by itself.

## Inputs and outputs

seed.jsonl contains FLUX-authored examples. eval.jsonl is a disjoint holdout set. The supervised target is a single JSON object using response_schema.json:

- style and target_interval_ms describe the proposed editing pace.
- assistant_message is the chat response.
- edit_plan contains a hook, cut rationale, visual rules, audio rules and caption rules.
- requires_user_review is always true.
- source_media_changed is always false.

The training code masks user/system prompt tokens so the loss is applied to assistant output. It uses LoRA on attention and MLP projections, gradient checkpointing, one example per device batch and eight-step gradient accumulation.

## Suggested acceptance gates

Do not deploy the adapter just because training loss decreases. Require:
1. Valid JSON on at least 95% of held-out prompts.
2. Correct style classification on at least 90% of held-out prompts.
3. No invented footage inspection, beat timestamps, licenses or assets.
4. Human review of every generated plan and real timeline preview.
5. On-device latency, memory, thermal and battery tests on the supported Android range.

These thresholds are proposed gates, not measured results. With only 48 train and 32 validation examples, use this first run to validate the pipeline only, not as evidence of general editing skill.

## Learning from video references (YouTube and other sources)

Video-analysis integrations such as vidIQ can help inspect a reference video's structure, hook, pacing, transitions, captions and sound design. They are research inputs, not a training dataset by themselves. Do not scrape or retain full videos, audio, subtitles or frame sequences from arbitrary YouTube URLs.

Only turn a reference into a training example when the source is user-owned, public-domain, appropriately licensed for the intended use, or the owner has explicitly granted permission. Keep the source URL, creator, license/permission basis and analysis date with the annotation. Do not copy dialogue, lyrics, captions or other expressive material into the prompt or target. Convert the analysis into original, concise editing principles and a human-authored FLUX edit plan.

Each candidate example must:
- Be reviewed and corrected by a human editor before it enters `seed.jsonl`.
- Describe editing decisions (hook, cut rationale, visual, audio and caption rules), not claim FLUX has inspected the user's footage.
- Avoid invented timestamps, beat markers, clip identities, scene descriptions or asset rights.
- Be split by source video/channel into train or held-out evaluation, never both. Keep evaluation examples untouched during training.
- Record provenance and permission details; remove the source media after analysis unless retention is expressly permitted.

A plugin connection is required before FLUX can use its video-analysis features in this workflow. The current training script does not call YouTube or vidIQ APIs and does not automatically ingest videos. Plugin findings must first be reviewed and converted into the existing JSONL example format; only then can the LoRA training script consume them.

## Quality gates for every new training round

Do not increase the dataset by duplicating prompts or generating synthetic paraphrases of the existing seed set. Prefer diverse, editor-reviewed examples from different creators, genres, pacing patterns and languages. Keep a fixed holdout set and compare each candidate adapter against the previous adapter on the same prompts. Reject a run if JSON validity, style selection, timeline usefulness or factual restraint regresses. Report measured scores and device tests separately from training loss.

