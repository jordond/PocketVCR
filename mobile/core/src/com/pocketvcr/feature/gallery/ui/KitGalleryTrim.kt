package com.pocketvcr.feature.gallery.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.pocketvcr.feature.trim.ui.SamplePicture
import com.pocketvcr.feature.trim.ui.Tab
import com.pocketvcr.feature.trim.ui.TrimDraft
import com.pocketvcr.feature.trim.ui.TrimSample
import com.pocketvcr.feature.trim.ui.TrimScreen
import com.pocketvcr.feature.trim.ui.components.KeepQuestion
import com.pocketvcr.feature.trim.ui.components.TrimBar
import com.pocketvcr.feature.trim.ui.components.TrimKeys
import com.pocketvcr.feature.trim.ui.components.TrimReadouts
import com.pocketvcr.feature.trim.ui.sampleFrames
import com.pocketvcr.feature.trim.ui.trimState
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.gallery_trim_bar
import com.pocketvcr.resources.gallery_trim_keys
import com.pocketvcr.resources.gallery_trim_question
import com.pocketvcr.resources.gallery_trim_readouts
import com.pocketvcr.resources.gallery_trim_screens
import com.pocketvcr.resources.gallery_trim_show_question
import com.pocketvcr.resources.trim_title
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonVariant
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.locals.LocalReducedMotion
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.Theme
import kotlin.time.Duration.Companion.seconds

/** The width over the height of the phone the design draws the screen on. */
private const val PhoneAspect = 390f / 844f

private val FourMinutes = 240.seconds
private val Part = TrimDraft(114.seconds, 126.seconds, FourMinutes)

/** The trim screen: its bar, its keys, its display, and the screen in each state the design draws. */
@Composable
internal fun TrimSamples() {
  var asking by remember { mutableStateOf(false) }
  Ground(Ground.Night, modifier = Modifier.fillMaxWidth()) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.xxl),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.xl),
    ) {
      Text(Res.string.trim_title, style = Theme.typography.screenTitle)
      SampleGroup(Res.string.gallery_trim_bar) {
        Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
          Bar(Part, place = 120)
          Bar(Part, place = 114, held = Tab.Start)
          Bar(Part, place = 114, window = 99, zoomed = true)
          Bar(Part, place = 160, window = 150, zoomed = true)
          Bar(TrimDraft(114.seconds, FourMinutes, FourMinutes), place = 240)
        }
      }
      SampleGroup(Res.string.gallery_trim_keys) {
        Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
          TrimKeys(playing = false, previewing = false, enabled = true, oneRow = false, dispatcher = {})
          TrimKeys(playing = true, previewing = false, enabled = true, oneRow = false, dispatcher = {})
          TrimKeys(playing = true, previewing = true, enabled = true, oneRow = false, dispatcher = {})
          TrimKeys(playing = false, previewing = false, enabled = false, oneRow = false, dispatcher = {})
          TrimKeys(playing = false, previewing = false, enabled = true, oneRow = true, dispatcher = {})
        }
      }
      SampleGroup(Res.string.gallery_trim_readouts) {
        Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
          TrimReadouts(126.seconds, 114.seconds, 126.seconds, 12.seconds, tapeTime = null, largeText = false)
          TrimReadouts(130.seconds, 0.seconds, FourMinutes, FourMinutes, tapeTime = 462.seconds, largeText = false)
          TrimReadouts(126.seconds, 114.seconds, 126.seconds, 12.seconds, tapeTime = null, largeText = true)
        }
      }
      SampleGroup(Res.string.gallery_trim_screens) {
        Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xl)) {
          TrimSample.entries.filter { it != TrimSample.Ask }.forEach { sample ->
            CompositionLocalProvider(LocalReducedMotion provides (sample == TrimSample.Reduced)) {
              Box(Modifier.fillMaxWidth().aspectRatio(PhoneAspect)) {
                TrimScreen(trimState(sample), picture = { SamplePicture(it) }, dispatcher = {})
              }
            }
          }
        }
      }
      SampleGroup(Res.string.gallery_trim_question) {
        Button(
          text = Res.string.gallery_trim_show_question,
          onClick = { asking = true },
          variant = ButtonVariant.Outline,
        )
        KeepQuestion(visible = asking, dispatcher = { asking = false })
      }
    }
  }
}

@Composable
private fun Bar(
  draft: TrimDraft,
  place: Int,
  window: Int = 0,
  zoomed: Boolean = false,
  held: Tab? = null,
) {
  TrimBar(
    draft = draft,
    place = place.seconds,
    zoomed = zoomed,
    windowStart = window.seconds,
    frames = if (zoomed) sampleFrames(window.seconds) else emptyList(),
    enabled = true,
    dispatcher = {},
    heldTab = held,
  )
}
