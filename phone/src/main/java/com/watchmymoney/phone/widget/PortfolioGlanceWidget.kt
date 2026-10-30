package com.watchmymoney.phone.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.watchmymoney.model.WearSyncConstants
import com.watchmymoney.phone.MainActivity
import com.watchmymoney.phone.data.repository.PhonePortfolioRepository
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class RefreshPortfolioWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        PhonePortfolioRepository.getInstance(context).triggerImmediateSync()
    }
}

class PortfolioGlanceWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = context.getSharedPreferences("portfolio_widget_prefs", Context.MODE_PRIVATE)
        val totalValue = prefs.getFloat("total_value", 0.0f).toDouble()
        val displayPnLPercent = prefs.getFloat(
            "display_pnl_percent",
            prefs.getFloat("today_pnl_percent", 0.0f)
        ).toDouble()
        val displayPnLAmount = prefs.getFloat(
            "display_pnl_amount",
            prefs.getFloat("today_pnl_amount", 0.0f)
        ).toDouble()
        val baseCurrency = prefs.getString("base_currency", "TWD") ?: "TWD"
        val colorConvention = prefs.getString("color_convention", WearSyncConstants.COLOR_CONVENTION_TW)
            ?: WearSyncConstants.COLOR_CONVENTION_TW
        val preferredMetric = prefs.getString("preferred_metric", WearSyncConstants.METRIC_TOTAL)
            ?: WearSyncConstants.METRIC_TOTAL
        val timestamp = prefs.getLong("timestamp", System.currentTimeMillis())

        provideContent {
            GlanceTheme {
                WidgetContent(
                    totalValue = totalValue,
                    pnlPercent = displayPnLPercent,
                    pnlAmount = displayPnLAmount,
                    baseCurrency = baseCurrency,
                    colorConvention = colorConvention,
                    preferredMetric = preferredMetric,
                    timestamp = timestamp
                )
            }
        }
    }

    @Composable
    private fun WidgetContent(
        totalValue: Double,
        pnlPercent: Double,
        pnlAmount: Double,
        baseCurrency: String,
        colorConvention: String,
        preferredMetric: String,
        timestamp: Long
    ) {
        val isPositive = pnlAmount >= 0
        val positiveColor = if (colorConvention == WearSyncConstants.COLOR_CONVENTION_TW) {
            Color(0xFFEF4444)
        } else {
            Color(0xFF10B981)
        }
        val negativeColor = if (colorConvention == WearSyncConstants.COLOR_CONVENTION_TW) {
            Color(0xFF10B981)
        } else {
            Color(0xFFEF4444)
        }
        val pnlColor = if (isPositive) positiveColor else negativeColor
        val sign = if (isPositive) "+" else ""

        val currencySymbol = WearSyncConstants.currencySymbolFor(baseCurrency)
        val currencyFormat = DecimalFormat("#,##0.00")
        val percentFormat = DecimalFormat("0.00")
        val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
        val metricBadge = if (preferredMetric == WearSyncConstants.METRIC_1D) "1D" else "Total"

        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .appWidgetBackground()
                .cornerRadius(20.dp)
                .background(GlanceTheme.colors.widgetBackground)
                .clickable(actionStartActivity<MainActivity>())
                .padding(14.dp)
        ) {
            Column(
                modifier = GlanceModifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Portfolio ($metricBadge)",
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    )
                    Spacer(modifier = GlanceModifier.defaultWeight())
                    Text(
                        text = "↻ ${timeFormat.format(Date(timestamp))}",
                        style = TextStyle(
                            color = GlanceTheme.colors.primary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = GlanceModifier
                            .clickable(actionRunCallback<RefreshPortfolioWidgetAction>())
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }

                Spacer(modifier = GlanceModifier.height(4.dp))

                Text(
                    text = "$currencySymbol${currencyFormat.format(totalValue)}",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                )

                Spacer(modifier = GlanceModifier.height(6.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "$sign${percentFormat.format(pnlPercent)}%",
                        style = TextStyle(
                            color = ColorProvider(pnlColor),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(modifier = GlanceModifier.width(8.dp))
                    Text(
                        text = "($sign$currencySymbol${currencyFormat.format(pnlAmount)})",
                        style = TextStyle(
                            color = ColorProvider(pnlColor),
                            fontSize = 13.sp
                        )
                    )
                }
            }
        }
    }
}
