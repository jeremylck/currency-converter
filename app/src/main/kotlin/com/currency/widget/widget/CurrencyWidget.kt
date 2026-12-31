package com.currency.widget.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import com.currency.widget.R
import com.currency.widget.data.ActiveSide
import com.currency.widget.data.PairState
import com.currency.widget.data.RatesRepository
import com.currency.widget.data.RatesSnapshot
import com.currency.widget.data.WidgetStateStore
import com.currency.widget.domain.AmountExpressionEvaluator
import com.currency.widget.domain.CurrencyCatalog
import com.currency.widget.domain.CurrencyFormatter
import com.currency.widget.domain.CurrencyInfo
import java.math.BigDecimal

open class CurrencyWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val stateStore = WidgetStateStore.getInstance(context)
        val ratesRepo = RatesRepository.getInstance(context)

        val initialPair = stateStore.getWidgetState(appWidgetId)
        val initialRates = ratesRepo.getSnapshot()

        provideContent {
            val pair by stateStore.observeWidgetState(appWidgetId)
                .collectAsState(initial = initialPair)
            val rates by ratesRepo.snapshotFlow
                .collectAsState(initial = initialRates)

            GlanceTheme {
                WidgetContent(
                    widgetId = appWidgetId,
                    pair = pair,
                    rates = rates,
                )
            }
        }
    }
}

class CurrencyDetailedWidget : CurrencyWidget()

suspend fun updateAllCurrencyWidgets(context: Context) {
    CurrencyWidget().updateAll(context)
    CurrencyDetailedWidget().updateAll(context)
}

suspend fun updateCurrencyWidgetById(context: Context, appWidgetId: Int) {
    val updated = runCatching {
        val gid = GlanceAppWidgetManager(context).getGlanceIdBy(appWidgetId)
        val provider = AppWidgetManager.getInstance(context).getAppWidgetInfo(appWidgetId)?.provider
        if (provider?.className == CurrencyWidgetDetailedReceiver::class.java.name) {
            CurrencyDetailedWidget().update(context, gid)
        } else {
            CurrencyWidget().update(context, gid)
        }
    }.isSuccess
    if (!updated) {
        updateAllCurrencyWidgets(context)
    }
}

@Composable
private fun WidgetContent(
    widgetId: Int,
    pair: PairState,
    rates: RatesSnapshot,
) {
    val size = LocalSize.current
    val context = LocalContext.current
    val fontScale = context.resources.configuration.fontScale
    val widgetWidthDp = size.width.value
    val widgetHeightDp = size.height.value
    val leftInfo = CurrencyCatalog.find(pair.fromCode)
    val rightInfo = CurrencyCatalog.find(pair.toCode)
    val leftActive = pair.activeSide == ActiveSide.LEFT

    val parsedAmount = AmountExpressionEvaluator.evaluate(pair.rawAmount)
        ?: CurrencyFormatter.parseAmount(pair.rawAmount)
    val convertedValue = if (leftActive) {
        CurrencyFormatter.convert(
            amount = parsedAmount,
            fromCode = leftInfo.code,
            toCode = rightInfo.code,
            usdRates = rates.rates,
        )
    } else {
        CurrencyFormatter.convert(
            amount = parsedAmount,
            fromCode = rightInfo.code,
            toCode = leftInfo.code,
            usdRates = rates.rates,
        )
    }

    val isNarrow2Col = size.width < 180.dp
    val is1RowShort = size.height < 135.dp
    val isTall = size.height >= 200.dp

    fun formatSides(compact: Boolean, threshold: BigDecimal): Pair<String, String> {
        return if (leftActive) {
            val leftText = CurrencyFormatter.formatInputForWidget(
                rawAmount = pair.rawAmount,
                currency = leftInfo,
                compact = compact,
                compactThreshold = threshold,
            )
            val rightText = convertedValue?.let {
                CurrencyFormatter.formatConverted(
                    value = it,
                    currency = rightInfo,
                    compact = compact,
                    compactThreshold = threshold,
                )
            } ?: "--"
            leftText to rightText
        } else {
            val leftText = convertedValue?.let {
                CurrencyFormatter.formatConverted(
                    value = it,
                    currency = leftInfo,
                    compact = compact,
                    compactThreshold = threshold,
                )
            } ?: "--"
            val rightText = CurrencyFormatter.formatInputForWidget(
                rawAmount = pair.rawAmount,
                currency = rightInfo,
                compact = compact,
                compactThreshold = threshold,
            )
            leftText to rightText
        }
    }

    val unitRate = if (leftActive) {
        CurrencyFormatter.formatUnitRate(leftInfo.code, rightInfo.code, rates.rates)
    } else {
        CurrencyFormatter.formatUnitRate(rightInfo.code, leftInfo.code, rates.rates)
    }

    when {
        isNarrow2Col && is1RowShort -> {
            val (leftDisplay, rightDisplay) = formatSides(compact = true, threshold = BigDecimal("1000000"))
            Compact2x1Layout(
                context = context,
                widgetId = widgetId,
                widgetWidthDp = widgetWidthDp,
                fontScale = fontScale,
                leftInfo = leftInfo,
                rightInfo = rightInfo,
                leftDisplay = leftDisplay,
                rightDisplay = rightDisplay,
                leftActive = leftActive,
            )
        }
        isNarrow2Col -> {
            val (leftDisplay, rightDisplay) = formatSides(compact = true, threshold = BigDecimal("100000000"))
            Compact2x2Layout(
                context = context,
                widgetId = widgetId,
                widgetWidthDp = widgetWidthDp,
                fontScale = fontScale,
                leftInfo = leftInfo,
                rightInfo = rightInfo,
                leftDisplay = leftDisplay,
                rightDisplay = rightDisplay,
                leftActive = leftActive,
                shortStatus = CurrencyFormatter.formatSyncTime(
                    updatedAtMillis = rates.updatedAtMillis,
                    isFallback = rates.isFallback,
                    short = true,
                ),
            )
        }
        is1RowShort -> {
            val isWide4Col = size.width >= 270.dp
            val threshold = if (isWide4Col) BigDecimal("1000000000") else BigDecimal("100000000")
            val (leftDisplay, rightDisplay) = formatSides(compact = true, threshold = threshold)
            WideStrip1RowLayout(
                context = context,
                widgetId = widgetId,
                widgetWidthDp = widgetWidthDp,
                widgetHeightDp = widgetHeightDp,
                fontScale = fontScale,
                leftInfo = leftInfo,
                rightInfo = rightInfo,
                leftDisplay = leftDisplay,
                rightDisplay = rightDisplay,
                leftActive = leftActive,
                isWide4Col = isWide4Col,
            )
        }
        isTall -> {
            val (leftDisplay, rightDisplay) = formatSides(compact = false, threshold = BigDecimal("1000000000"))
            ExpandedStackedLayout(
                context = context,
                widgetId = widgetId,
                widgetWidthDp = widgetWidthDp,
                fontScale = fontScale,
                leftInfo = leftInfo,
                rightInfo = rightInfo,
                leftDisplay = leftDisplay,
                rightDisplay = rightDisplay,
                leftActive = leftActive,
                unitRate = unitRate,
                statusText = CurrencyFormatter.formatSyncTime(
                    updatedAtMillis = rates.updatedAtMillis,
                    isFallback = rates.isFallback,
                    short = false,
                ),
            )
        }
        else -> {
            val (leftDisplay, rightDisplay) = formatSides(compact = false, threshold = BigDecimal("1000000000"))
            WideSplitLayout(
                context = context,
                widgetId = widgetId,
                widgetWidthDp = widgetWidthDp,
                fontScale = fontScale,
                leftInfo = leftInfo,
                rightInfo = rightInfo,
                leftDisplay = leftDisplay,
                rightDisplay = rightDisplay,
                leftActive = leftActive,
                showFooter = size.height >= 145.dp,
                unitRate = unitRate,
                statusText = CurrencyFormatter.formatSyncTime(
                    updatedAtMillis = rates.updatedAtMillis,
                    isFallback = rates.isFallback,
                    short = false,
                ),
            )
        }
    }
}

@Composable
private fun Compact2x1Layout(
    context: Context,
    widgetId: Int,
    widgetWidthDp: Float,
    fontScale: Float,
    leftInfo: CurrencyInfo,
    rightInfo: CurrencyInfo,
    leftDisplay: String,
    rightDisplay: String,
    leftActive: Boolean,
) {
    val leftBg = if (leftActive) GlanceTheme.colors.secondaryContainer else GlanceTheme.colors.primaryContainer
    val leftFg = if (leftActive) GlanceTheme.colors.onSecondaryContainer else GlanceTheme.colors.onPrimaryContainer
    val rightBg = if (leftActive) GlanceTheme.colors.primaryContainer else GlanceTheme.colors.secondaryContainer
    val rightFg = if (leftActive) GlanceTheme.colors.onPrimaryContainer else GlanceTheme.colors.onSecondaryContainer

    Row(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(28.dp)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val equalsWidthDp = 12f
        val availableTextDp = (((widgetWidthDp - 24f - equalsWidthDp) / 2f) - 12f - 2f).coerceAtLeast(32f)
        val leftText = "${leftInfo.flag} $leftDisplay"
        val rightText = "${rightInfo.flag} $rightDisplay"
        val leftSp = CurrencyFormatter.fitFontSp(
            text = leftText,
            availableWidthDp = availableTextDp,
            maxSp = 13f,
            minSp = 8.5f,
            fontScale = fontScale,
        ).sp
        val rightSp = CurrencyFormatter.fitFontSp(
            text = rightText,
            availableWidthDp = availableTextDp,
            maxSp = 13f,
            minSp = 8.5f,
            fontScale = fontScale,
        ).sp

        Box(
            modifier = GlanceModifier
                .defaultWeight()
                .fillMaxHeight()
                .background(leftBg)
                .cornerRadius(16.dp)
                .padding(horizontal = 6.dp)
                .clickable(
                    actionStartActivity(
                        buildOverlayIntent(context, widgetId, WidgetActionKeys.MODE_AMOUNT_LEFT),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = leftText,
                style = TextStyle(
                    color = leftFg,
                    fontSize = leftSp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
        }

        Box(
            modifier = GlanceModifier.width(equalsWidthDp.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "=",
                style = TextStyle(
                    color = GlanceTheme.colors.onSurfaceVariant,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
        }

        Box(
            modifier = GlanceModifier
                .defaultWeight()
                .fillMaxHeight()
                .background(rightBg)
                .cornerRadius(16.dp)
                .padding(horizontal = 6.dp)
                .clickable(
                    actionStartActivity(
                        buildOverlayIntent(context, widgetId, WidgetActionKeys.MODE_AMOUNT_RIGHT),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = rightText,
                style = TextStyle(
                    color = rightFg,
                    fontSize = rightSp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun WideStrip1RowLayout(
    context: Context,
    widgetId: Int,
    widgetWidthDp: Float,
    widgetHeightDp: Float,
    fontScale: Float,
    leftInfo: CurrencyInfo,
    rightInfo: CurrencyInfo,
    leftDisplay: String,
    rightDisplay: String,
    leftActive: Boolean,
    isWide4Col: Boolean,
) {
    val maxSp = if (isWide4Col) 22f else 18f
    val outerPadDp = 12f
    val effectiveMaxSp = maxSp.coerceAtMost(((widgetHeightDp - (outerPadDp * 2f) - 24f) * 0.45f).coerceAtLeast(13f))
    val minSp = 9.5f
    val pillHorizontalPadDp = 10f
    val pillHorizontalPad = pillHorizontalPadDp.dp
    val labelSp = if (isWide4Col) 12.sp else 11.sp
    val centerEqualsDp = if (isWide4Col) 16f else 14f

    val availableTextDp = (
        ((widgetWidthDp - (outerPadDp * 2f) - centerEqualsDp) / 2f) - (pillHorizontalPadDp * 2f) - 4f
    ).coerceAtLeast(40f)

    val leftSp = CurrencyFormatter.fitFontSp(
        text = leftDisplay,
        availableWidthDp = availableTextDp,
        maxSp = effectiveMaxSp,
        minSp = minSp,
        fontScale = fontScale,
    ).sp
    val rightSp = CurrencyFormatter.fitFontSp(
        text = rightDisplay,
        availableWidthDp = availableTextDp,
        maxSp = effectiveMaxSp,
        minSp = minSp,
        fontScale = fontScale,
    ).sp

    val leftBg = if (leftActive) GlanceTheme.colors.secondaryContainer else GlanceTheme.colors.primaryContainer
    val leftFg = if (leftActive) GlanceTheme.colors.onSecondaryContainer else GlanceTheme.colors.onPrimaryContainer
    val rightBg = if (leftActive) GlanceTheme.colors.primaryContainer else GlanceTheme.colors.secondaryContainer
    val rightFg = if (leftActive) GlanceTheme.colors.onPrimaryContainer else GlanceTheme.colors.onSecondaryContainer

    Row(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(28.dp)
            .padding(outerPadDp.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Left card: centered currency label + full-width number (tap to edit left)
        Column(
            modifier = GlanceModifier
                .defaultWeight()
                .fillMaxHeight()
                .background(leftBg)
                .cornerRadius(16.dp)
                .padding(horizontal = pillHorizontalPad, vertical = 4.dp)
                .clickable(
                    actionStartActivity(
                        buildOverlayIntent(context, widgetId, WidgetActionKeys.MODE_AMOUNT_LEFT),
                    ),
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${leftInfo.flag} ${leftInfo.code} ▾",
                style = TextStyle(
                    color = leftFg,
                    fontSize = labelSp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
                modifier = GlanceModifier
                    .padding(vertical = 1.dp)
                    .clickable(
                        actionStartActivity(
                            buildOverlayIntent(context, widgetId, WidgetActionKeys.MODE_PICK_FROM),
                        ),
                    ),
            )
            Spacer(modifier = GlanceModifier.height(2.dp))
            Text(
                text = leftDisplay,
                style = TextStyle(
                    color = leftFg,
                    fontSize = leftSp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
        }

        Box(
            modifier = GlanceModifier.width(centerEqualsDp.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "=",
                style = TextStyle(
                    color = GlanceTheme.colors.onSurfaceVariant,
                    fontSize = if (isWide4Col) 15.sp else 13.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
        }

        // Right card: centered currency label + full-width number (tap to edit right)
        Column(
            modifier = GlanceModifier
                .defaultWeight()
                .fillMaxHeight()
                .background(rightBg)
                .cornerRadius(16.dp)
                .padding(horizontal = pillHorizontalPad, vertical = 4.dp)
                .clickable(
                    actionStartActivity(
                        buildOverlayIntent(context, widgetId, WidgetActionKeys.MODE_AMOUNT_RIGHT),
                    ),
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${rightInfo.flag} ${rightInfo.code} ▾",
                style = TextStyle(
                    color = rightFg,
                    fontSize = labelSp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
                modifier = GlanceModifier
                    .padding(vertical = 1.dp)
                    .clickable(
                        actionStartActivity(
                            buildOverlayIntent(context, widgetId, WidgetActionKeys.MODE_PICK_TO),
                        ),
                    ),
            )
            Spacer(modifier = GlanceModifier.height(2.dp))
            Text(
                text = rightDisplay,
                style = TextStyle(
                    color = rightFg,
                    fontSize = rightSp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun Compact2x2Layout(
    context: Context,
    widgetId: Int,
    widgetWidthDp: Float,
    fontScale: Float,
    leftInfo: CurrencyInfo,
    rightInfo: CurrencyInfo,
    leftDisplay: String,
    rightDisplay: String,
    leftActive: Boolean,
    shortStatus: String,
) {
    val availableTextDp = (widgetWidthDp - 24f - 20f - 62f).coerceAtLeast(48f)
    val topBg = if (leftActive) GlanceTheme.colors.secondaryContainer else GlanceTheme.colors.primaryContainer
    val topFg = if (leftActive) GlanceTheme.colors.onSecondaryContainer else GlanceTheme.colors.onPrimaryContainer
    val bottomBg = if (leftActive) GlanceTheme.colors.primaryContainer else GlanceTheme.colors.secondaryContainer
    val bottomFg = if (leftActive) GlanceTheme.colors.onPrimaryContainer else GlanceTheme.colors.onSecondaryContainer

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(28.dp)
            .padding(12.dp),
    ) {
        // Top tonal card
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .defaultWeight()
                .background(topBg)
                .cornerRadius(16.dp)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${leftInfo.flag} ${leftInfo.code}",
                style = TextStyle(
                    color = topFg,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
                modifier = GlanceModifier
                    .padding(vertical = 4.dp)
                    .clickable(
                        actionStartActivity(
                            buildOverlayIntent(context, widgetId, WidgetActionKeys.MODE_PICK_FROM),
                        ),
                    ),
            )
            Spacer(modifier = GlanceModifier.width(6.dp))
            Box(
                modifier = GlanceModifier
                    .defaultWeight()
                    .fillMaxHeight()
                    .clickable(
                        actionStartActivity(
                            buildOverlayIntent(context, widgetId, WidgetActionKeys.MODE_AMOUNT_LEFT),
                        ),
                    ),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Text(
                    text = leftDisplay,
                    style = TextStyle(
                        color = topFg,
                        fontSize = CurrencyFormatter.fitFontSp(
                            text = leftDisplay,
                            availableWidthDp = availableTextDp,
                            maxSp = 16f,
                            minSp = 9.5f,
                            fontScale = fontScale,
                        ).sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.End,
                    ),
                    maxLines = 1,
                )
            }
        }

        Box(
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "=",
                style = TextStyle(
                    color = GlanceTheme.colors.onSurfaceVariant,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
        }

        // Bottom tonal card
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .defaultWeight()
                .background(bottomBg)
                .cornerRadius(16.dp)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${rightInfo.flag} ${rightInfo.code}",
                style = TextStyle(
                    color = bottomFg,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
                modifier = GlanceModifier
                    .padding(vertical = 4.dp)
                    .clickable(
                        actionStartActivity(
                            buildOverlayIntent(context, widgetId, WidgetActionKeys.MODE_PICK_TO),
                        ),
                    ),
            )
            Spacer(modifier = GlanceModifier.width(6.dp))
            Box(
                modifier = GlanceModifier
                    .defaultWeight()
                    .fillMaxHeight()
                    .clickable(
                        actionStartActivity(
                            buildOverlayIntent(context, widgetId, WidgetActionKeys.MODE_AMOUNT_RIGHT),
                        ),
                    ),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Text(
                    text = rightDisplay,
                    style = TextStyle(
                        color = bottomFg,
                        fontSize = CurrencyFormatter.fitFontSp(
                            text = rightDisplay,
                            availableWidthDp = availableTextDp,
                            maxSp = 16f,
                            minSp = 9.5f,
                            fontScale = fontScale,
                        ).sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.End,
                    ),
                    maxLines = 1,
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(5.dp))

        // Compact footer refresh row
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp)
                .clickable(actionRunCallback<RefreshRatesAction>()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_refresh),
                contentDescription = context.getString(R.string.cd_refresh_rates),
                colorFilter = ColorFilter.tint(GlanceTheme.colors.onSurfaceVariant),
                modifier = GlanceModifier.size(11.dp),
            )
            Spacer(modifier = GlanceModifier.width(4.dp))
            Text(
                text = shortStatus,
                style = TextStyle(
                    color = GlanceTheme.colors.onSurfaceVariant,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun WideSplitLayout(
    context: Context,
    widgetId: Int,
    widgetWidthDp: Float,
    fontScale: Float,
    leftInfo: CurrencyInfo,
    rightInfo: CurrencyInfo,
    leftDisplay: String,
    rightDisplay: String,
    leftActive: Boolean,
    showFooter: Boolean,
    unitRate: String?,
    statusText: String,
) {
    val centerEqualsDp = 16f
    val availableTextDp = (((widgetWidthDp - 24f - centerEqualsDp) / 2f) - 24f - 4f).coerceAtLeast(62f)
    val leftBg = if (leftActive) GlanceTheme.colors.secondaryContainer else GlanceTheme.colors.primaryContainer
    val leftFg = if (leftActive) GlanceTheme.colors.onSecondaryContainer else GlanceTheme.colors.onPrimaryContainer
    val rightBg = if (leftActive) GlanceTheme.colors.primaryContainer else GlanceTheme.colors.secondaryContainer
    val rightFg = if (leftActive) GlanceTheme.colors.onPrimaryContainer else GlanceTheme.colors.onSecondaryContainer

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(28.dp)
            .padding(12.dp),
    ) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .defaultWeight(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Left card
            Column(
                modifier = GlanceModifier
                    .defaultWeight()
                    .fillMaxHeight()
                    .background(leftBg)
                    .cornerRadius(16.dp)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .clickable(
                        actionStartActivity(
                            buildOverlayIntent(context, widgetId, WidgetActionKeys.MODE_AMOUNT_LEFT),
                        ),
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${leftInfo.flag} ${leftInfo.code} ▾",
                    style = TextStyle(
                        color = leftFg,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                    modifier = GlanceModifier
                        .padding(vertical = 2.dp)
                        .clickable(
                            actionStartActivity(
                                buildOverlayIntent(context, widgetId, WidgetActionKeys.MODE_PICK_FROM),
                            ),
                        ),
                )
                Spacer(modifier = GlanceModifier.height(2.dp))
                Text(
                    text = leftDisplay,
                    style = TextStyle(
                        color = leftFg,
                        fontSize = CurrencyFormatter.fitFontSp(
                            text = leftDisplay,
                            availableWidthDp = availableTextDp,
                            maxSp = 24f,
                            minSp = 10f,
                            fontScale = fontScale,
                        ).sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
            }

            Box(
                modifier = GlanceModifier.width(centerEqualsDp.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "=",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
            }

            // Right card
            Column(
                modifier = GlanceModifier
                    .defaultWeight()
                    .fillMaxHeight()
                    .background(rightBg)
                    .cornerRadius(16.dp)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .clickable(
                        actionStartActivity(
                            buildOverlayIntent(context, widgetId, WidgetActionKeys.MODE_AMOUNT_RIGHT),
                        ),
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${rightInfo.flag} ${rightInfo.code} ▾",
                    style = TextStyle(
                        color = rightFg,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                    modifier = GlanceModifier
                        .padding(vertical = 2.dp)
                        .clickable(
                            actionStartActivity(
                                buildOverlayIntent(context, widgetId, WidgetActionKeys.MODE_PICK_TO),
                            ),
                        ),
                )
                Spacer(modifier = GlanceModifier.height(2.dp))
                Text(
                    text = rightDisplay,
                    style = TextStyle(
                        color = rightFg,
                        fontSize = CurrencyFormatter.fitFontSp(
                            text = rightDisplay,
                            availableWidthDp = availableTextDp,
                            maxSp = 24f,
                            minSp = 10f,
                            fontScale = fontScale,
                        ).sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
            }
        }

        if (showFooter) {
            Spacer(modifier = GlanceModifier.height(6.dp))
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .clickable(actionRunCallback<RefreshRatesAction>()),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_refresh),
                        contentDescription = context.getString(R.string.cd_refresh_rates),
                        colorFilter = ColorFilter.tint(GlanceTheme.colors.onSurfaceVariant),
                        modifier = GlanceModifier.size(12.dp),
                    )
                    Spacer(modifier = GlanceModifier.width(4.dp))
                    Text(
                        text = statusText,
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 11.sp,
                        ),
                        maxLines = 1,
                    )
                }

                if (unitRate != null) {
                    Text(
                        text = unitRate,
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpandedStackedLayout(
    context: Context,
    widgetId: Int,
    widgetWidthDp: Float,
    fontScale: Float,
    leftInfo: CurrencyInfo,
    rightInfo: CurrencyInfo,
    leftDisplay: String,
    rightDisplay: String,
    leftActive: Boolean,
    unitRate: String?,
    statusText: String,
) {
    val availableTextDp = (widgetWidthDp - 24f - 28f - 106f).coerceAtLeast(80f)
    val topBg = if (leftActive) GlanceTheme.colors.secondaryContainer else GlanceTheme.colors.primaryContainer
    val topFg = if (leftActive) GlanceTheme.colors.onSecondaryContainer else GlanceTheme.colors.onPrimaryContainer
    val bottomBg = if (leftActive) GlanceTheme.colors.primaryContainer else GlanceTheme.colors.secondaryContainer
    val bottomFg = if (leftActive) GlanceTheme.colors.onPrimaryContainer else GlanceTheme.colors.onSecondaryContainer

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(28.dp)
            .padding(12.dp),
    ) {
        // Top card
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .defaultWeight()
                .background(topBg)
                .cornerRadius(16.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = GlanceModifier
                    .clickable(
                        actionStartActivity(
                            buildOverlayIntent(context, widgetId, WidgetActionKeys.MODE_PICK_FROM),
                        ),
                    ),
            ) {
                Text(
                    text = "${leftInfo.flag} ${leftInfo.code} ▾",
                    style = TextStyle(
                        color = topFg,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
                Text(
                    text = leftInfo.name,
                    style = TextStyle(
                        color = topFg,
                        fontSize = 11.sp,
                    ),
                    maxLines = 1,
                )
            }
            Spacer(modifier = GlanceModifier.width(10.dp))
            Box(
                modifier = GlanceModifier
                    .defaultWeight()
                    .fillMaxHeight()
                    .clickable(
                        actionStartActivity(
                            buildOverlayIntent(context, widgetId, WidgetActionKeys.MODE_AMOUNT_LEFT),
                        ),
                    ),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Text(
                    text = leftDisplay,
                    style = TextStyle(
                        color = topFg,
                        fontSize = CurrencyFormatter.fitFontSp(
                            text = leftDisplay,
                            availableWidthDp = availableTextDp,
                            maxSp = 24f,
                            minSp = 12f,
                            fontScale = fontScale,
                        ).sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.End,
                    ),
                    maxLines = 1,
                )
            }
        }

        Box(
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(18.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "=",
                style = TextStyle(
                    color = GlanceTheme.colors.onSurfaceVariant,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
        }

        // Bottom card
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .defaultWeight()
                .background(bottomBg)
                .cornerRadius(16.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = GlanceModifier
                    .clickable(
                        actionStartActivity(
                            buildOverlayIntent(context, widgetId, WidgetActionKeys.MODE_PICK_TO),
                        ),
                    ),
            ) {
                Text(
                    text = "${rightInfo.flag} ${rightInfo.code} ▾",
                    style = TextStyle(
                        color = bottomFg,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
                Text(
                    text = rightInfo.name,
                    style = TextStyle(
                        color = bottomFg,
                        fontSize = 11.sp,
                    ),
                    maxLines = 1,
                )
            }
            Spacer(modifier = GlanceModifier.width(10.dp))
            Box(
                modifier = GlanceModifier
                    .defaultWeight()
                    .fillMaxHeight()
                    .clickable(
                        actionStartActivity(
                            buildOverlayIntent(context, widgetId, WidgetActionKeys.MODE_AMOUNT_RIGHT),
                        ),
                    ),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Text(
                    text = rightDisplay,
                    style = TextStyle(
                        color = bottomFg,
                        fontSize = CurrencyFormatter.fitFontSp(
                            text = rightDisplay,
                            availableWidthDp = availableTextDp,
                            maxSp = 24f,
                            minSp = 12f,
                            fontScale = fontScale,
                        ).sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.End,
                    ),
                    maxLines = 1,
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(8.dp))

        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = GlanceModifier
                    .defaultWeight()
                    .clickable(actionRunCallback<RefreshRatesAction>()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_refresh),
                    contentDescription = context.getString(R.string.cd_refresh_rates),
                    colorFilter = ColorFilter.tint(GlanceTheme.colors.onSurfaceVariant),
                    modifier = GlanceModifier.size(13.dp),
                )
                Spacer(modifier = GlanceModifier.width(4.dp))
                Text(
                    text = statusText,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 11.sp,
                    ),
                    maxLines = 1,
                )
            }

            if (unitRate != null) {
                Text(
                    text = unitRate,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}
