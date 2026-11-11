package app.bekindrewind.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import app.bekindrewind.resources.Res
import app.bekindrewind.resources.action_more
import app.bekindrewind.resources.tape_actions
import app.bekindrewind.resources.tape_missing
import app.bekindrewind.ui.icons.Icons
import app.bekindrewind.ui.kit.Icon
import app.bekindrewind.ui.kit.OutlineOverlay
import app.bekindrewind.ui.kit.Sticker
import app.bekindrewind.ui.kit.StickerSize
import app.bekindrewind.ui.kit.Tag
import app.bekindrewind.ui.kit.Text
import app.bekindrewind.ui.kit.pressIntoShadow
import app.bekindrewind.ui.kit.rememberPressProgress
import app.bekindrewind.ui.theme.LocalContentColor
import app.bekindrewind.ui.theme.ShadowCast
import app.bekindrewind.ui.theme.SleeveColor
import app.bekindrewind.ui.theme.Theme
import app.bekindrewind.ui.theme.fadedFill
import org.jetbrains.compose.resources.stringResource

private const val ThumbnailAspectRatio = 4f / 3f
private const val NameMaxLines = 2
private const val StickerTiltDegrees = 12f
private const val ScanLinePitchInBorders = 2f
private const val ScanLineWidthInBorders = 0.5f

private val Desaturate = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

/**
 * A tape on the shelf, drawn as its printed sleeve: the label picture, the tape's [name], a
 * [secondLine] and the [duration]. The name is the date the video was shot unless the user renamed
 * the tape, and the caller formats all three.
 *
 * [thumbnail] fills a 4:3 window. Without it the window shows blank scan lines, which is also what
 * to show while the picture loads. A tape that is not [available] (its video is missing) loses its
 * colour and shows a "Missing" tag in place of the duration; it still reports taps.
 *
 * [sticker] is the text of a small sticker on the top corner, which pops in when it appears.
 * [onLongClick] and [onMoreClick] both open the tape's actions; the more button shows only when
 * [onMoreClick] is given. The sleeve presses into its shadow, so leave [Theme.elevation]'s `md`
 * clear to its right and below it.
 */
@Composable
fun TapeSleeve(
    name: String,
    secondLine: String,
    duration: String,
    sleeveColor: SleeveColor,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    available: Boolean = true,
    sticker: String? = null,
    onLongClick: (() -> Unit)? = null,
    onMoreClick: (() -> Unit)? = null,
    thumbnail: (@Composable () -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val press = rememberPressProgress(interactionSource)

    val colors = Theme.colors
    val shape = Theme.shapes.sm
    val fill = if (available) sleeveColor.fill else sleeveColor.fadedFill

    CompositionLocalProvider(LocalContentColor provides sleeveColor.content) {
        Box(
            modifier =
                modifier.pressIntoShadow(
                    progress = press,
                    elevation = Theme.elevation.md,
                    shape = shape,
                    shadowColor = colors.shadow,
                    cast = ShadowCast.Diagonal,
                ),
        ) {
            Column(
                modifier =
                    Modifier
                        .clip(shape)
                        .background(fill)
                        .border(
                            width = Theme.borders.regular,
                            color = if (focused) colors.focusRing else colors.outline,
                            shape = shape,
                        ).combinedClickable(
                            interactionSource = interactionSource,
                            indication = null,
                            role = Role.Button,
                            onLongClickLabel = stringResource(Res.string.tape_actions),
                            onLongClick = onLongClick,
                            onClick = onClick,
                        ).padding(Theme.borders.regular + Theme.spacing.xs),
                verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
            ) {
                Thumbnail(available = available, content = thumbnail)
                Titles(name = name, secondLine = secondLine)
                if (available) {
                    Tag(duration, color = colors.surface, style = Theme.typography.caption)
                } else {
                    Tag(Res.string.tape_missing, color = colors.danger)
                }
            }
            if (onMoreClick != null) {
                MoreButton(sleeveColor = sleeveColor, fill = fill, onClick = onMoreClick)
            }
            if (sticker != null) {
                Sticker(
                    text = sticker,
                    modifier =
                        Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = Theme.spacing.sm, y = -Theme.spacing.sm),
                    tiltDegrees = StickerTiltDegrees,
                    size = StickerSize.Small,
                )
            }
        }
    }
}

@Composable
private fun Thumbnail(available: Boolean, content: (@Composable () -> Unit)?) {
    val shape = Theme.shapes.xs
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .aspectRatio(ThumbnailAspectRatio)
                .then(
                    if (available) Modifier else Modifier.graphicsLayer { colorFilter = Desaturate },
                ).clip(shape),
        propagateMinConstraints = true,
    ) {
        if (content != null) content() else BlankPicture()
        OutlineOverlay(shape = shape, width = Theme.borders.thin)
    }
}

@Composable
private fun BlankPicture() {
    val ground = Theme.colors.contentMuted
    val line = Theme.colors.shadow
    val border = Theme.borders.thin
    Box(
        Modifier.drawBehind {
            drawRect(ground)
            val pitch = border.toPx() * ScanLinePitchInBorders
            val width = border.toPx() * ScanLineWidthInBorders
            var y = pitch / 2
            while (y < size.height) {
                drawLine(line, Offset(0f, y), Offset(size.width, y), strokeWidth = width)
                y += pitch
            }
        },
    )
}

/**
 * The name may take two lines. The block is as tall as two lines of name and the second line
 * whatever the name's length, so that sleeves in a row are the same height. The height comes from
 * laying out empty lines in the same styles, because a font's own metrics can make a line taller
 * than the style's line height.
 */
@Composable
private fun Titles(name: String, secondLine: String) {
    val nameStyle = Theme.typography.cardTitle
    val secondStyle = Theme.typography.label

    Box {
        Column(Modifier.clearAndSetSemantics {}) {
            Text(text = "", style = nameStyle, minLines = NameMaxLines)
            Text(text = "", style = secondStyle)
        }
        Column {
            Text(
                text = name,
                style = nameStyle,
                overflow = TextOverflow.Ellipsis,
                maxLines = NameMaxLines,
            )
            Text(
                text = secondLine,
                style = secondStyle,
                overflow = TextOverflow.Ellipsis,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun BoxScope.MoreButton(
    sleeveColor: SleeveColor,
    fill: Color,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val shape = Theme.shapes.circle

    Box(
        modifier =
            Modifier
                .align(Alignment.BottomEnd)
                .size(Theme.sizes.touchTarget)
                .clip(shape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick,
                ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier
                    .size(Theme.sizes.iconSmall + Theme.spacing.xs)
                    .then(if (pressed) Modifier.background(sleeveColor.content, shape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon = Icons.More,
                contentDescription = stringResource(Res.string.action_more),
                tint = if (pressed) fill else sleeveColor.content,
                size = Theme.sizes.iconSmall,
            )
        }
    }
}
