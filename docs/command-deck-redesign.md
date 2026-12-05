# ADVIS Command Deck redesign

The user chose a blue-black, reflective cockpit with elliptical metallic rings, a strong original wordmark, a voice control, compact signal display, and tinted, expandable data panels. The two reference images informed the styling and hierarchy only. The application ships no reference image, character art, film logo, suit controls, fabricated data, or copyrighted screen captures.

## First native build

- Get the layered reactor, blue-black glass, beveled highlights, inset display areas and original identity into the actual installed app. Keep text contrast above decoration, preserve motion-off, and test a narrow viewport with larger type.
- The real widgets start with local time and device power. Preserve actual values in suitable tabular readouts, with quiet units. Tap to expand/collapse inline. Compact mode retains the command path and replies without making the large reactor mandatory.
- Put the pending Clock handoff in a Now strip. Show a **duration**, not a running timer. Confirmation brackets represent pending action even after rotation or a voice handoff; Clock launches only after Continue in Clock. Cancel clears the action. Do not show a countdown for an external timer that ADVIS cannot observe.
- Expose only available capabilities in the reactor’s menu. Give appearance controls a shared dialog style; prefer original profile palettes, bounded motion, and locally optional cues.

## Follow-through and acceptance

- The full visual checklist includes original launcher and wordmark, compact responsive hierarchy, glass and subtle raised/inset surfaces, brushed-edge highlights, real tabular numbers and understated units, short state-specific motion, inline widget detail, and consistent overlays.
- For output speech, use only provider PCM/range metadata where available. The waveform should be small and cannot masquerade as live dictation or ambient listening. Text stays readable, with no fabricated alignment when callbacks are unavailable. Recognition remains an explicit Android provider handoff.
- True timer-ignition motion belongs to the ADVIS-owned countdown, not a Clock timer the console cannot observe.
- Project, web weather, analytics, and device widgets are later local/read-only integrations. Illustrations and example labels in the references aren't evidence of a connected service. Build real capability or show an honest unavailable state, never a made-up number.

## Material refinement

The dock floats above the scrolling console rather than reserving a disconnected solid row. On Android 12+ with hardware rendering it samples the app’s own scroll layer and applies a native `RenderEffect` blur *before* drawing a translucent tint. Buttons and text are a separate sharp foreground. It does not capture the device screen or require any permission. On older devices it draws the same app layer into a small private buffer, transforms it through an edge-clamped blur, then composites the tinted result. Re-render only after affected layout, scrolling, or content changes. Use an opaque matte surface when blur is off or unavailable. The owner can turn it off in Mode. Dialogs use Android’s background blur when the platform supports cross-window effects and the same matte fallback otherwise.

Outside the glass, use calmer matte widgets and a single primary accent; avoid repeated neon outlines. Test older Android fallback in the installed app and test live blur separately on a supported hardware-accelerated Android device.

## A shared light field, not painted panels

The next glass pass gives the deck one original, static light field with a raking highlight through the instrument area. Time, power, and replies sample the same field at their actual positions. Scroll or expand a widget to see the frosted light shift with the panel. The dock samples both the world and the scroll layer behind it. The two readouts remain crisp; glass does not blur the text or alter what the widgets report. Mode → Glass effects compares the layered treatment with matte surfaces. The reactor retains the moving instrument state without a second grid competing with the light field.

## ADVIS-owned timer

Choose **Start here** from a timer preview for an honest countdown in Now. Clock remains a separate explicit handoff for a timer with the system Clock app. ADVIS stores a monotonic start and duration in Activity state, so the ring and remaining time catch up after an interrupted foreground session or ordinary recreation. The timer ticks only while the screen is foregrounded; there is no background alarm, notification, wake lock, or durable timer across reboot. The optional existing cues apply only to foreground completion. A second command never silently overwrites a running timer or an unconfirmed one. A battery or time reply can appear while the original preview stays in Now. A new timer request does not replace it: decide whether to start or cancel the first one. Cancel leaves an unrelated reply on screen. If Clock is unavailable, its handoff does not consume the preview.


## Reply clearance

A new reply uses the laid-out dock edge, not the bottom of the screen, when scrolling into view. If the reply and its action fit above Now, the whole card stays visible. If the card is taller, the console reveals its start and leaves manual scrolling available. A short keyboard-layout reconciliation never runs on timer ticks, ordinary resume, or after the owner touches the screen again.
