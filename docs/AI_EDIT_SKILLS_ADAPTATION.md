# FLUX AI Edit: skill adaptation, chat and training boundary

## Current implementation boundary

The AI Edit surface is now conversational, but the reply engine in this change is a small offline command interpreter. It is not a trained language model and must not be presented as ChatGPT. It recognizes common edit genres and follow-up pacing requests, suggests a style recipe, and builds the existing editable-layer timing plan. It does not yet analyze the pixels or audio of source footage, detect beats, create B-roll, synthesize transitions, or generate a complete cut list.

The chat and basic timing path work without a network connection, account, API key or subscription. A later local LLM can improve natural-language understanding while the deterministic planner and validator remain the safe fallback.

## Knowledge adapted for FLUX

1. **Editorial decision process.** Capture the brief (video type, audience, platform, aspect ratio and target duration), find the hook/story, assemble meaningful shots, set rhythm, add justified graphics/captions, mix audio, match color, review, then export only after approval.
2. **Motivated cuts.** A cut must remove dead time, change information, or follow action. Never cut through a word or remove context needed to understand what happened.
3. **Speech-first audio.** Dialogue remains intelligible; duck music under voice, preserve room tone where useful, and avoid effects over important words. Loudness targets are export-profile measurements, not hardcoded guesses.
4. **Graphics and captions.** Attach captions to speech timing, keep text readable and inside platform safe areas, and show a graphic only when it explains or emphasizes something.
5. **Motion and color.** Punch-ins, shake, blur and flashes need a reason. Match exposure and white balance across a scene before adding a stylistic grade.
6. **Editable timeline semantics.** Keep independently editable clips, titles, overlays, captions and SFX as separate items or logical groups. Timing should belong to the item being edited; preserve locked layers and original media.
7. **Review and provenance.** Produce a reviewable plan, inspect timestamps and continuity, preserve source files, track media permissions, and do not render/publish without user approval.

## Style coverage

The bootstrap profiles are deliberately broad: gaming, AMV/velocity, music video, cinematic, vlog, Shorts/Reels, tutorial, podcast/interview, documentary/essay, travel, product/commercial, sports, comedy/meme, aesthetic/ambient, dynamic fast-cut and mixed styles. A request may combine styles; the long-term planner should represent the combination as separate timeline sections, not collapse the whole video into one preset.

## Data and model work

- The initial JSONL examples are authored specifically for FLUX and retain no video/audio bytes.
- Keep a source/license/permission record for every reference and every asset.
- Do not use a public TikTok/YouTube URL as a training license.
- Do not copy proprietary After Effects/VEGAS/Sapphire plugin code, binaries or paid preset packs. Reimplement visual techniques as original FLUX effects.
- Split validation/test examples by entire source video and project to prevent leakage.
- Evaluate with timestamp accuracy, cut rationale, speech/caption alignment, audio intelligibility, user editability and export correctness.
- Fine-tuning requires a separate, reviewed, licensed dataset and actual compute. No fine-tuning is claimed by this commit.

## Upstream references

- https://github.com/kmilo93sd/agent-video-editor — MIT for its code and text; its bundled sound and graphics assets have separately recorded CC0-1.0 licensing.
- https://github.com/remotion-dev/skills — public Agent Skills covering editable timeline and caption workflows; FLUX reuses only general design ideas here.
- https://github.com/agenticluke/claude-skill-video-editing-plus — MIT workflow reference for source inspection, reviewable edit decisions and export verification.

This change does not copy any upstream binary media. Any future asset import must be audited file-by-file and retain the original license evidence.
