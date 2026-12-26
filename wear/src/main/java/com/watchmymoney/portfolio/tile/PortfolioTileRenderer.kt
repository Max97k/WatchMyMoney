package com.watchmymoney.portfolio.tile

import android.content.Context
import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.DimensionBuilders.expand
import androidx.wear.protolayout.DimensionBuilders.wrap
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.protolayout.material3.Typography
import androidx.wear.protolayout.material3.materialScope
import androidx.wear.protolayout.material3.primaryLayout
import androidx.wear.protolayout.material3.text
import androidx.wear.protolayout.material3.textEdgeButton
import androidx.wear.protolayout.types.LayoutColor
import androidx.wear.protolayout.types.layoutString
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import com.watchmymoney.MainActivity
import com.watchmymoney.model.PortfolioSnapshotDto
import com.watchmymoney.model.WearSyncConstants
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
                    .addKeyToExtraMapping(
                        "route",
                        ActionBuilders.stringExtra("portfolio_detail")
                    )
                    .build()
            )
            .build()

        val rootModifier = ModifiersBuilders.Modifiers.Builder()
            .setClickable(
                ModifiersBuilders.Clickable.Builder()
                    .setId("open_portfolio")
                    .setOnClick(clickAction)
                    .build()
            )
            .build()

        val contentLayout = materialScope(
            context = context,
            deviceConfiguration = deviceParams,
            allowDynamicTheme = true
        ) {
            if (snapshot != null) {
                val currSymbol = WearSyncConstants.currencySymbolFor(snapshot.baseCurrency)
                val valueStr = "$currSymbol${String.format(Locale.US, "%,.0f", snapshot.totalValue)}"

                val isTotalPreferred = snapshot.preferredMetric == WearSyncConstants.METRIC_TOTAL &&
                    snapshot.totalCostBasis > 0.0
                val pnlAmount = if (isTotalPreferred) snapshot.totalReturnAmount else snapshot.todayPnLAmount
                val pnlPercent = if (isTotalPreferred) snapshot.totalReturnRate else snapshot.todayPnLPercent
                val metricPrefix = if (isTotalPreferred) "Total " else "1D "

                val sign = if (pnlAmount >= 0) "+" else ""
                val deltaStr = "$metricPrefix${String.format(Locale.US, "%s%,.0f (%s%.1f%%)", sign, pnlAmount, sign, pnlPercent)}"

                val isTwColors = snapshot.colorConvention == WearSyncConstants.COLOR_CONVENTION_TW
                val positiveColor = if (isTwColors) 0xFFEF5350.toInt() else 0xFF4CAF50.toInt()
                val negativeColor = if (isTwColors) 0xFF4CAF50.toInt() else 0xFFEF5350.toInt()
                val deltaColor = if (pnlAmount >= 0) positiveColor else negativeColor

                val topMover = snapshot.items.maxByOrNull {
                    if (isTotalPreferred) it.unrealizedPnLPercent else it.todayPnLPercent
                }
                val chipLabel = if (topMover != null) {
                    val moverRate = if (isTotalPreferred) topMover.unrealizedPnLPercent else topMover.todayPnLPercent
                    val moverSign = if (moverRate >= 0) "+" else ""
                    "${topMover.symbol} $moverSign${String.format(Locale.US, "%.1f%%", moverRate)}"
                } else {
                    "Portfolio"
                }

                primaryLayout(
                    titleSlot = {
                        text(
                            text = "PORTFOLIO".layoutString,
                            typography = Typography.LABEL_SMALL,
                            color = colorScheme.onSurfaceVariant
                        )
                    },
                    mainSlot = {
                        LayoutElementBuilders.Column.Builder()
                            .setWidth(expand())
                            .setHeight(wrap())
                            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
                            .addContent(
                                text(
                                    text = valueStr.layoutString,
                                    typography = Typography.NUMERAL_SMALL,
                                    color = colorScheme.onSurface
                                )
                            )
                            .addContent(
                                text(
                                    text = deltaStr.layoutString,
                                    typography = Typography.BODY_SMALL,
                                    color = LayoutColor(deltaColor)
                                )
                            )
                            .build()
                    },
                    bottomSlot = {
                        textEdgeButton(
                            onClick = ModifiersBuilders.Clickable.Builder()
                                .setId("open_portfolio_chip")
                                .setOnClick(clickAction)
                                .build(),
                            labelContent = {
                                text(text = chipLabel.layoutString)
                            }
                        )
                    }
                )
            } else {
                primaryLayout(
                    titleSlot = {
                        text(
                            text = "PORTFOLIO".layoutString,
                            typography = Typography.LABEL_SMALL,
                            color = colorScheme.onSurfaceVariant
                        )
                    },
                    mainSlot = {
                        LayoutElementBuilders.Column.Builder()
                            .setWidth(expand())
                            .setHeight(wrap())
                            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
                            .addContent(
                                text(
                                    text = "No Data".layoutString,
                                    typography = Typography.TITLE_MEDIUM,
                                    color = colorScheme.onSurface
                                )
                            )
                            .addContent(
                                text(
                                    text = "Sync from phone".layoutString,
                                    typography = Typography.BODY_SMALL,
                                    color = colorScheme.onSurfaceVariant
                                )
                            )
                            .build()
                    },
                    bottomSlot = {
                        textEdgeButton(
                            onClick = ModifiersBuilders.Clickable.Builder()
                                .setId("open_portfolio_empty")
                                .setOnClick(clickAction)
                                .build(),
                            labelContent = {
                                text(text = "Open App".layoutString)
                            }
                        )
                    }
                )
            }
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
