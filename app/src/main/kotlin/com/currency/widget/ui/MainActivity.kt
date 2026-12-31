package com.currency.widget.ui

import android.appwidget.AppWidgetManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.currency.widget.R
import com.currency.widget.data.AppConverterState
import com.currency.widget.data.BundledFallbackRates
import com.currency.widget.data.FavoritePair
import com.currency.widget.data.RatesRepository
import com.currency.widget.data.RatesSnapshot
import com.currency.widget.data.RefreshOutcome
import com.currency.widget.data.WidgetStateStore
import com.currency.widget.domain.AmountExpressionEvaluator
import com.currency.widget.domain.CurrencyCatalog
import com.currency.widget.domain.CurrencyFormatter
import com.currency.widget.domain.CurrencyInfo
import com.currency.widget.ui.components.ActiveWidgetsCard
import com.currency.widget.ui.components.CheatSheetCard
import com.currency.widget.ui.components.CurrencyPickerContent
import com.currency.widget.ui.components.MathOperatorBar
import com.currency.widget.ui.components.formatPercentShort
import com.currency.widget.ui.theme.CurrencyTheme
import com.currency.widget.widget.CurrencyWidgetDetailedReceiver
import com.currency.widget.widget.CurrencyWidgetReceiver
import com.currency.widget.widget.updateAllCurrencyWidgets
import com.currency.widget.widget.updateCurrencyWidgetById
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.math.BigDecimal

private enum class MainTab(
    val label: String,
    val title: String,
    val iconRes: Int,
) {
    CONVERT("Convert", "Currency", R.drawable.ic_convert),
    RATES("Rates", "Rates & Reference", R.drawable.ic_table),
    WIDGETS("Widgets", "Widgets", R.drawable.ic_widgets),
}

private sealed interface AppPickerTarget {
    data class ReplaceCurrency(val index: Int) : AppPickerTarget
    data object AddCurrency : AppPickerTarget
    data class EditWidget(val widgetId: Int, val pickLeft: Boolean) : AppPickerTarget
}

private val FX_MARKUP_PRESETS = listOf(0.0, 1.5, 2.0, 3.0, 5.0)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val stateStore = WidgetStateStore.getInstance(applicationContext)
        val ratesRepo = RatesRepository.getInstance(applicationContext)

        setContent {
            CurrencyTheme {
                CurrencyCompanionScreen(
                    stateStore = stateStore,
                    ratesRepo = ratesRepo,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CurrencyCompanionScreen(
    stateStore: WidgetStateStore,
    ratesRepo: RatesRepository,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val keyboardController = LocalSoftwareKeyboardController.current

    var selectedTab by rememberSaveable { mutableStateOf(MainTab.CONVERT) }
    val convertScroll = rememberScrollState()
    val ratesScroll = rememberScrollState()
    val widgetsScroll = rememberScrollState()

    val defaultState = remember {
        val (from, to) = CurrencyCatalog.defaultPairForLocale()
        AppConverterState(
            currencies = listOf(from, to),
            activeCurrencyCode = from,
            rawInput = "100",
            favoritePairs = listOf(FavoritePair(from, to)),
            fxMarkupPercent = 0.0,
        )
    }
    val appState by stateStore.observeAppConverterState().collectAsState(initial = defaultState)
    val rates by ratesRepo.snapshotFlow.collectAsState(
        initial = RatesSnapshot(
            rates = BundledFallbackRates.usdRates,
            updatedAtMillis = 0L,
            sourceName = "Cached",
            isFallback = true,
        ),
    )

    // Track placed home screen widgets and refresh whenever returning to the app
    var widgetIds by remember { mutableStateOf(queryPlacedWidgetIds(context)) }
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                widgetIds = queryPlacedWidgetIds(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val activeWidgets by remember(widgetIds) {
        stateStore.observeActiveWidgets(widgetIds)
    }.collectAsState(initial = emptyList())

    var isRefreshing by remember { mutableStateOf(false) }
    var pickerTarget by remember { mutableStateOf<AppPickerTarget?>(null) }
    var showAddWidgetSheet by remember { mutableStateOf(false) }
    var flipUnitRate by remember { mutableStateOf(false) }
    var showMarkupPicker by remember { mutableStateOf(false) }
    var saveInputJob by remember { mutableStateOf<Job?>(null) }
    val appVersionName = remember(context) { resolveAppVersionName(context) }

    // Derive activeCode directly from appState so swaps update both slot currencies and active highlight in one atomic frame (no color flash)
    val activeCode = appState.activeCurrencyCode
        .takeIf { it in appState.currencies }
        ?: appState.currencies.first()

    var activeField by remember {
        mutableStateOf(
            TextFieldValue(
                text = appState.rawInput,
                selection = TextRange(appState.rawInput.length),
            ),
        )
    }

    LaunchedEffect(appState.rawInput) {
        if (saveInputJob?.isActive != true && appState.rawInput != activeField.text) {
            activeField = TextFieldValue(
                text = appState.rawInput,
                selection = TextRange(appState.rawInput.length),
            )
        }
    }

    fun scheduleSaveInput(code: String, raw: String, immediate: Boolean = false) {
        saveInputJob?.cancel()
        saveInputJob = scope.launch {
            if (!immediate) delay(150L)
            stateStore.setAppInput(code, raw)
        }
    }

    LaunchedEffect(Unit) {
        val outcome = ratesRepo.refresh(force = false)
        if (outcome is RefreshOutcome.Updated) {
            updateAllCurrencyWidgets(context)
        }
    }

    val currencyInfos = remember(appState.currencies) {
        appState.currencies.map { CurrencyCatalog.find(it) }
    }
    val firstInfo = currencyInfos.firstOrNull() ?: CurrencyCatalog.find("USD")
    val secondInfo = currencyInfos.getOrNull(1) ?: CurrencyCatalog.find("EUR")
    val activeInfo = CurrencyCatalog.find(activeCode)

    val evaluatedAmount = AmountExpressionEvaluator.evaluate(activeField.text)
    val effectiveAmount = evaluatedAmount ?: BigDecimal.ZERO
    val hasExpression = AmountExpressionEvaluator.isExpression(activeField.text)
    val evaluatedPreview = if (hasExpression && evaluatedAmount != null) {
        "= ${CurrencyFormatter.formatConverted(evaluatedAmount, activeInfo)}"
    } else {
        null
    }

    val unitRate = remember(firstInfo.code, secondInfo.code, flipUnitRate, rates.rates, appState.fxMarkupPercent) {
        if (!flipUnitRate) {
            CurrencyFormatter.formatUnitRate(firstInfo.code, secondInfo.code, rates.rates, appState.fxMarkupPercent)
        } else {
            CurrencyFormatter.formatUnitRate(secondInfo.code, firstInfo.code, rates.rates, appState.fxMarkupPercent)
        }
    }

    val isCurrentPairFavorite = appState.favoritePairs.any { fav ->
        (fav.fromCode == firstInfo.code && fav.toCode == secondInfo.code) ||
            (fav.fromCode == secondInfo.code && fav.toCode == firstInfo.code)
    }

    fun convertedFor(targetInfo: CurrencyInfo): BigDecimal? {
        if (targetInfo.code == activeInfo.code) return effectiveAmount
        return CurrencyFormatter.convertWithMarkup(
            amount = effectiveAmount,
            fromCode = activeInfo.code,
            toCode = targetInfo.code,
            usdRates = rates.rates,
            markupPercent = appState.fxMarkupPercent,
        )
    }

    fun switchActiveCurrency(targetInfo: CurrencyInfo) {
        if (activeCode == targetInfo.code) return
        val currentConverted = convertedFor(targetInfo)
        val seedText = currentConverted?.let { CurrencyFormatter.formatEditableNumber(it, targetInfo) } ?: ""
        activeField = TextFieldValue(
            text = seedText,
            selection = TextRange(0, seedText.length),
        )
        scheduleSaveInput(targetInfo.code, seedText, immediate = true)
    }

    fun handleActiveInput(targetInfo: CurrencyInfo, next: TextFieldValue) {
        val sanitized = AmountExpressionEvaluator.sanitizeExpressionInput(next.text)
        val selection = if (sanitized == next.text) {
            TextRange(
                next.selection.start.coerceIn(0, sanitized.length),
                next.selection.end.coerceIn(0, sanitized.length),
            )
        } else {
            TextRange(sanitized.length)
        }
        val changed = sanitized != activeField.text || activeCode != targetInfo.code
        activeField = next.copy(text = sanitized, selection = selection)
        if (changed) {
            scheduleSaveInput(
                code = targetInfo.code,
                raw = sanitized,
                immediate = activeCode != targetInfo.code,
            )
        }
    }

    fun triggerManualRefresh() {
        if (isRefreshing) return
        scope.launch {
            isRefreshing = true
            when (val outcome = ratesRepo.refresh(force = true)) {
                is RefreshOutcome.Updated -> {
                    updateAllCurrencyWidgets(context)
                    snackbarHostState.showSnackbar("Exchange rates updated")
                }
                is RefreshOutcome.SkippedFresh -> {
                    snackbarHostState.showSnackbar("Exchange rates are up to date")
                }
                is RefreshOutcome.Failed -> {
                    snackbarHostState.showSnackbar("Offline — using cached rates")
                }
            }
            isRefreshing = false
        }
    }

    fun copyFormatted(text: String) {
        if (text.isBlank()) return
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("Converted currency", text))
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            scope.launch {
                snackbarHostState.showSnackbar("Copied $text")
            }
        }
    }

    fun requestPinWidget(detailed: Boolean) {
        val appWidgetManager = AppWidgetManager.getInstance(context)
        val receiverClass = if (detailed) {
            CurrencyWidgetDetailedReceiver::class.java
        } else {
            CurrencyWidgetReceiver::class.java
        }
        val provider = ComponentName(context, receiverClass)
        if (appWidgetManager.isRequestPinAppWidgetSupported) {
            val accepted = appWidgetManager.requestPinAppWidget(provider, null, null)
            scope.launch {
                if (accepted) {
                    snackbarHostState.showSnackbar("Follow the prompt to place Currency on your home screen")
                } else {
                    snackbarHostState.showSnackbar("Pin the widget via your launcher's Widgets menu")
                }
            }
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("Long-press your home screen → Widgets → Currency")
            }
        }
    }

    suspend fun updateSingleWidget(widgetId: Int) {
        updateCurrencyWidgetById(context, widgetId)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = selectedTab.title,
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                actions = {
                    if (isRefreshing) {
                        Box(
                            modifier = Modifier.padding(end = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.2.dp,
                            )
                        }
                    } else {
                        IconButton(onClick = { triggerManualRefresh() }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_refresh),
                                contentDescription = stringResource(R.string.cd_refresh_rates),
                            )
                        }
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                MainTab.entries.forEach { tab ->
                    val selected = tab == selectedTab
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            if (selectedTab != tab) {
                                keyboardController?.hide()
                                selectedTab = tab
                            }
                        },
                        icon = {
                            Icon(
                                painter = painterResource(tab.iconRes),
                                contentDescription = tab.label,
                                modifier = Modifier.size(22.dp),
                            )
                        },
                        label = { Text(tab.label) },
                    )
                }
            }
        },
        floatingActionButton = {
            when (selectedTab) {
                MainTab.CONVERT -> {
                    if (currencyInfos.size < WidgetStateStore.MAX_APP_CURRENCIES) {
                        ExtendedFloatingActionButton(
                            onClick = { pickerTarget = AppPickerTarget.AddCurrency },
                            expanded = convertScroll.value < 60,
                            icon = {
                                Icon(
                                    painter = painterResource(R.drawable.ic_add),
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                            },
                            text = { Text("Add currency") },
                        )
                    }
                }
                MainTab.WIDGETS -> {
                    ExtendedFloatingActionButton(
                        onClick = { showAddWidgetSheet = true },
                        expanded = widgetsScroll.value < 60,
                        icon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_add),
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        text = { Text("Add widget") },
                    )
                }
                MainTab.RATES -> Unit
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        when (selectedTab) {
            MainTab.CONVERT -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .imePadding()
                        .verticalScroll(convertScroll)
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Favorite pairs quick-switch strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isCurrentPairFavorite) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier.clickable {
                                scope.launch {
                                    stateStore.toggleFavoritePair(firstInfo.code, secondInfo.code)
                                }
                            },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    painter = painterResource(
                                        if (isCurrentPairFavorite) R.drawable.ic_star else R.drawable.ic_star_outline,
                                    ),
                                    contentDescription = if (isCurrentPairFavorite) {
                                        "Remove favorite pair"
                                    } else {
                                        "Save favorite pair"
                                    },
                                    tint = if (isCurrentPairFavorite) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(16.dp),
                                )
                                if (!isCurrentPairFavorite) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Save",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        for (fav in appState.favoritePairs) {
                            val favFrom = CurrencyCatalog.find(fav.fromCode)
                            val favTo = CurrencyCatalog.find(fav.toCode)
                            val selected = (fav.fromCode == firstInfo.code && fav.toCode == secondInfo.code) ||
                                (fav.fromCode == secondInfo.code && fav.toCode == firstInfo.code)

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                modifier = Modifier.clickable {
                                    scope.launch {
                                        stateStore.applyFavoritePair(fav.fromCode, fav.toCode)
                                    }
                                },
                            ) {
                                Text(
                                    text = "${favFrom.flag} ${favFrom.code} · ${favTo.flag} ${favTo.code}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }

                    // Bidirectional Multi-Currency Converter Stack with Swap between top two cards
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                currencyInfos.take(2).forEachIndexed { index, info ->
                                    val isActive = info.code == activeInfo.code
                                    val converted = convertedFor(info)
                                    val fieldValue = if (isActive) {
                                        activeField
                                    } else {
                                        val txt = converted?.let { CurrencyFormatter.formatEditableNumber(it, info) } ?: ""
                                        TextFieldValue(text = txt, selection = TextRange(txt.length))
                                    }
                                    val formattedCopy = converted?.let { CurrencyFormatter.formatConverted(it, info) } ?: ""

                                    val containerColor = if (isActive) {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.primaryContainer
                                    }
                                    val contentColor = if (isActive) {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    }

                                    CompanionCurrencyCard(
                                        info = info,
                                        field = fieldValue,
                                        isActive = isActive,
                                        evaluatedPreview = if (isActive) evaluatedPreview else null,
                                        fxMarkupPercent = if (!isActive) appState.fxMarkupPercent else 0.0,
                                        canRemove = currencyInfos.size > 2,
                                        containerColor = containerColor,
                                        contentColor = contentColor,
                                        onPickCurrency = { pickerTarget = AppPickerTarget.ReplaceCurrency(index) },
                                        onFocused = { switchActiveCurrency(info) },
                                        onValueChange = { handleActiveInput(info, it) },
                                        onClear = {
                                            activeField = TextFieldValue("")
                                            scheduleSaveInput(info.code, "", immediate = true)
                                        },
                                        onCopy = { copyFormatted(formattedCopy) },
                                        onRemove = {
                                            scope.launch { stateStore.removeAppCurrency(index) }
                                        },
                                        onDone = { keyboardController?.hide() },
                                    )
                                }
                            }

                            // Centered overlapping Swap button between top two currency cards
                            FilledTonalIconButton(
                                onClick = {
                                    saveInputJob?.cancel()
                                    val pending = activeField.text
                                    scope.launch { stateStore.swapAppTopTwo(pendingRawInput = pending) }
                                },
                                shape = CircleShape,
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .size(44.dp)
                                    .border(3.dp, MaterialTheme.colorScheme.background, CircleShape),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_swap_vert),
                                    contentDescription = stringResource(R.string.cd_swap_currencies),
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                        }

                        // Additional 3rd–6th live currency cards
                        currencyInfos.drop(2).forEachIndexed { offset, info ->
                            val index = offset + 2
                            val isActive = info.code == activeInfo.code
                            val converted = convertedFor(info)
                            val fieldValue = if (isActive) {
                                activeField
                            } else {
                                val txt = converted?.let { CurrencyFormatter.formatEditableNumber(it, info) } ?: ""
                                TextFieldValue(text = txt, selection = TextRange(txt.length))
                            }
                            val formattedCopy = converted?.let { CurrencyFormatter.formatConverted(it, info) } ?: ""

                            val containerColor = if (isActive) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            }
                            val contentColor = if (isActive) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            }

                            CompanionCurrencyCard(
                                info = info,
                                field = fieldValue,
                                isActive = isActive,
                                evaluatedPreview = if (isActive) evaluatedPreview else null,
                                fxMarkupPercent = if (!isActive) appState.fxMarkupPercent else 0.0,
                                canRemove = currencyInfos.size > 2,
                                containerColor = containerColor,
                                contentColor = contentColor,
                                onPickCurrency = { pickerTarget = AppPickerTarget.ReplaceCurrency(index) },
                                onFocused = { switchActiveCurrency(info) },
                                onValueChange = { handleActiveInput(info, it) },
                                onClear = {
                                    activeField = TextFieldValue("")
                                    scheduleSaveInput(info.code, "", immediate = true)
                                },
                                onCopy = { copyFormatted(formattedCopy) },
                                onRemove = {
                                    scope.launch { stateStore.removeAppCurrency(index) }
                                },
                                onDone = { keyboardController?.hide() },
                            )
                        }
                    }

                    // Inline math & quick tip/tax operator strip
                    MathOperatorBar(
                        hasExpression = hasExpression,
                        onInsertToken = { token ->
                            val next = AmountExpressionEvaluator.appendToken(activeField.text, token)
                            activeField = TextFieldValue(text = next, selection = TextRange(next.length))
                            scheduleSaveInput(activeCode, next)
                        },
                        onEvaluateCommit = {
                            val evaluated = AmountExpressionEvaluator.evaluate(activeField.text)
                            if (evaluated != null) {
                                val plain = AmountExpressionEvaluator.formatEvaluatedPlain(evaluated)
                                activeField = TextFieldValue(text = plain, selection = TextRange(plain.length))
                                scheduleSaveInput(activeCode, plain, immediate = true)
                            }
                        },
                    )

                    // Combined Interactive Unit Rate + FX Markup row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (unitRate != null) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { flipUnitRate = !flipUnitRate },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = unitRate,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        painter = painterResource(R.drawable.ic_swap_horiz),
                                        contentDescription = "Flip unit rate",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (appState.fxMarkupPercent > 0.0) {
                                MaterialTheme.colorScheme.tertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            modifier = Modifier.clickable { showMarkupPicker = !showMarkupPicker },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (appState.fxMarkupPercent == 0.0) {
                                        "Mid-market"
                                    } else {
                                        "+${formatPercentShort(appState.fxMarkupPercent)}% FX"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = if (appState.fxMarkupPercent > 0.0) {
                                        MaterialTheme.colorScheme.onTertiaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Icon(
                                    painter = painterResource(R.drawable.ic_chevron_down),
                                    contentDescription = "FX markup options",
                                    tint = if (appState.fxMarkupPercent > 0.0) {
                                        MaterialTheme.colorScheme.onTertiaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                    }

                    // Expandable FX markup preset strip
                    AnimatedVisibility(visible = showMarkupPicker) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            for (preset in FX_MARKUP_PRESETS) {
                                val selected = appState.fxMarkupPercent == preset
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        scope.launch { stateStore.setAppFxMarkup(preset) }
                                        showMarkupPicker = false
                                    },
                                    label = {
                                        Text(
                                            text = if (preset == 0.0) "Mid-market (0%)" else "+${formatPercentShort(preset)}%",
                                        )
                                    },
                                )
                            }
                        }
                    }

                    // Quiet heads-up only when rates are offline defaults or older than 24h
                    val isRatesStaleOrOffline = rates.isFallback ||
                        rates.updatedAtMillis <= 0L ||
                        (System.currentTimeMillis() - rates.updatedAtMillis) > STALE_RATES_THRESHOLD_MILLIS
                    if (isRatesStaleOrOffline) {
                        val staleText = if (rates.isFallback || rates.updatedAtMillis <= 0L) {
                            "Offline defaults · Tap to refresh"
                        } else {
                            "${CurrencyFormatter.formatRelativeTime(rates.updatedAtMillis)} · Tap to refresh"
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isRefreshing) { triggerManualRefresh() },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_refresh),
                                    contentDescription = stringResource(R.string.cd_refresh_rates),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isRefreshing) "Refreshing exchange rates…" else staleText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    // Clearance so the Extended FAB never covers scroll content
                    Spacer(modifier = Modifier.height(84.dp))
                }
            }

            MainTab.RATES -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(ratesScroll)
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Always-expanded Travel Cheat Sheet
                    CheatSheetCard(
                        firstCurrency = firstInfo,
                        secondCurrency = secondInfo,
                        usdRates = rates.rates,
                        fxMarkupPercent = appState.fxMarkupPercent,
                        alwaysExpanded = true,
                        onSelectAmount = { code, amount ->
                            val plain = amount.toPlainString()
                            activeField = TextFieldValue(text = plain, selection = TextRange(plain.length))
                            scheduleSaveInput(code, plain, immediate = true)
                            selectedTab = MainTab.CONVERT
                        },
                    )

                    // Exchange Rates & Sync Status Card
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = CurrencyFormatter.formatRelativeTime(
                                        updatedAtMillis = rates.updatedAtMillis,
                                        isFallback = rates.isFallback,
                                    ),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${rates.rates.size} currencies · ${rates.sourceName} · Cached offline",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            FilledTonalButton(
                                onClick = { triggerManualRefresh() },
                                enabled = !isRefreshing,
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                Text(if (isRefreshing) "Syncing…" else "Refresh")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }

            MainTab.WIDGETS -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(widgetsScroll)
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ActiveWidgetsCard(
                        widgets = activeWidgets,
                        usdRates = rates.rates,
                        onPickWidgetCurrency = { widgetId, pickLeft ->
                            pickerTarget = AppPickerTarget.EditWidget(widgetId, pickLeft)
                        },
                    )

                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "Two-Way Widget Controls",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Tap either side on your home screen widget to edit that currency immediately, or swap currencies right from the floating input sheet. Available in compact 4×1 and detailed 4×2 presets, and resizable across 2×1, 3×1, 4×1, 2×2, 4×2, and 4×3 sizes.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Text(
                        text = "Currency v$appVersionName",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                    )

                    // Clearance for the Extended FAB
                    Spacer(modifier = Modifier.height(84.dp))
                }
            }
        }
    }

    val activeTarget = pickerTarget
    if (activeTarget != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val pickerTitle = when (activeTarget) {
            is AppPickerTarget.ReplaceCurrency -> "Choose currency"
            AppPickerTarget.AddCurrency -> "Add currency"
            is AppPickerTarget.EditWidget -> if (activeTarget.pickLeft) "Widget left currency" else "Widget right currency"
        }
        val selectedCode = when (activeTarget) {
            is AppPickerTarget.ReplaceCurrency -> appState.currencies.getOrNull(activeTarget.index).orEmpty()
            AppPickerTarget.AddCurrency -> ""
            is AppPickerTarget.EditWidget -> {
                val entry = activeWidgets.firstOrNull { it.widgetId == activeTarget.widgetId }
                if (activeTarget.pickLeft) entry?.pair?.fromCode.orEmpty() else entry?.pair?.toCode.orEmpty()
            }
        }

        ModalBottomSheet(
            onDismissRequest = { pickerTarget = null },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            CurrencyPickerContent(
                title = pickerTitle,
                selectedCode = selectedCode,
                recentCodes = appState.recentCurrencies,
                onSelect = { selected ->
                    scope.launch {
                        when (activeTarget) {
                            is AppPickerTarget.ReplaceCurrency -> {
                                stateStore.replaceAppCurrency(activeTarget.index, selected.code)
                            }
                            AppPickerTarget.AddCurrency -> {
                                stateStore.addAppCurrency(selected.code)
                            }
                            is AppPickerTarget.EditWidget -> {
                                if (activeTarget.pickLeft) {
                                    stateStore.setFromCurrency(activeTarget.widgetId, selected.code)
                                } else {
                                    stateStore.setToCurrency(activeTarget.widgetId, selected.code)
                                }
                                updateSingleWidget(activeTarget.widgetId)
                            }
                        }
                        pickerTarget = null
                    }
                },
                onClose = { pickerTarget = null },
                autoFocusSearch = false,
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .heightIn(max = 520.dp),
            )
        }
    }

    if (showAddWidgetSheet) {
        val addSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAddWidgetSheet = false },
            sheetState = addSheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Add home screen widget",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Choose a starting size. Both widgets can be freely resized after placing.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                showAddWidgetSheet = false
                                requestPinWidget(detailed = false)
                            },
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "Compact (4×1)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = "Clean two-card strip · Default",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                showAddWidgetSheet = false
                                requestPinWidget(detailed = true)
                            },
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "Detailed (4×2)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Shows live rate & sync time",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompanionCurrencyCard(
    info: CurrencyInfo,
    field: TextFieldValue,
    isActive: Boolean,
    evaluatedPreview: String?,
    fxMarkupPercent: Double,
    canRemove: Boolean,
    containerColor: Color,
    contentColor: Color,
    onPickCurrency: () -> Unit,
    onFocused: () -> Unit,
    onValueChange: (TextFieldValue) -> Unit,
    onClear: () -> Unit,
    onCopy: () -> Unit,
    onRemove: () -> Unit,
    onDone: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = containerColor,
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                onFocused()
                focusRequester.requestFocus()
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                CurrencyPill(
                    flag = info.flag,
                    code = info.code,
                    name = info.name,
                    containerColor = containerColor,
                    contentColor = contentColor,
                    onClick = onPickCurrency,
                    modifier = Modifier.weight(1f, fill = false),
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onCopy,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_copy),
                            contentDescription = stringResource(R.string.cd_copy_result),
                            tint = contentColor,
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    if (canRemove && !isActive) {
                        IconButton(
                            onClick = onRemove,
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_remove),
                                contentDescription = "Remove currency",
                                tint = contentColor.copy(alpha = 0.72f),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            val amountSp = CurrencyFormatter.adaptiveFontSp(
                textLength = field.text.length,
                maxSp = 36f,
                minSp = 20f,
                shrinkStartChars = 8,
                stepChars = 2,
                stepSp = 3f,
            ).sp
            val symbolSp = CurrencyFormatter.adaptiveFontSp(
                textLength = field.text.length,
                maxSp = 28f,
                minSp = 18f,
                shrinkStartChars = 8,
                stepChars = 2,
                stepSp = 2.5f,
            ).sp

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = info.symbol,
                    style = MaterialTheme.typography.headlineMedium.copy(fontSize = symbolSp),
                    color = contentColor.copy(alpha = 0.72f),
                )
                Spacer(modifier = Modifier.width(6.dp))
                BasicTextField(
                    value = field,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.displaySmall.copy(
                        fontSize = amountSp,
                        color = contentColor,
                        fontWeight = FontWeight.Bold,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { onDone() }),
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester)
                        .onFocusChanged { state ->
                            if (state.isFocused) {
                                onFocused()
                            }
                        },
                    decorationBox = { innerTextField ->
                        if (field.text.isEmpty()) {
                            Text(
                                text = "0",
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontSize = amountSp,
                                    color = contentColor.copy(alpha = 0.35f),
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                        }
                        innerTextField()
                    },
                )
                if (isActive && field.text.isNotEmpty()) {
                    IconButton(
                        onClick = onClear,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = "Clear amount",
                            tint = contentColor.copy(alpha = 0.78f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            if (evaluatedPreview != null) {
                Text(
                    text = evaluatedPreview,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor.copy(alpha = 0.8f),
                    modifier = Modifier.padding(top = 4.dp),
                )
            } else if (fxMarkupPercent > 0.0) {
                Text(
                    text = "Includes +${formatPercentShort(fxMarkupPercent)}% FX fee",
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor.copy(alpha = 0.72f),
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun CurrencyPill(
    flag: String,
    code: String,
    name: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pillColor = if (containerColor.luminance() > 0.5f) {
        Color.White.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = pillColor,
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = flag, fontSize = 20.sp)
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = code,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = contentColor,
                )
                Text(
                    text = name,
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                painter = painterResource(R.drawable.ic_chevron_down),
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

private const val STALE_RATES_THRESHOLD_MILLIS = 24L * 60L * 60L * 1000L

private fun resolveAppVersionName(context: Context): String {
    return runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull().orEmpty().ifBlank { "1.4" }
}

private fun queryPlacedWidgetIds(context: Context): List<Int> {
    val manager = AppWidgetManager.getInstance(context)
    val compactIds = manager.getAppWidgetIds(ComponentName(context, CurrencyWidgetReceiver::class.java)).toList()
    val detailedIds = manager.getAppWidgetIds(ComponentName(context, CurrencyWidgetDetailedReceiver::class.java)).toList()
    return (compactIds + detailedIds).distinct()
}
