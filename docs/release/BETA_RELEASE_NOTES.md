# Beta release — 1.0.0-beta.1 (versionCode 1)

## Before you publish
* **Rights:** the game art, audio and name come from the original Flash game. Publish only once redistribution rights are confirmed (see the project constraints).
* Signing and building the bundle are yours. Nothing in the project holds a keystore or passwords.

## Build the bundle
1. Android Studio → **Build → Generate Signed App Bundle or APK → Android App Bundle** → choose your upload keystore → **release**.
   Command line equivalent: configure a `signingConfigs` block (or sign the output with `jarsigner`), then:
   ```powershell
   .\gradlew.bat bundleRelease
   ```
   Output: `app/build/outputs/bundle/release/app-release.aab`. It is 17.5 MB and contains all 4 ABIs; Play splits it per device.
2. Upload to Play Console → **Testing → Closed testing** (or Internal testing) → create a release.
3. Bump `versionCode` (`app/build.gradle.kts`) for every upload.

## Facts for the Play Console
| Item | Value |
|---|---|
| Package (applicationId) | `com.tower.defense.r` (Java code stays in `com.tower.defense`) |
| Version | 1.0.0-beta.1 (code 1) |
| min / target SDK | 24 / 37 |
| Estimated download (arm64 phone) | ~15.9 MB (assets 14.2 + dex 1.0 + native 0.5 + res 0.2), measured from the bundle's contents. Play's own figure may differ slightly |
| Permissions | none (no INTERNET); fully offline |
| Data collected | none. Settings and local high scores stay in app preferences (allowBackup is on) |
| Orientation | landscape (sensorLandscape) |
| Ads / IAP | none |
| Hi-res icon | `docs/release/play_store_icon_512.png` |
| Content rating hints | cartoon fantasy/military combat, cartoon blood decals, no user interaction or purchases |

Still needed for the listing (not generated): feature graphic 1024x500, phone screenshots (take them on a device or with
`adb exec-out screencap -p > shot.png`), short and full description, privacy policy URL (Play requires one even when no data is collected).

## Release build verification (done)
* R8-optimised release build, signed locally with the debug key **only for testing**: installs, cold start 0.96 s on
  the Pixel 10 emulator, extreme battle into era 1 (8 unit types unlocked) with no crashes, PSS 59 MB.
* Feature and AI audits against the original ActionScript: `reverse_engineering/reports/AI_AUDIT.md` and `FEATURE_AUDIT.md`. Summary in `docs/FIDELITY_REPORT.md`.
* Emulator flow test: `reverse_engineering/reports/TEST_REPORT.md`.

## What testers should know
* Main menu: PLAY, OPTIONS, HELP, HIGH SCORES. Android back cancels tower placement, pauses the battle, or goes back a menu.
* Drag to pan the battlefield, pinch to zoom. Tap a unit box to train; tap a tower box, then a highlighted tile, to build.
* High scores are saved on the device from the results screen (enter a name, SUBMIT) and listed under HIGH SCORES (top 10).

## Known issues / follow-ups
* The win results screen (frame 100) was verified only through a debug hook.
* Size can still drop by about 3 MB: mirror the left-facing frames and re-encode the menu music (`docs/ASSET_PIPELINE_OPTIMIZATION.md` §9).
* Not tested on a physical device or tablet aspect ratios (only the 2424x1080 emulator). Wide aspect ratios up to 2.53:1 are covered by the extended menu art; wider screens fall back to blurred sides.
