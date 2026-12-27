# FLUX AI chat — visual reference notes

Android Compose implementation only. These pages were reviewed for interaction and visual patterns; no component source, React code, Tailwind styles, assets, or copied implementation code was used.

## References and ideas adapted

- [21st.dev AI chat interface collection](https://21st.dev/community/components/explore/ai-chat-interface-ui): conversation-first composition, clear input area, and a visible typing state.
- [Agent Dock](https://dev.21st.dev/%40dqnamo/components/agent-dock): compact agent identity, expressive status, and a clear distinction between idle and working.
- [Animated AI Chat](https://dev.21st.dev/%40jatin-yadav05/components/animated-ai-chat): restrained glass-like layering, soft gradients, and subtle motion rather than a flat chat box.
- [Streaming Chat](https://dev.21st.dev/%40infiniterraetincelle/components/streaming-chat): streaming reply treatment, explicit stop action, and follow-latest scrolling that should not pull the reader away when they scroll upward.

## FLUX-specific implementation

- Violet mascot and violet-first palette remain native Compose drawing and app theme elements.
- The assistant face changes to its thinking expression while a reply is being generated.
- Starter prompts cover gaming, AMV/velocity, cinematic, and vlog editing.
- Streaming output follows the latest message while the reader is at the bottom; scrolling upward reveals a jump-to-latest control instead of forcing the scroll.
- The Stop control cancels the active response coroutine and preserves any partial text already received.
- No claims are made about media analysis or edits that the app has not actually performed. Applying a timeline plan remains a separate explicit action.
- This remains Android-only. Desktop sources are untouched.
