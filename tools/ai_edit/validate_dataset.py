#!/usr/bin/env python3
"""Validate the small, human-authored FLUX AI Edit bootstrap corpus."""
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


def validate(path: Path) -> int:
    seen: set[str] = set()
    count = 0
    for line_number, raw in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
        if not raw.strip():
            continue
        try:
            item = json.loads(raw)
        except json.JSONDecodeError as error:
            raise ValueError(f"{path}:{line_number}: invalid JSON: {error}") from error

        required = {"id", "prompt", "style", "task", "plan", "source", "split"}
        missing = required - item.keys()
        if missing:
            raise ValueError(f"{path}:{line_number}: missing fields: {sorted(missing)}")
        identifier = item["id"]
        if not isinstance(identifier, str) or not identifier or identifier in seen:
            raise ValueError(f"{path}:{line_number}: empty or duplicate id: {identifier!r}")
        seen.add(identifier)

        if item["style"] not in ALLOWED_STYLES:
            raise ValueError(f"{path}:{line_number}: unknown style {item['style']!r}")
        if item["task"] != "edit_plan" or item["split"] not in {"bootstrap", "train", "validation", "test"}:
            raise ValueError(f"{path}:{line_number}: unsupported task or split")
        if not isinstance(item["prompt"], str) or len(item["prompt"].strip()) < 8:
            raise ValueError(f"{path}:{line_number}: prompt is too short")

        plan = item["plan"]
        missing_plan = REQUIRED_PLAN - plan.keys()
        if missing_plan:
            raise ValueError(f"{path}:{line_number}: missing plan fields: {sorted(missing_plan)}")
        for key in ("visual_rules", "audio_rules", "caption_rules"):
            if not isinstance(plan[key], list) or not plan[key] or not all(isinstance(v, str) and v for v in plan[key]):
                raise ValueError(f"{path}:{line_number}: {key} must be a non-empty list of strings")

        source = item["source"]
        if source.get("kind") != "human_authored_bootstrap" or source.get("media_retained") is not False:
            raise ValueError(f"{path}:{line_number}: bootstrap records must not retain source media")
        if source.get("license") != "Apache-2.0":
            raise ValueError(f"{path}:{line_number}: unexpected dataset record license")
        count += 1

    if count == 0:
        raise ValueError(f"{path}: no examples found")
    print(f"OK: {count} AI Edit bootstrap examples")
    return count


if __name__ == "__main__":
    try:
        validate(Path(sys.argv[1]) if len(sys.argv) > 1 else Path(__file__).with_name("seed.jsonl"))
    except (OSError, ValueError) as error:
        print(error, file=sys.stderr)
        raise SystemExit(1)
