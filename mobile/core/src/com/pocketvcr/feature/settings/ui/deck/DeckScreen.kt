package com.pocketvcr.feature.settings.ui.deck

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.pocketvcr.core.domain.settings.DeckStyle
import com.pocketvcr.core.domain.settings.SoundSet
import com.pocketvcr.core.domain.store.PackChoice
import com.pocketvcr.core.platform.billing.DisplayPrice
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_back
import com.pocketvcr.resources.deck_chooser_in_use
import com.pocketvcr.resources.deck_chooser_note
import com.pocketvcr.resources.deck_chooser_tagline
import com.pocketvcr.resources.deck_chooser_title
import com.pocketvcr.resources.deck_sounds_hear
import com.pocketvcr.resources.deck_sounds_hear_button
import com.pocketvcr.resources.deck_sounds_hear_match
import com.pocketvcr.resources.deck_sounds_match
import com.pocketvcr.resources.deck_sounds_priced
import com.pocketvcr.resources.deck_sounds_stop
import com.pocketvcr.resources.deck_sounds_title
import com.pocketvcr.resources.deck_sounds_unpriced
import com.pocketvcr.resources.store_packs_decks
import com.pocketvcr.ui.components.BandedCard
import com.pocketvcr.ui.components.ColourBar
import com.pocketvcr.ui.components.PackThumb
import com.pocketvcr.ui.components.PriceTag
import com.pocketvcr.ui.components.line
import com.pocketvcr.ui.components.title
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonSize
import com.pocketvcr.ui.kit.ButtonVariant
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.Icon
import com.pocketvcr.ui.kit.IconButton
import com.pocketvcr.ui.kit.RadioGroup
import com.pocketvcr.ui.kit.ScreenTitle
import com.pocketvcr.ui.kit.Separator
import com.pocketvcr.ui.kit.Tag
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.kit.scrollUnderBars
import com.pocketvcr.ui.locals.LocalAppNavigator
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.SleeveColor
import com.pocketvcr.ui.theme.Theme
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.dispatcher.rememberRelay
import dev.stateholder.extensions.HandleEvents
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.metroViewModel
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun DeckScreen(model: DeckModel = metroViewModel()) {
  val navigator = LocalAppNavigator.current
  val state by model.collectAsState()

  HandleEvents(model) { event ->
    when (event) {
      is DeckModel.Event.OpenPack -> navigator.toPack(event.pack)
    }
  }

  val dispatcher =
    rememberDispatcher<DeckAction> { action ->
      when (action) {
        DeckAction.Back -> navigator.back()
        is DeckAction.SetDeck -> model.setDeck(action.deck)
        is DeckAction.SetSounds -> model.setSounds(action.set)
        is DeckAction.Hear -> model.hear(action.option)
      }
    }

  DisposableEffect(model) { onDispose(model::stopHearing) }

  DeckScreen(
    deck = state.deck,
    decks = state.decks,
    sounds = state.soundOption,
    soundOptions = state.soundOptions,
    hearing = state.hearing,
    canHear = state.canHear,
    dispatcher = dispatcher,
  )
}

/**
 * The deck chooser: each deck as a row. The one in use says so, one that is owned is picked
 * with a tap, and one that is not carries its price and opens its pack's page.
 */
@Composable
internal fun DeckScreen(
  deck: DeckStyle,
  decks: List<PackChoice<DeckStyle>>,
  sounds: DeckModel.SoundOption?,
  soundOptions: List<DeckModel.SoundOption>,
  /** The line being heard, or null when none is. */
  hearing: DeckModel.SoundOption?,
  /** False where nothing can sound, so no line has a play button. */
  canHear: Boolean,
  dispatcher: Dispatcher<DeckAction>,
  modifier: Modifier = Modifier,
) {
  Ground(Ground.Counter, modifier = modifier.fillMaxSize()) {
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .scrollUnderBars(rememberScrollState())
          .padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.md),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
    ) {
      IconButton(
        icon = Icons.Back,
        contentDescription = stringResource(Res.string.action_back),
        onClick = dispatcher.rememberRelay(DeckAction.Back),
        elevation = Theme.elevation.sm,
      )
      Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
        ScreenTitle(Res.string.deck_chooser_title)
        Text(Res.string.deck_chooser_tagline, style = Theme.typography.body)
        ColourBar(Modifier.padding(top = Theme.spacing.xxs))
      }
      // The shadows of the cards hang past their right edge, so the column leaves them room.
      Column(
        Modifier.fillMaxWidth().padding(end = Theme.elevation.md, bottom = Theme.elevation.md),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.xl),
      ) {
        BandedCard(stringResource(Res.string.store_packs_decks), SleeveColor.Teal, icon = Icons.Deck) {
          Column(Modifier.selectableGroup()) {
            decks.forEachIndexed { index, choice ->
              if (index > 0) Separator()
              DeckRow(
                choice = choice,
                inUse = choice.value == deck,
                onClick = { dispatcher(DeckAction.SetDeck(choice.value)) },
              )
            }
          }
          if (decks.any { !it.usable }) {
            Separator()
            CardNote(Res.string.deck_chooser_note)
          }
        }
        BandedCard(stringResource(Res.string.deck_sounds_title), SleeveColor.Yellow, icon = Icons.Sound) {
          RadioGroup(
            value = sounds,
            onValueChange = { dispatcher(DeckAction.SetSounds(it.set)) },
            options = soundOptions,
            contentDescription = stringResource(Res.string.deck_sounds_title),
            divided = true,
            trailing =
              if (canHear) {
                { option -> HearButton(option, playing = hearing?.set == option.set && hearing != null, dispatcher) }
              } else {
                null
              },
          ) { option ->
            val name = stringResource(option.set?.pack?.title ?: Res.string.deck_sounds_match)
            when {
              option.usable -> name
              option.price != null -> stringResource(Res.string.deck_sounds_priced, name, option.price.formatted)
              else -> stringResource(Res.string.deck_sounds_unpriced, name)
            }
          }
        }
      }
    }
  }
}

/**
 * One deck as a row of the card. The one in use stands on paper with its tag tilted, and one that
 * is not owned ends in a chevron after its price, since it leads to the store.
 */
@Composable
private fun DeckRow(
  choice: PackChoice<DeckStyle>,
  inUse: Boolean,
  onClick: () -> Unit,
) {
  val pack = choice.value.pack
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .background(if (inUse) Theme.colors.ground else Theme.colors.surface)
        .clickable(role = Role.Button, onClick = onClick)
        .semantics { selected = inUse }
        .padding(horizontal = Theme.spacing.sm, vertical = Theme.spacing.xs),
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    PackThumb(pack, Modifier.width(Theme.sizes.storeThumb))
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs)) {
      Text(pack.title, style = Theme.typography.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
      Text(
        pack.line,
        color = Theme.colors.contentMuted,
        style = Theme.typography.caption,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }
    when {
      inUse -> Tag(Res.string.deck_chooser_in_use, tiltDegrees = InUseTilt, outline = Theme.colors.shadow)
      choice.price != null -> PriceTag(choice.price.formatted)
    }
    if (!choice.usable) Icon(Icons.Chevron, size = Theme.sizes.iconSmall)
  }
}

/** Plays a short run of a line's sounds, or stops it, without picking the line or opening the store. */
@Composable
private fun HearButton(
  option: DeckModel.SoundOption,
  playing: Boolean,
  dispatcher: Dispatcher<DeckAction>,
) {
  val description =
    when {
      playing -> stringResource(Res.string.deck_sounds_stop)
      option.set == null -> stringResource(Res.string.deck_sounds_hear_match)
      else -> stringResource(Res.string.deck_sounds_hear, stringResource(option.set.pack.title))
    }
  // A small pill that says what it does, outlined while idle and lit magenta while it plays.
  Button(
    text = if (playing) Res.string.deck_sounds_stop else Res.string.deck_sounds_hear_button,
    onClick = { dispatcher(DeckAction.Hear(option)) },
    modifier = Modifier.semantics { contentDescription = description },
    variant = if (playing) ButtonVariant.Primary else ButtonVariant.Outline,
    size = ButtonSize.Small,
    leadingIcon = if (playing) Icons.Stop else Icons.Play,
  )
}

/** A note at the foot of a card. */
@Composable
private fun CardNote(text: StringResource) {
  Text(
    text,
    modifier = Modifier.fillMaxWidth().padding(Theme.spacing.md),
    color = Theme.colors.contentMuted,
    style = Theme.typography.caption,
  )
}

private const val InUseTilt = 3f

@Preview
@Composable
private fun DeckScreenPreview() {
  Theme {
    DeckScreen(
      deck = DeckStyle.Combo,
      decks =
        DeckStyle.entries.map { style ->
          PackChoice(
            value = style,
            usable = style <= DeckStyle.Combo,
            price = DisplayPrice("$1.99").takeIf { style > DeckStyle.Combo },
          )
        },
      sounds = DeckModel.SoundOption(set = null),
      soundOptions =
        listOf(DeckModel.SoundOption(set = null)) +
          SoundSet.entries.map { set ->
            DeckModel.SoundOption(
              set = set,
              usable = set <= SoundSet.TopLoader,
              price = DisplayPrice("$0.99").takeIf { set > SoundSet.TopLoader },
            )
          },
      hearing = DeckModel.SoundOption(set = SoundSet.Combo),
      canHear = true,
      dispatcher = {},
    )
  }
}
