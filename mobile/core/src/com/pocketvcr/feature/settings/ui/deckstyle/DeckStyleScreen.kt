package com.pocketvcr.feature.settings.ui.deckstyle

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
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.settings.DeckStyle
import com.pocketvcr.core.model.settings.SoundSet
import com.pocketvcr.core.model.store.PackChoice
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonSize
import com.pocketvcr.designsystem.kit.button.ButtonVariant
import com.pocketvcr.designsystem.kit.button.Icon
import com.pocketvcr.designsystem.kit.foundation.GroundSurface
import com.pocketvcr.designsystem.kit.foundation.Separator
import com.pocketvcr.designsystem.kit.input.RadioGroup
import com.pocketvcr.designsystem.kit.layout.scrollUnderBars
import com.pocketvcr.designsystem.kit.text.ScreenTitle
import com.pocketvcr.designsystem.kit.text.Tag
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.preview.WindowPreviews
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.settings.ui.previewPackPrice
import com.pocketvcr.navigation.AppNavigator
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.deck_chooser_in_use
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
import com.pocketvcr.resources.picture_members_only
import com.pocketvcr.resources.store_packs_decks
import com.pocketvcr.ui.copy.line
import com.pocketvcr.ui.copy.title
import com.pocketvcr.ui.membership.MemberChip
import com.pocketvcr.ui.print.BackButton
import com.pocketvcr.ui.print.BandedCard
import com.pocketvcr.ui.print.ColourBar
import com.pocketvcr.ui.store.PackThumb
import com.pocketvcr.ui.store.PriceTag
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.dispatcher.rememberRelay
import dev.stateholder.extensions.HandleEvents
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.metroViewModel
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun DeckStyleScreen(
  navigator: AppNavigator,
  model: DeckStyleModel = metroViewModel(),
) {
  val state by model.collectAsState()

  HandleEvents(model) { event ->
    when (event) {
      is DeckStyleModel.Event.OpenPack -> navigator.toPack(event.pack)
    }
  }

  val dispatcher =
    rememberDispatcher<DeckStyleAction> { action ->
      when (action) {
        DeckStyleAction.Back -> navigator.back()
        is DeckStyleAction.SetDeck -> model.setDeck(action.deck)
        is DeckStyleAction.SetSounds -> model.setSounds(action.set)
        is DeckStyleAction.Hear -> model.hear(action.option)
      }
    }

  DisposableEffect(model) { onDispose(model::stopHearing) }

  DeckStyleScreen(
    deck = state.deck,
    decks = state.decks,
    sounds = state.soundOption,
    soundOptions = state.soundOptions,
    hearing = state.hearing,
    canHear = state.canHear,
    dispatcher = dispatcher,
  )
}

@Composable
internal fun DeckStyleScreen(
  deck: DeckStyle,
  decks: List<PackChoice<DeckStyle>>,
  sounds: DeckStyleModel.SoundOption?,
  soundOptions: List<DeckStyleModel.SoundOption>,
  hearing: DeckStyleModel.SoundOption?,
  canHear: Boolean,
  dispatcher: Dispatcher<DeckStyleAction>,
  modifier: Modifier = Modifier,
) {
  GroundSurface(Ground.Counter, modifier = modifier.fillMaxSize()) {
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .scrollUnderBars(rememberScrollState())
          .padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.md),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
    ) {
      BackButton(onClick = dispatcher.rememberRelay(DeckStyleAction.Back))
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
                onClick = { dispatcher(DeckStyleAction.SetDeck(choice.value)) },
              )
            }
          }
        }
        BandedCard(stringResource(Res.string.deck_sounds_title), SleeveColor.Yellow, icon = Icons.Sound) {
          RadioGroup(
            value = sounds,
            onValueChange = { dispatcher(DeckStyleAction.SetSounds(it.set)) },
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

// One that is not owned ends in a chevron after its price, or after the member chip for a members' deck a guest lacks,
// since it leads to the store or the members' gate.
@Composable
private fun DeckRow(
  choice: PackChoice<DeckStyle>,
  inUse: Boolean,
  onClick: () -> Unit,
) {
  val pack = choice.value.pack
  val membersOnly = stringResource(Res.string.picture_members_only)
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .background(if (inUse) Theme.colors.ground else Theme.colors.surface)
        .clickable(role = Role.Button, onClick = onClick)
        .semantics {
          selected = inUse
          if (choice.membersOnly) stateDescription = membersOnly
        }.padding(horizontal = Theme.spacing.sm, vertical = Theme.spacing.xs),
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
      choice.membersOnly -> MemberChip()
    }
    if (!choice.usable) Icon(Icons.Chevron, size = Theme.sizes.iconSmall)
  }
}

@Composable
private fun HearButton(
  option: DeckStyleModel.SoundOption,
  playing: Boolean,
  dispatcher: Dispatcher<DeckStyleAction>,
) {
  val description =
    when {
      playing -> stringResource(Res.string.deck_sounds_stop)
      option.set == null -> stringResource(Res.string.deck_sounds_hear_match)
      else -> stringResource(Res.string.deck_sounds_hear, stringResource(option.set.pack.title))
    }
  Button(
    text = if (playing) Res.string.deck_sounds_stop else Res.string.deck_sounds_hear_button,
    onClick = { dispatcher(DeckStyleAction.Hear(option)) },
    modifier = Modifier.semantics { contentDescription = description },
    variant = if (playing) ButtonVariant.Primary else ButtonVariant.Outline,
    size = ButtonSize.Small,
    leadingIcon = if (playing) Icons.Stop else Icons.Play,
  )
}

private const val InUseTilt = 3f

private class PreviewDeckStyleScreen(
  val deck: DeckStyle = DeckStyle.Combo,
  val sounds: SoundSet? = null,
  val hearing: SoundSet? = null,
  val canHear: Boolean = true,
  val allOwned: Boolean = false,
)

private class DeckStyleScreenProvider : PreviewParameterProvider<PreviewDeckStyleScreen> {
  override val values =
    sequenceOf(
      PreviewDeckStyleScreen(),
      PreviewDeckStyleScreen(sounds = SoundSet.TopLoader, hearing = SoundSet.Combo),
      PreviewDeckStyleScreen(canHear = false),
      PreviewDeckStyleScreen(deck = DeckStyle.entries.last(), allOwned = true),
    )
}

@Composable
private fun DeckStyleScreenOf(preview: PreviewDeckStyleScreen) {
  PreviewTheme(Ground.Counter) {
    DeckStyleScreen(
      deck = preview.deck,
      decks =
        DeckStyle.entries.map { style ->
          val owned = preview.allOwned || style <= DeckStyle.Combo
          val members = !owned && style.pack.members
          PackChoice(
            value = style,
            usable = owned,
            price = previewPackPrice().takeIf { !owned && !members },
            membersOnly = members,
          )
        },
      sounds = DeckStyleModel.SoundOption(set = preview.sounds),
      soundOptions =
        listOf(DeckStyleModel.SoundOption(set = null)) +
          SoundSet.entries.map { set ->
            val owned = preview.allOwned || set <= SoundSet.TopLoader
            DeckStyleModel.SoundOption(
              set = set,
              usable = owned,
              price = previewPackPrice().takeIf { !owned },
            )
          },
      hearing = preview.hearing?.let { DeckStyleModel.SoundOption(set = it) },
      canHear = preview.canHear,
      dispatcher = {},
    )
  }
}

@WindowPreviews
@Composable
private fun DeckStyleScreenPreview(
  @PreviewParameter(DeckStyleScreenProvider::class) preview: PreviewDeckStyleScreen,
) {
  DeckStyleScreenOf(preview)
}

@LargeTextPreview
@Composable
private fun DeckStyleScreenLargeTextPreview() {
  DeckStyleScreenOf(PreviewDeckStyleScreen())
}
