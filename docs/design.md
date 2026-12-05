# The console

ADVIS is the instrument, not a grid of arbitrary meters. The first screen answers: is ADVIS waiting on voice, what can I ask, and how do I switch to typing?

The visual language borrows from the layered screen graphics in [Perception’s Iron Man 2 interface reel](https://www.youtube.com/watch?v=bilx8jswWcg): blue-black surfaces, a cyan signal, recessed concentric rings, small amber state highlights, and a technical grid. The actual dial is new vector geometry drawn natively; no movie art, logos, or copied HUD assets. The grid and framing stay still. There is no fictional CPU, health or targeting readout.

On launch the inner and outer arcs rotate into alignment; a real reply fires a short outward pulse, and a proposed timer settles on amber until confirmation is replaced by another state. The dial is not a live microphone meter. The canvas is the only animated region. At rest there is no loop; window/foreground loss ends animation, consecutive cues start at the currently sampled ring angle, and system animations-off shows the final frame.

Speak is the primary control. Type reveals the same command path and hides the examples until the composer closes. Quick examples sit near the command controls and exercise implemented actions. The Clock handoff requires a separate confirmation. Native labels describe what is happening without relying on colors or animation.

## Command Deck

The home dashboard pairs the reactor with two readouts from the device: local time/date and actual battery/charge state. Tap either for its full local reply. The quick-action dock includes a timer, command help, and a bounded recent-session log. The log stores action labels and timestamps in current Android instance state; no durable conversation or owner data is sent or retained. Your next timer action appears only after a real preview, never as a filler card.

The interface embeds Oxanium for display and Space Grotesk for controls and body. Both were sourced unmodified from Google Fonts revision `4662aa00aa3cbe69de11428b65ead922c2ab9683`; their SIL Open Font License files are included under `app/src/main/assets/licenses`. No font download is required to run the app.

The next typography pass uses genuine Orbitron weight axes for the ADVIS wordmark, greeting, system captions and instrument numerals. It replaces the earlier light display face without using film lettering or logos. Space Grotesk remains for body content. Orbitron is unmodified from the same pinned Google Fonts revision and ships with its OFL license.
