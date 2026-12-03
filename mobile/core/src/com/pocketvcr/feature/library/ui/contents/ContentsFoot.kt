package com.pocketvcr.feature.library.ui.contents

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.model.tape.PictureTurn
import com.pocketvcr.designsystem.motion.LocalReducedMotion
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.feature.library.ui.contents.ContentsFoot.Kind
import com.pocketvcr.feature.library.ui.contents.components.ContentsAddVideos
import com.pocketvcr.feature.library.ui.contents.components.ContentsDropStrip
import com.pocketvcr.feature.library.ui.contents.components.ContentsDropTarget
import com.pocketvcr.feature.library.ui.contents.components.ContentsPickedCard
import com.pocketvcr.feature.library.ui.contents.components.ContentsPickedStrip
import com.pocketvcr.feature.library.ui.contents.components.ContentsPictureCard
import com.pocketvcr.feature.library.ui.contents.components.ContentsPictureStrip
import com.pocketvcr.feature.library.ui.contents.components.ContentsStrip
import com.pocketvcr.feature.library.ui.contents.components.ContentsTrimCard
import com.pocketvcr.feature.library.ui.contents.components.ContentsTrimStrip
import com.pocketvcr.feature.library.ui.contents.components.StripDrag
import com.pocketvcr.ui.contents.ContentsEntry
import dev.stateholder.dispatcher.Dispatcher
import kotlinx.datetime.TimeZone

/**
 * Holds what the bar at the foot of the screen shows, with all it needs, so a bar on its way out still draws what it
 * showed after the screen has moved on.
 */
@Immutable
internal sealed interface ContentsFoot {
  val kind: Kind

  enum class Kind { Add, Drop, Picked, Picture, Trim }

  data class Add(
    val note: TapeContentsModel.Note?,
  ) : ContentsFoot {
    override val kind = Kind.Add
  }

  data object Drop : ContentsFoot {
    override val kind = Kind.Drop
  }

  data class Picked(
    val entry: ContentsEntry,
    val index: Int,
    val videos: Int,
    val numbered: Int,
    val picture: ImageBitmap?,
  ) : ContentsFoot {
    override val kind = Kind.Picked
  }

  data class Picture(
    val entry: ContentsEntry,
    val turn: PictureTurn,
  ) : ContentsFoot {
    override val kind = Kind.Picture
  }

  data class Trim(
    val entry: ContentsEntry,
    val lane: TrimLane,
  ) : ContentsFoot {
    override val kind = Kind.Trim
  }
}

/**
 * Raises the new bar from the foot as the old one drops away. A different video picked keeps its bar in place.
 * On the wide screen's pane the bars are cards instead of sheets.
 */
@Composable
internal fun ContentsFootBar(
  foot: ContentsFoot,
  wide: Boolean,
  drag: StripDrag,
  cut: MutableState<PictureCut>,
  zone: TimeZone,
  onDone: () -> Unit,
  onPicture: () -> Unit,
  onPictureDone: () -> Unit,
  dispatcher: Dispatcher<TapeContentsAction>,
  modifier: Modifier = Modifier,
) {
  val reduced = LocalReducedMotion.current
  AnimatedContent(
    targetState = foot,
    modifier = modifier,
    transitionSpec = { footSwap(reduced) },
    contentAlignment = Alignment.BottomCenter,
    contentKey = { it.kind },
    label = "ContentsFoot",
  ) { shown ->
    when (shown) {
      is ContentsFoot.Trim -> {
        if (wide) {
          ContentsTrimCard(
            shown.entry,
            shown.lane,
            dispatcher,
          )
        } else {
          ContentsTrimStrip(shown.entry, shown.lane, dispatcher)
        }
      }
      ContentsFoot.Drop -> {
        if (wide) ContentsDropTarget(drag) else ContentsDropStrip(drag)
      }
      is ContentsFoot.Picture -> {
        if (wide) {
          ContentsPictureCard(shown.entry, shown.turn, cut, onPictureDone, dispatcher)
        } else {
          ContentsPictureStrip(shown.entry, shown.turn, cut, onPictureDone, dispatcher)
        }
      }
      is ContentsFoot.Picked -> {
        if (wide) {
          ContentsPickedCard(
            shown.entry,
            shown.index,
            shown.videos,
            shown.numbered,
            shown.picture,
            zone,
            onDone,
            onPicture,
            dispatcher,
          )
        } else {
          ContentsPickedStrip(
            shown.entry,
            shown.index,
            shown.videos,
            shown.numbered,
            shown.picture,
            zone,
            onDone,
            onPicture,
            dispatcher,
          )
        }
      }
      is ContentsFoot.Add -> {
        if (wide) ContentsAddVideos(shown.note, dispatcher) else ContentsStrip(shown.note, dispatcher)
      }
    }
  }
}

// A held block swaps the bar for the drop target at once, since the finger is already on its way there.
private fun AnimatedContentTransitionScope<ContentsFoot>.footSwap(reduced: Boolean): ContentTransform {
  val quick = initialState.kind == Kind.Drop || targetState.kind == Kind.Drop
  val length = if (quick) Motion.Fast else Motion.Base
  val enter = fadeIn(tween(length, easing = Motion.EaseOut))
  val exit = fadeOut(tween(length, easing = Motion.EaseIn))
  val sizing = SizeTransform(clip = false) { _, _ -> tween(length, easing = Motion.Standard) }
  if (reduced) return (enter togetherWith exit).using(sizing)
  return (enter + slideInVertically(tween(length, easing = Motion.EaseOut)) { it })
    .togetherWith(exit + slideOutVertically(tween(length, easing = Motion.EaseIn)) { it })
    .using(sizing)
}
