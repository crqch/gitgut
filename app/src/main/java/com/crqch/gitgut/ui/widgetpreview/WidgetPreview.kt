package com.crqch.gitgut.ui.widgetpreview

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crqch.gitgut.config.WidgetFonts
import com.crqch.gitgut.config.WidgetType
import com.crqch.gitgut.config.applyAlpha
import com.crqch.gitgut.config.parseHexColor
import com.crqch.gitgut.widget.AndroidTextMeasurer
import com.crqch.gitgut.widget.GraphLayout
import com.crqch.gitgut.widget.GridBitmapRenderer
import com.crqch.gitgut.widget.WidgetLayoutCalculator
import com.crqch.gitgut.widget.WidgetRenderData
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class PreviewSize(val label: String, val widthDp: Float, val heightDp: Float)

object PreviewSizes {
    val graph = listOf(
        PreviewSize("4×1", 320f, 86f),
        PreviewSize("4×2", 320f, 150f),
        PreviewSize("4×3", 320f, 220f),
        PreviewSize("4×4", 320f, 290f),
        PreviewSize("4×5", 320f, 360f),
    )
    val number = listOf(
        PreviewSize("1×1", 78f, 78f),
        PreviewSize("2×1", 162f, 78f),
        PreviewSize("2×2", 162f, 162f),
        PreviewSize("1×2", 78f, 162f),
    )
    fun forType(type: WidgetType): List<PreviewSize> = if (type == WidgetType.GRAPH) graph else number
}

/**
 * Renders a widget exactly as the real Glance widget does: the same layout calculator, the same
 * grid bitmap renderer, the same bundled font files and the same pixel font sizes. Only the text
 * layer uses Compose text instead of RemoteViews TextViews.
 */
@Composable
fun WidgetCanvas(
    data: WidgetRenderData,
    widthDp: Float,
    heightDp: Float,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val densityScale = density.density
    val widthPx = (widthDp * densityScale).roundToInt().coerceAtLeast(1)
    val heightPx = (heightDp * densityScale).roundToInt().coerceAtLeast(1)
    val measurer = remember(data.font) { AndroidTextMeasurer(context, data.font) }
    val family = WidgetFonts.composeFamily(data.font)

    val graphLayout: GraphLayout? = remember(widthPx, heightPx, data, data.config.type) {
        if (data.config.type == WidgetType.GRAPH) {
            WidgetLayoutCalculator.computeGraphLayout(
                widthPx = widthPx,
                heightPx = heightPx,
                density = densityScale,
                paddingDp = data.config.paddingDp,
                showAvatar = data.config.showAvatar,
                showTitle = data.config.showTitle,
                showTotal = data.config.showTotal,
                showMonthLabels = data.config.showMonthLabels,
                titleText = data.title,
                totalText = data.totalText,
                measurer = measurer,
            )
        } else {
            null
        }
    }
    val numberLayout = remember(widthPx, heightPx, data, data.config.type) {
        if (data.config.type == WidgetType.NUMBER) {
            WidgetLayoutCalculator.computeNumberLayout(
                widthPx = widthPx,
                heightPx = heightPx,
                density = densityScale,
                paddingDp = data.config.paddingDp,
                showCaption = data.config.showCaption,
                numberText = data.totalText,
                captionText = "contributions",
                measurer = measurer,
            )
        } else {
            null
        }
    }

    val root = Modifier
        .size(widthDp.dp, heightDp.dp)
        .clip(RoundedCornerShape(data.config.cornerRadiusDp.dp))
        .background(Color(data.theme.backgroundArgb))
        .semantics { contentDescription = data.contentDescription }
        .testTag("widget-preview")
        .then(modifier)

    if (data.config.type == WidgetType.GRAPH && graphLayout != null) {
        val gridBitmap = remember(widthPx, heightPx, data, graphLayout) {
            if (data.emptyMessage != null || graphLayout.geometry.isEmpty) null
            else GridBitmapRenderer.renderGrid(context, data, graphLayout)?.asImageBitmap()
        }
        val messageBitmap = remember(widthPx, heightPx, data, graphLayout) {
            val message = data.emptyMessage ?: return@remember null
            GridBitmapRenderer.renderMessage(
                context = context,
                message = message,
                widthPx = graphLayout.message.width,
                heightPx = graphLayout.message.height,
                theme = data.theme,
                font = data.font,
                density = densityScale,
            )?.asImageBitmap()
        }
        val avatarBitmap = remember(data, graphLayout.avatarSizePx) {
            if (!data.config.showAvatar || graphLayout.avatarSizePx <= 0) null
            else (data.avatar ?: GridBitmapRenderer.fallbackAvatar(
                initial = data.config.primaryUser(),
                sizePx = graphLayout.avatarSizePx,
                backgroundArgb = parseHexColor(data.theme.colors.accent),
                textArgb = parseHexColor(data.theme.colors.background),
                typeface = measurer.typeface(bold = true),
            )).asImageBitmap()
        }

        Box(modifier = root) {
            Column(
                modifier = Modifier.fillMaxSize().padding(data.config.paddingDp.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Top,
            ) {
                if (graphLayout.showHeader && graphLayout.headerHeightPx > 0) {
                    val headerH = with(density) { graphLayout.headerHeightPx.toDp() }
                    val showTitle = data.config.showTitle && graphLayout.titleWidthPx > 0 && graphLayout.titleFontPx > 0f
                    val showTotal = data.config.showTotal && graphLayout.totalWidthPx > 0 && graphLayout.totalFontPx > 0f
                    val showAvatar = data.config.showAvatar && graphLayout.avatarSizePx > 0 && avatarBitmap != null
                    val innerGap = with(density) { graphLayout.innerGapPx.toDp() }
                    Row(
                        modifier = Modifier.fillMaxWidth().height(headerH),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (showAvatar) {
                            Image(
                                bitmap = avatarBitmap!!,
                                contentDescription = null,
                                modifier = Modifier.size(with(density) { graphLayout.avatarSizePx.toDp() }),
                                contentScale = ContentScale.Crop,
                            )
                            if (showTitle || showTotal) Spacer(Modifier.width(innerGap))
                        }
                        if (showTitle) {
                            Box(
                                modifier = Modifier.width(with(density) { graphLayout.titleWidthPx.toDp() }).height(headerH),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                BasicText(
                                    text = data.title,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    style = TextStyle(
                                        fontFamily = family,
                                        fontWeight = FontWeight.Normal,
                                        fontSize = with(density) { graphLayout.titleFontPx.toSp() },
                                        color = Color(parseHexColor(data.theme.colors.text)),
                                        letterSpacing = 0.sp,
                                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                                    ),
                                )
                            }
                        }
                        if (showTitle && showTotal) Spacer(Modifier.width(innerGap))
                        if (!showTitle && showTotal) {
                            val avatarBlock = if (showAvatar) graphLayout.avatarSizePx + graphLayout.innerGapPx else 0
                            val spacerPx = max(0, graphLayout.content.width - avatarBlock - graphLayout.totalWidthPx)
                            if (spacerPx > 0) Spacer(Modifier.width(with(density) { spacerPx.toDp() }))
                        }
                        if (showTotal) {
                            Box(
                                modifier = Modifier.width(with(density) { graphLayout.totalWidthPx.toDp() }).height(headerH),
                                contentAlignment = Alignment.CenterEnd,
                            ) {
                                BasicText(
                                    text = data.totalText,
                                    maxLines = 1,
                                    softWrap = false,
                                    style = TextStyle(
                                        fontFamily = family,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = with(density) { graphLayout.totalFontPx.toSp() },
                                        color = Color(parseHexColor(data.theme.colors.accent)),
                                        letterSpacing = 0.sp,
                                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                                    ),
                                )
                            }
                        }
                    }
                }

                val targetTop = if (messageBitmap != null) graphLayout.message.top else graphLayout.gridBitmapTopPx
                val consumed = graphLayout.content.top + if (graphLayout.showHeader) graphLayout.headerHeightPx else 0
                val topGapPx = (targetTop - consumed).coerceAtLeast(0)
                if (topGapPx > 0) Spacer(Modifier.height(with(density) { topGapPx.toDp() }))

                if (messageBitmap != null) {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(with(density) { graphLayout.message.height.toDp() }),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Image(
                            bitmap = messageBitmap,
                            contentDescription = null,
                            modifier = Modifier.size(
                                with(density) { graphLayout.message.width.toDp() },
                                with(density) { graphLayout.message.height.toDp() },
                            ),
                            contentScale = ContentScale.FillBounds,
                        )
                    }
                } else if (gridBitmap != null && graphLayout.gridBitmapWidthPx > 0 && graphLayout.gridBitmapHeightPx > 0) {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(with(density) { graphLayout.gridBitmapHeightPx.toDp() }),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Image(
                            bitmap = gridBitmap,
                            contentDescription = null,
                            modifier = Modifier.size(
                                with(density) { graphLayout.gridBitmapWidthPx.toDp() },
                                with(density) { graphLayout.gridBitmapHeightPx.toDp() },
                            ),
                            contentScale = ContentScale.FillBounds,
                        )
                    }
                }
            }
        }
    } else if (numberLayout != null) {
        val numberMessage = remember(widthPx, heightPx, data, numberLayout) {
            val message = data.emptyMessage ?: return@remember null
            GridBitmapRenderer.renderMessage(
                context = context,
                message = message,
                widthPx = numberLayout.content.width,
                heightPx = numberLayout.content.height,
                theme = data.theme,
                font = data.font,
                density = densityScale,
            )?.asImageBitmap()
        }
        Box(modifier = root, contentAlignment = Alignment.Center) {
            if (numberMessage != null) {
                Image(
                    bitmap = numberMessage,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(data.config.paddingDp.dp)
                        .size(
                            with(density) { numberLayout.content.width.toDp() },
                            with(density) { numberLayout.content.height.toDp() },
                        ),
                    contentScale = ContentScale.FillBounds,
                )
            } else {
                Column(
                    modifier = Modifier.fillMaxSize().padding(data.config.paddingDp.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .width(with(density) { numberLayout.numberArea.width.toDp() })
                            .height(with(density) { numberLayout.numberArea.height.toDp() }),
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            text = data.totalText,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.graphicsLayer { translationY = numberLayout.opticalShiftPx },
                            style = TextStyle(
                                fontFamily = family,
                                fontWeight = FontWeight.Bold,
                                fontSize = with(density) { numberLayout.numberFontPx.toSp() },
                                color = Color(parseHexColor(data.theme.colors.accent)),
                                letterSpacing = 0.sp,
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                            ),
                        )
                    }
                    if (numberLayout.showCaption && numberLayout.captionHeightPx > 0) {
                        if (numberLayout.captionGapPx > 0) {
                            Spacer(Modifier.height(with(density) { numberLayout.captionGapPx.toDp() }))
                        }
                        Box(
                            modifier = Modifier
                                .width(with(density) { numberLayout.content.width.toDp() })
                                .height(with(density) { numberLayout.captionHeightPx.toDp() }),
                            contentAlignment = Alignment.Center,
                        ) {
                            BasicText(
                                text = "contributions",
                                maxLines = 1,
                                softWrap = false,
                                style = TextStyle(
                                    fontFamily = family,
                                    fontWeight = FontWeight.Normal,
                                    fontSize = with(density) { numberLayout.captionFontPx.toSp() },
                                    color = Color(applyAlpha(parseHexColor(data.theme.colors.text), 0.72f)),
                                    letterSpacing = 0.sp,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Scales the true-size widget canvas down to fit the available preview area without changing its
 * internal proportions, and puts it on a soft wallpaper-like backdrop so transparent widgets read
 * correctly.
 */
@Composable
fun WidgetPreviewFrame(
    data: WidgetRenderData,
    widthDp: Float,
    heightDp: Float,
    modifier: Modifier = Modifier,
    maxWidthDp: Dp = 340.dp,
    maxHeightDp: Dp = 230.dp,
    backdrop: Brush = PreviewBackdrop.default,
    backdropShape: RoundedCornerShape = RoundedCornerShape(24.dp),
    framePadding: Dp = 14.dp,
) {
    val scale = min(
        1f,
        min(
            (maxWidthDp.value - framePadding.value * 2) / widthDp,
            (maxHeightDp.value - framePadding.value * 2) / heightDp,
        ),
    ).coerceAtLeast(0.1f)
    val outerW = (widthDp * scale).dp
    val outerH = (heightDp * scale).dp
    Box(
        modifier = modifier
            .clip(backdropShape)
            .background(backdrop)
            .padding(framePadding),
        contentAlignment = Alignment.Center,
    ) {
        Box(modifier = Modifier.size(outerW, outerH)) {
            Box(
                modifier = Modifier
                    .requiredSize(widthDp.dp, heightDp.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        transformOrigin = TransformOrigin(0f, 0f)
                    },
            ) {
                WidgetCanvas(data = data, widthDp = widthDp, heightDp = heightDp)
            }
        }
    }
}

object PreviewBackdrop {
    val default = Brush.linearGradient(
        colors = listOf(Color(0xFF2A3A57), Color(0xFF335C67), Color(0xFF1B2A41)),
    )
    val light = Brush.linearGradient(
        colors = listOf(Color(0xFFDCE9F5), Color(0xFFE7F0E4), Color(0xFFF3E9DD)),
    )
}
