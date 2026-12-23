package com.currency.widget.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle

private val CurrencyTypography = Typography().let { base ->
    base.copy(
        displaySmall = base.displaySmall.withTabularNums(),
        headlineLarge = base.headlineLarge.withTabularNums(),
        headlineMedium = base.headlineMedium.withTabularNums(),
        headlineSmall = base.headlineSmall.withTabularNums(),
        titleLarge = base.titleLarge.withTabularNums(),
    )
}

private fun TextStyle.withTabularNums(): TextStyle =
    copy(fontFeatureSettings = "tnum")

@Composable
fun CurrencyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = if (darkTheme) {
        dynamicDarkColorScheme(context)
    } else {
        dynamicLightColorScheme(context)
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = CurrencyTypography,
        content = content,
    )
}
