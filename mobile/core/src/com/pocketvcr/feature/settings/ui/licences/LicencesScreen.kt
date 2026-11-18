package com.pocketvcr.feature.settings.ui.licences

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.pocketvcr.core.domain.licences.Licence
import com.pocketvcr.core.domain.licences.LicenceId
import com.pocketvcr.feature.settings.ui.licences.components.LicenceRow
import com.pocketvcr.feature.settings.ui.licences.components.LicenceTextView
import com.pocketvcr.feature.settings.ui.licences.components.LicenceUnreadable
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_back
import com.pocketvcr.resources.licences_back_to_list
import com.pocketvcr.resources.licences_empty
import com.pocketvcr.resources.licences_title
import com.pocketvcr.ui.components.ColourBar
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.EmptyState
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.IconButton
import com.pocketvcr.ui.kit.ScreenTitle
import com.pocketvcr.ui.kit.Separator
import com.pocketvcr.ui.kit.Spinner
import com.pocketvcr.ui.kit.Surface
import com.pocketvcr.ui.locals.LocalAppNavigator
import com.pocketvcr.ui.navigation.LocalSplitPane
import com.pocketvcr.ui.navigation.paneSides
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.LocalColors
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.theme.colors
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.dispatcher.rememberRelay
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.metroViewModel
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun LicencesScreen(model: LicencesModel = metroViewModel()) {
  val navigator = LocalAppNavigator.current
  val state by model.collectAsState()

  val dispatcher =
    rememberDispatcher<LicencesAction> { action ->
      when (action) {
        LicencesAction.Back -> if (state.open != null) model.closeText() else navigator.back()
        is LicencesAction.Open -> model.open(action.id)
        LicencesAction.CloseText -> model.closeText()
      }
    }
  NavigationBackHandler(
    state = rememberNavigationEventState(NavigationEventInfo.None),
    isBackEnabled = state.open != null,
    onBackCompleted = dispatcher.rememberRelay(LicencesAction.CloseText),
  )

  LicencesScreen(
    loading = state.loading,
    licences = state.licences,
    open = state.open,
    dispatcher = dispatcher,
  )
}

/**
 * Beside Settings in a window with two panes it is that screen's second half: its heading
 * is a section's, and it has a back button only while a licence's text is open, which is all there
 * is to go back from. Leaving is the Settings pane's back button.
 */
@Composable
internal fun LicencesScreen(
  loading: Boolean,
  licences: List<Licence>,
  open: LicencesModel.OpenLicence?,
  dispatcher: Dispatcher<LicencesAction>,
  modifier: Modifier = Modifier,
) {
  val beside = LocalSplitPane.current != null
  Ground(Ground.Counter, modifier = modifier.fillMaxSize()) {
    Column(
      modifier =
        Modifier
          .widthIn(max = if (beside) Theme.sizes.readingMaxWidth else Dp.Unspecified)
          .fillMaxSize()
          .safeDrawingPadding()
          .paneSides()
          .padding(vertical = Theme.spacing.md),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.xl),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
        Row(
          modifier = Modifier.heightIn(min = Theme.sizes.touchTarget),
          horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (!beside || open != null) {
            IconButton(
              icon = Icons.Back,
              // Beside Settings there are two back buttons on the screen, which must not read alike.
              contentDescription =
                stringResource(if (beside) Res.string.licences_back_to_list else Res.string.action_back),
              onClick = dispatcher.rememberRelay(LicencesAction.Back),
              elevation = Theme.elevation.sm,
            )
          }
          ScreenTitle(
            Res.string.licences_title,
            style = if (beside) Theme.typography.title else Theme.typography.screenTitle,
          )
        }
        ColourBar()
      }
      // The lists and the text are white cards, so they take the paper colours, whose muted text
      // reads on white. The end padding leaves room for the card's shadow.
      Box(Modifier.fillMaxSize().padding(end = Theme.elevation.md, bottom = Theme.elevation.md)) {
        when (open) {
          is LicencesModel.OpenLicence.Text -> {
            OnPaper { LicenceTextView(open.name, open.licenceName, open.paragraphs) }
          }
          is LicencesModel.OpenLicence.Unreadable -> {
            LicenceUnreadable(open.name, open.licenceName)
          }
          null -> {
            LicenceListOrNotice(loading, licences, dispatcher)
          }
        }
      }
    }
  }
}

@Composable
private fun LicenceListOrNotice(
  loading: Boolean,
  licences: List<Licence>,
  dispatcher: Dispatcher<LicencesAction>,
) {
  when {
    loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Spinner() }
    licences.isEmpty() -> EmptyState(stringResource(Res.string.licences_empty))
    else -> LicenceList(licences, dispatcher)
  }
}

@Composable
private fun LicenceList(
  licences: List<Licence>,
  dispatcher: Dispatcher<LicencesAction>,
) {
  OnPaper {
    Surface(Modifier.fillMaxSize(), elevation = Theme.elevation.md) {
      LazyColumn {
        items(licences, key = { it.id.value }) { licence ->
          if (licence != licences.first()) Separator()
          LicenceRow(licence, onClick = { dispatcher(LicencesAction.Open(licence.id)) })
        }
      }
    }
  }
}

@Composable
private fun OnPaper(content: @Composable () -> Unit) {
  CompositionLocalProvider(LocalColors provides Ground.Paper.colors, content = content)
}

private class PreviewLicences(
  val loading: Boolean = false,
  val licences: List<Licence> = emptyList(),
  val open: LicencesModel.OpenLicence? = null,
)

private val PreviewLicenceList =
  listOf(
    Licence(LicenceId("compose"), "Compose Multiplatform", "Apache License 2.0"),
    Licence(LicenceId("filmstrip"), "filmstrip", "Apache License 2.0"),
    Licence(LicenceId("font"), "Space Grotesk", "SIL Open Font License 1.1"),
  )

private class LicencesProvider : PreviewParameterProvider<PreviewLicences> {
  override val values =
    sequenceOf(
      PreviewLicences(licences = PreviewLicenceList),
      PreviewLicences(loading = true),
      PreviewLicences(),
      PreviewLicences(
        licences = PreviewLicenceList,
        open =
          LicencesModel.OpenLicence.Text(
            name = "Compose Multiplatform",
            licenceName = "Apache License 2.0",
            paragraphs =
              listOf(
                "Apache License\nVersion 2.0, January 2004",
                "Licensed under the Apache License, Version 2.0 (the \"License\"); you may not use this file " +
                  "except in compliance with the License.",
              ),
          ),
      ),
      PreviewLicences(
        licences = PreviewLicenceList,
        open = LicencesModel.OpenLicence.Unreadable(name = "Space Grotesk", licenceName = "SIL Open Font License 1.1"),
      ),
    )
}

@Preview
@Composable
private fun LicencesScreenPreview(
  @PreviewParameter(LicencesProvider::class) preview: PreviewLicences,
) {
  Theme {
    LicencesScreen(
      loading = preview.loading,
      licences = preview.licences,
      open = preview.open,
      dispatcher = {},
    )
  }
}
