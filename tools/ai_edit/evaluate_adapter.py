from __future__ import annotations

import argparse
import json
from pathlib import Path

import torch
from peft import PeftModel
from transformers import AutoModelForCausalLM, AutoTokenizer

SYSTEM_PROMPT = """You are FLUX, an offline video-editing assistant. Understand the user's editing goal, reply in the user's language (Russian or English), and produce one valid JSON object only. Do not use markdown fences or add text outside JSON. Do not claim to have watched footage that was not provided. Treat the plan as a proposal for a human-reviewable editable timeline. Do not invent media, asset rights, events, dialogue, beat timestamps or project facts. Preserve source clips and locked layers."""


def contains_cyrillic(text: str) -> bool:
    return any('\u0400' <= char <= '\u04ff' for char in text)


def parse_json(text: str):
    start = text.find("{")
    end = text.rfind("}")
    if start < 0 or end < start:
        return None
    try:
        return json.loads(text[start:end + 1])
    except json.JSONDecodeError:
        return None


def main() -> None:
    parser = argparse.ArgumentParser(description="Evaluate a FLUX AI Edit LoRA adapter on held-out prompts.")
    parser.add_argument("--adapter", type=Path, required=True)
    parser.add_argument("--validation", type=Path, default=Path(__file__).with_name("eval.jsonl"))
    parser.add_argument("--base-model", default="Qwen/Qwen3-0.6B")
    parser.add_argument("--report", type=Path, default=Path("build/ai-edit-evaluation.json"))
    args = parser.parse_args()

    device = "cuda" if torch.cuda.is_available() else "cpu"
    dtype = torch.float16 if device == "cuda" else torch.float32
    tokenizer = AutoTokenizer.from_pretrained(args.adapter, use_fast=True)
    model = AutoModelForCausalLM.from_pretrained(args.base_model, torch_dtype=dtype, low_cpu_mem_usage=True)
    model = PeftModel.from_pretrained(model, args.adapter)
    model.to(device)
    model.eval()

    rows = [json.loads(line) for line in args.validation.read_text(encoding="utf-8").splitlines() if line.strip()]
    results = []
    schema_ok = 0
    style_ok = 0
    language_ok_count = 0
    for item in rows:
        prompt = tokenizer.apply_chat_template(
            [
                {"role": "system", "content": SYSTEM_PROMPT},
                {"role": "user", "content": item["prompt"]},
            ],
            tokenize=False,
            add_generation_prompt=True,
            enable_thinking=False,
        )
        inputs = tokenizer(prompt, return_tensors="pt", add_special_tokens=False).to(device)
        with torch.inference_mode():
            output = model.generate(
                **inputs,
                max_new_tokens=384,
                do_sample=False,
                repetition_penalty=1.05,
                pad_token_id=tokenizer.eos_token_id,
            )
        generated = tokenizer.decode(output[0][inputs["input_ids"].shape[-1]:], skip_special_tokens=True)
        data = parse_json(generated)
        required = {
            "schema_version", "intent", "style", "target_interval_ms", "assistant_message",
            "edit_plan", "requires_user_review", "source_media_changed",
        }
        plan = data.get("edit_plan") if isinstance(data, dict) else None
        valid = (
            isinstance(data, dict)
            and required <= data.keys()
            and data.get("schema_version") == 1
            and data.get("intent") == "edit_plan"
            and data.get("target_interval_ms") in range(150, 10001)
            and isinstance(data.get("assistant_message"), str)
            and isinstance(plan, dict)
            and all(isinstance(plan.get(key), str) and plan[key] for key in ("hook", "cut_rule"))
            and all(isinstance(plan.get(key), list) and plan[key] for key in ("visual_rules", "audio_rules", "caption_rules"))
            and data.get("requires_user_review") is True
            and data.get("source_media_changed") is False
        )
        correct_style = valid and data["style"] == item["style"]
        message = data.get("assistant_message", "") if isinstance(data, dict) else ""
        language_ok = valid and (contains_cyrillic(message) if item["language"] == "ru" else not contains_cyrillic(message))
        schema_ok += int(valid)
        style_ok += int(correct_style)
        language_ok_count += int(language_ok)
        results.append({
            "id": item["id"],
            "expected_style": item["style"],
            "predicted_style": data.get("style") if isinstance(data, dict) else None,
            "valid_schema": bool(valid),
            "correct_style": bool(correct_style),
            "expected_language": item["language"],
            "correct_language": bool(language_ok),
            "raw_output": generated,
        })

    report = {
        "base_model": args.base_model,
        "adapter": str(args.adapter),
        "examples": len(rows),
        "valid_json_rate": schema_ok / max(len(rows), 1),
        "style_accuracy": style_ok / max(len(rows), 1),
        "language_accuracy": language_ok_count / max(len(rows), 1),
        "results": results,
    }
    args.report.parent.mkdir(parents=True, exist_ok=True)
    args.report.write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(json.dumps({k: v for k, v in report.items() if k != "results"}, indent=2))


if __name__ == "__main__":
    main()
