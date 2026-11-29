package com.pocketvcr.feature.settings.ui.licences

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.pocketvcr.core.model.licences.Licence
import com.pocketvcr.designsystem.kit.feedback.EmptyState
import com.pocketvcr.designsystem.kit.feedback.Spinner
import com.pocketvcr.designsystem.kit.foundation.GroundSurface
import com.pocketvcr.designsystem.kit.foundation.ProvideGround
import com.pocketvcr.designsystem.kit.foundation.Separator
import com.pocketvcr.designsystem.kit.foundation.Surface
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.preview.WindowPreviews
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.settings.ui.licences.components.LicenceRow
import com.pocketvcr.feature.settings.ui.licences.components.LicenceTextView
import com.pocketvcr.feature.settings.ui.licences.components.LicenceUnreadable
import com.pocketvcr.feature.settings.ui.paneSides
import com.pocketvcr.navigation.AppNavigator
import com.pocketvcr.navigation.LocalSplitPane
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_back
import com.pocketvcr.resources.licences_back_to_list
import com.pocketvcr.resources.licences_empty
import com.pocketvcr.resources.licences_title
import com.pocketvcr.ui.print.ScreenHeader
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.dispatcher.rememberRelay
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.metroViewModel
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun LicencesScreen(
  navigator: AppNavigator,
  model: LicencesModel = metroViewModel(),
) {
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
 * Serves, beside Settings in a two-pane window, as its second half: its heading is a section's, and it has
 * a back button only while a licence's text is open. Leaving is the Settings pane's back button.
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
  GroundSurface(Ground.Counter, modifier = modifier.fillMaxSize()) {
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
      val back = dispatcher.rememberRelay(LicencesAction.Back)
      ScreenHeader(
        title = Res.string.licences_title,
        onBack = back.takeIf { !beside || open != null },
        // Beside Settings there are two back buttons on the screen, which must not read alike.
        backLabel = stringResource(if (beside) Res.string.licences_back_to_list else Res.string.action_back),
        titleStyle = if (beside) Theme.typography.title else Theme.typography.screenTitle,
      )
      // The lists and the text are white cards, so they take the paper colours, whose muted text reads on
      // white. The end padding leaves room for the card's shadow.
      Box(Modifier.fillMaxSize().padding(end = Theme.elevation.md, bottom = Theme.elevation.md)) {
        when (open) {
          is LicencesModel.OpenLicence.Text -> {
            ProvideGround(Ground.Paper) { LicenceTextView(open.name, open.licenceName, open.paragraphs) }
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
  ProvideGround(Ground.Paper) {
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

private class PreviewLicences(
  val loading: Boolean = false,
  val licences: List<Licence> = emptyList(),
  val open: LicencesModel.OpenLicence? = null,
)

private class LicencesProvider : PreviewParameterProvider<PreviewLicences> {
  override val values =
    sequenceOf(
      PreviewLicences(licences = previewLicences()),
      PreviewLicences(loading = true),
      PreviewLicences(),
      PreviewLicences(
        licences = previewLicences(),
        open =
          LicencesModel.OpenLicence.Text(
            name = "Compose Multiplatform",
            licenceName = "Apache License 2.0",
            paragraphs = previewLicenceParagraphs(),
          ),
      ),
      PreviewLicences(
        licences = previewLicences(),
        open = LicencesModel.OpenLicence.Unreadable(name = "Space Grotesk", licenceName = "SIL Open Font License 1.1"),
      ),
    )
}

@Composable
private fun LicencesScreenOf(preview: PreviewLicences) {
  PreviewTheme(Ground.Counter) {
    LicencesScreen(loading = preview.loading, licences = preview.licences, open = preview.open, dispatcher = {})
  }
}

@WindowPreviews
@Composable
private fun LicencesScreenPreview(
  @PreviewParameter(LicencesProvider::class) preview: PreviewLicences,
) {
  LicencesScreenOf(preview)
}

@LargeTextPreview
@Composable
private fun LicencesScreenLargeTextPreview() {
  LicencesScreenOf(PreviewLicences(licences = previewLicences()))
}
