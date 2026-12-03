**Lower refresh rate "matched to the game" works with PyroWave.** Installs over Build 171.

## Changes
- With **Lower refresh rate → On, matched to the game**, a PyroWave stream now moves the screen to the game's own frame rate once it has held steady for two seconds, for example 60 Hz for a 60 fps game in a 120 fps stream, as H.264/HEVC/AV1 streams already did. Before, PyroWave ignored the game's rate and the screen stayed at the stream's rate, which made a 60 fps game stutter on a 120 Hz screen.
- It needs a PC that announces clock sync (Rubylight); with another host the setting still works as plain On.
