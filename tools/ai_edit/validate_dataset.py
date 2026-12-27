#!/usr/bin/env python3
"""Validate the FLUX AI Edit JSONL corpora before training or evaluation."""
from __future__ import annotations

import json
import sys
from pathlib import Path

ALLOWED_STYLES = {
    "gaming", "amv_velocity", "music_video", "cinematic", "vlog", "short_form",
    "tutorial", "podcast_interview", "documentary", "travel", "product_commercial",
    "sports", "comedy_meme", "aesthetic", "dynamic", "mixed",
}
REQUIRED_PLAN = {"hook", "cut_rule", "visual_rules", "audio_rules", "caption_rules"}


def validate(path: Path, expected_split: str, expected_source: str) -> int:
    seen: set[str] = set()
    count = 0
    for line_number, raw in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
        if not raw.strip():
            continue
        try:
            item = json.loads(raw)
        except json.JSONDecodeError as error:
            raise ValueError(f"{path}:{line_number}: invalid JSON: {error}") from error

        required = {"id", "prompt", "style", "task", "plan", "source", "split", "language"}
        missing = required - item.keys()
        if missing:
            raise ValueError(f"{path}:{line_number}: missing fields: {sorted(missing)}")
        identifier = item["id"]
        if not isinstance(identifier, str) or not identifier or identifier in seen:
            raise ValueError(f"{path}:{line_number}: empty or duplicate id: {identifier!r}")
        seen.add(identifier)

        if item["style"] not in ALLOWED_STYLES:
            raise ValueError(f"{path}:{line_number}: unknown style {item['style']!r}")
        if item["language"] not in {"en", "ru"}:
            raise ValueError(f"{path}:{line_number}: language must be en or ru")
        if item["task"] != "edit_plan" or item["split"] != expected_split:
            raise ValueError(f"{path}:{line_number}: unexpected task or split")
        if not isinstance(item["prompt"], str) or len(item["prompt"].strip()) < 8:
            raise ValueError(f"{path}:{line_number}: prompt is too short")

        plan = item["plan"]
        missing_plan = REQUIRED_PLAN - plan.keys()
        if missing_plan:
            raise ValueError(f"{path}:{line_number}: missing plan fields: {sorted(missing_plan)}")
        if not all(isinstance(plan[key], str) and plan[key].strip() for key in ("hook", "cut_rule")):
            raise ValueError(f"{path}:{line_number}: hook and cut_rule must be non-empty strings")
        for key in ("visual_rules", "audio_rules", "caption_rules"):
            if not isinstance(plan[key], list) or not plan[key] or not all(isinstance(v, str) and v.strip() for v in plan[key]):
                raise ValueError(f"{path}:{line_number}: {key} must be a non-empty list of strings")

        source = item["source"]
        if source.get("kind") != expected_source or source.get("media_retained") is not False:
            raise ValueError(f"{path}:{line_number}: invalid source provenance or retained media")
        if source.get("license") != "Apache-2.0":
            raise ValueError(f"{path}:{line_number}: unexpected dataset record license")
        count += 1

    if count == 0:
        raise ValueError(f"{path}: no examples found")
    print(f"OK: {count} {expected_split} examples in {path}")
    return count


def main() -> int:
    root = Path(__file__).resolve().parent
    train = Path(sys.argv[1]) if len(sys.argv) > 1 else root / "seed.jsonl"
    evaluation = Path(sys.argv[2]) if len(sys.argv) > 2 else root / "eval.jsonl"
    train_count = validate(train, "bootstrap", "human_authored_bootstrap")
    eval_count = validate(evaluation, "validation", "human_authored_holdout")
    train_ids = {json.loads(line)["id"] for line in train.read_text(encoding="utf-8").splitlines() if line.strip()}
    eval_ids = {json.loads(line)["id"] for line in evaluation.read_text(encoding="utf-8").splitlines() if line.strip()}
    overlap = train_ids & eval_ids
    if overlap:
        raise ValueError("train/validation id overlap: " + ", ".join(sorted(overlap)))
    print(f"OK: {train_count} train + {eval_count} validation examples; IDs are disjoint")
    return 0


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except (OSError, ValueError) as error:
        print(error, file=sys.stderr)
        raise SystemExit(1)
