# ADVIS Console implementation plan

The release unit is a working Android flow, not a count of screens. Features below are a backlog unless explicitly described as implemented. Keep the existing ADVIS apps unchanged, use a separate Android package, and use no account for local actions. Optional device or backend pairing is not a sign-up.

## Foundation: first local loop

Implemented in the first source build: native responsive console; one finite response animation; clear standby, no-provider, review and confirmation states; Android speech-provider handoff; typed fallback; battery and local time; confirmation before handing an explicit countdown to Android Clock. Rules and action execution are independent of presentation. This is neither a wake-word service nor a general model. Add tests before expanding the dispatcher.

Acceptance: emulator install alongside other packages, tiny and normal screens, battery and time without a connection, timer preview does not dispatch, canceling dictation preserves a typed draft, no microphone starts on launch, no unsupported write implied. Phone-specific features require a supported physical device.

## Milestone 1: reliable voice and local actions

- Explicit listen, think, speak, offline/unavailable and idle indicators; let the owner stop spoken replies; avoid stale speech callbacks after cancellation, lock or backgrounding.
- English and Hindi dictation, mixed replies where the installed provider supports them, short/normal/detailed responses, pronunciation dictionary, explicit concise/warm/dry tone with optional adaptation. Tone must not change authorization.
- Native Android default-assistant entry where made available; test role assignment and Samsung shortcuts on physical hardware. Optional wake phrase is a separate feasibility check requiring a platform-supported, visible, user-enabled solution. Never promise unrestricted Bixby-equivalent access.
- Whitelisted, owner-initiated actions via supported Android APIs; dry-run/confirmation where appropriate. Expand alarms, timers and stopwatch, app/workspace launches, and selected phone actions without background control or permission bypass.
- Call workflow: distinguish opening the dialer with a confirmed number from an assistant calling the user's phone. The latter needs an explicitly approved telephony integration and consent, with cost and availability verified; neither is enabled by a generic assistant request.

## Milestone 2: personal day and local memory

Implemented slice: the native Next Up widget keeps one explicitly pinned task on this phone. Open the editor from the card or type `next up`; Save task pins it, Edit changes it, and Done clears it. Reopening the app keeps the pinned title. No reminders, background notifications, history, account, or calendar connection are implied.

- Natural-language reminders with editable times; recurring and custom schedules; snooze preserving source; quiet hours; scheduled inbox, failure status and global pause.
- Morning briefing and nightly wrap-up; approved, inspectable routine steps; no silent sharing or external actions.
- Explicit memory capture, editable facts with provenance, project boundaries, private mode, decision journal, expiry and conflict review, context preview, and export. Persist only with an explicit setting and predictable deletion.
- Calendar preview/conflicts and meeting prep, draft replies only before approval, task extraction/deduplication, deliberate paste utilities, source/file handoff, templates, connection dashboard with scope and revocation.

## Milestone 3: grounded information and Pitara

- Bring a private Core through scoped endpoint pairing, with no credentials in source. No-key local use remains useful. Clearly separate local actions, source-backed research, and unavailable general intelligence; don't wrap a fabricated answer as research.
- Source links and dates, authorized project search, page-cited PDFs, document diffs, uploaded image understanding, note synthesis, comparisons, research watchlists, saved sources, and offline indexed files.
- Read-only aggregate Admission Pitara traffic brief, measurement/freshness labels, equivalent-window anomalies, acquisition and top pages, inquiry funnel, verified outage checks, campaigns, deadline watch and weekly report. Tests use synthetic counts until restricted backend access and a live validation are authorized.

## Milestone 4: devices and the rest of the interface

- Device continuity, capability labels, preferred delivery device, Android quick action, glance view, interrupted draft, offline essentials, per-device mic settings, guest isolation and sync status.
- Command palette, activity timeline, meaningful assistant visuals, context cards, pinned actions, quiet mode, saved layouts, keyboard navigation, reduced motion, and visual/spoken/silent notifications. Evaluate Next Up, Project Orbit, Device Constellation, Pitara Pulse and Activity Beacon where real data exists rather than cloning the web dashboard.
- Separate desktop companion: signed installer, readiness checks, private enrollment and revocation, explicit host approval/display choice, visible view-only session, distinct remote-control permission with stop controls, quality and timeout, and audit history without saved video. Not unattended access; not part of the first APK.

## Release gates

Unit tests for local routing and fallbacks, build and lint, real native screens at multiple widths and font sizes, keyboard and TalkBack, reduced motion, Android install/update with the same signer, and device-specific tests before any Samsung claim. Production signature/distribution and live integrations are separate approvals. Do not expose credentials, owner data or test artifacts with private content.
