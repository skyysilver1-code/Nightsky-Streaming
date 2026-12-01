# Nightsky Streaming Build 154

Based on Nightjar 6.3.1, commit `2e847def04d367bad870c95f3859f1cbe348aeb5`. Android package `com.butterpollo.client.nightskystreaming`, version `6.3.1-nightsky154`, version code 1504. Build 154 is the Build 149 source (version code 446), renumbered so it installs over Build 153; the Nightjar 7.0.1 line (Builds 150 to 153) is on the branch `build153-backup`. Includes the Rust engine, Thor controls, fullscreen keyboard, themes, presets, CAS and LumaSharpen.

## Building the Android update

Use JDK 21, Android platform 37.0, NDK 29.0.14206865 and Rust with the aarch64-linux-android target. Set ANDROID_HOME to the SDK directory and run:

```sh
bash gradlew -PabiFilters=arm64-v8a -PdebugNotDebuggable -PunsignedUpdate :app:assembleNonRootDebug -x :app:verifyReleaseSigning
```

Sign the resulting APK with the original Nightsky keystore using `Sign-Nightsky.ps1 -UnsignedApk <apk> -Build 154`. The script refuses build numbers containing 2, 6 or 8. The expected signing certificate SHA-256 is `162be63796e67ed5a7143d03321b1eab991362773a482e3a0d07b0d51dfd1684`.

## Building on GitHub

Push this source to a GitHub repository (private is fine) and run **Actions > Nightsky APK > Run workflow**. It builds the arm64 APK and attaches it to the run as a download. Tick "Also run the Rust tests and the Android unit tests" for a full check.

To have it signed there, add two repository secrets (Settings > Secrets and variables > Actions): `NIGHTSKY_KEYSTORE_B64`, the base64 of `Nightsky-Streaming.p12`, and `NIGHTSKY_KEYSTORE_PASSWORD`. The workflow checks the certificate against the SHA-256 above and fails if it differs. Without the secrets the APK is unsigned.

Nightjar's own workflows are in `.github/upstream-workflows/`, where GitHub does not run them.

## Changes in Build 149

- Presets no longer save or restore the bottom-screen panel (`desktop_controls_config_v1`: pointer speed, scroll direction, double-tap right-click and so on) or the floating keyboard appearance. Bottom-screen layout and appearance stay global, and changing them no longer marks a preset Custom. Older presets that captured these keys are ignored for them on load.
- Presets saved by older builds without the GPU-driver, host-profile, per-game or stream-profile sections now load, and show as the active preset, instead of failing.
- Caps Lock sent from a hotkey or bottom-row button now updates the Thor keyboard's letter legends. Before, only a Shift double-tap did, so the legends could show the opposite case to what the host typed.
- TV/controller top row: hidden controls past the row's end now lead back to the last shown control. Before, with no PC, Right from Presets could follow a stale link and fall through to the content below.
- `PcViewLifecycleTest` expects the intended path Settings → Presets → Search → Add PC (Presets ends the row with no PC).
- Signing script renamed to `Sign-Nightsky.ps1` and takes `-Build`; it rejects build numbers containing 2, 6 or 8.
- Version: `6.3.1-nightsky149`, versionCode 443.

Known host-side limits (not fixable in the client): Windows ignores an injected Win+L, and a Caps Lock that was already on at the host before streaming is not reported to the client, so the legends start out assuming it is off.

## Trackpad statistics

Bottom-screen settings → Trackpad → Stream statistics → Show statistics in trackpad. This optional view uses the existing detailed stream statistics and updates once per second in normal and fullscreen layouts. Pointer gestures pass through. Host hardware telemetry is outside this view. The native libraries are reused byte for byte from signed Build 143 because their source is unchanged.

Build 149 fixes bottom-screen statistics collection when the main display overlay is disabled. Collection follows the trackpad statistics view lifecycle and stops when the view is detached, hidden or inactive.

Build 149 automatically hides trackpad statistics and pauses their collection while the bottom keyboard is shown, including fullscreen mode. Closing the keyboard restores statistics when the option remains enabled.
