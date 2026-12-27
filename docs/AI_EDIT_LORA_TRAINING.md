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

These thresholds are proposed gates, not measured results. With only 16 train and 16 validation examples, use this first run to validate the pipeline only, not as evidence of general editing skill.
