package com.pocketvcr.feature.settings.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import com.pocketvcr.core.platform.app.Link
import com.pocketvcr.core.platform.app.StoreListing
import com.pocketvcr.core.platform.clipboard.setText
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.settings_delete_data_body
import com.pocketvcr.resources.settings_delete_data_body_no_id
import com.pocketvcr.resources.settings_delete_data_no_mail
import com.pocketvcr.resources.settings_delete_data_subject
import com.pocketvcr.resources.settings_link_failed
import com.pocketvcr.resources.settings_support_id_copied
import com.pocketvcr.ui.kit.snackbar.SnackbarHostState
import com.pocketvcr.ui.kit.snackbar.SnackbarMessage
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString

/** Opens pages, the store listing and mail through the system, and says so in a snackbar when nothing can. */
@Composable
internal fun rememberSettingsEffects(
  model: SettingsModel,
  snackbars: SnackbarHostState,
): SettingsEffects {
  val uriHandler = LocalUriHandler.current
  val clipboard = LocalClipboard.current
  val scope = rememberCoroutineScope()
  return remember(model, snackbars, uriHandler, clipboard, scope) {
    object : SettingsEffects {
      override fun open(link: Link) {
        if (!uriHandler.tryOpen(link)) {
          scope.launch { snackbars.show(SnackbarMessage(text = getString(Res.string.settings_link_failed, link.uri))) }
        }
      }

      override fun rate(listing: StoreListing) {
        when (listing) {
          is StoreListing.Listed -> if (!uriHandler.tryOpen(listing.app)) open(listing.web)
          StoreListing.Pending -> Unit
        }
      }

      override fun copySupportId() {
        val id = model.state.value.supportId ?: return
        scope.launch {
          clipboard.setText(id.value)
          snackbars.show(SnackbarMessage(text = getString(Res.string.settings_support_id_copied)))
        }
      }

      override fun requestDataDeletion() {
        val id = model.state.value.supportId
        scope.launch {
          val body =
            if (id != null) {
              getString(Res.string.settings_delete_data_body, id.value)
            } else {
              getString(Res.string.settings_delete_data_body_no_id)
            }
          val mail = mailLink(PrivacyEmail, getString(Res.string.settings_delete_data_subject), body)
          if (!uriHandler.tryOpen(mail)) {
            snackbars.show(SnackbarMessage(text = getString(Res.string.settings_delete_data_no_mail, PrivacyEmail)))
          }
        }
      }
    }
  }
}

/** Android throws when no app handles the link; iOS and the web open what they can and do not say. */
private fun UriHandler.tryOpen(link: Link): Boolean = runCatching { openUri(link.uri) }.isSuccess
