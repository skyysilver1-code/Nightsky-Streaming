# Upstream Nightjar workflows (turned off)

These are Nightjar's own CI, release, Play Store and macOS workflows. GitHub only runs files in
`.github/workflows/`, so keeping them here turns them off: in a Nightsky repository they would
spend Actions minutes (macOS runners count ten times) and try to publish Nightjar releases.

Nightsky's build is `.github/workflows/nightsky-apk.yml`. Move a file back to use it.
