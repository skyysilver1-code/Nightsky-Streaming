## Nightsky Streaming Build 430

**CAS and Luma sharpening now work with Balanced frame pacing and Display phase lock**

- Sharpened frames are now timed to your screen's refreshes, just like frames without sharpening. Before, two of them could land on the same refresh, which skipped one and repeated another.
- The time sharpening takes is measured more accurately, so the PC is no longer asked to send frames earlier than needed.
- This also covers Low latency, Smoothest video and PC frame timing.

Display phase lock needs a PC that supports it, such as Rubylight. It stays off with Smooth, FSR, SGSR and PyroWave.

Installs over earlier Nightsky builds. Your PCs, settings, layouts and presets stay.
