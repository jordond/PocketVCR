package com.pocketvcr.feature.settings.ui.deck

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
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
import com.pocketvcr.resources.deck_sounds_match
import com.pocketvcr.resources.deck_sounds_note
import com.pocketvcr.resources.deck_sounds_priced
import com.pocketvcr.resources.deck_sounds_title
import com.pocketvcr.resources.deck_sounds_unpriced
import com.pocketvcr.ui.components.PackThumb
import com.pocketvcr.ui.components.PriceTag
import com.pocketvcr.ui.components.StandingTag
import com.pocketvcr.ui.components.StoreRow
import com.pocketvcr.ui.components.line
import com.pocketvcr.ui.components.title
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.IconButton
import com.pocketvcr.ui.kit.RadioGroup
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.locals.LocalAppNavigator
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.Theme
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.dispatcher.rememberRelay
import dev.stateholder.extensions.HandleEvents
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.metroViewModel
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
      }
    }

  DeckScreen(
    deck = state.deck,
    decks = state.decks,
    sounds = state.soundOption,
    soundOptions = state.soundOptions,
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
  dispatcher: Dispatcher<DeckAction>,
  modifier: Modifier = Modifier,
) {
  Ground(Ground.Paper, modifier = modifier.fillMaxSize()) {
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .safeDrawingPadding()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.md),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
    ) {
      IconButton(
        icon = Icons.Back,
        contentDescription = stringResource(Res.string.action_back),
        onClick = dispatcher.rememberRelay(DeckAction.Back),
      )
      Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
        Text(Res.string.deck_chooser_title, style = Theme.typography.screenTitle)
        Text(Res.string.deck_chooser_tagline, color = Theme.colors.contentMuted, style = Theme.typography.body)
      }
      // The shadows of the rows hang past their right edge, so the column leaves them room.
      Column(
        Modifier.fillMaxWidth().padding(end = Theme.elevation.md).selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
      ) {
        decks.forEach { choice ->
          val inUse = choice.value == deck
          StoreRow(
            name = stringResource(choice.value.pack.title),
            line = stringResource(choice.value.pack.line),
            onClick = { dispatcher(DeckAction.SetDeck(choice.value)) },
            modifier = Modifier.semantics { selected = inUse },
            tag = {
              when {
                inUse -> StandingTag(stringResource(Res.string.deck_chooser_in_use))
                choice.price != null -> PriceTag(choice.price.formatted)
              }
            },
          ) {
            PackThumb(choice.value.pack, Modifier.fillMaxWidth())
          }
        }
      }
      if (decks.any { !it.usable }) {
        Text(Res.string.deck_chooser_note, color = Theme.colors.contentMuted, style = Theme.typography.caption)
      }
      Text(Res.string.deck_sounds_title, style = Theme.typography.cardTitle)
      RadioGroup(
        value = sounds,
        onValueChange = { dispatcher(DeckAction.SetSounds(it.set)) },
        options = soundOptions,
        contentDescription = stringResource(Res.string.deck_sounds_title),
      ) { option ->
        val name = stringResource(option.set?.pack?.title ?: Res.string.deck_sounds_match)
        when {
          option.usable -> name
          option.price != null -> stringResource(Res.string.deck_sounds_priced, name, option.price.formatted)
          else -> stringResource(Res.string.deck_sounds_unpriced, name)
        }
      }
      Text(Res.string.deck_sounds_note, color = Theme.colors.contentMuted, style = Theme.typography.caption)
    }
  }
}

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
      dispatcher = {},
    )
  }
}
