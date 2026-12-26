package com.watchmymoney.portfolio.complication

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.MonochromaticImage
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.RangedValueComplicationData
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService
import com.watchmymoney.MainActivity
import com.watchmymoney.R
import com.watchmymoney.model.WearSyncConstants
import com.watchmymoney.portfolio.data.PortfolioRepository
import java.util.Locale

class PortfolioComplicationService : SuspendingComplicationDataSourceService() {

    override fun getPreviewData(type: ComplicationType): ComplicationData? {
        val tapIntent = getTapIntent()
        val monochromeIcon = MonochromaticImage.Builder(
            Icon.createWithResource(this, R.drawable.ic_complication)
        ).build()
        return when (type) {
            ComplicationType.SHORT_TEXT -> {
                ShortTextComplicationData.Builder(
                    text = PlainComplicationText.Builder("+2.5%").build(),
                    contentDescription = PlainComplicationText.Builder("Portfolio P&L").build()
                )
                    .setTitle(PlainComplicationText.Builder("P&L").build())
                    .setMonochromaticImage(monochromeIcon)
                    .setTapAction(tapIntent)
                    .build()
            }
            ComplicationType.RANGED_VALUE -> {
                RangedValueComplicationData.Builder(
                    value = 2.5f,
                    min = -5.0f,
                    max = 5.0f,
                    contentDescription = PlainComplicationText.Builder("Portfolio P&L").build()
                )
                    .setText(PlainComplicationText.Builder("+2.5%").build())
                    .setTitle(PlainComplicationText.Builder("P&L").build())
                    .setMonochromaticImage(monochromeIcon)
                    .setTapAction(tapIntent)
                    .build()
            }
            else -> null
        }
    }

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? {
        val repository = PortfolioRepository.getInstance(applicationContext)
        val snapshot = repository.getSnapshot()

        val useTotalReturn = snapshot != null &&
            snapshot.preferredMetric == WearSyncConstants.METRIC_TOTAL &&
            snapshot.totalCostBasis > 0.0

        val pnlPercent = when {
            snapshot == null -> 0.0
            useTotalReturn -> snapshot.totalReturnRate
            else -> snapshot.todayPnLPercent
        }
        val titleLabel = if (useTotalReturn) "Total" else "P&L"

        val sign = if (pnlPercent > 0) "+" else ""
        val formattedPercent = if (snapshot != null) {
            String.format(Locale.US, "%s%.1f%%", sign, pnlPercent)
        } else {
            "--%"
        }

        val tapIntent = getTapIntent()

        return when (request.complicationType) {
            ComplicationType.SHORT_TEXT -> {
                ShortTextComplicationData.Builder(
                    text = PlainComplicationText.Builder(formattedPercent).build(),
                    contentDescription = PlainComplicationText.Builder("Portfolio $titleLabel: $formattedPercent").build()
                )
                    .setTitle(PlainComplicationText.Builder(titleLabel).build())
                    .setMonochromaticImage(
                        MonochromaticImage.Builder(
                            Icon.createWithResource(this, R.drawable.ic_complication)
                        ).build()
                    )
                    .setTapAction(tapIntent)
                    .build()
            }
            ComplicationType.RANGED_VALUE -> {
                val safePnl = if (pnlPercent.isFinite()) pnlPercent else 0.0
                val clamped = safePnl.coerceIn(-5.0, 5.0).toFloat()
                RangedValueComplicationData.Builder(
                    value = clamped,
                    min = -5.0f,
                    max = 5.0f,
                    contentDescription = PlainComplicationText.Builder("Portfolio $titleLabel: $formattedPercent").build()
                )
                    .setText(PlainComplicationText.Builder(formattedPercent).build())
                    .setTitle(PlainComplicationText.Builder(titleLabel).build())
                    .setMonochromaticImage(
                        MonochromaticImage.Builder(
                            Icon.createWithResource(this, R.drawable.ic_complication)
                        ).build()
                    )
                    .setTapAction(tapIntent)
                    .build()
            }
            else -> null
        }
    }

    private fun getTapIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("route", "portfolio_detail")
        }
        return PendingIntent.getActivity(
            this,
            2001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
