package com.pocketvcr.ui.hardware.deck

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Icon
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.ui.hardware.DeckSkin

/**
 * Makes the whole display the button that opens the tape's list. A tape of one has none. The display reads as that
 * button alone, with what it shows in [description], so a screen reader does not say the counter after it. [label] is
 * the tab's text, for example `3 OF 5`.
 */
@Immutable
internal data class DeckList(
  val label: String,
  val description: String,
  val onOpen: () -> Unit,
)

internal fun Modifier.opensList(list: DeckList?): Modifier =
  if (list == null) {
    this
  } else {
    clickable(role = Role.Button, onClick = list.onOpen).clearAndSetSemantics {
      contentDescription = list.description
      role = Role.Button
      onClick {
        list.onOpen()
        true
      }
    }
  }

/**
 * Lights the tab in the display's own glow: a lit, filled shape reads as something to press on every deck, where a
 * third line of glowing text would not.
 */
@Composable
internal fun DeckListTab(
  label: String,
  skin: DeckSkin,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .heightIn(
          min = Theme.sizes.deckListTab,
        ).background(skin.displayGlow, Theme.shapes.xs),
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xxs, Alignment.CenterHorizontally),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(label, color = skin.displayGround, style = Theme.typography.deck.tab, maxLines = 1)
    Icon(Icons.TapeList, tint = skin.displayGround, size = Theme.sizes.deckTabIcon)
  }
}
