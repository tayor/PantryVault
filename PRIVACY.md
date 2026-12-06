# Privacy Policy — PantryVault

**PantryVault** (`app.pantryvault.android`) is built to be **100% offline-first and zero-network**.

## Data Collection

- **Zero data collected**: PantryVault does not collect, transmit, sell, or share any personal data, usage analytics, crash reports, advertising identifiers, or telemetry.
- **Zero network access**: `android.permission.INTERNET` and `android.permission.ACCESS_NETWORK_STATE` are explicitly stripped from the merged Android manifest at build time (`tools:node="remove"`), verified automatically in CI/release checks.
- **Zero proprietary SDKs**: The app contains no Google Play Services, Firebase, analytics, or ad SDKs. Google Play's encrypted `DEPENDENCY_INFO_BLOCK` is disabled in Gradle (`dependenciesInfo { includeInApk = false; includeInBundle = false }`).

## Local Storage & Backups

Android Cloud Auto Backup is disabled (`allowBackup="false"` and `<cloud-backup>` excluded). All pantry batches, barcode dictionary entries, and recipes are stored locally in Room SQLite with user-initiated JSON backup/restore.

## Android Permissions Used

- **`android.permission.CAMERA`**: Scan grocery barcodes (UPC/EAN) locally with ZXing.
- **`android.permission.POST_NOTIFICATIONS`**: Notify about upcoming pantry item expirations locally.
- **`android.permission.VIBRATE`**: Haptic confirmation when a barcode is scanned.
- **`android.permission.RECEIVE_BOOT_COMPLETED`**: Restore daily expiration check workers after device reboot.

## Verification

Because PantryVault is free and open-source software (`GPL-3.0-or-later`), anyone can audit the source code and inspect the built APK manifest with `aapt2 dump badging` to confirm that no network permissions or trackers are present.
