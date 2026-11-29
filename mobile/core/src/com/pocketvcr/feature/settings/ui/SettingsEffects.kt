package com.pocketvcr.feature.settings.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import co.touchlab.kermit.Logger
import com.pocketvcr.core.model.store.AppUserId
import com.pocketvcr.core.platform.app.AppListing
import com.pocketvcr.core.platform.app.ExternalLink
import com.pocketvcr.designsystem.kit.overlay.snackbar.SnackbarHostState
import com.pocketvcr.designsystem.kit.overlay.snackbar.SnackbarMessage
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.settings_delete_data_body
import com.pocketvcr.resources.settings_delete_data_body_no_id
import com.pocketvcr.resources.settings_delete_data_no_mail
import com.pocketvcr.resources.settings_delete_data_subject
import com.pocketvcr.resources.settings_link_failed
import com.pocketvcr.resources.settings_support_id_copied
import org.jetbrains.compose.resources.getString

private val Log = Logger.withTag("SettingsEffects")

/**
 * Each says so in a snackbar when nothing can. Run them from the screen's event handler, a coroutine.
 */
internal class SettingsEffects(
  private val uriHandler: UriHandler,
  private val clipboardWriter: ClipboardWriter,
  private val snackbars: SnackbarHostState,
) {
  suspend fun open(link: ExternalLink) {
    if (!uriHandler.tryOpen(link)) {
      snackbars.show(SnackbarMessage(text = getString(Res.string.settings_link_failed, link.uri)))
    }
  }

  suspend fun rate(listing: AppListing) {
    when (listing) {
      is AppListing.Listed -> if (!uriHandler.tryOpen(listing.app)) open(listing.web)
      AppListing.Pending -> Unit
    }
  }

  suspend fun copySupportId(id: AppUserId) {
    clipboardWriter.copy(id.value, Res.string.settings_support_id_copied)
  }

  /**
   * The mail names [id], or says there is none where it is null.
   */
  suspend fun requestDataDeletion(id: AppUserId?) {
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

@Composable
internal fun rememberSettingsEffects(snackbars: SnackbarHostState): SettingsEffects {
  val uriHandler = LocalUriHandler.current
  val clipboardWriter = rememberClipboardWriter(snackbars)
  return remember(uriHandler, clipboardWriter, snackbars) { SettingsEffects(uriHandler, clipboardWriter, snackbars) }
}

// Android throws when no app handles the link. iOS and the web open what they can and do not say.
private fun UriHandler.tryOpen(link: ExternalLink): Boolean =
  try {
    openUri(link.uri)
    true
  } catch (failure: Exception) {
    Log.w(failure) { "Nothing opened ${link.uri}" }
    false
  }
