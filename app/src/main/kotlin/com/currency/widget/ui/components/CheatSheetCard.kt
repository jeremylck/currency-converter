package com.currency.widget.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.currency.widget.R
import com.currency.widget.domain.CurrencyFormatter
import com.currency.widget.domain.CurrencyInfo
import java.math.BigDecimal

@Composable
fun CheatSheetCard(
    firstCurrency: CurrencyInfo,
    secondCurrency: CurrencyInfo,
    usdRates: Map<String, Double>,
    fxMarkupPercent: Double,
    onSelectAmount: (currencyCode: String, amount: BigDecimal) -> Unit,
    alwaysExpanded: Boolean = true,
    modifier: Modifier = Modifier,
) {
    var expanded by remember(alwaysExpanded) { mutableStateOf(alwaysExpanded) }
    var reversed by remember { mutableStateOf(false) }

    val fromInfo = if (reversed) secondCurrency else firstCurrency
    val toInfo = if (reversed) firstCurrency else secondCurrency
    val denominations = remember(fromInfo.code, usdRates) {
        CurrencyFormatter.cheatSheetDenominations(fromInfo, usdRates)
    }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "cheatSheetChevron",
    )

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (!alwaysExpanded) Modifier.clickable { expanded = !expanded } else Modifier)
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Quick Reference",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "${fromInfo.flag} ${fromInfo.code} → ${toInfo.flag} ${toInfo.code}" +
                            if (fxMarkupPercent > 0.0) " · +${formatPercentShort(fxMarkupPercent)}% FX" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (expanded || alwaysExpanded) {
                    FilledTonalIconButton(
                        onClick = { reversed = !reversed },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_swap_horiz),
                            contentDescription = "Flip reference direction",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                if (!alwaysExpanded) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        painter = painterResource(R.drawable.ic_chevron_down),
                        contentDescription = if (expanded) "Collapse" else "Expand",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(20.dp)
                            .rotate(chevronRotation),
                    )
                }
            }

            AnimatedVisibility(visible = expanded || alwaysExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val rows = denominations.chunked(2)
                    for (pairRow in rows) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            for (amount in pairRow) {
                                val converted = CurrencyFormatter.convertWithMarkup(
                                    amount = amount,
                                    fromCode = fromInfo.code,
                                    toCode = toInfo.code,
                                    usdRates = usdRates,
                                    markupPercent = fxMarkupPercent,
                                )
                                val leftLabel = CurrencyFormatter.formatInputForWidget(
                                    rawAmount = amount.toPlainString(),
                                    currency = fromInfo,
                                )
                                val rightLabel = converted?.let {
                                    CurrencyFormatter.formatConverted(it, toInfo)
                                } ?: "--"

                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { onSelectAmount(fromInfo.code, amount) },
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = leftLabel,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = rightLabel,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            textAlign = TextAlign.End,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Tap any value to load into Convert",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
        }
    }
}

internal fun formatPercentShort(percent: Double): String {
    return if (percent % 1.0 == 0.0) {
        percent.toInt().toString()
    } else {
        percent.toString()
    }
}
