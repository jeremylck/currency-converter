# Currency

A simple, no-frills Android 12+ currency converter built around a responsive **Material You** home screen widget.

## Screenshots

| Home Screen Widget | Companion App |
| :---: | :---: |
| <img src="docs/screenshots/widget.png" alt="Currency home screen widget showing JPY ¥1,000 = SGD S$8.05" width="420" /> | <img src="docs/screenshots/app.png" alt="Currency companion app Convert tab" width="240" /> |

---

## Features

- **Material You Dynamic Color**: Automatically adapts to your wallpaper palette and system light/dark mode, including a monochrome themed launcher icon on Android 13+.
- **Responsive Home Screen Widgets (`SizeMode.Exact`)**: Choose **Currency (`4×1` default)** for a compact strip or **Currency (With Rate) (`4×2`)** with live unit rate and sync time — both freely resizable across `2×1`, `2×2`, `3×1`, `4×1`, `4×2`, and `3×3` / `4×3+` grid sizes with uniform concentric `12dp` outer padding (`28dp` outer / `16dp` inner corners) and width-aware font auto-sizing (`fitFontSp`).
- **Direct Two-Way Widget Controls**:
  - **Tap either amount card** (separated by a slim `=`) → opens a translucent Material You floating sheet with that side immediately focused and pre-selected, live two-way conversion, a **Swap (`⇄`)** button that updates both the sheet and widget, copy on both rows, tap-to-refresh rate status, auto-shrinking long inputs, and an inline math/tip bar (`+`, `−`, `×`, `÷`, `%`, `+10%`, `+15%`).
  - **Tap either currency label** → opens a searchable picker across **160 ISO 4217 fiat currencies** with quick-tap **Recent** chips.
  - **Tap the status line** → manually refreshes exchange rates.
- **Independent Multi-Widget State**: Place multiple widgets on your home screen, each remembering its own currency pair, amount, and last-edited side (cleaned up automatically when removed).
- **Free Offline-Ready Exchange Rates**:
  - Fetches daily USD-referenced rates with **no API key** from `open.er-api.com`, falling back automatically to `fawazahmed0/currency-api` (jsDelivr CDN and Cloudflare Pages) and bundled first-launch defaults.
  - Cached locally in Preferences DataStore and synced silently every 12 hours via `WorkManager` when online.
- **3-Tab Material You Companion App**:
  - **Convert**: Multi-currency bidirectional converter stack (2–6 live currencies via an Extended FAB `+ Add currency`) with overlapping **Swap (`⇄`)**, favorite pair chips, inline math/tip bar, tappable unit rate flip, and optional FX markup fees (`Mid-market` to `+5%`).
  - **Rates**: Always-expanded magnitude-scaled travel cheat sheet (tap any denomination to load into Convert) and offline rate sync status.
  - **Widgets**: Live Active Home Screen Widgets manager (tap any widget's currency pills to update live) and Extended FAB `+ Add widget` pinning.

---

## Installing on an Android Phone (Android 12+)

### Option A: Install `Currency-v1.4.apk` directly on your phone
1. Copy [`releases/Currency-v1.4.apk`](./releases/Currency-v1.4.apk) to your phone (or open it from your phone's **Files → Downloads** folder).
2. Tap the `.apk` file. If prompted, allow installation from that source (e.g., **Files** or **Drive**) and tap **Install** *(if Play Protect shows an unrecognized-app prompt for a self-built APK, tap **More details → Install anyway**)*.
3. Open **Currency** and tap **Add widget** on the **Widgets** tab (or long-press your home screen → **Widgets → Currency**).

### Option B: Install via USB or Wireless ADB (`adb`)
Enable **USB debugging** (or **Wireless debugging**) on your phone and run:

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" install -r --user 0 "releases\Currency-v1.4.apk"
```

---

## Architecture & Project Structure

```text
app/src/main/
├── AndroidManifest.xml
├── kotlin/com/currency/widget/
│   ├── CurrencyApplication.kt          # Schedules 12h WorkManager periodic sync
│   ├── domain/
│   │   ├── AmountExpressionEvaluator.kt # BigDecimal inline math (+, -, ×, ÷, %, parentheses)
│   │   ├── CurrencyCatalog.kt          # 160 ISO 4217 fiat currencies, flags, symbols, search, locale defaults
│   │   └── CurrencyFormatter.kt        # BigDecimal math, FX markup, smart decimals, cheat sheet, fitFontSp
│   ├── data/
│   │   ├── BundledFallbackRates.kt     # First-launch offline default rates
│   │   ├── ExchangeRateApi.kt          # open.er-api.com + fawazahmed0/currency-api fallback parsers
│   │   ├── RatesRepository.kt          # DataStore-backed rate cache with Mutex deduplication
│   │   ├── WidgetStateStore.kt         # Per-widget active-side & companion multi-currency/favorites DataStore
│   │   └── RateRefreshWorker.kt        # Background CoroutineWorker updating rates & widgets
│   ├── widget/
│   │   ├── CurrencyWidget.kt           # Glance SizeMode.Exact responsive two-way widget layouts
│   │   ├── WidgetActions.kt            # Refresh ActionCallback & unique-URI overlay intents
│   │   └── CurrencyWidgetReceiver.kt   # GlanceAppWidgetReceiver + per-widget cleanup on delete
│   └── ui/
│       ├── MainActivity.kt             # Companion multi-currency converter, favorites, FX markup, widgets hub
│       ├── QuickInputActivity.kt       # Translucent bidirectional floating input & picker overlay
│       ├── components/
│       │   ├── ActiveWidgetsCard.kt    # Live overview & quick-edit for placed home screen widgets
│       │   ├── CheatSheetCard.kt       # Collapsible magnitude-scaled travel denomination reference
│       │   ├── CurrencyPickerContent.kt # Shared searchable Material 3 currency list
│       │   └── MathOperatorBar.kt      # Shared inline math & quick tip/tax operator strip
│       └── theme/
│           └── CurrencyTheme.kt        # Dynamic color theme + tabular numeral typography
└── res/
    ├── drawable/                       # Material vector icons, adaptive icon layers, preview shapes
    ├── layout/widget_preview.xml       # RemoteViews-compatible Material You widget picker preview
    ├── mipmap-anydpi-v26/              # Adaptive & monochrome themed launcher icons
    ├── values/ & values-night/         # Light/dark and translucent overlay themes
    └── xml/currency_widget_info.xml    # AppWidgetProvider metadata (minResizeWidth 110dp / 2 cells)
```

---

## Building & Testing (Windows PowerShell)

Requires **JDK 17** and **Android SDK Platform 35** (`minSdk = 31`, `compileSdk = 35`, `targetSdk = 35`).

```powershell
$jdk = Get-ChildItem "C:\Program Files\Eclipse Adoptium\jdk-17*" | Select-Object -First 1 -ExpandProperty FullName
$env:JAVA_HOME = $jdk
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"

.\gradlew.bat testDebugUnitTest assembleDebug assembleRelease --no-daemon
```

- **Build output**: R8-minified release build `app\build\outputs\apk\release\app-release.apk` (packaged in `releases\Currency-v1.4.apk`).
- **Unit test suites** (`app/src/test/kotlin/com/currency/widget/`, 28 tests total):
  - `AmountExpressionEvaluatorTest` (4 tests): inline arithmetic, operator precedence, parentheses, tip/tax `%`, trailing operators, divide-by-zero handling.
  - `CurrencyFormatterTest` (9 tests): input sanitization, standard & zero-decimal formatting, tiny non-zero decimals, compact thresholds, `fitFontSp` width/fontScale sizing, relative & static sync timestamps.
  - `ConversionLogicTest` (7 tests): USD/cross-rate conversion, FX markup fees, identity conversion, invalid/missing rates, unit-rate labels, cheat-sheet denominations, editable number formatting.
  - `CurrencyCatalogTest` (3 tests): catalog integrity (160 unique currencies), locale default pairs, search ranking.
  - `ExchangeRateApiParserTest` (5 tests): `open.er-api.com` & `fawazahmed0` JSON parsing, crypto filtering, and 512 KB bounded response caps.
