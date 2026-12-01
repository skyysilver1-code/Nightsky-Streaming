**Lower latency with CAS sharpening.** Installs over Build 157.

## Changes
- **CAS no longer turns off phase lock.** Before, turning on sharpening made the PC stop timing its frames to the Thor's screen, so each frame waited a few milliseconds for the next refresh. Now CAS measures how long its own step takes and the PC times frames around it. This should remove most of the extra display wait CAS added.
- **Faster CAS shader:** half-precision colour maths and a cheaper brightness curve. The picture looks nearly the same.
- The sharpening step runs at the same high priority as the video decoder.
- LumaSharpen gets the same phase-lock fix. FSR and SGSR upscaling are unchanged.

## How to check
With CAS on, the overlay's **Display wait** should drop compared with Build 157. If you see stutter or frames skipping with CAS that wasn't there before, tell me.
