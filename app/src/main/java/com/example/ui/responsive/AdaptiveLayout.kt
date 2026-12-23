package com.example.ui.responsive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Material 3 Window Width Size Classes derived strictly from container constraints
 * (never from LocalConfiguration.current) so split-screen, foldables, phones, and tablets
 * all adapt seamlessly without flickering.
 */
enum class AppWindowWidthClass {
    COMPACT,   // < 600.dp (portrait phones, split-screen panes)
    MEDIUM,    // 600.dp..839.dp (landscape phones, unfolded foldables, small tablets)
    EXPANDED   // >= 840.dp (tablets, large landscape screens, desktop/ChromeOS)
}

@Immutable
data class AdaptiveMetrics(
    val widthClass: AppWindowWidthClass,
    val availableWidth: Dp,
    val horizontalPadding: Dp,
    val cardSpacing: Dp,
    val gridColumns: Int,
    val maxTwoColumnGrid: Int,
    val maxContentWidth: Dp,
    val dialogMaxWidth: Dp,
    val useNavRail: Boolean,
    val isNarrowPhone: Boolean
) {
    companion object {
        fun fromMaxWidth(maxWidth: Dp): AdaptiveMetrics {
            val widthClass = when {
                maxWidth >= 840.dp -> AppWindowWidthClass.EXPANDED
                maxWidth >= 600.dp -> AppWindowWidthClass.MEDIUM
                else -> AppWindowWidthClass.COMPACT
            }
            return AdaptiveMetrics(
                widthClass = widthClass,
                availableWidth = maxWidth,
                horizontalPadding = when {
                    maxWidth < 360.dp -> 12.dp
                    widthClass == AppWindowWidthClass.COMPACT -> 16.dp
                    widthClass == AppWindowWidthClass.MEDIUM -> 20.dp
                    else -> 24.dp
                },
                cardSpacing = when (widthClass) {
                    AppWindowWidthClass.COMPACT -> 12.dp
                    AppWindowWidthClass.MEDIUM -> 14.dp
                    AppWindowWidthClass.EXPANDED -> 16.dp
                },
                gridColumns = when (widthClass) {
                    AppWindowWidthClass.COMPACT -> 1
                    AppWindowWidthClass.MEDIUM -> 2
                    AppWindowWidthClass.EXPANDED -> 3
                },
                maxTwoColumnGrid = when (widthClass) {
                    AppWindowWidthClass.COMPACT -> 1
                    else -> 2
                },
                maxContentWidth = when (widthClass) {
                    AppWindowWidthClass.COMPACT -> Dp.Unspecified
                    AppWindowWidthClass.MEDIUM -> 920.dp
                    AppWindowWidthClass.EXPANDED -> 1120.dp
                },
                dialogMaxWidth = when (widthClass) {
                    AppWindowWidthClass.COMPACT -> 540.dp
                    AppWindowWidthClass.MEDIUM -> 580.dp
                    AppWindowWidthClass.EXPANDED -> 640.dp
                },
                useNavRail = widthClass != AppWindowWidthClass.COMPACT,
                isNarrowPhone = maxWidth < 360.dp
            )
        }
    }
}

/**
 * Container-aware wrapper that measures available width via [BoxWithConstraints] and
 * provides [AdaptiveMetrics] to its content while centering constrained layouts on wide screens.
 */
@Composable
fun AdaptiveContainer(
    modifier: Modifier = Modifier,
    content: @Composable (AdaptiveMetrics) -> Unit
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val metrics = AdaptiveMetrics.fromMaxWidth(maxWidth)
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            val innerModifier = if (metrics.maxContentWidth != Dp.Unspecified) {
                Modifier
                    .fillMaxSize()
                    .widthIn(max = metrics.maxContentWidth)
            } else {
                Modifier.fillMaxSize()
            }
            Box(modifier = innerModifier) {
                content(metrics)
            }
        }
    }
}

/**
 * Renders a list of cards inside an existing [LazyListScope] as 1 column on compact phones,
 * or 2–3 evenly spaced columns on Medium/Expanded screens while preserving hoisted [LazyListState].
 */
fun <T> LazyListScope.adaptiveGridItems(
    items: List<T>,
    columns: Int,
    spacing: Dp,
    key: (T) -> Any,
    contentType: String = "adaptive_grid_row",
    itemContent: @Composable (T) -> Unit
) {
    val safeColumns = columns.coerceAtLeast(1)
    if (safeColumns == 1) {
        items(items = items, key = key, contentType = { contentType }) { item ->
            itemContent(item)
        }
    } else {
        val rows = items.chunked(safeColumns)
        items(
            items = rows,
            key = { row -> row.joinToString(separator = "|") { key(it).toString() } },
            contentType = { contentType }
        ) { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing),
                verticalAlignment = Alignment.Top
            ) {
                rowItems.forEach { item ->
                    Box(modifier = Modifier.weight(1f)) {
                        itemContent(item)
                    }
                }
                repeat(safeColumns - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
