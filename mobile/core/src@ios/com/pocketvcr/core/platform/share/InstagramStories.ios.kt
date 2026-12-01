package com.pocketvcr.core.platform.share

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import platform.Foundation.NSData
import platform.Foundation.NSDate
import platform.Foundation.NSURL
import platform.Foundation.dataWithContentsOfFile
import platform.Foundation.dateWithTimeIntervalSinceNow
import platform.UIKit.UIApplication
import platform.UIKit.UIPasteboard
import platform.UIKit.UIPasteboardOptionExpirationDate

private const val StoriesScheme = "instagram-stories://share"
private const val SourceApplication = "source_application"
private const val BackgroundVideo = "com.instagram.sharedSticker.backgroundVideo"

// Long enough for the switch to Instagram, and gone before the next app looks at the pasteboard.
private const val ItemLifetimeSeconds = 300.0

internal actual fun instagramStories(): InstagramStories = IosInstagramStories()

internal class IosInstagramStories : InstagramStories {
  private val composer: NSURL? = NSURL.URLWithString("$StoriesScheme?$SourceApplication=$MetaAppId")

  // Needs `instagram-stories` in `LSApplicationQueriesSchemes`: without it `canOpenURL` is always false.
  override fun isAvailable(): Boolean =
    MetaAppId.isNotBlank() && composer?.let { UIApplication.sharedApplication.canOpenURL(it) } == true

  override suspend fun share(path: String): Boolean {
    val url = composer ?: return false
    // The pasteboard carries the video's bytes, which a story's limit keeps small.
    val video = withContext(Dispatchers.Default) { NSData.dataWithContentsOfFile(path) } ?: return false
    return withContext(Dispatchers.Main) {
      UIPasteboard.generalPasteboard.setItems(
        listOf(mapOf<Any?, Any?>(BackgroundVideo to video)),
        options =
          mapOf<Any?, Any?>(
            UIPasteboardOptionExpirationDate to NSDate.dateWithTimeIntervalSinceNow(ItemLifetimeSeconds),
          ),
      )
      UIApplication.sharedApplication.openURL(url, options = emptyMap<Any?, Any>(), completionHandler = null)
      true
    }
  }
}
