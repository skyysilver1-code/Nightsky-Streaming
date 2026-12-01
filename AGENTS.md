# Nightjar

Host-neutral Moonlight-protocol client for Android and desktop, mirrored to RamazanKara/nightjar.

- Gate host-specific extras by the `HostCapabilities` model, never by brand checks. User-facing Android text says Nightsky and stays host-neutral.
- Android and desktop stay at parity: a feature or setting lands on both in one change, with shared logic in the `client/protocol` Rust crate. On-screen touch controls are Android-only.
- Desktop (`protocol/desktop`) builds for Windows, Linux and macOS. `cfg(unix)` includes macOS: gate Linux-only code (VAAPI, Vulkan video, DMA-BUF, D-Bus, sysfs) with `target_os = "linux"`. No Mac is available here; the macOS CI job is the Mac gate. A changed shader `.spv` needs its Metal translation regenerated (`protocol/desktop/src/metal/generate.py`).
- A behaviour whose default is in question becomes a setting in its fitting section (Debug is for diagnostic switches only); measurements decide the default. Never delete a setting.
- The overlay's "Host processing" is the video header's per-frame value, as stock Moonlight shows it; other overlay timings cover only Nightjar's own interval.
- Keep the Android update package `com.butterpollo.client.nightskystreaming` and the existing Nightsky signing key.
- Never rename existing preference keys (`SettingsKeysTest` enforces this).
- Native moonlight-common-c fixes live in `moonlight-core/patches/*.patch`; Gradle and `test-native.sh` reapply the set when its stamp changes.

## Release signing

Keep credentials outside the checkout and verify updates against the existing Nightsky certificate. See [NIGHTSKY-BUILD.md](NIGHTSKY-BUILD.md).
