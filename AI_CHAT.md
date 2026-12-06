# AI_CHAT: ADVIS Console

The handoff for this native Android Command Deck lives here. Start with the [implementation plan](docs/implementation-plan.md) and latest entry, then verify the checked-out commit. Add one numbered, dated entry when a change affects command behavior, the deck, device compatibility or release readiness. Record observed device state and test evidence separately from planned work. Keep old entries intact and don't include transcripts or device identifiers.

## Message 1: Dot (2026-12-06)

> **Branch:** `main` · **Commit inspected:** `01eddf7213b34233fe04c0817af2b5e7cb0b546a`  
> **App identity:** ADVIS Console, `com.advis.console`, version 0.1.11, version code 12; Android 8+.

### What the deck does today
- The Command Deck uses a shared frosted backdrop, deck profiles and a compact presentation. The permanent text composer stays usable without a network or account. On narrow screens the reply reveals above the floating dock instead of underneath it. See the [design notes](docs/command-deck-redesign.md) and [reply viewport helper](app/src/main/java/com/advis/console/ReplyViewport.java).
- Time, battery, one offline Next Up task, and a native in-app countdown are local. Ordinary replies do not replace a pending timer confirmation. An Android Clock handoff is a separate confirmed action; the console does not imply it can observe an external timer.
- Input uses an explicitly launched Android speech provider. A returned transcript is a draft, not an instruction to execute. Reply speech can use a locally installed offline English voice. The [Android assistant entry](docs/android-assistant-entry.md) opens the visible console only where the owner selects it and the device supports it. It does not start capture automatically.

### Evidence and limits
- For this baseline, `bash tests/run.sh`, `gradle assembleDebug` and `gradle lintDebug` passed in the release pass. Android 8 emulation exercised the command and timer flow, including a narrow viewport with larger type. Newer glass rendering and manufacturer-specific assistant gestures were not physically verified.
- Countdown and Next Up are not background alerts or reboot-persistent jobs. There is no backend chat, passive wake phrase, or powered-off listening. Do not mark commands as supported just because the deck renders.
- For a follow-up visual pass, test contrast and panel readability on both blur implementations, then recheck Send and Stop with the keyboard open and larger system text. Keep the sound and haptic cues optional.
