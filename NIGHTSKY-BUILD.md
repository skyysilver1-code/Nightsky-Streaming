# Nightsky Streaming Build 433

Based on Nightjar 8.2.1, tag `v8.2.1`. Android package `com.butterpollo.client.nightskystreaming`, version `nightsky433`, version code 1773. Includes the Rust engine, Thor controls, floating and fullscreen keyboards, themes, presets, CAS and LumaSharpen.

## Building the Android update

Use JDK 21, Android platform 37.0, NDK 29.0.14206865 and Rust with the aarch64-linux-android target. Set ANDROID_HOME to the SDK directory and run:

```sh
bash gradlew -PabiFilters=arm64-v8a -PdebugNotDebuggable -PunsignedUpdate :app:assembleDebug -x :app:verifyReleaseSigning
```

`gradle.properties` sets `debugIdSuffix=.nightskystreaming`, which gives the package name above. The SDL sources under `protocol/vendor/sdl3-src/SDL` are included in this archive (the git submodule pin is the same in 6.3.1, 7.0.1, 7.0.7, 7.1.2 and 7.3.0).

Sign the resulting APK with the original Nightsky keystore using `Sign-Nightsky.ps1 -UnsignedApk <apk> -Build 175`. The script refuses build numbers containing 2, 6 or 8. The expected signing certificate SHA-256 is `162be63796e67ed5a7143d03321b1eab991362773a482e3a0d07b0d51dfd1684`.

## Building on GitHub

Push this source to a GitHub repository (private is fine) and run **Actions > Nightsky APK > Run workflow**. It builds the arm64 APK and attaches it to the run as a download. Tick "Also run the Rust tests and the Android unit tests" for a full check.

To have it signed there, add two repository secrets (Settings > Secrets and variables > Actions): `NIGHTSKY_KEYSTORE_B64`, the base64 of `Nightsky-Streaming.p12`, and `NIGHTSKY_KEYSTORE_PASSWORD`. The workflow checks the certificate against the SHA-256 above and fails if it differs. Without the secrets the APK is unsigned.

Nightjar's own workflows are in `.github/upstream-workflows/`, where GitHub does not run them.

## Merging a new Nightjar release

Always, before a new Nightjar release becomes the base: (1) audit the upstream diff for malware (new network endpoints, downloaders, `exec`/`Runtime`/shell use, dynamic code loading, new permissions, obfuscated or binary additions, changed dependencies, build scripts and CI workflows); (2) merge by three-way tree merge against the previous base tag and resolve every conflict so Nightsky features keep working; (3) check compatibility and bugs: every Nightsky override still builds against the upstream APIs it touches, the generated settings are current, `SettingsKeysTest` and the preset tests pass, and a CI run with the Rust and Android unit tests is green.

## Changes in Build 433

- **Nightjar 8.2.1 is the base** (from 8.1.3), merged as described above: 8.1.5, 8.1.6, 8.1.7, 8.2.0 and 8.2.1.
- **Left out**: the keyboard accessibility service, start at boot and the Android TV wake relay (taken out of the main manifest: Nightjar's `githubUpdates=false` strips them from release-type builds only, and Nightsky ships a debug-type one), interface sounds (`UiSoundscape`, `InterfaceSounds`, `BackSounds`), the built-in Tailscale and ZeroTier (never packed without `-PoverlaySdk`), the donation link, and `gradlew`'s lock script from outside the checkout.
- **Nightsky's defaults**: Direct to screen is Off (`DirectToScreen.fromPreference`; the old Vulkan front buffer choice still moves to Fastest), as are Play over the internet and Stream tips. The automatic connection test keeps its switch (`conntest_auto`), which Nightjar retired.
- **CAS and Luma** run as before in GLES and in PyroWave's renderer. Predicted frames have no sharpened variant, so with either chosen Frame generation on this device stays out and says so (`PreferenceConfiguration.canGenerateFrames`, `frame_generation_reason_sharpening`); PyroWave's noise and deband filters rest while it runs.
- **The stream menu** opens on Nightjar's new row. Nightsky adds Bottom controls, Sharpening while CAS or Luma is chosen, and Reconnect; the active preset stands in the row's line of facts. More leads to the modules, where Nightsky's cards, list and Customize buttons are as before. A sub-setting returns to the module it was opened from (`StreamMenu.restorePage`, `openModule`). The bitrate dialogs keep their live slider.
- **The bottom screen** reads the video from its `SurfaceView`; Nightjar no longer has a `TextureView`.

## Changes in Build 431

- One vibration for each tap and hold on the panel's trackpad, on every device. The pad (`DesktopTrackpad`) played its own touch feedback, a click for a tap and a long press for a hold, on top of the panel's pulse for the same mouse button, also with Vibrate on input off. The panel's pad now leaves it to the panel (`setHaptics(false)`), and `setHaptics` covers a hold too.

## Changes in Build 430

- **CAS and Luma work with Balanced and the phase lock as an unfiltered picture does.** Everything that gives a frame a refresh of its own was left out while a presenter was in use, so two sharpened frames could land on one refresh and leave the next empty. Now they are planned onto the screen's refreshes too, with the time the presenter needs added to Android's deadline (`MediaCodecVsyncPacer.presenterLeadNs`): Balanced and Smoothest at the screen's rate, Low latency's turns, Fractional V-Sync's holds and PC frame times. The upscalers (Smooth, FSR, SGSR) stay as they were.
- Balanced's vsync queue (60 fps on 120 Hz, or a PC without the phase lock) stamps a sharpened frame for the refresh its draw surely makes (`sharpenedTurnNs`), and no longer asks the PC for it earlier by the draw, which only starts after the callback.
- The presenter's lead is measured better (`GlesUpscaler.noteLead`): one slow frame, a wait for a free screen buffer or the magnifier's redraw no longer push it to 8 ms, the draw is no longer counted twice, and it stays put until it is 1 ms shorter.
- One vibration for each tap on a phone's panel (`ThorControlsLayout.vibrate`). Since Build 341 a press there played the view's touch feedback and the panel's own pulse; only the pulse stays, which follows Vibration strength. The scroll ticks had the same.

## Changes in Build 419

- The wheel page's haptics settings are felt on any motor. `WheelMotor` no longer plays the motor maker's own ticks, which some devices play at one strength whatever is asked: a stronger tick is now a longer and harder pulse, sent as the panel's other touch feedback is. Wide notches stay single ticks in a fast turn (`WheelFeel.WHEEL_MS`, `PEDAL_MS`); before, the motor's limit made every spacing the same buzz. Letting go of a strength slider plays a tick.

## Changes in Build 417

- **Cruise** on the wheel page (`PadInput.cruise`): holds the gas where the finger left it until the brake is touched (this page's or a controller's left trigger, `ThorGamepad.onBrake`), it is tapped again, or the panel lets go of everything (another page, the stream's end, the window losing focus). A control of the layout like the others (`ControlsDoc.CRUISE`); a wheel layout kept before gets it on a free spot (`Defaults.withCruise`). The settings' **Cruise button** is the same switch as the editor's Hide.
- **Wheel and pedal haptics** (`WheelFeel`, `WheelMotor`): close notches with a tick each, a click at the wheel's middle, a thud on its lock, and stronger, closer notches down each pedal. Settings: on or off, a strength and a notch distance for the wheel and for the pedals. While the device plays the game's rumble the ticks wait.

## Changes in Build 415

- **The wheel page can be a USB steering wheel** ([docs/steering-wheel.md](docs/steering-wheel.md)): its settings choose Gamepad (the default) or USB steering wheel. The engine serves a virtual HID joystick (`usb/wheel.rs`) through Nightjar's USB forwarding (`UsbForwarding.setWheel`); without a PC that takes it the page stays a gamepad.
- As a gamepad, **Cancel the game's deadzone** now starts at 24 %, what GTA VI ignores of a stick, so the least turn steers. A value set before stays.

## Changes in Build 414

- Settings no longer says Display phase lock is not used while CAS or Luma sharpening is chosen: the stream keeps it with both (since Build 159; Balanced and PC frame times since 391). The upscalers (Smooth, FSR, SGSR) still turn it off, and so does PyroWave, which has its own display clock (`SettingRules.unusedReason`).

## Changes in Build 411

- **Gamepad and wheel layouts stay**: the editor in a stream edits the layout for all games unless the game has its own (Save as… under the editor's All games button makes one); before, every edit was kept for that game alone. While there is no layout for all games, the first unnamed one kept for a game becomes it (`TouchControls.shareOwn`). A game started from Home and from the PC's list has one ID (`GameThorControls.gamepadGameId` with the stable ID). Saving drops the older layouts of near panel shapes (`GameLayouts.put`), which came back when the panel's height changed a little. A size still in the open bar counts as changed.
- The ring around a tilted stick with a larger input radius is gone; the knob still goes as far.

## Changes in Build 410

- **Find PCs is back** on the PCs page, beside Add PC and first among the actions while there is no PC. The network is searched only when it is chosen, for ten seconds (`PcView.toggleDiscovery`, `ComputerManagerBinder.startDiscovery`); it reads Stop meanwhile, and leaving the page ends it. Polling alone no longer searches.
- **Nightjar's new icon**: launcher, themed icon, the mark in the app and the TV banner, which says Nightsky (`scripts/make_icons.py`).

## Changes in Build 409

- **Nightsky's latency and PyroWave tuning is gone**; Nightjar's own code runs in its place. Removed: Android low-latency decoder mode, Decoder performance hints, Group incoming video packets, Video data straight to the decoder, Decoder priority for receiving, Instant mouse and pen input, Prioritize stream traffic, Frames waiting for the decoder, Boost GPU performance for PyroWave, Steadier PyroWave bitrate recovery, and the game's own rate for Lower refresh rate on PyroWave. Their keys are retired and stored values are cleared.
- **Chipset low latency** (`nightsky_vendor_low_latency`, on by default) stays, now a main row at the top of Advanced. Off, the decoder gets none of the chipset's keys, for devices whose picture glitches with them. Presets neither save nor load it.

## Changes in Build 407

- **Nightjar 8.1.3 is the base** (from 7.9.4), merged as described above. Home, PCs, the settings pages, the Control Center, split screen, Work and the other screens are Nightjar's new ones, with Nightsky's name, launcher icon, banner and mark.
- **Presets**: a button beside Search on Home and PCs (`ShellBar`, `view_custom_presets.xml`), on a phone beside Add PC on the PCs page. Presets from earlier builds load as they were: the overlay's opacity goes over to Nightjar's new setting (`performance_overlay_panel_opacity`), a preset without a frame pacing means Low latency, settings new in 8.1.3 stay as they are, and the menu's buttons (now on the Controller page) stay out of presets.
- **The bottom screen and the panel under a phone's video** are unchanged. A side of a split screen has none (`GameThorControls.videoUsesSecondScreen`).
- **Nightsky's defaults**: Low latency frame pacing (nobody is asked about Balanced), Play over the internet and Stream tips off, no donation link. Interface sounds stay out.
- PCs are found by Nightjar's own search while the PCs page is open; Nightsky's Search for PCs button is gone.
- Settings files are generated from `protocol/policy/settings.toml` (`scripts/generate-settings.py`).

## Changes in Build 405

- **The input radius shows in the stick**: above 100 % the knob goes further by as much as the finger does (`ControlsPainter.knobTravel`), kept in the view, and above 100 % a ring marks full tilt while the stick is tilted. A tilted stick is drawn over the other controls.
- **Deadzones** in the on-screen gamepad's settings, 0 to 50 %: each stick's (`stick_deadzone_l` / `_r`, 10 % as before; `PadInput.stickDead`) and the wheel's centre (`wheel_deadzone`, 0 as before). **Cancel the game's deadzone** (`wheel_start`, 0 as before) is the strength the steering starts at (`PadInput.steer`).

## Changes in Build 404

- **Input radius** sliders in the on-screen gamepad's settings, one for each stick (50 to 400 %, 100 % as before): how far the finger goes from where it came down for full tilt (`PadInput.stickRange`). Kept in `stick_range_l` / `stick_range_r`, shared by the gamepad and the wheel page; Swipe keeps its own sensitivity.

## Changes in Build 403

- **Centred grid** in the gamepad and wheel layout editor: the lines and the places a control snaps to are counted from the middle of the panel (`EditorModel.moveTo`, `TouchControls.drawGrid`) instead of its top left corner, with the two middle lines brighter. Saved layouts are not moved.
- **LB, LT, RB and RT are twice as high**: the themes' pictures were made anew at twice the height (corners, rim and letters keep their shape), Peanuts' own look draws a taller pill, shortened only where another control or the edge is nearer (`TouchControls.shoulders`). A touch counts all over the shape (`PadInput.Control.tall`).
- **The pedals' pictures move**: `TouchControls.poll` redrew only when a button or stick changed, so in Builds 400 and 401 the PC got the gas and brake but their caps and percentages stood still unless the wheel was turning. A floating right stick no longer takes a touch near a pedal's end.
- **Fixed sticks tilt from where the finger comes down** (`PadInput.tilt`), as a floating one does, without leaving their place: a touch on their edge no longer throws them there.

## Changes in Build 401

- **Wheel page art**: the user's Racing-Controls sheet, cut into a wheel (made exactly round, so it turns true), two pedal tracks (cleared of their caps) and two caps, in `assets/padskin/race/`; drawn by `ControlsPainter.wheel` / `pedal` whatever the theme, with the drawn look of Build 400 left as the fallback. A pedal has the picture's shape (`PadInput.PEDAL_H`), and its cap's centre is under the finger (`PEDAL_TRAVEL`): 0 % where it rests, 100 % at the top.
- The wheel page's first layout has a larger wheel and pedals (`Defaults.WHEEL`, sizes for each orientation). Reset in its layout editor puts these back; in Build 400 it put the gamepad's defaults there. A pedal can be picked up in the editor anywhere on it.
- **Edit controls without a PC** (Presets on Home and on the PC list): loads a stream preset or keeps the current settings, asks whose gamepad layout when a game has its own (`ControlsEditorGames`, from the saved game lists), and opens `ControlsEditorActivity`: a black screen with the stream's controls panel under it (or on the AYN Thor's bottom screen), in the size it has in a stream, writing the same settings. Nothing it presses is sent.
- With the gamepad on, a narrow panel's top bar shows the FPS without the delay, which no longer fits beside the wheel button.

## Changes in Build 400

- **Wheel mode** for driving games (GTA VI and the like): a Wheel mode button in the controls panel's top bar while the gamepad shows switches to the wheel page, a gamepad page of its own (`TouchControls.forPanel(..., wheel)`: its own preference file `peanuts_touch_controls_wheel`, so its own layout, per-game layouts, size and opacity, edited apart from the gamepad's; the theme and button names stay the gamepad's).
  - The left stick is a **steering wheel**: a finger on it turns it with the finger's turn around its centre, as on a real wheel, up to the steering lock; the left stick's X goes from -1 to 1 over the lock (Y stays 0). It returns to the middle when the finger lifts.
  - **Steering ratio** (the wheel page's settings): the wheel's turn lock to lock, 60 to 900 degrees in 15 degree steps, 180 by default (90 each way for full steering).
  - LT and RT are the **brake and gas pedals**: tall pedals whose value is the height the finger is on (bottom 0, top full, the last 4 % at each end off and full), following the finger, 0 when it lifts; sent as analog triggers.
  - In `PadInput` (the ported input_map.c) as two new kinds, NXT_WHEEL and NXT_PEDAL; drawn by `ControlsPainter.wheel` / `pedal` (leather rim with an orange top mark and stitching, three spokes, hub; pedals with ticks, a fill, a ribbed cap, percent and BRAKE / GAS); the editor frames a pedal by its own shape. Its first layout is `Defaults.wheel` (landscape for the Thor's bottom screen, portrait for a phone's panel).
  - The stream menu's Edit gamepad edits the page showing.

## Changes in Build 399

- **Gamepad themes**: Gamepad settings > Theme: Default (Peanuts' drawn look), Xbox, Xbox Classic (Back / Start), PlayStation, Switch 2 Graphite. The pictures are the user's (Controller-Buttons and Switch2-Graphite-Buttons), as their BananaNative Enhanced fork ships them, in `app/src/main/assets/padskin/`; its `PadSkin` (which picture a control shows) and `PadSkinArt` (decoded at the size drawn, kept) are ported into `com.limelight.peanuts`, and `ControlsPainter` draws them before Peanuts' own look. New here: Switch 2's Home and Capture pictures. The face buttons follow their place (the right one shows Xbox B / Circle); a button of your own keeps the default look. Choosing the Xbox or PlayStation theme also names the buttons that way (Buttons).
- **Stream menu**: Quick has **Gamepad** (Show / Hide gamepad) and **Edit gamepad** (Edit gamepad layout) cards whenever the controls panel can show. Showing the gamepad opens the controls panel if it is closed and switches it to the gamepad; Edit gamepad also opens Peanuts' layout editor on it, where the controls are moved (`GameThorControls.toggleGamepad` / `editGamepadLayout`, `ThorControlsLayout.setGamepad`, `TouchControls.editWhenReady`). Both are Android-only entries placed on Quick like Apply preset.

## Changes in Build 397

- **On-screen gamepad from Peanuts Native** (igawa6/peanuts-native at f96bf82a, GPL-3.0; notice in `app/src/main/assets/NOTICE-PEANUTS.txt`). A gamepad button in the controls panel's top bar (the AYN Thor's bottom screen, and the panel under a phone's video) swaps the trackpad and keyboard for Peanuts' on-screen controller and hides the mouse buttons and the keyboard button; the rest of the top bar stays. Copied as it is into `com.limelight.peanuts` (TouchControls, ControlsPainter, StickFloat, PictureFit, Skins, the colour picker; `touch/`: ControlsDoc, Defaults, EditorModel, Colors, ControllerSettings, AutoHide, GameLayouts, Presets, LegacyLayout, SkinZip, Json; `ui/Sheet`), with Peanuts' own checks run against the copy. Its native touch mapping (`dm/host/android/input_map.c`, `nxin_touch_*`) is ported to Java line for line (`PadInput`), so a touch presses what it does in Peanuts: the reach and hold rings, two face buttons pressed between them, the D-pad's diagonals and slide, fixed / floating / hidden / swipe sticks.
- Customizable as in Peanuts: the layout editor (move, resize with two fingers or the size bar, hide, reset, undo, grid, a button's presses, buttons of your own, stick modes, round or cross D-pad, each control's colour and opacity, colour presets), a layout per game (This game / All games, saved layouts by name; a game is the PC and its app, hashed to Peanuts' 16-digit key), opacity, size, the press vibration and each stick's mode. The panel's settings button opens them while the gamepad shows (also a long press on the gamepad's own show / hide button).
- Xbox or PlayStation buttons (Gamepad settings > Buttons): Peanuts' buttons keep their places; the bottom face button is A (Cross), the shoulders LB / RB / LT / RT (L1 / R1 / L2 / R2), View and Menu (Create and Options) drawn as their symbols. The PC always gets an Xbox pad: player 1, merged with the Thor's own controller and the panel's gamepad hotkeys (`ThorGamepad.pad`, `NvConnection.setThorPad`); Home is the Xbox (PS) button and Capture Share (Create), held as long as the finger.
- Peanuts' sheets open on the Thor's bottom screen as panels of the controls window (`Sheet.anchor`), since that screen is a Presentation with no Activity behind it.
- Not copied: Peanuts' Settings pages, skin import, layout importers (RetroArch, ARMSX2, .pnc files) and its Switch-only parts.
- Preset shortcuts: adding one asks for its name (the preset's, to change or keep), and Presets > Home screen shortcuts (or a saved preset's own menu) renames one already on the home screen.

## Changes in Build 395

- A preset's home screen shortcut now applies the preset and starts the PC's Desktop app straight away, through `ShortcutTrampoline` like a game's own shortcut (so connecting, the PIN lock and Resume work the same). Adding the shortcut asks which PC when more than one is saved (`PresetShortcutPicker`); with none saved it only opens the app. The Desktop's id and UUID come from the PC's saved game list; without one, the trampoline finds it by the name Desktop. Shortcuts are per preset and PC (`preset:custom:<name>@<pc uuid>`), and deleting or renaming a preset disables all of its shortcuts.

## Changes in Build 393

- CAS (and Luma) stay on at an odd stream size such as 2541x1272. 4:2:0 video has no odd sizes, so the PC encodes such a stream a column or row smaller (2540x1272), and the upscaler's crop check took that for a resize and switched sharpening off (`UpscalingPolicy.pictureCrop` now also accepts the stream size rounded down to even).
- The bottom keyboard toolbar's toggles (123 number pad, scroll pad) no longer light up when on; the keyboard or pad they show is the state. Screen readers still hear On or Off.
- Home screen shortcuts for presets: Manage presets > a preset > Add to home screen, and Settings > Stream presets > a preset > Add to home screen for the built-in ones. The shortcut applies the preset and opens the app (a running stream keeps going; the preset is used from the next stream). A deleted or renamed preset's shortcut is disabled with a note. The shortcut's activity (`PresetShortcutActivity`) is not exported, so other apps cannot switch presets. Needs Android 8 and a launcher that takes pinned shortcuts.

## Changes in Build 391

- Nightjar 7.9.4 is the base (was 7.8.0). Everything Nightsky added in Builds 303 to 390 is kept, and the app's screens stay the Nightjar 7.3.1 ones: upstream's changes to its own redesign (quick-play strip, hero art, Control Center tab underline, interface sounds) are not taken.
- Audit of 7.8.0 to 7.9.4: no new permission, no new Android dependency or Rust crate in the app, no new prebuilt binary in the app, no new internet address. New network behaviour: while a PC search runs and multicast finds nothing for 3 s, the app tries port 47989 on the addresses of its own /24 (or smaller) network once. It runs only inside a search here, because Nightsky searches only when asked.
- 3D LUT (new upstream): runs after CAS and Luma on the MediaCodec path (`sharpen.frag`, `lumasharpen.frag` have the `LUT3D` variant). In the PyroWave renderer an active LUT replaces CAS and the picture filters, which have no LUT variant there.
- Stats on the bottom screen: 7.9 only builds the overlay's text while the main overlay shows, so the trackpad asks for it itself (`GameOverlays.thorPadStatsText`).
- Settings switches sections in place since 7.9; the section being left keeps its scroll position and a picked section opens at its top, as before.
- Cover memory is freed when Android asks for it and when a stream opens (`CoverMemory`); upstream does this from its hero art loader, which Nightsky does not have.
- The Home artwork switch (new upstream) also clears Nightsky's home stage.
- Phase lock with CAS or Luma: 7.9 reports each frame's readiness after its release, which Nightsky's own release path skipped with PC frame times; it reports there again. Balanced pacing now keeps the phase lock with CAS and Luma too (it was off), less the presenter's lead (`MediaCodecVsyncPacer.displayReadyNs`).
- Frames sharpened by CAS or Luma count in the capture-to-submit timing again (`FrameLatencyStats.onPresenterHandedOff`).
- A 3D LUT on its own (no sharpening, no Vulkan) is set up again after a stream resize, as CAS and Luma are, so the portrait split screen does not switch it off.

## Changes in Build 390

- The desktop no longer shakes when the portrait split screen starts. The stream's starting size was worked out with the old 6 dp gap above the panel, so it was resized a moment later once the panel was up. Both now use the same gap.
- No gap is left between the desktop video and the split-screen keyboard's top border: the panel reaches up to the picture's bottom edge, however the video was fitted.

## Changes in Build 379

- CAS and Luma no longer switch themselves off to direct output when the portrait split screen's keyboard panel comes up and the stream resizes. The restart that follows the resize was marking the sharpening as failed before it could be set up again.
- The black line above the split-screen keyboard's top border is gone; the video now meets the border directly.

## Changes in Build 377

- The phone's split-screen keyboard panel has a subtle 1 dp line along its top edge, in the selected theme's divider colour, between the desktop video and the keyboard.
- The space above the top toolbar buttons now matches the space below them. The trackpad and keys get the room back.

## Changes in Build 375

- Presets now also save and restore the finger shortcuts, the keyboard shortcuts, every stream hotkey and the overlay's customised metrics and position. Before, these were left out, so a preset restored some input and overlay choices but not these. Loading a preset removes a hotkey it does not have, and changing one marks the preset as customised. Presets saved by older builds leave these as they are until they are saved again (`CustomStreamPresets`).

## Changes in Build 374

- "Scroll pad width" in Settings > Trackpad > Scrolling sets how wide the left scroll pad is, from 50 to 200 percent of its default width.

## Changes in Build 373

- The two-way scroll pad is its own panel beside the trackpad instead of lying over it, 5% narrower than first planned.
- The scroll strip ticks as you scroll, like the pad. "Scroll vibration" in Settings > Trackpad > Scrolling turns the ticks off for both.
- "Backspace beside the arrow keys" in Settings > Keyboard > Key positions puts Backspace in the top row after the arrows and the right Shift where Backspace was. It applies while the hotkeys are hidden.

## Changes in Build 371

- A new toolbar button shows a scroll pad over the left of the trackpad. It scrolls up and down or left and right, and a drag stays on the axis it started along, so the two never fight (`AxisScrollPad`). Its speed, direction and momentum are the scroll strip's.
- Settings > Buttons > Toolbar buttons chooses which top buttons show (Hotkeys, Fn keys, Number pad, Extra bottom buttons, Scroll pad, Fullscreen). Settings and X always stay.

## Changes in Build 370

- The invisible scroll pads over the split screen video are 80 dp wide on each side (were 168 dp); the trackpad between them takes the rest (`ScreenPad`).

## Changes in Build 359

- The invisible trackpad over the split screen video is three times bigger: it covers the whole video area (was the bottom third) and its two scroll pads are 168 dp wide (was 56 dp), at most 28% of the width each so the trackpad between them keeps room (`ScreenPad`).

## Changes in Build 357

- CAS and Luma sharpening stay on in the portrait split screen. They used to switch off for the rest of the stream when the output surface changed size (the panel coming up) or the stream was resized to the video area's shape; now a new surface size only moves their viewport (`GlesUpscaler`), and a stream resize sets them up again at the new size when the decoder restarts (`MediaCodecReconfigure`, `MediaCodecRecovery`). FSR and SGSR still fall back, as they scale to a fixed size.

## Changes in Build 355

- Portrait split screen: an invisible trackpad with a scroll pad on each side over the bottom third of the video (`ScreenPad`). The keyboard panel's settings, Trackpad > Trackpad over the screen, turn it on (`screenPad` in the bottom-screen bindings, off by default). The pad uses the panel's pointer, tap, hold-to-drag, scroll speed and momentum settings and buzzes on taps, hold-to-drag and scroll steps; it goes away with the panel.

## Changes in Build 354

- Desktop size in portrait gains 40% and 30% (Huge icons, Giant icons); the 50% choice is now Very large icons. The long side never goes below 480 pixels (`SplitScreenShape.scaledLongSide`), so a 720p Resolution stops at 480 for 30% and 40%; the in-stream resize keeps its own 256 pixel floor.

## Changes in Build 353

- New setting, Touch & mouse > Desktop size in portrait (`list_phone_split_desktop_size`: Standard, Larger icons 75%, Large icons 60%, Largest icons 50%): the portrait split screen's desktop is streamed at that share of the Resolution's long side, so icons and text look bigger. The in-stream resize keeps the same pixel budget because it follows the launch size.

## Changes in Build 351

- Portrait split screen: the keyboard panel moves down. Under it stays only a small strip (16 dp at most, `SplitScreenShape.clearance`) for the navigation pill, where it used to keep the system's whole gesture reserve; the launch-shape estimate uses the same strip.

## Changes in Build 349

- New setting, Touch & mouse > Keep video clear of the camera (`checkbox_phone_split_clear_cutout`, on by default): in the portrait split screen the video starts below the front camera cutout in any video scaling mode (`AdaptiveLayout.setClearCutoutTop`); the launch-shape estimate (`GameVideoOutput.splitAreaEstimate`) takes the cutout into account.

## Changes in Build 347

- Portrait split screen: the launch-shape estimate no longer subtracts the system bars (hidden during the stream), so the desktop fills the video area's height as well as its width (`GameVideoOutput.splitAreaEstimate`).

## Changes in Build 345

- Portrait split screen: on a host that shapes the stream, the desktop now starts in the shape of the video area above the panel (`SplitScreenShape`, `GameVideoOutput.splitAreaEstimate`), instead of the phone's whole screen, so it fills the width at once; the resize after layout still refines it.

## Changes in Build 344

- Holding X on the split screen panel leaves the stream (`holdHideToQuit` behaviour is on there by default: quits the PC's app, or just leaves the stream when that is not allowed).
- Touchscreen Trackpad mode buzzes on each click (`TrackpadContext.setClickFeedback`, `Haptics.perform`).
- Portrait split screen: Automatic orientation now counts as Rotate for the stream itself (`GameStreamUiSetup`), not only for the phone's turning, so a host that shapes the stream (virtual display) starts the desktop in portrait and resizes it to the video area above the panel.

## Changes in Build 341

- Portrait split screen: the panel's keys, trackpad and buttons now send input (`GameTouchInput.canSendDesktopInput` accepts the inline panel through `GameThorControls.acceptsInput`), and armed toggles are no longer cleared on every status refresh.
- Every button, key and trackpad tap vibrates on the phone's panel (`Haptics.perform` with the buzz channel); on until the player chooses otherwise under Vibrate on input (`ThorBindings.hapticsChosen`).
- The number pad fits the panel at any size (capped at 420 dp wide, filling the height), and in fullscreen it has its own abc and exit-fullscreen buttons. A short panel (under 300 dp) trims its toolbar, footer and extra rows (`ThorControlsLayout.dc`).
- The PC's desktop follows the video area above the panel (`GameVideoReconfigure.splitVideoArea`) on a host that shapes the stream (Rubylight virtual display) or with a native-size stream; the stream menu's Bottom controls entry shows or hides the panel.

## Changes in Build 340

- Portrait split screen (Settings > Touch & mouse, `checkbox_phone_split_controls`, off by default): on a phone held upright the AYN Thor bottom-screen panel (`DesktopControlsPanel`, docked) sits under the video inside the stream window, with a 6 dp gap. `seekbar_phone_split_size` sets its share of the height (25 to 50 %, default 35). `AdaptiveLayout.setExtraBottom` keeps that room clear of video; Automatic orientation turns the stream upright with the phone while the setting is on. The panel stops above the navigation gesture bar; its bottom corners and the buttons in the bottom corners (`ScreenCurve`, any theme) follow the screen's own corner radius on Android 12 and newer. Implemented in `GameThorControls` (`syncInline`, `followScreenCurve`).

## Changes in Build 339

- Finger shortcuts: a three- or four-finger touch the phone cancels soon after landing (close fingers) still fires the swipe when the fingers had already moved 8 dp in one direction.

## Changes in Build 337

- Finger shortcuts: with swipes set for three or four fingers, a cancelled touch is no longer taken for a tap (the floating keyboard no longer pops up while swiping), a tap may move 20 dp at most instead of 36 dp, a swipe fires at 40 dp, and a swipe is still read when some of the fingers drop out of the touch.

## Changes in Build 335

- Finger shortcuts (Settings > Touch & mouse): a key combination for a three- or four-finger tap or swipe up, down, left or right, stored as JSON under `finger_shortcuts`. `list_three_finger_tap` and `list_four_finger_tap` gain the value `shortcut`. A swipe fires when the fingers have moved 56 dp along one axis and takes the touches from the trackpad and the PC.

## Changes in Build 333

- Video scaling "Centered safe fit" (stored `safe_fit_centred`, key unchanged) became "Centered fit": plain Fit on the whole panel, centred, ignoring the camera cutout, so the picture is no longer shrunk by a mirrored cutout gap.

## Changes in Build 331

- Double tap on Win (floating and bottom-screen keyboards) sends a lone Windows key press to open Start; one tap still arms Win. Three-finger floating-keyboard tap now also counts a system cancel inside the tap window (fingers close together), tolerates finger-split flicker and palm-like tool types, and allows 36 dp of movement.

## Changes in Build 319

- New Video scaling choice, Centered safe fit: like Safe fit, but the gap kept for the camera cutout and rounded corners is mirrored on the opposite side, so the picture stays centred and the camera sits over black. Stored as `safe_fit_centred`; older builds read it as Fit.
- Floating keyboard: Shift, Ctrl, Alt and Win act like the bottom screen's modifiers (hold sends the real key, tap arms for the next key, double tap keeps it armed until tapped again), and its keys use the bottom screen's glass look. The theme button toggles dark glass and All Black OLED panels.
- Three-finger tap for the floating keyboard is timed from the third finger landing and allows up to 450 ms from the first touch (was 300 ms from the first touch), for phones such as the OnePlus 15R.

## Changes in Build 317

- Bottom-screen number pad: no function keys and no modifier row now, and the arrow keys sit left of the pad in an inverted T (up above, left, down, right below), as on a keyboard.
- Hold the keyboard button to lock the bottom screen: every other button and the pad are dimmed and ignore touches, and a padlock shows on the keyboard button. Tap it to unlock.

## Changes in Build 315

- Bottom-screen keyboard: Ctrl, Alt and Win now work like Shift. Holding sends the real key (it registers in key testers), a tap arms it for the next key, and a double tap keeps it armed until tapped again (shown with a dot). Win's real key goes down after a long press.
- The Shift beside Win sends the right Shift; the letter-row Shift still sends the left one.
- New "123" button in the bottom toolbar swaps the keyboard for a real number pad (Num, / * -, 7-9, 4-6, 1-3, wide 0 and ., tall + and Enter), sending real numpad keys.
- Clipboard key: tap copies on the PC (Ctrl+C), double tap pastes the newest copied text, hold opens a list of texts copied on this device with Paste and Remove for each and Clear all. The list lives in memory only.
- The "Hold Ctrl, Alt and Win" option is gone from the bottom-screen settings, since this is now always on.

## Changes in Build 311

- App screens back to Nightjar 7.3.1: the Android side of upstream's liquid-glass and Obsidian Ruby redesign (commits 191c10d59, d4dd1d870, b4e97242e, 3b7c20ecb) is reversed, so the home screen, game library, game details, search, settings layouts, glass, colours and fonts are the 7.3.1 ones. Streaming, audio, controller and network changes from 7.8.0 stay.
- Removed with the redesign: hero art, IGDB rating rings, detail cards, the library filter popover, LT/RT tab switching and interface sounds. The settings "Interface sounds" (checkbox_ui_sounds) and Nightsky's "Look" (nightsky_look) are retired; stored values are cleared.
- The bottom screen is unchanged from Build 309.

## Changes in Build 309

- AYN Thor bottom screen: the Classic theme now reaches the keys, hotkeys, toolbar buttons, trackpad and scroll strip. Before, the pads fell back to the gray glass drawing and the keys looked like Deep Navy. They now use obsidian faces with a thin light edge and a ruby edge when pressed or selected.

## Changes in Build 307

- AYN Thor bottom screen: new theme "Classic" in the theme picker (Settings > Appearance > Theme), with Nightjar 7.3.1's obsidian panels, thin light edges and ruby accent on flat keys. It is a separate pick from the Look setting. Stored as bottom-screen theme mode 9 (`ThorTheme.CLASSIC`).
- AYN Thor bottom screen: settings reworded in plain language: shorter labels (for example "Show FPS and delay", "Hold Ctrl, Alt and Win", "Hotkey profiles", "Bottom-row buttons", "Stats detail") and one-line help. Nothing was removed or moved, and the stored keys are unchanged.

## Changes in Build 305

- New setting Look (Settings, App): Classic or Current. Classic, the default, brings back Nightjar 7.3.1's glass edges and sheen, cover rims, title weight and plain Settings search field. Current is Nightjar 7.8.0's Ruby look. Screens are laid out the same in both, so the redesigned home, game detail and search layouts stay. It is stored as `nightsky_look` and restyles open screens at once. The classic values live in `colors_classic_look.xml` (read by `GlassSpec` and a few drawn views) and the `ThemeOverlay.Nightsky.Classic` overlays.
- Fixed in the repo: the retired `nightsky_hevc_low_latency` key is registered as retired and its stored value moves to Nightjar's HEVC low-latency setting.

## Changes in Build 303

- Nightjar 7.8.0 is the base (was 7.3.1). Everything Nightsky added in Builds 190 to 301 is kept. Nightjar's changes since 7.3.1 are in its own release notes (7.3.2 to 7.8.0).
- HEVC low-latency flags: Nightjar 7.5 brought back its own Auto/On/Off setting, so Nightsky's duplicate row is gone. A value saved in the old Nightsky row is still used until the new one is set. The Android low-latency mode, chipset keys and decoder performance hints rows stay.
- PyroWave: Nightjar's new decoder patch 0006 (skip empty detail bands) is not applied on Android, because it is rebased on the desktop pin's PyroWave commit. Nightsky's own Android patch is now 0007.
- Nightjar's iOS workflow was added to `.github/upstream-workflows/` with the other turned-off upstream workflows.

## Changes in Build 301

- Network and error log: warnings, errors, connection changes, lost networks, disconnects (with error code and port test) and the last 15 seconds of round trip, loss and Wi-Fi signal before a drop, kept in a file across restarts. It appears in Report a problem.
- AYN Thor bottom keyboard: with Shift on, comma types " and period types ?.

## Changes in Build 300

- AYN Thor bottom keyboard: Shift works like a real Shift while held (run in games, Shift+click); a quick tap arms it for the next key or click, a double tap is Caps Lock. The keyboard covers the trackpad's whole frame. A "Show frame time on the trackpad" switch in the Status bar settings.

## Changes in Build 199

- AYN Thor bottom keyboard: a long Shift hold no longer turns Caps Lock off; only a tap does.

## Changes in Build 197

- AYN Thor bottom screen: Trackpad stats style (Statistics, Compact, Micro) in the Status bar settings. Statistics also shows the PC GPU's load, temperature, power and VRAM (the CPU's built-in graphics left out) and the frame time with a 40-second graph. Holding Shift for about 100 ms arms it, a tap toggles it, a double tap is Caps Lock, and an armed Shift goes down with a trackpad click. The bottom keyboard fills the trackpad's area.

## Changes in Build 195

- AYN Thor bottom screen: the stats add a frame time line with a graph of the last 40 seconds, and name the PC's GPU with its VRAM. A Shift tapped on the bottom keyboard goes down with a trackpad click and up after it.

## Changes in Build 194

- AYN Thor bottom screen: the stats also show the PC's GPU usage, temperature and power. The bottom keyboard fills the trackpad's area. With Shift on, the `,` `-` `.` keys show and type `?` `_` `"`.

## Changes in Build 193

- Advanced → Compatibility: the decoder low-latency choices Nightjar 7.3 made automatic are settings again, with Auto (7.3's behaviour) as the default: Android low-latency decoder mode (Auto, On, Off), Chipset low-latency keys, HEVC low-latency flags (Auto, On, Off) and Decoder performance hints. Keys `nightsky_android_low_latency`, `nightsky_vendor_low_latency`, `nightsky_hevc_low_latency`, `nightsky_performance_hints`, read through `NightskyLowLatency` in `MediaCodecCodecSelector` and `MediaCodecSession`.

## Changes in Build 191

- Advanced → Compatibility: seven engine tuning rows that Nightjar 7.3 made constant are Nightsky settings again, with 7.3's behaviour as the default, so nothing changes until one is switched: Group incoming video packets, Video data straight to the decoder, Decoder priority for receiving, Instant mouse and pen input, Prioritize stream traffic, Frames waiting for the decoder (3, 5, 8 or 15) and Boost GPU performance for PyroWave (Adreno). New keys `nightsky_receive_coalescing`, `nightsky_codec_direct`, `nightsky_receive_decode_priority`, `nightsky_unbatched_input`, `nightsky_network_priority`, `nightsky_decode_queue_frames`, `nightsky_gpu_max_clocks`; they feed the engine through `NvConnectionPreflight` and `MediaCodecDecoderRenderer`, which 7.3 hardcoded. The decoder low-latency flags, frame pacing options, compatibility video view, foldable decoder sizing and host frame times stay retired: Nightjar removed or rebuilt the code behind them.

## Changes in Build 190

- Nightjar 7.3.1 on the Build 174 (Nightjar 7.0.7) source: 7.3.1 fixes the missing cursor on devices whose OEM virtual mouse (for example a "Virtual Mouse" device) was taken for a real one, and lets a controller layout be saved per game. Compared against 7.0.7 to check that no Nightsky change was lost.

## Changes in Build 175

- Nightjar 7.3.0 is the new base, via 7.1.2 (audited: no new endpoints, executables, permissions or dependency changes beyond the release's own; merged with the sharpening presenter, local cursor, bottom-screen controls, floating keyboard, stream menu customizations and slider-commit changes kept). 7.3.0 drops the root build flavor (tasks are now `assembleDebug` / `testDebugUnitTest`) and retires Drop late frames, Host frame times, Real VRR, the decode queue and the low-latency decoder switches, and folds packed 4:4:4 into 4:4:4; presets no longer list those keys.
- Presets: they now also save touch mode, picture position, video scaling, absolute mouse, system key capture, client roaming and the sharp-colour keys, which had no schema default and were skipped. They no longer save or restore the stream menu's settings or the app's settings (theme, small icons, quick resume, update check, debug settings); presets from older builds stop restoring them too. `CustomStreamPresetsTest`.

## Changes in Build 174

- Local cursor: `LocalCursorView` covers the whole stream layout and draws the pointer at its position, instead of being a cursor-sized view moved by translation, which on the AYN Thor showed only inside a small patch of the video. `LocalCursorViewTest`.

## Changes in Build 173

- Lower refresh rate's "On, matched to the game" now works with PyroWave: the PyroWave session starts the host frame clock's content rate tracking (`MediaCodecSession.startPyroWave`), and `MediaCodecDecodeLoop.preparePyroWaveFrame` notes each frame's host time, as the MediaCodec path does, so the screen moves to the game's rate (for example 60 Hz for a 60 fps game in a 120 fps stream). Before, a PyroWave stream never measured the game's rate and the setting worked as plain On. It still needs a host that announces clock sync (Rubylight). `PyroWaveContentRateWiringTest`.

## Changes in Build 171

- Remote Input's top-screen keyboard is the PC layout with the F keys (the floating keyboard's compact US layout, `PcKeyboardLayout.COMPACT_ANSI`), over the whole black top screen with an 8 dp margin; `PcKeyboardView.setFillHeight` stretches its keys to the height. It sends through the floating keyboard's path (`GameKeyboardInput.sendTopKeyboardKey`).

## Changes in Build 170

- The local cursor (the trackpad's and Local mouse cursor's) is drawn at the PC cursor's size in the video by default, so it no longer jumps in size when the PC's own cursor shows: Nightsky's arrow at 0.8 stream pixels a unit, and the PC's cursor shapes one host pixel to one stream pixel on screen. New setting Touch & mouse → Larger local cursor (`nightsky_large_local_cursor`, off) brings back Nightjar's size, one PC pixel at 100% to one dp.
- Remote Input's top-screen keyboard spans the whole width and 70% of the screen's height (was 60%).
- Control Center: Reconnect is a footer button left of Disconnect, in its style but as an icon capsule (named for TalkBack and in a tooltip), and no page lists it; the dock's footer list holds it before Disconnect. The footer bar lets capsules of their own widths share the line when equal ones would not fit but these do, so Quit game stays beside Disconnect. Apply preset is one of Quick's cards (it was on Power), after the others and before the user's shortcuts; Customize buttons can still move it to Quick's list.

## Changes in Build 159

- CAS keeps the host's phase lock. Before, any GPU presenter turned it off ("upscaling"), so frames reached the Thor at a random point between refreshes and waited for the next one. Now the frame counts as ready once CAS's draw is queued: the presenter measures its lead (release to queued present, over the last 8 frames, plus its GPU time and 1 ms, between 2 and 8 ms) and the slack reported to the host is less that lead. LumaSharpen gets the same; the upscalers (FSR, SGSR) still turn phase lock off.
- The CAS shader is cheaper: FP16 (mediump) colour maths and a gamma 2.0 transfer (c * c and sqrt) in place of the exact sRGB curve, which cost 18 pow() calls a pixel. The result looks near-identical.
- The presenter's thread runs at urgent-display priority, as the decoder's does.

## Changes in Build 157

- Based on Nightjar 7.0.7 (from 7.0.1), with every Nightsky change kept. New from Nightjar: smoother frame pacing and faster startup, Local mouse cursor, Control Center size, Report device battery, LB/RB Control Center shortcuts with LT/RT switching tabs, French AZERTY keyboard, Steam Controller (2026) over Bluetooth, and the fixes of 7.0.2 to 7.0.7.
- Win tapped twice on the on-screen keyboard now opens Start on every keyboard, as Nightjar 7.0.6 does (Nightsky's floating keyboard already did); Win no longer locks.

## Changes in Build 155

- The same code as Build 153, back on Nightjar 7.0.1 after Build 154 (the Build 149 source on Nightjar 6.3.1). Renumbered so it installs over Build 154.

## Changes in Build 153

- Trackpad stats show the overlay's first line (resolution, codec, HDR, engine and FPS) again, on the trackpad and in fullscreen.
- Settings: a link into a section (such as the stream size) opens it for that visit only, and picking a section shows its top; the whole Android unit-test suite passes.

## Changes in Build 151

- Trackpad stats: in fullscreen they sit under the battery and clock instead of over them, use the clock's lighter type.
- Remote Input: the PC is asked to keep its own displays (`hostDisplay=physical`), so no virtual display appears, on hosts that offer display choices. The small-stream form keeps the host's choice, because a 640x360 mode on a physical display could change the monitor's resolution. The top screen stays black with no label; touches still reach the stream.
- New bottom-screen setting, Keyboard > Remote Input > "Show the keyboard on the top screen". In Remote Input the keyboard button then opens the keyboard on the lower part of the black top screen while the bottom screen keeps the trackpad; Fn changes that keyboard. Off by default.

Build 150 was the 7.0.1 rebase below, renumbered (version code 1500) to install over Build 149.

## Changes in Build 145

Rebase onto Nightjar 7.0.1. Upstream's tabbed Control Center replaces the old stream menu and its More page; Nightsky's items are added to it:

- Floating keyboard and Bottom controls are Quick tiles; Sharpening is a Picture tile; Apply preset sits in Power next to Reconnect; Controller mouse settings is the first row of Quick's list and Customize buttons the last. The active preset's name shows in the Control Center heading.
- Customize buttons now moves an item between its tab's cards and its tab's list (shown as Card or List). Saved choices from Build 144 still apply.
- The Bitrate & FPS item shows the current bitrate and frame rate, and the Overlay item shows the overlay mode.

New in Build 145: stream stats on the AYN Thor trackpad. Turn on "Show stream stats on the trackpad" in the bottom screen's settings (Appearance > Status bar). The main overlay's statistics then show in the trackpad's top left corner, in fullscreen too, and hide while the keyboard covers the trackpad. They are measured even with the main screen's overlay off. In Input-only mode the "Input only" label no longer shows on the top screen.

Nightsky behavior kept where 7.0.1 changed it:

- No blur behind the Control Center or stream sheets. The opaque panel keeps the game sharp and saves GPU time. Upstream's blur code is still there, behind a switch.
- The PC list does not search the network on its own. Search runs for 10 seconds when asked, from the toolbar or from the empty page's Search button, and stops when the page is left. Upstream's footer under the PC list is gone.
- The bitrate slider in the rate dialog sends the new bitrate as soon as it is released and keeps the dialog open; a typed frame rate still waits for OK.

Fixes:

- Without changes, 7.0.1's Control Center would have failed on every stream: the shared Rust model refuses tiles it does not know, and the label lookup throws for them. Nightsky's tiles now have a module in `nightjar-policy`, and the Android-only rows are placed on the Android side.
- Steadier PyroWave bitrate recovery (`steady_pyrowave_bitrate`) was read but never reached the bitrate controller in Build 144. It is now passed to the Rust controller: unless congestion is severe, it waits for one more sample before lowering the bitrate, and it raises it back in steps half as large.
- The settings catalog (`protocol/policy/settings.toml`) now lists Nightsky's three new settings rows, so `scripts/generate-settings.py --check` passes again; `docs/settings.md` is regenerated.
- Upstream's new user-facing text says Nightsky in every language, apart from the wake-relay message, which refers to the desktop Nightjar app. The refresh-rate hints and the engine start-up errors say Nightsky too.
- Tests updated for Nightsky behavior: on-demand PC search, the top row Settings → Presets → Search → Add PC, the rate dialog slider, floating-keyboard taps, the host FPS on the bottom screen, CAS and LumaSharpen strengths in host profiles, the Control Center without blur, and a new `NightskyControlCenterTest`.

Not verified in this environment: the APK build, the Gradle unit tests, the Rust tests and the native (C++/Vulkan) build. Java sources were compiled against the Android 36 API with stand-ins for AndroidX and Material; the only errors left are from those missing libraries.

## Changes in Build 144

- Presets no longer save or restore the bottom-screen panel (`desktop_controls_config_v1`: pointer speed, scroll direction, double-tap right-click and so on) or the floating keyboard appearance. Bottom-screen layout and appearance stay global, and changing them no longer marks a preset Custom. Older presets that captured these keys are ignored for them on load.
- Presets saved by older builds without the GPU-driver, host-profile, per-game or stream-profile sections now load, and show as the active preset, instead of failing.
- Caps Lock sent from a hotkey or bottom-row button now updates the Thor keyboard's letter legends. Before, only a Shift double-tap did, so the legends could show the opposite case to what the host typed.
- TV/controller top row: hidden controls past the row's end now lead back to the last shown control. Before, with no PC, Right from Presets could follow a stale link and fall through to the content below.
- `PcViewLifecycleTest` expects the intended path Settings → Presets → Search → Add PC (Presets ends the row with no PC).
- Signing script renamed to `Sign-Nightsky.ps1` and takes `-Build`; it rejects build numbers containing 2, 6 or 8.
- Version: `6.3.1-nightsky144`, versionCode 443.

Known host-side limits (not fixable in the client): Windows ignores an injected Win+L, and a Caps Lock that was already on at the host before streaming is not reported to the client, so the legends start out assuming it is off.
