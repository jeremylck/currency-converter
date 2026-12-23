# Currency Converter — Project Guidelines

Minimal Android 12+ (`minSdk 31`, `targetSdk 35`) Kotlin + Jetpack Compose + Glance Material You currency converter (`com.currency.widget`) centered on a responsive home screen widget. See `README.md` for architecture, features, and project structure.

## Build, Test & Deploy (Windows PowerShell 5.1)
- Always set `JAVA_HOME` (Eclipse Temurin JDK 17) and `ANDROID_HOME` (`%LOCALAPPDATA%\Android\Sdk`) inline before invoking Gradle, and use `;` with `$LASTEXITCODE` checks (never `&&` or `||`).
- Verify every change by running unit tests and building the debug APK:
  ```powershell
  $jdk = Get-ChildItem "C:\Program Files\Eclipse Adoptium\jdk-17*" | Select-Object -First 1 -ExpandProperty FullName
  $env:JAVA_HOME = $jdk
  $env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
  .\gradlew.bat testDebugUnitTest assembleDebug --no-daemon
  ```
- When a device is authorized via `adb devices -l`, deploy with `adb install -r "app\build\outputs\apk\debug\app-debug.apk"`.
- Release builds (`assembleRelease`) use R8 (`isMinifyEnabled = true`, `isShrinkResources = true`) with the debug keystore for in-place sideloading; package versioned APKs into `releases\Currency-v<versionName>.apk` (never the project root).
- **R8 Full-Mode Verification**: Whenever modifying `app/proguard-rules.pro`, build config, or adding dependencies that use reflection (Room/WorkManager, Glance `ActionCallback`, DataStore/Glance protobufs), preserve constructor keep rules (including `-keep class * extends androidx.room.RoomDatabase { public <init>(); }`) and verify in `app\build\outputs\mapping\release\mapping.txt` and `usage.txt` that `WorkDatabase_Impl.<init>()` and reflective entrypoints were not stripped before packaging a release APK.

## Architecture & Widget Invariants
- Keep Glance (`androidx.glance.*`) code strictly isolated in `widget/` and Compose UI (`androidx.compose.*`) in `ui/`.
- `CurrencyWidget` uses `SizeMode.Exact` and `CurrencyFormatter.fitFontSp(...)` with `configuration.fontScale` and exact available `dp` width. Whenever changing widget outer/inner padding or center `=` divider widths in `CurrencyWidget.kt`, update the corresponding `availableTextDp` and height cap formulas so numbers never truncate or clip vertically.
- Keep `is1RowShort` at `size.height < 135.dp` and `showFooter` at `size.height >= 145.dp` so `4×1` widgets on tall Pixel grids stay footer-free.
- In `WideStrip1RowLayout` and `WideSplitLayout`, keep label + number vertically centered (`Alignment.CenterVertically`) inside the card `Column` (avoid `Box(Modifier.defaultWeight())` wrappers that stretch empty vertical space) and preserve concentric Material You outer padding (`10–16.dp`) and radii (`26–28.dp` outer / `16–18.dp` inner).
- Both widget sides edit directly (`MODE_AMOUNT_LEFT` / `MODE_AMOUNT_RIGHT`) with two-tone active/converted shading and static clock sync timestamps (`CurrencyFormatter.formatSyncTime`), while Swap (`⇄`) lives in `QuickInputActivity` and `MainActivity`.
- Derive active currency highlighting directly from DataStore state (avoid duplicating `activeCode` in `LaunchedEffect`-synced local state so swaps never cause a 1-frame color flash), debounce rapid typing writes to DataStore/Glance IPC (~150 ms) with flush-on-dismiss, and keep `.distinctUntilChanged()` on DataStore flows.
- Preserve unique `Intent.data` URIs (`currencywidget://widget/$widgetId/$mode`) in `WidgetActions.kt` and RemoteViews-only views in `res/layout/widget_preview.xml`.

## Repository & Preservation
- Hosted privately at `jeremylck/currency-converter` (default branch `main`, initial release tag `v1.3`).
- Store README screenshots in `docs/screenshots/` (`widget.png`, `app.png`) and embed them cleanly in `README.md`.
- Keep `.kotlin/`, `/releases/`, and `*.apk` ignored in `.gitignore`; attach release APKs via GitHub Releases rather than committing them.
