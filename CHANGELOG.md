# Changelog

## [1.10] - Flexible live sign-off and cleaner typography

- Restore selecting a finish time ahead of now when ending a live shift. Confirmation saves the chosen finish time and closes live tracking immediately. Earlier finish times remain supported after the last status change.
- Add an explicit finish date for overnight shifts and later corrections; retain validation against finishing before the last status change. Starting and resting keep their existing time limits.
- Replace serif headings with clean, consistent sans-serif typography across the app.
- Preserve the application ID, signing identity, local records and backup format.

## [1.8] - Functional settings and release automation

- Pay-period dashboard view uses configured weekly, calendar-monthly or anchored fortnightly cycles. Anchor is user-selected and backed up in Excel; missing anchors use a clearly explained weekly fallback.
- Previous/next and trend navigation use actual period boundaries. Existing Day, Week and Month views remain available.
- Respect report-comment visibility in exported files, use configured work-day hours for new shift defaults, detect overlaps across adjacent dates.
- Signed release workflow runs on main version changes, retains manual dispatch, tests before signing and skips existing releases.

## [1.7] - Settings organisation

- Group settings by work and earnings, personalisation, and app/data.
- Put pay history, default rates, allowances, overtime and pay cycle together; move entry fields and auto-fill to shift tracking, standard hours to work/leave defaults, and display preferences to appearance.
- Separate backup/recovery from reset/delete and move version, updates and changelog into About; keep stored preferences, calculations and backup format unchanged.
- Clarify reset behaviour and retain nested back navigation.

## [1.6] - FW visual identity and pay history

- Approved FW Timesheets artwork, navy/ice-blue/gold theme, improved shift cards and settings layout.
- Effective-dated pay profiles for base rate, hourly additions, tool and night allowances, overtime and call-out minimum; legacy estimates explicitly labelled, uncovered dates excluded from wage estimates.
- Preserve dated profiles through DataStore and verified XLSX backup/restore; schema and signed app identity unchanged.
- Reports and statistics show coverage warnings instead of misleading historical totals.
- Clarify that pay-cycle preference is not yet used to anchor dashboard ranges; retain existing settings and remove duplicate trend toggle.

## [1.5] - Reliability and usability

- Configurable named hourly allowance and tool allowance (hour, worked day or worked week), included in earnings and Excel backup/restore; defaults to zero.

- Verified daily local recovery snapshots, retaining up to fourteen days; export from Settings.
- Live shifts remain available from the dashboard while tracking, including overnight work.
- Validate manual entries, prevent repeated save taps, fix date picker UTC conversion.
- Calculate weekly overtime separately per configured week; clamp invalid negative durations.
- Prevent destructive schema fallback, improve settings input persistence, and count distinct public holiday work dates.
- Existing application ID, signing key and database schema unchanged.

## [1.4] - FW Timesheets migration and backup reliability overhaul

- New application ID allows installation alongside the original TimeSheet.
- In-app signed APK update checks at startup and on demand.

- Generate and verify Excel backups before writing; re-read and compare the saved file.
- Preserve long signatures, exact shift timestamps, IDs, public holiday flags, site IDs, allowances and live settings.
- Include backup format and record counts; reject malformed or incomplete backups.
- Confirm restores, create a verified recovery file and replace database records in a Room transaction.
- Export the latest recovery copy from Settings. Remove automatic cache-file restoration.
- Keep compatibility with the existing three-sheet Excel backup format, subject to fields available in those files.
- Release signing and device verification are pending; do not uninstall the existing application.

## [1.3] - 2026-06-06

### Added
- **Dash Swiping**: Swipe left or right on the dashboard to quickly navigate between weeks (or days/months).
- **Notes in Live Mode**: You can now add and edit notes during an ongoing live shift. Notes are persisted across app restarts and saved to the final shift entry.
- **Public Holiday Marking**: Standard "WORK" shifts can now be marked as worked on a Public Holiday.
- **PH Worked Counter**: Added a new counter in the App Statistics screen to track the number of Public Holidays worked Year-to-Date (YTD).
- **Report Indicators**: Shifts worked on public holidays are now clearly marked with a "(PH)" indicator in the report preview and all export formats (PDF, Excel, CSV, TSV, Plain Text).

### Changed
- Updated dashboard shift list to show a "PH" badge for shifts worked on public holidays.
- Incremented app version to v1.3.

## [1.2] - Previous Release
- Added support for Night Allowance and Call-Out shifts.
- Implemented Excel and CSV export functionality.
- Added data persistence for Live Mode.
- General UI improvements and bug fixes.
