package com.pocketvcr.feature.settings.ui.licences

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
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
import com.pocketvcr.resources.licences_empty
import com.pocketvcr.resources.licences_title
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.EmptyState
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.IconButton
import com.pocketvcr.ui.kit.Separator
import com.pocketvcr.ui.kit.Spinner
import com.pocketvcr.ui.kit.Surface
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.locals.LocalAppNavigator
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.Theme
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

@Composable
internal fun LicencesScreen(
  loading: Boolean,
  licences: List<Licence>,
  open: LicencesModel.OpenLicence?,
  dispatcher: Dispatcher<LicencesAction>,
  modifier: Modifier = Modifier,
) {
  Ground(Ground.Paper, modifier = modifier.fillMaxSize()) {
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .safeDrawingPadding()
          .padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.md),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.xl),
    ) {
      Row(
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          icon = Icons.Back,
          contentDescription = stringResource(Res.string.action_back),
          onClick = dispatcher.rememberRelay(LicencesAction.Back),
        )
        Text(Res.string.licences_title, style = Theme.typography.screenTitle)
      }
      when (open) {
        is LicencesModel.OpenLicence.Text -> LicenceTextView(open.name, open.licenceName, open.paragraphs)
        is LicencesModel.OpenLicence.Unreadable -> LicenceUnreadable(open.name, open.licenceName)
        null -> LicenceListOrNotice(loading, licences, dispatcher)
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
  Surface(Modifier.fillMaxSize()) {
    LazyColumn {
      items(licences, key = { it.id.value }) { licence ->
        if (licence != licences.first()) Separator()
        LicenceRow(licence, onClick = { dispatcher(LicencesAction.Open(licence.id)) })
      }
    }
  }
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
