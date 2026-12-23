# Światło roślin

Android app (Jetpack Compose / Material 3): phone light sensor -> PPFD & DLI estimate, plus a Polish horticultural care guide for common house plants and Cannabis growth stages (seedling, clone, vegetative, early flowering, late flowering/ripening, mother plant).

## Features
- Live PPFD arc gauge with target range indicator, reading hold/freeze, DLI calculation, and outdoor-readable light/dark themes.
- Plant catalog with search, category filters, and detailed Polish care guides.
- Cannabis stage picker with horticultural PPFD/DLI targets (without CO₂), photoperiods (18/6, 12/12), autoflower guidance, lamp distance hints, and light-stress symptoms.
- Light-source presets (white LED full/warm/cool, sunlight) and custom reference PAR/PPFD meter calibration.

## Release
1. Bump nothing by hand: `git tag v1.1 && git push origin v1.1`.
2. CI builds a signed APK (`versionCode` = run number) and attaches it to the GitHub Release.
3. Phone updates via Obtainium (source: this repo).

Signing key: the release keystore (alias `release`) and its password are kept outside this repository and must be backed up. Losing the key means a new app identity.

## Checks
Pull requests and pushes to `master` run unit tests, lint and a debug build on GitHub-hosted runners (`.github/workflows/ci.yml`). Release tags run the unit tests before building the signed APK.
