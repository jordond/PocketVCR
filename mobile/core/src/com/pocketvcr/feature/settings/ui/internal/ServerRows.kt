package com.pocketvcr.feature.settings.ui.internal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import com.pocketvcr.core.domain.config.ServerAddress
import com.pocketvcr.core.domain.config.SyncOutcome
import com.pocketvcr.feature.settings.ui.components.ActionRow
import com.pocketvcr.feature.settings.ui.components.StackedRow
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.internal_fetch_now
import com.pocketvcr.resources.internal_fetch_now_note
import com.pocketvcr.resources.internal_install_id
import com.pocketvcr.resources.internal_install_id_copy
import com.pocketvcr.resources.internal_install_id_failed
import com.pocketvcr.resources.internal_install_id_unread
import com.pocketvcr.resources.internal_last_synced
import com.pocketvcr.resources.internal_last_synced_never
import com.pocketvcr.resources.internal_server
import com.pocketvcr.resources.internal_server_asking
import com.pocketvcr.resources.internal_server_document
import com.pocketvcr.resources.internal_server_document_none
import com.pocketvcr.resources.internal_server_placeholder
import com.pocketvcr.resources.internal_server_production
import com.pocketvcr.resources.internal_server_use
import com.pocketvcr.resources.internal_sync_changed
import com.pocketvcr.resources.internal_sync_failed
import com.pocketvcr.resources.internal_sync_no_server
import com.pocketvcr.resources.internal_sync_not_modified
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonSize
import com.pocketvcr.ui.kit.ButtonVariant
import com.pocketvcr.ui.kit.Separator
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.kit.TextField
import com.pocketvcr.ui.theme.Theme
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The store display group's rows about the server: its last answer, a fetch, which server is asked,
 * and the install id it is asked with.
 */
@Composable
internal fun ColumnScope.ServerRows(
  server: ServerState,
  dispatcher: Dispatcher<InternalSettingsAction>,
) {
  StackedRow(Res.string.internal_server_document) {
    Text(
      server.document ?: stringResource(Res.string.internal_server_document_none),
      color = Theme.colors.contentMuted,
      style = Theme.typography.caption,
    )
  }
  Separator()
  StackedRow(Res.string.internal_last_synced) {
    Text(
      server.syncedAt ?: stringResource(Res.string.internal_last_synced_never),
      color = Theme.colors.contentMuted,
      style = Theme.typography.body,
    )
    server.last?.let { Text(it.label, color = Theme.colors.contentMuted, style = Theme.typography.caption) }
  }
  Separator()
  ActionRow(
    label = Res.string.internal_fetch_now,
    onClick = dispatcher.rememberRelay(InternalSettingsAction.FetchNow),
    note = Res.string.internal_fetch_now_note,
  )
  Separator()
  StackedRow(Res.string.internal_server) {
    // Made again when the stored address is read or changed, so the field starts on it.
    val typed = remember(server.chosen) { TextFieldState(server.chosen?.value.orEmpty()) }
    Text(
      stringResource(Res.string.internal_server_asking, (server.chosen ?: ServerAddress.Production).value),
      color = Theme.colors.contentMuted,
      style = Theme.typography.caption,
    )
    TextField(
      state = typed,
      modifier = Modifier.fillMaxWidth(),
      placeholder = stringResource(Res.string.internal_server_placeholder),
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
      Button(
        text = Res.string.internal_server_use,
        onClick = { dispatcher(InternalSettingsAction.ChooseServer(typed.text.toString())) },
        variant = ButtonVariant.Outline,
        size = ButtonSize.Small,
      )
      Button(
        text = Res.string.internal_server_production,
        onClick = dispatcher.rememberRelay(InternalSettingsAction.ChooseServer(null)),
        variant = ButtonVariant.Outline,
        size = ButtonSize.Small,
      )
    }
  }
  Separator()
  // Too long to sit beside its label, as the support id in Settings.
  StackedRow(Res.string.internal_install_id) {
    val read = server.installId
    Text(
      when (read) {
        is InstallIdRead.Read -> read.id.value
        InstallIdRead.Unread -> stringResource(Res.string.internal_install_id_unread)
        InstallIdRead.Failed -> stringResource(Res.string.internal_install_id_failed)
      },
      color = Theme.colors.contentMuted,
      style = Theme.typography.readoutSmall,
    )
    if (read is InstallIdRead.Read) {
      Button(
        text = Res.string.internal_install_id_copy,
        onClick = dispatcher.rememberRelay(InternalSettingsAction.CopyInstallId),
        variant = ButtonVariant.Outline,
        size = ButtonSize.Small,
      )
    }
  }
}

private val SyncOutcome.label: StringResource
  get() =
    when (this) {
      SyncOutcome.Changed -> Res.string.internal_sync_changed
      SyncOutcome.NotModified -> Res.string.internal_sync_not_modified
      SyncOutcome.Failed -> Res.string.internal_sync_failed
      SyncOutcome.NoServer -> Res.string.internal_sync_no_server
    }
