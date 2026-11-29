package com.pocketvcr.core.platform.library

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.pocketvcr.core.model.library.LibraryAccess
import com.pocketvcr.core.platform.app.AppContext
import java.io.File

private const val AskedMarkerName = "video_library_asked"

/**
 * The process's grants. A screen's permission request makes its own from the screen's context, as a preview has one.
 */
internal val AppVideoLibraryGrants: VideoLibraryGrants by lazy { VideoLibraryGrants(AppContext.context) }

internal fun LibraryAccess.lists(): Boolean = this == LibraryAccess.Full || this == LibraryAccess.Limited

internal class VideoLibraryGrants(
  context: Context,
  private val sdk: Int = Build.VERSION.SDK_INT,
) {
  private val context = context.applicationContext

  // In the no-backup folder so a restore or reinstall, which loses the answer, also loses the marker.
  private val askedMarker = File(this.context.noBackupFilesDir, AskedMarkerName)

  // Differs by Android version.
  val requested: List<String> =
    when {
      sdk >= ApiSelectedVideos -> {
        listOf(
          Manifest.permission.READ_MEDIA_VIDEO,
          Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
        )
      }
      sdk >= ApiGranularMedia -> {
        listOf(Manifest.permission.READ_MEDIA_VIDEO)
      }
      else -> {
        listOf(Manifest.permission.READ_EXTERNAL_STORAGE)
      }
    }

  /**
   * Read fresh each time: the manifest is the switch for the grid, and the user can change a grant in settings.
   */
  fun access(): LibraryAccess =
    libraryAccess(
      sdk = sdk,
      declared = declared(),
      video = granted(Manifest.permission.READ_MEDIA_VIDEO),
      userSelected = granted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED),
      storage = granted(Manifest.permission.READ_EXTERNAL_STORAGE),
      asked = asked(),
    )

  private val declared: Boolean by lazy { readDeclared() }

  fun declared(): Boolean = declared

  private fun readDeclared(): Boolean {
    val packages = context.packageManager
    val info =
      try {
        if (sdk >= ApiGranularMedia) {
          packages.getPackageInfo(
            context.packageName,
            PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()),
          )
        } else {
          @Suppress("DEPRECATION")
          packages.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        }
      } catch (_: PackageManager.NameNotFoundException) {
        return false
      }
    return requested.first() in info.requestedPermissions.orEmpty()
  }

  fun asked(): Boolean = askedMarker.exists()

  fun markAsked() {
    askedMarker.createNewFile()
  }

  private fun granted(permission: String): Boolean =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}
