package com.crqch.gitgut.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Typeface
import android.text.SpannableString
import android.text.Spanned
import android.text.style.StyleSpan
import android.util.TypedValue
import android.view.Gravity
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.action
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.ImageProvider
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.unit.ColorProvider
import com.crqch.gitgut.R
import com.crqch.gitgut.config.WidgetFont
import com.crqch.gitgut.config.applyAlpha
import com.crqch.gitgut.config.parseHexColor
import com.crqch.gitgut.ui.config.WidgetConfigActivity
import kotlin.math.max
import kotlin.math.roundToInt

private fun textRemoteViews(
    context: Context,
    font: WidgetFont,
    text: String,
    colorArgb: Int,
    fontSizePx: Float,
    bold: Boolean,
    gravity: Int,
    paddingTop: Int = 0,
    paddingBottom: Int = 0,
): RemoteViews {
    val rv = RemoteViews(context.packageName, font.layoutRes)
    val id = R.id.widget_text
    val content: CharSequence = if (bold && text.isNotEmpty()) {
        SpannableString(text).apply {
            setSpan(StyleSpan(Typeface.BOLD), 0, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    } else {
        text
    }
    rv.setTextViewText(id, content)
    rv.setTextColor(id, colorArgb)
    rv.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_PX, fontSizePx.coerceAtLeast(1f))
    rv.setInt(id, "setGravity", gravity)
    if (paddingTop > 0 || paddingBottom > 0) {
        rv.setViewPadding(id, 0, paddingTop, 0, paddingBottom)
    }
    return rv
}

@Composable
private fun widgetClickAction(
    data: WidgetRenderData,
    appWidgetId: Int,
    onClick: () -> Unit,
): Action = if (data.config.users.isEmpty()) {
    actionStartActivity(
        WidgetConfigActivity::class.java,
        actionParametersOf(
            ActionParameters.Key<Int>(AppWidgetManager.EXTRA_APPWIDGET_ID) to appWidgetId,
            ActionParameters.Key<Boolean>(WidgetConfigActivity.EXTRA_EDIT_MODE) to true,
        ),
    )
} else {
    action(key = "refresh-$appWidgetId") { onClick() }
}

@Composable
fun GraphWidgetContent(
    data: WidgetRenderData,
    appWidgetId: Int,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val size = LocalSize.current
    val density = context.resources.displayMetrics.density.coerceAtLeast(0.5f)
    val widthPx = (size.width.value * density).roundToInt().coerceAtLeast(1)
    val heightPx = (size.height.value * density).roundToInt().coerceAtLeast(1)
    val measurer = remember(data.font) { AndroidTextMeasurer(context, data.font) }
    val layout = remember(widthPx, heightPx, data) {
        WidgetLayoutCalculator.computeGraphLayout(
            widthPx = widthPx,
            heightPx = heightPx,
            density = density,
            paddingDp = data.config.paddingDp,
            showAvatar = data.config.showAvatar,
            showTitle = data.config.showTitle,
            showTotal = data.config.showTotal,
            showMonthLabels = data.config.showMonthLabels,
            titleText = data.title,
            totalText = data.totalText,
            measurer = measurer,
        )
    }

    val gridUri = remember(widthPx, heightPx, data, layout) {
        if (data.emptyMessage != null || layout.geometry.isEmpty) {
            null
        } else {
            val bitmap = GridBitmapRenderer.renderGrid(context, data, layout)
            if (bitmap == null) {
                null
            } else {
                val uri = WidgetBitmapStore.save(
                    context = context,
                    appWidgetId = appWidgetId,
                    widthPx = bitmap.width,
                    heightPx = bitmap.height,
                    bitmap = bitmap,
                )
                bitmap.recycle()
                uri
            }
        }
    }
    val messageUri = remember(widthPx, heightPx, data, layout) {
        val message = data.emptyMessage ?: return@remember null
        val bitmap = GridBitmapRenderer.renderMessage(
            context = context,
            message = message,
            widthPx = layout.message.width,
            heightPx = layout.message.height,
            theme = data.theme,
            font = data.font,
            density = density,
        ) ?: return@remember null
        val uri = WidgetBitmapStore.save(
            context = context,
            appWidgetId = appWidgetId,
            widthPx = bitmap.width,
            heightPx = bitmap.height,
            bitmap = bitmap,
        )
        bitmap.recycle()
        uri
    }
    val avatarBitmap = remember(data, layout.avatarSizePx) {
        if (!data.config.showAvatar || layout.avatarSizePx <= 0) {
            null
        } else {
            data.avatar ?: GridBitmapRenderer.fallbackAvatar(
                initial = data.config.primaryUser(),
                sizePx = layout.avatarSizePx,
                backgroundArgb = parseHexColor(data.theme.colors.accent),
                textArgb = parseHexColor(data.theme.colors.background),
                typeface = measurer.typeface(bold = true),
            )
        }
    }

    val rootModifier = GlanceModifier
        .fillMaxSize()
        .background(ColorProvider(Color(data.theme.backgroundArgb)))
        .cornerRadius(data.config.cornerRadiusDp.dp)
        .clickable(widgetClickAction(data, appWidgetId, onClick))
        .semantics { contentDescription = data.contentDescription }

    Box(modifier = rootModifier, contentAlignment = Alignment.TopStart) {
        Box(
            modifier = GlanceModifier.fillMaxSize().padding(data.config.paddingDp.dp),
            contentAlignment = Alignment.TopStart,
        ) {
            Column(
                modifier = GlanceModifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalAlignment = Alignment.Top,
            ) {
                if (layout.showHeader && layout.headerHeightPx > 0) {
                    HeaderRow(
                        context = context,
                        data = data,
                        layout = layout,
                        density = density,
                        avatarBitmap = avatarBitmap,
                    )
                }

                val targetTop = if (messageUri != null) layout.message.top else layout.gridBitmapTopPx
                val consumed = layout.content.top + if (layout.showHeader) layout.headerHeightPx else 0
                val topGapPx = (targetTop - consumed).coerceAtLeast(0)
                if (topGapPx > 0) {
                    Spacer(GlanceModifier.height((topGapPx / density).dp))
                }

                if (messageUri != null) {
                    val w = layout.message.width
                    val h = layout.message.height
                    if (w > 0 && h > 0) {
                        Box(
                            modifier = GlanceModifier.fillMaxWidth().height((h / density).dp),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            Image(
                                provider = ImageProvider(messageUri),
                                contentDescription = null,
                                modifier = GlanceModifier.size((w / density).dp, (h / density).dp),
                                contentScale = ContentScale.FillBounds,
                            )
                        }
                    }
                } else if (gridUri != null && layout.gridBitmapWidthPx > 0 && layout.gridBitmapHeightPx > 0) {
                    val w = layout.gridBitmapWidthPx
                    val h = layout.gridBitmapHeightPx
                    Box(
                        modifier = GlanceModifier.fillMaxWidth().height((h / density).dp),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Image(
                            provider = ImageProvider(gridUri),
                            contentDescription = null,
                            modifier = GlanceModifier.size((w / density).dp, (h / density).dp),
                            contentScale = ContentScale.FillBounds,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderRow(
    context: Context,
    data: WidgetRenderData,
    layout: GraphLayout,
    density: Float,
    avatarBitmap: android.graphics.Bitmap?,
) {
    val headerHeightDp = (layout.headerHeightPx / density).dp
    val showTitle = data.config.showTitle && layout.titleWidthPx > 0 && layout.titleFontPx > 0f
    val showTotal = data.config.showTotal && layout.totalWidthPx > 0 && layout.totalFontPx > 0f
    val showAvatar = data.config.showAvatar && layout.avatarSizePx > 0 && avatarBitmap != null
    Row(
        modifier = GlanceModifier.fillMaxWidth().height(headerHeightDp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.Start,
    ) {
        if (showAvatar) {
            Image(
                provider = ImageProvider(avatarBitmap!!),
                contentDescription = null,
                modifier = GlanceModifier.size((layout.avatarSizePx / density).dp),
                contentScale = ContentScale.Crop,
            )
            if (showTitle || showTotal) {
                Spacer(GlanceModifier.width((layout.innerGapPx / density).dp))
            }
        }
        if (showTitle) {
            val rv = textRemoteViews(
                context = context,
                font = data.font,
                text = data.title,
                colorArgb = parseHexColor(data.theme.colors.text),
                fontSizePx = layout.titleFontPx,
                bold = false,
                gravity = Gravity.START or Gravity.CENTER_VERTICAL,
            )
            AndroidRemoteViews(
                remoteViews = rv,
                modifier = GlanceModifier
                    .width((layout.titleWidthPx / density).dp)
                    .height(headerHeightDp),
            )
        }
        if (showTitle && showTotal) {
            Spacer(GlanceModifier.width((layout.innerGapPx / density).dp))
        }
        if (!showTitle && showTotal) {
            val avatarBlock = if (showAvatar) layout.avatarSizePx + layout.innerGapPx else 0
            val spacerPx = max(0, layout.content.width - avatarBlock - layout.totalWidthPx)
            if (spacerPx > 0) Spacer(GlanceModifier.width((spacerPx / density).dp))
        }
        if (showTotal) {
            val rv = textRemoteViews(
                context = context,
                font = data.font,
                text = data.totalText,
                colorArgb = parseHexColor(data.theme.colors.accent),
                fontSizePx = layout.totalFontPx,
                bold = true,
                gravity = Gravity.END or Gravity.CENTER_VERTICAL,
            )
            AndroidRemoteViews(
                remoteViews = rv,
                modifier = GlanceModifier
                    .width((layout.totalWidthPx / density).dp)
                    .height(headerHeightDp),
            )
        }
    }
}

@Composable
fun NumberWidgetContent(
    data: WidgetRenderData,
    appWidgetId: Int,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val size = LocalSize.current
    val density = context.resources.displayMetrics.density.coerceAtLeast(0.5f)
    val widthPx = (size.width.value * density).roundToInt().coerceAtLeast(1)
    val heightPx = (size.height.value * density).roundToInt().coerceAtLeast(1)
    val measurer = remember(data.font) { AndroidTextMeasurer(context, data.font) }
    val layout = remember(widthPx, heightPx, data) {
        WidgetLayoutCalculator.computeNumberLayout(
            widthPx = widthPx,
            heightPx = heightPx,
            density = density,
            paddingDp = data.config.paddingDp,
            showCaption = data.config.showCaption,
            numberText = data.totalText,
            captionText = "contributions",
            measurer = measurer,
        )
    }

    val messageUri = remember(widthPx, heightPx, data, layout) {
        val message = data.emptyMessage ?: return@remember null
        val bitmap = GridBitmapRenderer.renderMessage(
            context = context,
            message = message,
            widthPx = layout.content.width,
            heightPx = layout.content.height,
            theme = data.theme,
            font = data.font,
            density = density,
        ) ?: return@remember null
        val uri = WidgetBitmapStore.save(
            context = context,
            appWidgetId = appWidgetId,
            widthPx = bitmap.width,
            heightPx = bitmap.height,
            bitmap = bitmap,
        )
        bitmap.recycle()
        uri
    }

    val rootModifier = GlanceModifier
        .fillMaxSize()
        .background(ColorProvider(Color(data.theme.backgroundArgb)))
        .cornerRadius(data.config.cornerRadiusDp.dp)
        .clickable(widgetClickAction(data, appWidgetId, onClick))
        .semantics { contentDescription = data.contentDescription }

    Box(modifier = rootModifier, contentAlignment = Alignment.Center) {
        Box(
            modifier = GlanceModifier.fillMaxSize().padding(data.config.paddingDp.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (messageUri != null && layout.content.width > 0 && layout.content.height > 0) {
                Image(
                    provider = ImageProvider(messageUri),
                    contentDescription = null,
                    modifier = GlanceModifier
                        .width((layout.content.width / density).dp)
                        .height((layout.content.height / density).dp),
                    contentScale = ContentScale.FillBounds,
                )
            } else Column(
                modifier = GlanceModifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (layout.numberArea.width > 0 && layout.numberArea.height > 0) {
                    val shift = layout.opticalShiftPx.roundToInt()
                    val rv = textRemoteViews(
                        context = context,
                        font = data.font,
                        text = data.totalText,
                        colorArgb = parseHexColor(data.theme.colors.accent),
                        fontSizePx = layout.numberFontPx,
                        bold = true,
                        gravity = Gravity.CENTER,
                        paddingTop = max(0, shift * 2),
                        paddingBottom = max(0, -shift * 2),
                    )
                    AndroidRemoteViews(
                        remoteViews = rv,
                        modifier = GlanceModifier
                            .width((layout.numberArea.width / density).dp)
                            .height((layout.numberArea.height / density).dp),
                    )
                }
                if (layout.showCaption && layout.captionHeightPx > 0) {
                    if (layout.captionGapPx > 0) {
                        Spacer(GlanceModifier.height((layout.captionGapPx / density).dp))
                    }
                    val captionRgb = applyAlpha(parseHexColor(data.theme.colors.text), 0.72f)
                    val rv = textRemoteViews(
                        context = context,
                        font = data.font,
                        text = "contributions",
                        colorArgb = captionRgb,
                        fontSizePx = layout.captionFontPx,
                        bold = false,
                        gravity = Gravity.CENTER,
                    )
                    AndroidRemoteViews(
                        remoteViews = rv,
                        modifier = GlanceModifier
                            .width((layout.content.width / density).dp)
                            .height((layout.captionHeightPx / density).dp),
                    )
                }
            }
        }
    }
}
