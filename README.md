# TimeSheet

A comprehensive Android application for tracking work shifts, managing leave, and generating detailed reports.

## Features

### Shift Management
- **Manual Entry**: Easily add shifts with start/finish times and unpaid breaks.
- **Live Mode**: Track your current shift in real-time with a "Live Shift" timer. Includes the ability to add notes during the shift.
- **Shift Types**: Support for various types including WORK, PTO, Public Holidays, Sick Leave, and Bereavement Leave.
- **Overtime Tracking**: Automatic calculation of overtime based on daily or weekly thresholds.
- **Special Allowances**: Support for Call-Out shifts and Night Shift allowances.

### Dashboard & Navigation
- **Visual Summary**: See your total hours and estimated earnings for the current period at a glance.
- **Period Navigation**: Quickly jump between weeks using intuitive swipe gestures or the date picker.
- **Recent Sites**: Intelligent suggestions for frequently used site IDs or equipment tags.

### Statistics & Insights
- **Lifetime Stats**: Overview of total hours worked and estimated earnings.
- **YTD Leave Tracking**: Monitor your usage of PTO, sick leave, and other leave types for the year.
- **PH Worked Counter**: Specifically track the number of worked public holidays.
- **Trend Charts**: Visual representation of your working hours over the last few periods.

### Reporting & Exporting
- **Detailed Preview**: Review your timesheet in a clean, professional format before sharing.
- **Multiple Formats**: Export your data to PDF, Excel (.xlsx), CSV, TSV, or Plain Text.
- **Customizable Reports**: Toggle visibility of site IDs, notes, earnings, and signature lines.
- **Digital Signatures**: Add your own digital signature directly within the app for professional verification.

## Technology Stack
- **Language**: Kotlin
- **UI Framework**: Jetpack Compose
- **Database**: Room (SQLite)
- **Data Persistence**: DataStore (Preferences)
- **Exports**: Apache POI (Excel), Android PdfDocument

## Changelog
See [CHANGELOG.md](CHANGELOG.md) for a history of recent updates.

## Author
Created by Jesse Walls
