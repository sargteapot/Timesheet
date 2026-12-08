# FW Timesheets maintenance handover

Current production before v1.6: signed v1.5, installed and working. v1.6 is a development update; verify CI and signed release before use. Stable application ID nz.co.fordwalls.fwtimesheets; same permanent signing identity. The original-app instructions below are historical. Dated pay profiles must not invent dates; private rates belong on-device, not in this repository.

## Source of truth
- Repository: https://github.com/sargteapot/Timesheet
- Default branch: main
- Existing Android application ID: nz.co.fordwalls.timesheet
- Baseline source version: 1.3 (version code 3)
- Kotlin, Jetpack Compose, Room/SQLite, DataStore, Apache POI, Android PdfDocument.
- Existing build configuration: AGP 9.2.1, Gradle 9.4.1, compile SDK 36.1, JDK 17 for CI.

## Chat-based development
1. Read the current code and changelog before modifying it. Treat GitHub as the source of truth.
2. Keep changes focused; add regression tests for shift calculations, leave, pay periods and export behavior where applicable.
3. Use the Android CI workflow to run :app:testDebugUnitTest and :app:assembleDebug. Inspect logs and test reports; do not declare a build successful before verifying.
4. Test updates on a separate device or test install before using them for real work records.
5. Update CHANGELOG.md and versionName/versionCode for releases. Do not publish personal timesheet data, signing keys, exports or passwords in the public repository.

## Data and upgrade safety
The existing app stores records locally using Room and settings via DataStore. Preserve the application ID, existing database schema/migrations and user settings. Never uninstall the existing app to resolve an update conflict without first establishing a verified restorable backup. A PDF/Excel/CSV report alone is not proof of a complete restorable backup. Preserve historical shifts, leave, live-shift state and settings during migrations. Avoid destructive migrations.

## Signing and distribution
The new workflow builds test/debug artifacts, not production updates. The signing certificate of the currently installed app is not yet verified. Identify and recover its original signing key before configuring a signed release workflow. Do not assume the FW Clicker signing key matches this app. Store any signing credentials only in protected GitHub secrets, never in the repository or logs. Verify a matching signing certificate and a higher version code before offering an update. If the original key is unavailable, establish and test a full backup/restore migration before any replacement. In-app update checking and automatic signed releases are future work, not yet implemented.

## CI
Workflow: .github/workflows/android-ci.yml
Runs on pushes to main, pull requests targeting main, and manual dispatch. The debug APK is a development artifact; do not install it over the existing app unless signature compatibility is verified. A successful first build has not yet been verified at the time this handover is created.

## FW Timesheets migration
The replacement application ID is nz.co.fordwalls.fwtimesheets, version 1.4 (code 4). Install alongside the old app, import a verified backup, compare records and settings, and retain the original until migration is verified. Future updates use the same new permanent signing certificate. Configure FW_SIGNING_KEYSTORE_BASE64, FW_SIGNING_STORE_PASSWORD, FW_SIGNING_KEY_PASSWORD, FW_SIGNING_KEY_ALIAS in repository Actions secrets; never commit signing material. Release workflow requires manual dispatch until signing is configured. Debug APKs cannot replace the new signed installation.
