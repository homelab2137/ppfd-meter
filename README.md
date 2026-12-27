# Światło roślin

Android app (Jetpack Compose / Material 3): phone light sensor -> PPFD estimate (and a daily light total, DLI, for lamps), plus a Polish horticultural care guide for common house plants and Cannabis growth stages (seedling, clone, vegetative, early flowering, late flowering/ripening, mother plant).

## Features
- Tap "Mierz", and the app waits for a steady reading and holds it, then answers in plain words first (whether there is enough light for this plant, and what to do; a reading above the range is shown as fine) on a dark/right/bright scale. Lux, PPFD and the daily light total for lamps are under "Szczegóły: liczby". Light and dark themes.
- Plant catalog of 29 entries (28 house plant entries and Cannabis) with search by name, Latin name or Polish synonym, category filters, and Polish care guides. House plant care texts are our own wording of university extension and similar pages; a plant page lists them under "Skąd te porady" and the source of every light figure (or a mark that it has none) under "Skąd te liczby", both folded until tapped. Each page also has a cat and dog toxicity card. Polish plant names and synonyms are editorial, not sourced.
- "Mam tę roślinę" on a house plant page or in the catalog notes how many of that species you have (up to 99), with "Moje rośliny" in the catalog and owned plants first when choosing what to measure. Only the count per species is stored, on the phone; Cannabis cannot be marked.
- Cannabis stage picker with horticultural PPFD/DLI targets (without CO₂), photoperiods (18/6, 12/12), autoflower guidance, lamp distance hints, and light-stress symptoms.
- Window or lamp (white LED, fluorescent, HPS, metal halide) and calibration against a reference PAR/PPFD meter, used only for the kind of light it was made under. Sources for the conversion factors are in `model/LightSources.kt`.
- Every reading is an estimate: phone light sensors differ and the app has not been checked against a reference meter.

## Variants
| Gradle flavor | Application id | Content |
| --- | --- | --- |
| `home` | `dev.growbox.ppfd` | Everything above. This is what GitHub Releases and Obtainium ship. |
| `store` | `pl.swiatloroslin.app` | For Google Play: house plants only, no Cannabis guide. |

Guide data and texts live in `app/src/home`; `app/src/store` supplies the empty counterpart, so the content is not in the store package at all. `checkStore…Content` scans every built store APK and bundle and fails the build on a match. Shared tests run on both flavors, and the cases that need the guide are skipped in `store`.

The `store` id `pl.swiatloroslin.app` was chosen by the owner on 2026-12-27. It is permanent once uploaded to Google Play; it is defined in `app/build.gradle.kts`.

Release builds of both variants are shrunk with R8 (code and resources). The app needs Android 7.0 (API 24) or newer and targets Android 16 (API 36); it installs on a phone without a light sensor and says that it cannot measure.

## Release
1. Bump nothing by hand: `git tag v1.1 && git push origin v1.1`.
2. CI builds a signed APK (`versionCode` = run number) and attaches it to the GitHub Release.
3. Phone updates via Obtainium (source: this repo).

The same workflow also builds the Google Play bundle of the `store` flavor and keeps it as the workflow artifact `store-aab-unsigned`. **It is unsigned**, is not attached to the GitHub Release and cannot be uploaded to Google Play as it is. A separate Google Play upload key exists and is kept outside this repository; the workflows do not use it yet, so the bundle stays unsigned. The release key below never signs the `store` flavor. The build signs `store` release output with the upload key when `UPLOAD_KEYSTORE_FILE` and `UPLOAD_KEYSTORE_PASSWORD` are set (`UPLOAD_KEY_ALIAS` defaults to `upload`, `UPLOAD_KEY_PASSWORD` to the keystore password); the workflows set neither.

Signing key: the release keystore (alias `release`) and its password are kept outside this repository and must be backed up. Losing the key means a new app identity.

## Licence
The code is licensed under the MIT License (see `LICENSE`). The plant photos in `app/src/main/assets/plants/photos/` are not covered by it: each keeps the licence and credit listed in `PHOTO_CREDITS.md`, and the app shows the same credits on each plant page.

## Checks
Pull requests and pushes to `master` run unit tests, lint, debug and release builds of both variants and the store bundle on GitHub-hosted runners (`.github/workflows/ci.yml`). Release tags run the unit tests before building the signed APK.

Unit tests with a coverage report (JaCoCo XML and HTML in `app/build/reports/coverage/test/home/debug/`): `./gradlew :app:createHomeDebugUnitTestCoverageReport`. Store tests: `./gradlew :app:testStoreDebugUnitTest`.
