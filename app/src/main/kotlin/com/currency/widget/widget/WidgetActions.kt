package com.currency.widget.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.updateAll
import com.currency.widget.data.RatesRepository
import com.currency.widget.data.RefreshOutcome
import com.currency.widget.ui.QuickInputActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object WidgetActionKeys {
    const val EXTRA_WIDGET_ID = "extra_widget_id"
    const val EXTRA_MODE = "extra_mode"

    const val MODE_AMOUNT = "amount"
    const val MODE_AMOUNT_LEFT = "amount_left"
    const val MODE_AMOUNT_RIGHT = "amount_right"
    const val MODE_PICK_FROM = "pick_from"
    const val MODE_PICK_TO = "pick_to"
}

fun buildOverlayIntent(context: Context, widgetId: Int, mode: String): Intent {
    return Intent(context, QuickInputActivity::class.java).apply {
        action = Intent.ACTION_VIEW
        data = Uri.parse("currencywidget://widget/$widgetId/$mode")
        putExtra(WidgetActionKeys.EXTRA_WIDGET_ID, widgetId)
        putExtra(WidgetActionKeys.EXTRA_MODE, mode)
        addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS,
        )
    }
}

class RefreshRatesAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val outcome = RatesRepository.getInstance(context).refresh(force = true)
        CurrencyWidget().updateAll(context)
        val message = when (outcome) {
            is RefreshOutcome.Updated -> "Exchange rates updated"
            is RefreshOutcome.SkippedFresh -> "Rates are up to date"
            is RefreshOutcome.Failed -> "Offline — using cached rates"
        }
        withContext(Dispatchers.Main) {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }
}
