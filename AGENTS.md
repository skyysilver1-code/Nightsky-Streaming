# Nightjar

Host-neutral Moonlight-protocol client for Android and desktop. **`Rubylight/client/` is the sole editing source of truth for Nightjar** — never edit the mirrored `RamazanKara/nightjar` repository directly (`nightjar-mirror.yml` mirrors `client/` fast-forward once Nightjar checks pass).

- Start from the [code map](docs/code-map.md) and its narrowest test.
- Gate host extras by `HostCapabilities`, never by brand; user-facing Android text says Nightsky and stays host-neutral.
- Never add client-side workarounds in Nightjar to compensate for third-party host bugs (such as duplicate `<uniqueid>` on Vibepollo/Sunshine); fix host-side issues on the host when it is Rubylight, and otherwise tell the reporter it is a host-side bug.
- Android and desktop stay at parity: shared Rust lives under `protocol/`, and a decision both apps make goes in `nightjar-policy` (`protocol/policy/`), which Android reaches through JNI; touch controls are Android-only.
- Desktop builds for Windows, Linux and macOS: gate Linux-only code with `target_os = "linux"` (`cfg(unix)` includes macOS); a changed shader `.spv` needs `protocol/desktop-media/src/metal/generate.py`.
- Settings are declared once in `protocol/policy/settings.toml`; `python3 scripts/generate-settings.py` writes the generated Rust, Java and `docs/settings.md`, which are never edited by hand (`--check` finds stale ones). Design tokens live in `design/tokens.json` and are checked with `python3 scripts/gen_design_tokens.py --check`.
- Fewer settings: a safe, measured default instead of a new setting; merge related ones, drop always-right switches, hide what doesn't apply. A removed, merged or renamed key migrates or clears its stored values, and a retired name is never reused (`SettingsKeysTest`). A setting's help says what the player gets, what it costs and when to change it, in two short sentences, in both apps and all translations.
- Keep the Android update package `com.butterpollo.client.nightskystreaming` and the existing Nightsky signing key.
- A behaviour whose default is in question becomes a setting in its fitting section (Debug is for diagnostic switches only); measurements decide the default. Never delete a Nightsky setting.
- Never rename existing preference keys (`SettingsKeysTest` enforces this).
- The overlay's "Host processing" is the video header's per-frame value, as stock Moonlight shows it; other overlay timings cover only Nightsky's own interval.
- Native moonlight-common-c fixes live in `moonlight-core/patches/*.patch`; Gradle and `test-native.sh` reapply the set when its stamp changes.
- Fast local loop (from the repo root): `tools\dev.ps1 check -Local` or `python tools/dev.py cargo --client --incremental -- nextest run --profile local -p <crate> --locked`; single-ABI Android debug APKs use `-PabiFilters=arm64-v8a -PrustProfile=android-dev`; unit tests support `-PtestShard=1/2`.

## Release signing

Keep credentials outside the checkout and verify updates against the existing Nightsky certificate. See [NIGHTSKY-BUILD.md](NIGHTSKY-BUILD.md).
