package com.pocketvcr.ui.components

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
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Icon
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.theme.Theme

/**
 * The foot of a deck's display that says which video of the tape is playing, which also makes the
 * whole display the button that opens the list. A tape of one has none. The display reads as that
 * button alone: what it shows is in its description, so a reader does not say the counter after it.
 */
@Immutable
data class DeckList(
  /** For example `3 OF 5`. */
  val label: String,
  val description: String,
  val onOpen: () -> Unit,
)

/** The display as a button, for a deck whose tape has a list. */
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
 * A tab lit in the display's own glow, with dark lettering and the list mark: a lit, filled shape
 * reads as something to press on every deck, where a third line of glowing text would not.
 */
@Composable
internal fun ListTab(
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
    Text(label, color = skin.displayGround, style = Theme.typography.deckTab, maxLines = 1)
    Icon(Icons.TapeList, tint = skin.displayGround, size = Theme.sizes.deckTabIcon)
  }
}
