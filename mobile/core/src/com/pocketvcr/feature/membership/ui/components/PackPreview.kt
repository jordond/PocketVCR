package com.pocketvcr.feature.membership.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.pocketvcr.core.domain.look.TapeFormat
import com.pocketvcr.core.domain.settings.DeckStyle
import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.core.domain.store.PackKind
import com.pocketvcr.core.domain.tape.LabelSticker
import com.pocketvcr.core.domain.tape.SleeveStyle
import com.pocketvcr.core.domain.tape.runtime
import com.pocketvcr.core.platform.sound.SoundSample
import com.pocketvcr.feature.membership.ui.pack.PackSample
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.pack_betamax_noise
import com.pocketvcr.resources.pack_betamax_picture
import com.pocketvcr.resources.pack_betamax_text
import com.pocketvcr.resources.pack_broadcast_noise
import com.pocketvcr.resources.pack_broadcast_picture
import com.pocketvcr.resources.pack_broadcast_text
import com.pocketvcr.resources.pack_cctv_noise
import com.pocketvcr.resources.pack_cctv_picture
import com.pocketvcr.resources.pack_cctv_text
import com.pocketvcr.resources.pack_deck_description
import com.pocketvcr.resources.pack_detail_noise
import com.pocketvcr.resources.pack_detail_picture
import com.pocketvcr.resources.pack_detail_text
import com.pocketvcr.resources.pack_hi8_noise
import com.pocketvcr.resources.pack_hi8_picture
import com.pocketvcr.resources.pack_hi8_text
import com.pocketvcr.resources.pack_sleeve_sample
import com.pocketvcr.resources.pack_sleeve_shown
import com.pocketvcr.resources.pack_split_description
import com.pocketvcr.resources.pack_split_house
import com.pocketvcr.resources.pack_split_shown
import com.pocketvcr.resources.pack_stickers
import com.pocketvcr.resources.pack_vhs_noise
import com.pocketvcr.resources.pack_vhs_picture
import com.pocketvcr.resources.pack_vhs_text
import com.pocketvcr.resources.sound_eject
import com.pocketvcr.resources.sound_hear
import com.pocketvcr.resources.sound_pause
import com.pocketvcr.resources.sound_play
import com.pocketvcr.resources.sound_search
import com.pocketvcr.resources.sound_stop
import com.pocketvcr.resources.sound_tape_in
import com.pocketvcr.resources.sound_wind
import com.pocketvcr.ui.components.HardwarePreview
import com.pocketvcr.ui.components.LabelStickerDot
import com.pocketvcr.ui.components.PackThumb
import com.pocketvcr.ui.components.SleeveSamples
import com.pocketvcr.ui.components.SplitPicture
import com.pocketvcr.ui.components.date
import com.pocketvcr.ui.components.moment
import com.pocketvcr.ui.components.tapeLength
import com.pocketvcr.ui.components.text
import com.pocketvcr.ui.components.title
import com.pocketvcr.ui.components.toTapeDate
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Icon
import com.pocketvcr.ui.kit.ScrollingRow
import com.pocketvcr.ui.kit.Separator
import com.pocketvcr.ui.kit.Surface
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.theme.SleeveColor
import com.pocketvcr.ui.theme.Theme
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * What a pack looks or sounds like, which is the only place a pack is tried. A sleeve pack
 * is its four sleeves printed for the customer's newest tape, [sample], and its stickers. With
 * [lead] it is the first sleeve alone, for the takeover. A kind whose content is not built yet is
 * the pack's thumbnail, large.
 */
@Composable
internal fun PackPreview(
  pack: Pack,
  modifier: Modifier = Modifier,
  sample: PackSample = PackSample(),
  lead: Boolean = false,
  onHear: (SoundSample) -> Unit = {},
) {
  val style = SleeveStyle.entries.firstOrNull { it.pack == pack }
  val format = TapeFormat.entries.firstOrNull { it.pack == pack }
  val deck = DeckStyle.entries.firstOrNull { it.pack == pack }
  when {
    pack.kind == PackKind.Decks && deck != null -> {
      HardwarePreview(deck, stringResource(Res.string.pack_deck_description, stringResource(pack.title)), modifier)
    }
    pack.kind == PackKind.Sounds && !lead -> {
      SoundPreview(onHear, modifier)
    }
    pack.kind == PackKind.Sleeves && style != null -> {
      SleevePreview(style, sample, lead, modifier)
    }
    pack.kind == PackKind.Formats && format != null && !lead -> {
      FormatPreview(format, sample, modifier)
    }
    else -> {
      PackThumb(pack, modifier.width(Theme.sizes.packPreview))
    }
  }
}

private val SoundSample.label: StringResource
  get() =
    when (this) {
      SoundSample.TapeIn -> Res.string.sound_tape_in
      SoundSample.Play -> Res.string.sound_play
      SoundSample.Pause -> Res.string.sound_pause
      SoundSample.Search -> Res.string.sound_search
      SoundSample.Wind -> Res.string.sound_wind
      SoundSample.Stop -> Res.string.sound_stop
      SoundSample.Eject -> Res.string.sound_eject
    }

/** What a deck does, as a list to tap: each line plays the pack's sounds for it. */
@Composable
private fun SoundPreview(
  onHear: (SoundSample) -> Unit,
  modifier: Modifier = Modifier,
) {
  val hear = stringResource(Res.string.sound_hear)
  Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
    Surface(Modifier.fillMaxWidth().padding(end = Theme.elevation.sm), elevation = Theme.elevation.sm) {
      Column {
        SoundSample.entries.forEachIndexed { index, sample ->
          if (index > 0) Separator()
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClickLabel = hear) { onHear(sample) }
                .padding(horizontal = Theme.spacing.sm, vertical = Theme.spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(Icons.Play, tint = Theme.colors.primary, size = Theme.sizes.iconSmall)
            Text(sample.label, modifier = Modifier.weight(1f), style = Theme.typography.body)
          }
        }
      }
    }
  }
}

/** What a format changes, as three lines under its picture. */
private class FormatDetails(
  val picture: StringResource,
  val noise: StringResource,
  val text: StringResource,
)

private val TapeFormat.details: FormatDetails
  get() =
    when (this) {
      TapeFormat.Vhs -> {
        FormatDetails(Res.string.pack_vhs_picture, Res.string.pack_vhs_noise, Res.string.pack_vhs_text)
      }
      TapeFormat.Betamax -> {
        FormatDetails(Res.string.pack_betamax_picture, Res.string.pack_betamax_noise, Res.string.pack_betamax_text)
      }
      TapeFormat.Hi8 -> {
        FormatDetails(Res.string.pack_hi8_picture, Res.string.pack_hi8_noise, Res.string.pack_hi8_text)
      }
      TapeFormat.Cctv -> {
        FormatDetails(Res.string.pack_cctv_picture, Res.string.pack_cctv_noise, Res.string.pack_cctv_text)
      }
      TapeFormat.Broadcast -> {
        FormatDetails(
          Res.string.pack_broadcast_picture,
          Res.string.pack_broadcast_noise,
          Res.string.pack_broadcast_text,
        )
      }
    }

/**
 * A format on the customer's newest tape: one frame, VHS on the left and the format on the right,
 * and what the format changes. With no tape, or a frame that cannot be drawn, it is the pack's
 * thumbnail.
 */
@Composable
private fun FormatPreview(
  format: TapeFormat,
  sample: PackSample,
  modifier: Modifier = Modifier,
) {
  val zone = remember { TimeZone.currentSystemDefault() }
  val tape = sample.tape
  val split = sample.split
  val name = stringResource(format.pack.title)
  Column(
    modifier.fillMaxWidth(),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
  ) {
    // The frames take a moment to make, so their place is kept from the start and they fade in.
    if (format != TapeFormat.Vhs && (split != null || sample.pending)) {
      SplitPicture(
        first = split?.house,
        second = split?.format,
        firstName = stringResource(Res.string.pack_split_house),
        secondName = name,
        description = stringResource(Res.string.pack_split_description, name),
      )
      val made = remember(tape?.shotAt, zone) { tape?.shotAt?.toTapeDate(zone) }
      // Empty until the tape is known, so the line's place is kept too.
      Text(
        tape?.let { stringResource(Res.string.pack_split_shown, it.name ?: made?.date().orEmpty(), name) }.orEmpty(),
        modifier = Modifier.fillMaxWidth(),
        color = Theme.colors.contentMuted,
        style = Theme.typography.caption,
      )
    } else {
      PackThumb(format.pack, Modifier.width(Theme.sizes.packPreview))
    }
    val details = format.details
    Surface(Modifier.fillMaxWidth().padding(end = Theme.elevation.sm), elevation = Theme.elevation.sm) {
      Column {
        Detail(Res.string.pack_detail_picture, details.picture)
        Separator()
        Detail(Res.string.pack_detail_noise, details.noise)
        Separator()
        Detail(Res.string.pack_detail_text, details.text)
      }
    }
  }
}

@Composable
private fun Detail(
  label: StringResource,
  value: StringResource,
) {
  Row(
    Modifier.fillMaxWidth().padding(horizontal = Theme.spacing.sm, vertical = Theme.spacing.xs),
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
  ) {
    Text(label, modifier = Modifier.weight(DetailLabelShare), style = Theme.typography.label)
    Text(value, modifier = Modifier.weight(1f - DetailLabelShare), style = Theme.typography.body)
  }
}

private const val DetailLabelShare = 0.38f

@Composable
private fun SleevePreview(
  style: SleeveStyle,
  sample: PackSample,
  lead: Boolean,
  modifier: Modifier = Modifier,
) {
  val zone = remember { TimeZone.currentSystemDefault() }
  val tape = sample.tape
  val made = tape?.let { remember(it.shotAt, zone) { it.shotAt.toTapeDate(zone) } }
  val name = tape?.name ?: made?.date() ?: stringResource(Res.string.pack_sleeve_sample)
  val samples =
    @Composable { samplesModifier: Modifier ->
      SleeveSamples(
        style = style,
        name = name,
        secondLine = made?.let { if (tape.name == null) it.moment() else it.date() }.orEmpty(),
        duration =
          tape
            ?.parts
            ?.runtime()
            ?.tapeLength()
            .orEmpty(),
        picture = sample.picture,
        modifier = samplesModifier,
        only = SleeveColor.Magenta.takeIf { lead },
      )
    }
  if (lead) {
    samples(modifier)
    return
  }
  Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
    samples(Modifier)
    // Kept, empty, while the tape is looked up, so the stickers below do not move when it comes.
    if (tape != null || sample.pending) {
      Text(
        if (tape != null) stringResource(Res.string.pack_sleeve_shown, name) else "",
        color = Theme.colors.contentMuted,
        style = Theme.typography.caption,
      )
    }
    val stickers = LabelSticker.of(style)
    if (stickers.isNotEmpty()) {
      Text(Res.string.pack_stickers, style = Theme.typography.cardTitle)
      ScrollingRow(verticalAlignment = Alignment.CenterVertically) {
        stickers.forEach { LabelStickerDot(it, Modifier.clearAndSetSemantics {}) }
      }
      Text(
        stickers.map { stringResource(it.text) }.joinToString(),
        color = Theme.colors.contentMuted,
        style = Theme.typography.caption,
      )
    }
  }
}
