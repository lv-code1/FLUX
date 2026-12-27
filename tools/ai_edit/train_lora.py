from __future__ import annotations

import argparse
import json
import random
from pathlib import Path

import torch
from peft import LoraConfig, TaskType, get_peft_model
from torch.utils.data import Dataset
from transformers import AutoModelForCausalLM, AutoTokenizer, DataCollatorForSeq2Seq, Trainer, TrainingArguments

SYSTEM_PROMPT = """You are FLUX, an offline video-editing assistant. Understand the user's editing goal, reply in the user's language (Russian or English), and produce one valid JSON object only. Do not use markdown fences or add text outside JSON. Do not claim to have watched footage that was not provided. Treat the plan as a proposal for a human-reviewable editable timeline. Do not invent media, asset rights, events, dialogue, beat timestamps or project facts. Use only the requested style and editing principles. Preserve source clips and locked layers. Every output must use schema_version, intent, style, target_interval_ms, assistant_message, edit_plan, requires_user_review and source_media_changed."""
PACE_MS = {
    "gaming": 480, "amv_velocity": 650, "music_video": 550, "cinematic": 2600,
    "vlog": 1500, "short_form": 500, "tutorial": 2800, "podcast_interview": 2300,
    "documentary": 2400, "travel": 1800, "product_commercial": 1300, "sports": 500,
    "comedy_meme": 550, "aesthetic": 1700, "dynamic": 420, "mixed": 1100,
}


def target_for(item: dict) -> dict:
    plan = item["plan"]
    style = item["style"]
    return {
        "schema_version": 1,
        "intent": "edit_plan",
        "style": style,
        "target_interval_ms": PACE_MS[style],
        "assistant_message": f"{plan['hook']} {plan['cut_rule']}",
        "edit_plan": {
            "hook": plan["hook"],
            "cut_rule": plan["cut_rule"],
            "visual_rules": plan["visual_rules"],
            "audio_rules": plan["audio_rules"],
            "caption_rules": plan["caption_rules"],
        },
        "requires_user_review": True,
        "source_media_changed": False,
    }


def read_records(path: Path) -> list[dict]:
    return [json.loads(line) for line in path.read_text(encoding="utf-8").splitlines() if line.strip()]


class TokenizedChats(Dataset):
    def __init__(self, records: list[dict], tokenizer, max_length: int):
        self.rows = []
        for item in records:
            messages = [
                {"role": "system", "content": SYSTEM_PROMPT},
                {"role": "user", "content": item["prompt"]},
            ]
            prefix = tokenizer.apply_chat_template(
                messages,
                tokenize=False,
                add_generation_prompt=True,
                enable_thinking=False,
            )
            full = tokenizer.apply_chat_template(
                messages + [{"role": "assistant", "content": json.dumps(target_for(item), ensure_ascii=False)}],
                tokenize=False,
                add_generation_prompt=False,
                enable_thinking=False,
            )
            prefix_ids = tokenizer(prefix, add_special_tokens=False)["input_ids"]
            full_ids = tokenizer(full, add_special_tokens=False)["input_ids"]
            if full_ids[:len(prefix_ids)] != prefix_ids:
                raise ValueError("chat template prefix changed during tokenization for " + item["id"])
            if len(full_ids) > max_length:
                raise ValueError("example exceeds max length: " + item["id"])
            labels = list(full_ids)
            labels[:len(prefix_ids)] = [-100] * len(prefix_ids)
            if not any(token != -100 for token in labels):
                raise ValueError("assistant response produced no trainable tokens for " + item["id"])
            self.rows.append({"input_ids": full_ids, "attention_mask": [1] * len(full_ids), "labels": labels})

    def __len__(self):
        return len(self.rows)

    def __getitem__(self, index):
        return self.rows[index]


def main() -> None:
    parser = argparse.ArgumentParser(description="Offline LoRA fine-tuning for FLUX AI Edit.")
    parser.add_argument("--train", type=Path, default=Path(__file__).with_name("seed.jsonl"))
    parser.add_argument("--validation", type=Path, default=Path(__file__).with_name("eval.jsonl"))
    parser.add_argument("--base-model", default="Qwen/Qwen3-0.6B")
    parser.add_argument("--output", type=Path, default=Path("build/ai-edit-qwen3-lora"))
    parser.add_argument("--epochs", type=float, default=4.0)
    parser.add_argument("--learning-rate", type=float, default=0.0002)
    parser.add_argument("--max-length", type=int, default=1536)
    parser.add_argument("--allow-cpu", action="store_true")
    args = parser.parse_args()

    if not torch.cuda.is_available() and not args.allow_cpu:
        raise SystemExit("CUDA GPU not found. Use a GPU machine or pass --allow-cpu for a very slow CPU trial.")
    random.seed(42)
    torch.manual_seed(42)
    if torch.cuda.is_available():
        torch.cuda.manual_seed_all(42)

    train_records = read_records(args.train)
    validation_records = read_records(args.validation)
    if len(train_records) < 8 or len(validation_records) < 8:
        raise SystemExit("Need at least 8 training and 8 held-out validation examples.")
    if {r["id"] for r in train_records} & {r["id"] for r in validation_records}:
        raise SystemExit("Training and validation IDs must be disjoint.")

    tokenizer = AutoTokenizer.from_pretrained(args.base_model, use_fast=True)
    if tokenizer.pad_token is None:
        tokenizer.pad_token = tokenizer.eos_token
    tokenizer.padding_side = "right"

    use_bf16 = torch.cuda.is_available() and torch.cuda.is_bf16_supported()
    dtype = torch.bfloat16 if use_bf16 else (torch.float16 if torch.cuda.is_available() else torch.float32)
    model = AutoModelForCausalLM.from_pretrained(args.base_model, torch_dtype=dtype, low_cpu_mem_usage=True)
    model.config.use_cache = False
    model.gradient_checkpointing_enable()
    if hasattr(model, "enable_input_require_grads"):
        model.enable_input_require_grads()

    lora = LoraConfig(
        task_type=TaskType.CAUSAL_LM,
        r=16,
        lora_alpha=32,
        lora_dropout=0.05,
        target_modules=["q_proj", "k_proj", "v_proj", "o_proj", "gate_proj", "up_proj", "down_proj"],
        bias="none",
    )
    model = get_peft_model(model, lora)
    model.print_trainable_parameters()

    train_data = TokenizedChats(train_records, tokenizer, args.max_length)
    validation_data = TokenizedChats(validation_records, tokenizer, args.max_length)
    collator = DataCollatorForSeq2Seq(tokenizer, padding=True, label_pad_token_id=-100, return_tensors="pt")

    training_args = TrainingArguments(
        output_dir=str(args.output),
        num_train_epochs=args.epochs,
        learning_rate=args.learning_rate,
        per_device_train_batch_size=1,
        per_device_eval_batch_size=1,
        gradient_accumulation_steps=8,
        warmup_ratio=0.05,
        weight_decay=0.01,
        logging_steps=1,
        eval_strategy="epoch",
        save_strategy="epoch",
        save_total_limit=2,
        load_best_model_at_end=True,
        metric_for_best_model="eval_loss",
        greater_is_better=False,
        gradient_checkpointing=True,
        fp16=torch.cuda.is_available() and not use_bf16,
        bf16=use_bf16,
        optim="adamw_torch",
        report_to="none",
        remove_unused_columns=False,
        seed=42,
    )
    trainer = Trainer(
        model=model,
        args=training_args,
        train_dataset=train_data,
        eval_dataset=validation_data,
        data_collator=collator,
        processing_class=tokenizer,
    )
    result = trainer.train()
    trainer.save_model(str(args.output / "adapter"))
    tokenizer.save_pretrained(str(args.output / "adapter"))
    summary = {
        "base_model": args.base_model,
        "base_model_license": "Apache-2.0",
        "train_examples": len(train_data),
        "validation_examples": len(validation_data),
        "epochs": args.epochs,
        "learning_rate": args.learning_rate,
        "max_length": args.max_length,
        "train_loss": result.metrics.get("train_loss"),
        "global_steps": result.global_step,
        "adapter_only": True,
        "full_fine_tuned_weights_exported": False,
    }
    args.output.mkdir(parents=True, exist_ok=True)
    (args.output / "training-summary.json").write_text(json.dumps(summary, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(summary, indent=2))


if __name__ == "__main__":
    main()
