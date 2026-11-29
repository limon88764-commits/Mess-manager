# Mess Manager — Offline Android Application

Offline-first Android application for managing hostel/shared mess finances, daily meal attendance, deposits, fines, rotating duties, expenses, accounting reports, and Excel/PDF/CSV exports in Bangladeshi Taka (৳).

## Key Features
- **Offline-First Room Database:** Local SQLite persistence for members, deposits, attendance, meal charges, fine categories, fines, duties, expenses, adjustments, settings, and audit logs.
- **Dashboard:** Real-time mess cash balance, member balances, active member count, today's attendance & charges, monthly expenses, 8 quick actions, upcoming duties, and recent transactions.
- **Member Accounts & Profiles:** Opening balances, custom meal rates, deactivation preserving historical records, financial summaries, monthly attendance calendars, compact daily codes (`P35`, `A10`, `P35 + F10`), and running deposit balances.
- **Daily Attendance:** Fast one-tap "Mark All Present", date switching for previous days, configurable daily or per-member rates, and duplicate-entry prevention.
- **Fines & Duties:** Custom fine categories, reversal/edit audit history, duty rotation, and manager-confirmed fines for missed duties.
- **Expenses:** Categorized bazar & utility tracking (separate from personal member balances) with Photo Picker receipt attachments.
- **Exports & Backup:**
  - **Excel (`.xlsx`):** 9 structured worksheets (`Dashboard Summary`, `Member Balances`, `Deposit History`, `Daily Attendance`, `Meal Charges`, `Fine History`, `Duty History`, `Expense History`, `Monthly Summary`).
  - **PDF:** Individual Member Statement, Full Mess Report, Monthly Accounting Report, Daily Attendance Report, and Fine History Report.
  - **CSV:** UTF-8 BOM datasets for transactions, deposits, attendance, fines, and expenses.
  - **Backup & Restore:** Validated JSON backup with confirmation prompt and atomic database restore.

## Building & Testing
- **Android Studio:** Open the project root directory and run the `app` configuration.
- **Build Debug APK:** `gradle assembleDebug`
- **Build Release APK:** `gradle assembleRelease` (set `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` environment variables for release signing)
- **Run Unit & Robolectric Tests:** `gradle :app:testDebugUnitTest`
