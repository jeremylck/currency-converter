package com.currency.widget.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import com.currency.widget.data.WidgetStateStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

open class CurrencyWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CurrencyWidget()

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        val pendingResult = goAsync()
        val store = WidgetStateStore.getInstance(context)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                for (id in appWidgetIds) {
                    store.deleteWidget(id)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class CurrencyWidgetDetailedReceiver : CurrencyWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CurrencyDetailedWidget()
}
