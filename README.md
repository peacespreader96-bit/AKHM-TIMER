# AKHM

Permanent, 100% offline-first native Android study timer and private study archive built with **Kotlin**, **Jetpack Compose (Material 3)**, and **SQLite (WAL mode)** — zero HTML, zero WebView, and zero network permissions.

**Developer:** Afroz Khan ([`@ans_afroz_khan`](https://www.instagram.com/ans_afroz_khan/))  
**Package ID:** `com.akhm.study` *(installs cleanly alongside KHAN-AI `com.akhm.app`)*

## Highlights

- **Zero HTML / Zero Network:** Native Kotlin + Jetpack Compose Neon Glass UI (Dark & Light themes), native `android.graphics.pdf.PdfDocument` multi-page A4 report generator, and no `INTERNET` permission in `AndroidManifest.xml` (verified automatically in CI).
- **Crash-Safe Offline Vault:** Normalized `SQLiteOpenHelper` database in WAL mode with atomic transactions. Active study sessions survive backgrounding, Doze mode, process death, and device reboots.
- **Accurate Background Timer:** `StudyTimerService` (`foregroundServiceType="specialUse"`) displays a native SystemUI chronometer notification with Pause, Resume, and Finish actions — zero background polling loops and zero `WAKE_LOCK` permission bloat.
- **Exact IST (`Asia/Kolkata`) Analytics:** Splits sessions cleanly across IST midnight boundaries into daily, monthly, and subject totals, computes streaks (`>= 1s`), and runs a strict reconciliation assertion before every PDF export.
- **Full V3 & Legacy Backup Compatibility:** Export and restore/merge `study-hour-flow-backup` (v3) JSON files — including backups exported from the original HTML timer and legacy `studylog-v1` archives.
- **Private Photo Vault:** Up to 2 compressed local JPEG photos (EXIF-rotated, max 1000px, quality 78%) stored strictly in app-private storage.

## Build & Test

```bash
# Run all unit tests
gradle testDebugUnitTest

# Build Debug & Release APKs
gradle assembleDebug assembleRelease
```

To generate a local Gradle Wrapper (`./gradlew`):

```bash
gradle wrapper --gradle-version 8.14.3
```

## License

MIT License — see [LICENSE](LICENSE).
