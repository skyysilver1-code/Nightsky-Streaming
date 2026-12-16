**Nightjar 7.9.4 is now the base.** Installs over Build 390 and earlier.

## New from Nightjar
- **120 Hz and fixed-refresh screens:** reworked frame pacing, lost-frame recovery and phase lock.
- **Less work per frame:** faster error correction, audio, controller and PyroWave paths.
- **Vulkan front buffer** (off by default): draws straight into the displayed image for the lowest delay on devices that support it.
- **3D LUT colour calibration:** import a .cube file for each screen. Works together with CAS and Luma, except on PyroWave, where an active LUT replaces CAS.
- **Decoder CPU warm-up** (off by default), a switch for the automatic network test, and a Home artwork switch.
- **Fixes:** microphone start, trackpad taps release sooner, steadier scroll momentum, controller and USB fixes, and PC search on networks that block discovery.

## Fixed in Nightsky
- CAS and Luma keep the PC's frame timing in step with your screen in Balanced pacing too.
- CAS and Luma frames are counted in the capture-to-display timing.
- A colour LUT stays on when the portrait split screen resizes the stream.

## Kept from Nightsky
Split screen, Thor controls, scroll pads, keyboards, finger shortcuts, presets, CAS and Luma, the tuning settings and the Nightjar 7.3.1 look.
