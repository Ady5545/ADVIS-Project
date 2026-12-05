# Android assistant entry

The command field stays on screen at launch and after sending. Keyboard focus collapses decorative parts and quick actions, not Send or Stop. Unsubmitted text is restored with Activity state. If dictation returns while a different draft exists, ADVIS preserves the typed text and offers the transcript separately; neither draft is submitted automatically.

Mode → Android assistant asks Android to show its own role chooser on supported systems or opens visible settings. ADVIS handles the standard `ACTION_ASSIST` as a console entry point. Selecting the role is the owner's choice in Settings. Android and the manufacturer decide which gesture, key, and lock-screen behavior are available. ADVIS never reads or runs commands supplied in an exported assist Intent. It does not turn on the microphone automatically, override the lock screen, or ask to bypass Android's permission or battery controls.

A phone that is powered off cannot run the app or listen. Screen-off wake-word detection is a separate, device-dependent integration. Android's supported voice-service and hotword mechanisms do not mean an ordinary app can assume the manufacturer's low-power detector is available for its own custom phrase. No ADVIS wake phrase or background audio capture is enabled in this release.

References: [Android roles](https://source.android.com/docs/core/permissions/android-roles), [RoleManager](https://developer.android.com/reference/android/app/role/RoleManager), [VoiceInteractionService](https://developer.android.com/reference/android/service/voice/VoiceInteractionService), [while-in-use restrictions](https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start).
