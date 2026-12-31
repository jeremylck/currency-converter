# Currency Converter — Project Guidelines

Minimal Android 12+ (`minSdk 31`, `targetSdk 35`) Kotlin + Jetpack Compose + Glance Material You currency converter (`com.currency.widget`) centered on a responsive home screen widget. See `README.md` for architecture, features, and project structure.

## Build, Test & Deploy (Windows PowerShell 5.1)
- Always set `JAVA_HOME` (Eclipse Temurin JDK 17) and `ANDROID_HOME` (`%LOCALAPPDATA%\Android\Sdk`) inline before invoking Gradle, and use `;` with `$LASTEXITCODE` checks (never `&&` or `||`).
- Because this workspace lives under Windows Desktop (OneDrive/Defender scanning can lock incremental `app\build` folders), clear `app\build` before release builds if Gradle reports `Unable to delete directory` / `AccessDeniedException`:
  ```powershell
  $jdk = Get-ChildItem "C:\Program Files\Eclipse Adoptium\jdk-17*" | Select-Object -First 1 -ExpandProperty FullName
  $env:JAVA_HOME = $jdk
  $env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
  if (Test-Path "app\build") { cmd /c "rd /s /q app\build" }
  .\gradlew.bat testDebugUnitTest assembleDebug assembleRelease --no-daemon
  ```
- **Deploying to the user's phone (personal profile only):**
  - NEVER install to all profiles (Work Profile / Private Space). Always pass `--user 0`: `adb install -r --user 0 "releases\Currency-v<versionName>.apk"`.
  - The user's Pixel is already paired with this PC over Wireless Debugging. To auto-connect over Wi-Fi when Wireless Debugging is turned on, run `adb start-server`, retry `adb mdns services` after ~1.5–3 seconds if the first scan is empty so `_adb-tls-connect._tcp` has time to advertise, then run `adb connect <ip>:<port>` + `adb install -r --user 0 ...` in the same PowerShell command.
- Release builds (`assembleRelease`) use R8 (`isMinifyEnabled = true`, `isShrinkResources = true`) with the debug keystore for in-place sideloading; package versioned APKs into `releases\Currency-v<versionName>.apk` (never the project root).
- **R8 Full-Mode Verification**: Whenever modifying `app/proguard-rules.pro`, build config, or adding dependencies that use reflection (Room/WorkManager, Glance `ActionCallback`, DataStore/Glance protobufs), preserve constructor keep rules (including `-keep class * extends androidx.room.RoomDatabase { public <init>(); }`) and verify in `app\build\outputs\mapping\release\mapping.txt` and `usage.txt` that `WorkDatabase_Impl.<init>()` and reflective entrypoints (`CurrencyWidgetReceiver`, `CurrencyWidgetDetailedReceiver`, `CurrencyDetailedWidget`) were not stripped before packaging a release APK.

## User Shortcuts
- **"Update my phone"**: Build and test the app (including R8 verification), package `releases\Currency-v<versionName>.apk`, connect via USB or Wi-Fi ADB mDNS, and install to `--user 0` only. Do not commit, push, or create a GitHub release unless asked.
- **"Ship it"** (or **"Release vX.Y"**): Run the end-to-end release cleanly: bump `versionCode`/`versionName`, run unit tests + debug/release builds + R8 verification, package `releases\Currency-v<versionName>.apk`, install to `--user 0` if the phone is reachable, commit locally, push `main` to GitHub (using the `github-windows-api-push` `gh.cmd` API fallback if plain `git push` returns 403), and create the `v<versionName>` tag + GitHub Release (reminding the user to drag-and-drop the APK on the release Edit page if `uploads.github.com` is blocked).

## Architecture & Widget Invariants
- Keep Glance (`androidx.glance.*`) code strictly isolated in `widget/` and Compose UI (`androidx.compose.*`) in `ui/`.
- `CurrencyWidget` uses `SizeMode.Exact` and `CurrencyFormatter.fitFontSp(...)` with `configuration.fontScale` and exact available `dp` width. Whenever changing widget outer/inner padding or center `=` divider widths in `CurrencyWidget.kt`, update the corresponding `availableTextDp` and height cap formulas so numbers never truncate or clip vertically.
- Keep `is1RowShort` at `size.height < 135.dp` and `showFooter` at `size.height >= 145.dp` so `4×1` widgets on tall Pixel grids stay footer-free.
- Two widget providers are registered (`CurrencyWidgetReceiver` → `CurrencyWidget` defaulting to `4×1`, and `CurrencyWidgetDetailedReceiver` → `CurrencyDetailedWidget` defaulting to `4×2`). Always keep distinct `GlanceAppWidget` subclasses per receiver so Glance's DataStore provider map doesn't collide, and update widgets via `updateAllCurrencyWidgets(context)` / `updateCurrencyWidgetById(context, widgetId)` while querying both receivers in `queryPlacedWidgetIds(context)`.
- In `WideStrip1RowLayout`, `WideSplitLayout`, and all other widget sizes (`2×1`, `3×1`, `4×1`, `2×2`, `4×2`, `4×3+`), keep label + number vertically centered (`Alignment.CenterVertically`) inside the card `Column` (avoid `Box(Modifier.defaultWeight())` wrappers that stretch empty vertical space) and preserve uniform concentric Material You outer padding (`12.dp`) and radii (`28.dp` outer / `16.dp` inner).
- Both widget sides edit directly (`MODE_AMOUNT_LEFT` / `MODE_AMOUNT_RIGHT`) with two-tone active/converted shading and static clock sync timestamps (`CurrencyFormatter.formatSyncTime`), while Swap (`⇄`) lives in `QuickInputActivity` and `MainActivity`.
- Derive active currency highlighting directly from DataStore state (avoid duplicating `activeCode` in `LaunchedEffect`-synced local state so swaps never cause a 1-frame color flash), debounce rapid typing writes to DataStore/Glance IPC (~150 ms) with flush-on-dismiss, and keep `.distinctUntilChanged()` on DataStore flows.
- Preserve unique `Intent.data` URIs (`currencywidget://widget/$widgetId/$mode`) in `WidgetActions.kt` and RemoteViews-only views in `res/layout/widget_preview.xml` and `res/layout/widget_preview_detailed.xml`.

## Repository & Preservation
- Hosted publicly at `jeremylck/currency-converter` (default branch `main`, initial release tag `v1.3`).
- Store README screenshots in `docs/screenshots/` (`widget.png`, `app.png`) and embed them cleanly in `README.md`.
- Keep `.kotlin/`, `/releases/`, and `*.apk` ignored in `.gitignore`; attach release APKs via GitHub Releases rather than committing them.
