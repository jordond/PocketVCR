package com.pocketvcr.core.platform.share

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import co.touchlab.kermit.Logger
import com.pocketvcr.core.platform.app.AppContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private const val InstagramPackage = "com.instagram.android"
private const val AddToStory = "com.instagram.share.ADD_TO_STORY"
private const val SourceApplication = "source_application"
private const val Mp4 = "video/mp4"

// FileKit's provider, which the share sheet uses too. It serves the cache directory, where a copy is written.
private const val ProviderSuffix = ".FileKitFileProvider"

private val Log = Logger.withTag("InstagramStories")

internal actual fun instagramStories(): InstagramStories = AndroidInstagramStories(AppContext.context)

internal class AndroidInstagramStories(
  private val context: Context,
) : InstagramStories {
  override fun isAvailable(): Boolean = MetaAppId.isNotBlank() && resolvesAddToStory()

  override suspend fun share(path: String): Boolean {
    val uri =
      withContext(Dispatchers.IO) {
        runCatching { FileProvider.getUriForFile(context, context.packageName + ProviderSuffix, File(path)) }
          .onFailure { Log.w(it) { "The copy has no URI to share" } }
          .getOrNull()
      } ?: return false
    val story =
      addToStory().apply {
        putExtra(SourceApplication, MetaAppId)
        setDataAndType(uri, Mp4)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        // Started from the application's context, which has no task of its own.
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    // The flag covers the activity that is started. The grant lasts while Instagram reads the file in its own
    // process, once the composer has taken over.
    context.grantUriPermission(InstagramPackage, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
    return try {
      context.startActivity(story)
      true
    } catch (failure: ActivityNotFoundException) {
      refused(uri, failure)
    } catch (failure: SecurityException) {
      refused(uri, failure)
    }
  }

  // Nothing reads the file once the composer has not opened, so the grant is taken back.
  private fun refused(
    uri: Uri,
    failure: Exception,
  ): Boolean {
    Log.w(failure) { "Instagram did not take the story" }
    context.revokeUriPermission(InstagramPackage, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
    return false
  }

  // Needs the manifest's `<queries>` entry: without it the package is not visible and nothing resolves.
  private fun resolvesAddToStory(): Boolean {
    val probe = addToStory().apply { type = Mp4 }
    val packages = context.packageManager
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val flags = PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
      packages.resolveActivity(probe, flags) != null
    } else {
      packages.resolveActivity(probe, PackageManager.MATCH_DEFAULT_ONLY) != null
    }
  }

  private fun addToStory(): Intent = Intent(AddToStory).setPackage(InstagramPackage)
}
