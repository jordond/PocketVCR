package app.bekindrewind.core.platform.files

import app.bekindrewind.core.domain.library.LibraryAccess

internal const val ApiSelectedVideos = 34
internal const val ApiGranularMedia = 33

/** Which videos the app may list on Android, from what the manifest declares and the user has granted. */
internal fun libraryAccess(
  sdk: Int,
  declared: Boolean,
  video: Boolean,
  userSelected: Boolean,
  storage: Boolean,
  asked: Boolean,
): LibraryAccess {
  if (!declared) return LibraryAccess.PickerOnly
  val granted =
    when {
      sdk >= ApiSelectedVideos -> {
        when {
          video -> LibraryAccess.Full
          userSelected -> LibraryAccess.Limited
          else -> null
        }
      }
      sdk >= ApiGranularMedia -> {
        LibraryAccess.Full.takeIf { video }
      }
      else -> {
        LibraryAccess.Full.takeIf { storage }
      }
    }
  return granted ?: if (asked) LibraryAccess.None else LibraryAccess.PickerOnly
}
