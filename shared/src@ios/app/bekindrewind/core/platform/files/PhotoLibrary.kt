package app.bekindrewind.core.platform.files

import platform.Photos.PHAccessLevelReadWrite
import platform.Photos.PHAsset
import platform.Photos.PHAuthorizationStatusLimited
import platform.Photos.PHPhotoLibrary

/** Null when the asset is gone or the app may not read it, which PhotoKit does not tell apart. */
internal fun photoLibraryAsset(id: String): PHAsset? =
  PHAsset.fetchAssetsWithLocalIdentifiers(listOf(id), null).firstObject as? PHAsset

internal fun photoLibraryLimited(): Boolean =
  PHPhotoLibrary.authorizationStatusForAccessLevel(PHAccessLevelReadWrite) == PHAuthorizationStatusLimited
