package com.currency.widget.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.currency.widget.R
import com.currency.widget.data.ActiveSide
import com.currency.widget.data.BundledFallbackRates
import com.currency.widget.data.PairState
import com.currency.widget.data.RatesRepository
import com.currency.widget.data.RatesSnapshot
import com.currency.widget.data.RefreshOutcome
import com.currency.widget.data.WidgetStateStore
import com.currency.widget.domain.AmountExpressionEvaluator
import com.currency.widget.domain.CurrencyCatalog
import com.currency.widget.domain.CurrencyFormatter
import com.currency.widget.domain.CurrencyInfo
import com.currency.widget.ui.components.CurrencyPickerContent
import com.currency.widget.ui.components.MathOperatorBar
import com.currency.widget.ui.theme.CurrencyTheme
import com.currency.widget.widget.WidgetActionKeys
import com.currency.widget.widget.updateAllCurrencyWidgets
import com.currency.widget.widget.updateCurrencyWidgetById
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.math.BigDecimal

class QuickInputActivity : ComponentActivity() {

    private val flushScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var widgetIdState by mutableIntStateOf(-1)
    private var initialModeState by mutableStateOf(WidgetActionKeys.MODE_AMOUNT_LEFT)
    private var launchNonce by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        readLaunchExtras(intent)

        val stateStore = WidgetStateStore.getInstance(applicationContext)
        val ratesRepo = RatesRepository.getInstance(applicationContext)

        lifecycleScope.launch {
            val outcome = ratesRepo.refresh(force = false)
            if (outcome is RefreshOutcome.Updated) {
                updateTargetWidget(widgetIdState)
            }
        }

        setContent {
            CurrencyTheme {
                val widgetId = widgetIdState
                val initialMode = initialModeState
                val nonce = launchNonce
                val pair by stateStore.observeWidgetState(widgetId)
                    .collectAsState(initial = null)
                val recentCodes by stateStore.observeRecentCurrencies()
                    .collectAsState(initial = emptyList())
                val rates by ratesRepo.snapshotFlow.collectAsState(
                    initial = RatesSnapshot(
                        rates = BundledFallbackRates.usdRates,
                        updatedAtMillis = 0L,
                        sourceName = "Cached",
                        isFallback = true,
                    ),
                )

                val loadedPair = pair
                if (loadedPair != null) {
                    QuickInputOverlay(
                        widgetId = widgetId,
                        initialMode = initialMode,
                        launchNonce = nonce,
                        pair = loadedPair,
                        recentCodes = recentCodes,
                        usdRates = rates.rates,
                        updatedAtMillis = rates.updatedAtMillis,
                        isFallback = rates.isFallback,
                        stateStore = stateStore,
                        ratesRepo = ratesRepo,
                        onUpdateWidget = { updateTargetWidget(widgetId) },
                        onFlushPending = { rawToStore, side ->
                            flushScope.launch {
                                stateStore.setAmount(widgetId, rawToStore, activeSide = side)
                                updateTargetWidget(widgetId)
                            }
                        },
                        onShowToast = { msg ->
                            Toast.makeText(this@QuickInputActivity, msg, Toast.LENGTH_SHORT).show()
                        },
                        onCopy = { text -> copyToClipboard(text) },
                        onDismiss = { finish() },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readLaunchExtras(intent)
    }

    private fun readLaunchExtras(intent: Intent?) {
        widgetIdState = intent?.getIntExtra(WidgetActionKeys.EXTRA_WIDGET_ID, -1) ?: -1
        initialModeState = intent?.getStringExtra(WidgetActionKeys.EXTRA_MODE)
            ?: WidgetActionKeys.MODE_AMOUNT_LEFT
        launchNonce++
    }

    private suspend fun updateTargetWidget(widgetId: Int) {
        if (widgetId > 0) {
            updateCurrencyWidgetById(applicationContext, widgetId)
        } else {
            updateAllCurrencyWidgets(applicationContext)
        }
    }

    private fun copyToClipboard(text: String) {
        if (text.isBlank()) return
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("Converted currency", text))
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(this, "Copied $text", Toast.LENGTH_SHORT).show()
        }
    }
}

@Composable
private fun QuickInputOverlay(
    widgetId: Int,
    initialMode: String,
    launchNonce: Int,
    pair: PairState,
    recentCodes: List<String>,
    usdRates: Map<String, Double>,
    updatedAtMillis: Long,
    isFallback: Boolean,
    stateStore: WidgetStateStore,
    ratesRepo: RatesRepository,
    onUpdateWidget: suspend () -> Unit,
    onFlushPending: (String, ActiveSide) -> Unit,
    onShowToast: (String) -> Unit,
    onCopy: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var persistJob by remember { mutableStateOf<Job?>(null) }
    var pendingPersist by remember { mutableStateOf<Pair<String, ActiveSide>?>(null) }
    var isRefreshing by remember { mutableStateOf(false) }
    val launchedDirectlyInPicker = initialMode == WidgetActionKeys.MODE_PICK_FROM ||
        initialMode == WidgetActionKeys.MODE_PICK_TO
    var activeMode by remember(initialMode, launchNonce) { mutableStateOf(initialMode) }

    val leftInfo = CurrencyCatalog.find(pair.fromCode)
    val rightInfo = CurrencyCatalog.find(pair.toCode)

    val initialSide = when (initialMode) {
        WidgetActionKeys.MODE_AMOUNT_RIGHT -> ActiveSide.RIGHT
        WidgetActionKeys.MODE_AMOUNT_LEFT, WidgetActionKeys.MODE_AMOUNT -> ActiveSide.LEFT
        else -> pair.activeSide
    }

    var editingSide by remember(widgetId, initialMode, launchNonce) { mutableStateOf(initialSide) }
    var flipUnitRate by remember { mutableStateOf(false) }

    // Seed the initial TextFieldValue for whichever side the user tapped on the widget
    fun initialTextFor(side: ActiveSide): String {
        if (side == pair.activeSide) return pair.rawAmount
        val parsed = CurrencyFormatter.parseAmount(pair.rawAmount)
        val converted = if (pair.activeSide == ActiveSide.LEFT) {
            CurrencyFormatter.convert(parsed, leftInfo.code, rightInfo.code, usdRates)
        } else {
            CurrencyFormatter.convert(parsed, rightInfo.code, leftInfo.code, usdRates)
        }
        val targetInfo = if (side == ActiveSide.LEFT) leftInfo else rightInfo
        return converted?.let { CurrencyFormatter.formatEditableNumber(it, targetInfo) } ?: ""
    }

    var activeField by remember(widgetId, initialMode, launchNonce) {
        val text = initialTextFor(initialSide)
        mutableStateOf(
            TextFieldValue(
                text = text,
                selection = TextRange(0, text.length),
            ),
        )
    }

    val evaluatedAmount = AmountExpressionEvaluator.evaluate(activeField.text)
    val effectiveAmount = evaluatedAmount ?: BigDecimal.ZERO
    val hasExpression = AmountExpressionEvaluator.isExpression(activeField.text)

    val otherConverted = if (editingSide == ActiveSide.LEFT) {
        CurrencyFormatter.convert(effectiveAmount, leftInfo.code, rightInfo.code, usdRates)
    } else {
        CurrencyFormatter.convert(effectiveAmount, rightInfo.code, leftInfo.code, usdRates)
    }

    val leftFormattedCopy = if (editingSide == ActiveSide.LEFT) {
        CurrencyFormatter.formatConverted(effectiveAmount, leftInfo)
    } else {
        otherConverted?.let { CurrencyFormatter.formatConverted(it, leftInfo) } ?: ""
    }
    val rightFormattedCopy = if (editingSide == ActiveSide.RIGHT) {
        CurrencyFormatter.formatConverted(effectiveAmount, rightInfo)
    } else {
        otherConverted?.let { CurrencyFormatter.formatConverted(it, rightInfo) } ?: ""
    }

    val leftDisplayField = if (editingSide == ActiveSide.LEFT) {
        activeField
    } else {
        val text = otherConverted?.let { CurrencyFormatter.formatEditableNumber(it, leftInfo) } ?: ""
        TextFieldValue(text = text, selection = TextRange(text.length))
    }

    val rightDisplayField = if (editingSide == ActiveSide.RIGHT) {
        activeField
    } else {
        val text = otherConverted?.let { CurrencyFormatter.formatEditableNumber(it, rightInfo) } ?: ""
        TextFieldValue(text = text, selection = TextRange(text.length))
    }

    val unitRate = remember(leftInfo.code, rightInfo.code, editingSide, flipUnitRate, usdRates) {
        val leftFirst = (editingSide == ActiveSide.LEFT) xor flipUnitRate
        if (leftFirst) {
            CurrencyFormatter.formatUnitRate(leftInfo.code, rightInfo.code, usdRates)
        } else {
            CurrencyFormatter.formatUnitRate(rightInfo.code, leftInfo.code, usdRates)
        }
    }

    fun normalizedForWidget(rawExpr: String): String {
        val evaluated = AmountExpressionEvaluator.evaluate(rawExpr)
        return when {
            rawExpr.isBlank() -> ""
            AmountExpressionEvaluator.isExpression(rawExpr) && evaluated != null ->
                AmountExpressionEvaluator.formatEvaluatedPlain(evaluated)
            else -> CurrencyFormatter.sanitizeAmountInput(rawExpr)
        }
    }

    fun persistToWidget(rawExpr: String, side: ActiveSide, immediate: Boolean = false) {
        val toStore = normalizedForWidget(rawExpr)
        persistJob?.cancel()
        if (immediate) {
            pendingPersist = null
            persistJob = scope.launch {
                stateStore.setAmount(widgetId, toStore, activeSide = side)
                onUpdateWidget()
            }
        } else {
            pendingPersist = toStore to side
            persistJob = scope.launch {
                delay(150L)
                pendingPersist = null
                stateStore.setAmount(widgetId, toStore, activeSide = side)
                onUpdateWidget()
            }
        }
    }

    fun flushAndDismiss() {
        persistJob?.cancel()
        val pending = pendingPersist
        if (pending != null) {
            pendingPersist = null
            onFlushPending(pending.first, pending.second)
        }
        onDismiss()
    }

    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose {
            persistJob?.cancel()
            val pending = pendingPersist
            if (pending != null) {
                pendingPersist = null
                onFlushPending(pending.first, pending.second)
            }
        }
    }

    fun switchEditingSide(targetSide: ActiveSide) {
        if (editingSide == targetSide) return
        val seedText = if (targetSide == ActiveSide.LEFT) {
            leftDisplayField.text
        } else {
            rightDisplayField.text
        }
        editingSide = targetSide
        activeField = TextFieldValue(
            text = seedText,
            selection = TextRange(0, seedText.length),
        )
    }

    fun updateActiveText(next: TextFieldValue) {
        val sanitized = AmountExpressionEvaluator.sanitizeExpressionInput(next.text)
        val selection = if (sanitized == next.text) {
            TextRange(
                next.selection.start.coerceIn(0, sanitized.length),
                next.selection.end.coerceIn(0, sanitized.length),
            )
        } else {
            TextRange(sanitized.length)
        }
        val textChanged = sanitized != activeField.text
        activeField = next.copy(
            text = sanitized,
            selection = selection,
        )
        if (textChanged) {
            persistToWidget(sanitized, editingSide)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { flushAndDismiss() },
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            shadowElevation = 12.dp,
        ) {
            if (activeMode == WidgetActionKeys.MODE_PICK_FROM ||
                activeMode == WidgetActionKeys.MODE_PICK_TO
            ) {
                val pickingFrom = activeMode == WidgetActionKeys.MODE_PICK_FROM
                CurrencyPickerContent(
                    title = if (pickingFrom) "Left currency" else "Right currency",
                    selectedCode = if (pickingFrom) leftInfo.code else rightInfo.code,
                    recentCodes = recentCodes,
                    onSelect = { selected ->
                        scope.launch {
                            if (pickingFrom) {
                                stateStore.setFromCurrency(widgetId, selected.code)
                            } else {
                                stateStore.setToCurrency(widgetId, selected.code)
                            }
                            onUpdateWidget()
                            if (launchedDirectlyInPicker) {
                                onDismiss()
                            } else {
                                activeMode = if (editingSide == ActiveSide.LEFT) {
                                    WidgetActionKeys.MODE_AMOUNT_LEFT
                                } else {
                                    WidgetActionKeys.MODE_AMOUNT_RIGHT
                                }
                            }
                        }
                    },
                    onClose = {
                        if (launchedDirectlyInPicker) {
                            onDismiss()
                        } else {
                            activeMode = if (editingSide == ActiveSide.LEFT) {
                                WidgetActionKeys.MODE_AMOUNT_LEFT
                            } else {
                                WidgetActionKeys.MODE_AMOUNT_RIGHT
                            }
                        }
                    },
                    modifier = Modifier
                        .padding(16.dp)
                        .heightIn(max = 440.dp),
                )
            } else {
                BidirectionalAmountSheetContent(
                    leftInfo = leftInfo,
                    rightInfo = rightInfo,
                    editingSide = editingSide,
                    leftField = leftDisplayField,
                    rightField = rightDisplayField,
                    hasExpression = hasExpression,
                    evaluatedPreview = if (hasExpression && evaluatedAmount != null) {
                        val activeInfo = if (editingSide == ActiveSide.LEFT) leftInfo else rightInfo
                        "= ${CurrencyFormatter.formatConverted(evaluatedAmount, activeInfo)}"
                    } else {
                        null
                    },
                    unitRate = unitRate,
                    statusText = CurrencyFormatter.formatRelativeTime(
                        updatedAtMillis = updatedAtMillis,
                        isFallback = isFallback,
                    ),
                    isRefreshing = isRefreshing,
                    focusTriggerKey = launchNonce,
                    onRefreshRates = {
                        if (!isRefreshing) {
                            scope.launch {
                                isRefreshing = true
                                val outcome = ratesRepo.refresh(force = true)
                                when (outcome) {
                                    is RefreshOutcome.Updated -> {
                                        onUpdateWidget()
                                        onShowToast("Exchange rates updated")
                                    }
                                    is RefreshOutcome.SkippedFresh -> {
                                        onShowToast("Rates are up to date")
                                    }
                                    is RefreshOutcome.Failed -> {
                                        onShowToast("Offline — using cached rates")
                                    }
                                }
                                isRefreshing = false
                            }
                        }
                    },
                    onFocusSide = { side -> switchEditingSide(side) },
                    onFieldChange = { side, next ->
                        if (editingSide != side) {
                            editingSide = side
                        }
                        updateActiveText(next)
                    },
                    onClearActive = {
                        activeField = TextFieldValue("")
                        persistToWidget("", editingSide, immediate = true)
                    },
                    onInsertMathToken = { token ->
                        val next = AmountExpressionEvaluator.appendToken(activeField.text, token)
                        activeField = TextFieldValue(text = next, selection = TextRange(next.length))
                        persistToWidget(next, editingSide)
                    },
                    onCommitExpression = {
                        val evaluated = AmountExpressionEvaluator.evaluate(activeField.text)
                        if (evaluated != null) {
                            val plain = AmountExpressionEvaluator.formatEvaluatedPlain(evaluated)
                            activeField = TextFieldValue(text = plain, selection = TextRange(plain.length))
                            persistToWidget(plain, editingSide, immediate = true)
                        }
                    },
                    onPickLeft = {
                        persistJob?.cancel()
                        pendingPersist?.let {
                            pendingPersist = null
                            onFlushPending(it.first, it.second)
                        }
                        activeMode = WidgetActionKeys.MODE_PICK_FROM
                    },
                    onPickRight = {
                        persistJob?.cancel()
                        pendingPersist?.let {
                            pendingPersist = null
                            onFlushPending(it.first, it.second)
                        }
                        activeMode = WidgetActionKeys.MODE_PICK_TO
                    },
                    onSwap = {
                        persistJob?.cancel()
                        pendingPersist = null
                        val toStore = normalizedForWidget(activeField.text)
                        scope.launch {
                            stateStore.setAmount(widgetId, toStore, activeSide = editingSide)
                            stateStore.swap(widgetId)
                            onUpdateWidget()
                        }
                    },
                    onToggleUnitRate = { flipUnitRate = !flipUnitRate },
                    onCopyLeft = { onCopy(leftFormattedCopy) },
                    onCopyRight = { onCopy(rightFormattedCopy) },
                    onDone = { flushAndDismiss() },
                )
            }
        }
    }
}

@Composable
private fun BidirectionalAmountSheetContent(
    leftInfo: CurrencyInfo,
    rightInfo: CurrencyInfo,
    editingSide: ActiveSide,
    leftField: TextFieldValue,
    rightField: TextFieldValue,
    hasExpression: Boolean,
    evaluatedPreview: String?,
    unitRate: String?,
    statusText: String,
    isRefreshing: Boolean,
    focusTriggerKey: Int,
    onRefreshRates: () -> Unit,
    onFocusSide: (ActiveSide) -> Unit,
    onFieldChange: (ActiveSide, TextFieldValue) -> Unit,
    onClearActive: () -> Unit,
    onInsertMathToken: (String) -> Unit,
    onCommitExpression: () -> Unit,
    onPickLeft: () -> Unit,
    onPickRight: () -> Unit,
    onSwap: () -> Unit,
    onToggleUnitRate: () -> Unit,
    onCopyLeft: () -> Unit,
    onCopyRight: () -> Unit,
    onDone: () -> Unit,
) {
    val leftFocus = remember { FocusRequester() }
    val rightFocus = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(focusTriggerKey) {
        if (editingSide == ActiveSide.LEFT) {
            leftFocus.requestFocus()
        } else {
            rightFocus.requestFocus()
        }
        keyboardController?.show()
    }

    val leftActive = editingSide == ActiveSide.LEFT
    val leftBg = if (leftActive) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer
    val leftFg = if (leftActive) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onPrimaryContainer
    val rightBg = if (leftActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer
    val rightFg = if (leftActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
    ) {
        SheetCurrencyCard(
            info = leftInfo,
            field = leftField,
            isActive = leftActive,
            evaluatedPreview = if (leftActive) evaluatedPreview else null,
            containerColor = leftBg,
            contentColor = leftFg,
            focusRequester = leftFocus,
            onFocused = { onFocusSide(ActiveSide.LEFT) },
            onValueChange = { onFieldChange(ActiveSide.LEFT, it) },
            onClear = onClearActive,
            onPickCurrency = onPickLeft,
            onCopy = onCopyLeft,
            onDone = {
                keyboardController?.hide()
                onDone()
            },
        )

        // Middle unit rate (tap to flip) + Swap button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = unitRate ?: statusText,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onToggleUnitRate),
            )
            Spacer(modifier = Modifier.width(8.dp))
            FilledTonalIconButton(
                onClick = onSwap,
                shape = CircleShape,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier.size(38.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_swap_vert),
                    contentDescription = stringResource(R.string.cd_swap_currencies),
                    modifier = Modifier.size(19.dp),
                )
            }
        }

        SheetCurrencyCard(
            info = rightInfo,
            field = rightField,
            isActive = !leftActive,
            evaluatedPreview = if (!leftActive) evaluatedPreview else null,
            containerColor = rightBg,
            contentColor = rightFg,
            focusRequester = rightFocus,
            onFocused = { onFocusSide(ActiveSide.RIGHT) },
            onValueChange = { onFieldChange(ActiveSide.RIGHT, it) },
            onClear = onClearActive,
            onPickCurrency = onPickRight,
            onCopy = onCopyRight,
            onDone = {
                keyboardController?.hide()
                onDone()
            },
        )

        Spacer(modifier = Modifier.height(10.dp))

        MathOperatorBar(
            hasExpression = hasExpression,
            onInsertToken = onInsertMathToken,
            onEvaluateCommit = onCommitExpression,
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable(enabled = !isRefreshing, onClick = onRefreshRates)
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isRefreshing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                    )
                } else {
                    Icon(
                        painter = painterResource(R.drawable.ic_refresh),
                        contentDescription = stringResource(R.string.cd_refresh_rates),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp),
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isRefreshing) "Refreshing rates…" else statusText,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Button(
                onClick = {
                    keyboardController?.hide()
                    onDone()
                },
                shape = RoundedCornerShape(20.dp),
            ) {
                Text("Done")
            }
        }
    }
}

@Composable
private fun SheetCurrencyCard(
    info: CurrencyInfo,
    field: TextFieldValue,
    isActive: Boolean,
    evaluatedPreview: String?,
    containerColor: Color,
    contentColor: Color,
    focusRequester: FocusRequester,
    onFocused: () -> Unit,
    onValueChange: (TextFieldValue) -> Unit,
    onClear: () -> Unit,
    onPickCurrency: () -> Unit,
    onCopy: () -> Unit,
    onDone: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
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
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val pillColor = if (containerColor.luminance() > 0.5f) {
                    Color.White.copy(alpha = 0.55f)
                } else {
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
                }
                val amountSp = CurrencyFormatter.adaptiveFontSp(
                    textLength = field.text.length,
                    maxSp = 28f,
                    minSp = 17f,
                    shrinkStartChars = 7,
                    stepChars = 2,
                    stepSp = 2.5f,
                ).sp
                val symbolSp = CurrencyFormatter.adaptiveFontSp(
                    textLength = field.text.length,
                    maxSp = 22f,
                    minSp = 15f,
                    shrinkStartChars = 7,
                    stepChars = 2,
                    stepSp = 2f,
                ).sp

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = pillColor,
                    modifier = Modifier.clickable(onClick = onPickCurrency),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(text = info.flag, fontSize = 18.sp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = info.code,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = contentColor,
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Icon(
                            painter = painterResource(R.drawable.ic_chevron_down),
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Text(
                    text = info.symbol,
                    style = MaterialTheme.typography.headlineSmall.copy(fontSize = symbolSp),
                    color = contentColor.copy(alpha = 0.72f),
                )
                Spacer(modifier = Modifier.width(4.dp))

                BasicTextField(
                    value = field,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.headlineMedium.copy(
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
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontSize = amountSp,
                                    color = contentColor.copy(alpha = 0.38f),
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
                            tint = contentColor,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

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
            }

            if (evaluatedPreview != null) {
                Text(
                    text = evaluatedPreview,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor.copy(alpha = 0.78f),
                    modifier = Modifier.padding(top = 4.dp, start = 4.dp),
                )
            }
        }
    }
}
