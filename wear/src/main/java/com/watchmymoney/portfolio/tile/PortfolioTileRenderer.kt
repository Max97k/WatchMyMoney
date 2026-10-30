package com.watchmymoney.portfolio.tile

import android.content.Context
import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.ColorBuilders
import androidx.wear.protolayout.DimensionBuilders.expand
import androidx.wear.protolayout.DimensionBuilders.wrap
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.protolayout.material.CompactChip
import androidx.wear.protolayout.material.Text
import androidx.wear.protolayout.material.Typography
import androidx.wear.protolayout.material.layouts.PrimaryLayout
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import com.watchmymoney.MainActivity
import com.watchmymoney.model.PortfolioSnapshotDto
import java.util.Locale

object PortfolioTileRenderer {
    const val RESOURCES_VERSION = "1"

    fun renderTile(
        context: Context,
        requestParams: RequestBuilders.TileRequest,
        snapshot: PortfolioSnapshotDto?
    ): TileBuilders.Tile {
        val deviceParams = requestParams.deviceConfiguration

        val clickAction = ActionBuilders.LaunchAction.Builder()
            .setAndroidActivity(
                ActionBuilders.AndroidActivity.Builder()
                    .setPackageName(context.packageName)
                    .setClassName(MainActivity::class.java.name)
                    .build()
            )
            .build()

        val rootModifier = ModifiersBuilders.Modifiers.Builder()
            .setClickable(
                ModifiersBuilders.Clickable.Builder()
                    .setId("open_app")
                    .setOnClick(clickAction)
                    .build()
            )
            .build()

        val contentLayout = if (snapshot != null) {
            val currSymbol = when (snapshot.baseCurrency.uppercase(Locale.US)) {
                "USD" -> "$"
                "TWD" -> "NT$"
                "EUR" -> "€"
                "GBP" -> "£"
                "JPY" -> "¥"
                else -> "$"
            }
            val valueStr = "$currSymbol${String.format(Locale.US, "%,.0f", snapshot.totalValue)}"
            val sign = if (snapshot.todayPnLAmount >= 0) "+" else ""
            val deltaStr = String.format(Locale.US, "%s%,.0f (%s%.1f%%)", sign, snapshot.todayPnLAmount, sign, snapshot.todayPnLPercent)
            val deltaColor = if (snapshot.todayPnLAmount >= 0) 0xFF4CAF50.toInt() else 0xFFF44336.toInt()

            val topMover = snapshot.items.maxByOrNull { it.todayPnLPercent }
            val chipLabel = if (topMover != null) {
                val moverSign = if (topMover.todayPnLPercent >= 0) "+" else ""
                "${topMover.symbol} $moverSign${String.format(Locale.US, "%.1f%%", topMover.todayPnLPercent)}"
            } else {
                "Portfolio"
            }

            PrimaryLayout.Builder(deviceParams)
                .setPrimaryLabelTextContent(
                    Text.Builder(context, "PORTFOLIO")
                        .setTypography(Typography.TYPOGRAPHY_CAPTION1)
                        .setColor(ColorBuilders.argb(0xFFAAAAAA.toInt()))
                        .build()
                )
                .setContent(
                    LayoutElementBuilders.Column.Builder()
                        .setWidth(expand())
                        .setHeight(wrap())
                        .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
                        .addContent(
                            Text.Builder(context, valueStr)
                                .setTypography(Typography.TYPOGRAPHY_TITLE2)
                                .setColor(ColorBuilders.argb(0xFFFFFFFF.toInt()))
                                .build()
                        )
                        .addContent(
                            Text.Builder(context, deltaStr)
                                .setTypography(Typography.TYPOGRAPHY_BODY2)
                                .setColor(ColorBuilders.argb(deltaColor))
                                .build()
                        )
                        .build()
                )
                .setPrimaryChipContent(
                    CompactChip.Builder(context, chipLabel, ModifiersBuilders.Clickable.Builder().setOnClick(clickAction).build(), deviceParams)
                        .build()
                )
                .build()
        } else {
            PrimaryLayout.Builder(deviceParams)
                .setPrimaryLabelTextContent(
                    Text.Builder(context, "PORTFOLIO")
                        .setTypography(Typography.TYPOGRAPHY_CAPTION1)
                        .setColor(ColorBuilders.argb(0xFFAAAAAA.toInt()))
                        .build()
                )
                .setContent(
                    LayoutElementBuilders.Column.Builder()
                        .setWidth(expand())
                        .setHeight(wrap())
                        .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
                        .addContent(
                            Text.Builder(context, "No Data")
                                .setTypography(Typography.TYPOGRAPHY_TITLE3)
                                .setColor(ColorBuilders.argb(0xFFFFFFFF.toInt()))
                                .build()
                        )
                        .addContent(
                            Text.Builder(context, "Sync from phone")
                                .setTypography(Typography.TYPOGRAPHY_CAPTION2)
                                .setColor(ColorBuilders.argb(0xFF888888.toInt()))
                                .build()
                        )
                        .build()
                )
                .setPrimaryChipContent(
                    CompactChip.Builder(context, "Open App", ModifiersBuilders.Clickable.Builder().setOnClick(clickAction).build(), deviceParams)
                        .build()
                )
                .build()
        }

        val timeline = TimelineBuilders.Timeline.Builder()
            .addTimelineEntry(
                TimelineBuilders.TimelineEntry.Builder()
                    .setLayout(
                        LayoutElementBuilders.Layout.Builder()
                            .setRoot(
                                LayoutElementBuilders.Box.Builder()
                                    .setWidth(expand())
                                    .setHeight(expand())
                                    .setModifiers(rootModifier)
                                    .addContent(contentLayout)
                                    .build()
                            )
                            .build()
                    )
                    .build()
            )
            .build()

        return TileBuilders.Tile.Builder()
            .setResourcesVersion(RESOURCES_VERSION)
            .setTileTimeline(timeline)
            .setFreshnessIntervalMillis(15 * 60 * 1000L)
            .build()
    }
}
