package com.pocketvcr.core.platform.export

/**
 * Names the place [SaveDestination.Gallery] saves to as the platform's own Photos app names it.
 */
internal enum class GalleryName {
  Gallery,
  CameraRoll,
}

internal expect val galleryName: GalleryName
