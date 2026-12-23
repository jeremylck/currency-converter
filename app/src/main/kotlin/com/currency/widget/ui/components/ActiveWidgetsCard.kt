package com.currency.widget.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.currency.widget.R
import com.currency.widget.data.ActiveSide
import com.currency.widget.data.ActiveWidgetEntry
import com.currency.widget.domain.CurrencyCatalog
import com.currency.widget.domain.CurrencyFormatter

@Composable
fun ActiveWidgetsCard(
    widgets: List<ActiveWidgetEntry>,
    usdRates: Map<String, Double>,
    onPickWidgetCurrency: (widgetId: Int, pickLeft: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(R.drawable.ic_widgets),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (widgets.isEmpty()) {
                            "No Active Widgets Yet"
                        } else {
                            "Active Home Screen Widgets (${widgets.size})"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = if (widgets.isEmpty()) {
                            "Use the Add widget button below to pin a live converter to your home screen"
                        } else {
                            "Tap any currency pill below to update that widget live"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (widgets.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    widgets.forEach { entry ->
                        val leftInfo = CurrencyCatalog.find(entry.pair.fromCode)
                        val rightInfo = CurrencyCatalog.find(entry.pair.toCode)
                        val leftActive = entry.pair.activeSide == ActiveSide.LEFT
                        val parsed = CurrencyFormatter.parseAmount(entry.pair.rawAmount)

                        val leftText = if (leftActive) {
                            CurrencyFormatter.formatInputForWidget(entry.pair.rawAmount, leftInfo)
                        } else {
                            CurrencyFormatter.convert(parsed, rightInfo.code, leftInfo.code, usdRates)
                                ?.let { CurrencyFormatter.formatConverted(it, leftInfo) } ?: "--"
                        }
                        val rightText = if (!leftActive) {
                            CurrencyFormatter.formatInputForWidget(entry.pair.rawAmount, rightInfo)
                        } else {
                            CurrencyFormatter.convert(parsed, leftInfo.code, rightInfo.code, usdRates)
                                ?.let { CurrencyFormatter.formatConverted(it, rightInfo) } ?: "--"
                        }

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                WidgetSideChip(
                                    flag = leftInfo.flag,
                                    code = leftInfo.code,
                                    amountText = leftText,
                                    isPrimaryShade = !leftActive,
                                    onClick = { onPickWidgetCurrency(entry.widgetId, true) },
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "=",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 6.dp),
                                )
                                WidgetSideChip(
                                    flag = rightInfo.flag,
                                    code = rightInfo.code,
                                    amountText = rightText,
                                    isPrimaryShade = leftActive,
                                    onClick = { onPickWidgetCurrency(entry.widgetId, false) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetSideChip(
    flag: String,
    code: String,
    amountText: String,
    isPrimaryShade: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg = if (isPrimaryShade) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    val fg = if (isPrimaryShade) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bg,
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = flag, fontSize = 13.sp)
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "$code ▾",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = fg,
                    maxLines = 1,
                )
            }
            Text(
                text = amountText,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
