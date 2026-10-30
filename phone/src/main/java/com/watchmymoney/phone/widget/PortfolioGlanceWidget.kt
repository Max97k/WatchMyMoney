package com.watchmymoney.phone.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.appwidget.GlanceAppWidget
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
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PortfolioGlanceWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = context.getSharedPreferences("portfolio_widget_prefs", Context.MODE_PRIVATE)
        val totalValue = prefs.getFloat("total_value", 0.0f).toDouble()
        val todayPnLPercent = prefs.getFloat("today_pnl_percent", 0.0f).toDouble()
        val todayPnLAmount = prefs.getFloat("today_pnl_amount", 0.0f).toDouble()
        val baseCurrency = prefs.getString("base_currency", "USD") ?: "USD"
        val timestamp = prefs.getLong("timestamp", System.currentTimeMillis())

        provideContent {
            GlanceTheme {
                WidgetContent(
                    totalValue = totalValue,
                    todayPnLPercent = todayPnLPercent,
                    todayPnLAmount = todayPnLAmount,
                    baseCurrency = baseCurrency,
                    timestamp = timestamp
                )
            }
        }
    }

    @Composable
    private fun WidgetContent(
        totalValue: Double,
        todayPnLPercent: Double,
        todayPnLAmount: Double,
        baseCurrency: String,
        timestamp: Long
    ) {
        val isPositive = todayPnLAmount >= 0
        val pnlColor = if (isPositive) Color(0xFF10B981) else Color(0xFFEF4444)
        val sign = if (isPositive) "+" else ""

        val currencyFormat = DecimalFormat("#,##0.00")
        val percentFormat = DecimalFormat("0.00")
        val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(Color(0xFF1E293B))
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
                        text = "Portfolio Net Worth",
                        style = TextStyle(
                            color = ColorProvider(Color(0xFF94A3B8)),
                            fontSize = 12.sp
                        )
                    )
                    Spacer(modifier = GlanceModifier.defaultWeight())
                    Text(
                        text = "🕒 ${timeFormat.format(Date(timestamp))}",
                        style = TextStyle(
                            color = ColorProvider(Color(0xFF64748B)),
                            fontSize = 10.sp
                        )
                    )
                }

                Spacer(modifier = GlanceModifier.height(4.dp))

                Text(
                    text = "$baseCurrency ${currencyFormat.format(totalValue)}",
                    style = TextStyle(
                        color = ColorProvider(Color.White),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                )

                Spacer(modifier = GlanceModifier.height(6.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "$sign${percentFormat.format(todayPnLPercent)}%",
                        style = TextStyle(
                            color = ColorProvider(pnlColor),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(modifier = GlanceModifier.width(8.dp))
                    Text(
                        text = "($sign${currencyFormat.format(todayPnLAmount)})",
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
