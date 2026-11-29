package com.pocketvcr.core.platform.video

import com.pocketvcr.core.model.tape.video.VideoKey
import com.pocketvcr.core.model.tape.video.VideoRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class MediaStoreUrisTest {
  private val listed = "content://media/external/video/media/42"
  private val picked = "content://media/picker/0/com.android.providers.media.photopicker/media/42"
  private val cloud = "content://media/picker/0/com.example.cloud/media/42"
  private val otherUser = "content://media/picker/10/com.android.providers.media.photopicker/media/42"
  private val document = "content://com.android.providers.media.documents/document/video%3A42"
  private val imageDocument = "content://com.android.providers.media.documents/document/image%3A42"
  private val identity = MediaStoreVideoIdentity(userId = 0)

  @Test
  fun key_pickerAndMediaStoreUriOfOneVideo_areEqual() {
    assertEquals(identity.key(VideoRef.Uri(listed)), identity.key(VideoRef.Uri(picked)))
    assertEquals(identity.key(VideoRef.Uri(listed)), identity.key(VideoRef.Uri(document)))
  }

  @Test
  fun key_pickerUriOfAnotherUser_isItsOwn() {
    assertNotEquals(identity.key(VideoRef.Uri(listed)), identity.key(VideoRef.Uri(otherUser)))
    assertEquals(VideoRef.Uri(otherUser).ownKey(), identity.key(VideoRef.Uri(otherUser)))
  }

  @Test
  fun key_pickerUriOfTheRunningUser_matchesWhereTheUserIsNotZero() {
    val work = "content://media/picker/10/com.android.providers.media.photopicker/media/42"

    assertEquals(
      MediaStoreVideoIdentity(userId = 10).key(VideoRef.Uri(listed)),
      MediaStoreVideoIdentity(userId = 10).key(VideoRef.Uri(work)),
    )
  }

  @Test
  fun key_imageDocument_isItsOwn() {
    assertEquals(VideoRef.Uri(imageDocument).ownKey(), identity.key(VideoRef.Uri(imageDocument)))
  }

  @Test
  fun key_stampedAndUnstampedUriOfOneVideo_areEqual() {
    assertEquals(identity.key(VideoRef.Uri(listed)), identity.key(VideoRef.Uri(listed, stamp = "1:2")))
  }

  @Test
  fun key_cloudPickerUri_isItsOwn() {
    assertNotEquals(identity.key(VideoRef.Uri(listed)), identity.key(VideoRef.Uri(cloud)))
    assertEquals(VideoRef.Uri(cloud).ownKey(), identity.key(VideoRef.Uri(cloud)))
  }

  @Test
  fun key_fileRef_isItsOwn() {
    assertEquals(VideoKey("file:a.mp4"), identity.key(VideoRef.File("a.mp4")))
  }

  @Test
  fun isMediaStoreVideo_pickerUri_isFalse() {
    assertFalse(isMediaStoreVideo(picked))
    assertFalse(isMediaStoreVideo("content://media/picker_get_content/0/media/42"))
    assertFalse(isMediaStoreVideo(document))
  }

  @Test
  fun isMediaStoreVideo_externalVideoUri_isTrue() {
    assertTrue(isMediaStoreVideo(listed))
  }

  @Test
  fun isMissing_mediaStoreUriWithRow_isFalse() {
    assertFalse(isMissingContent(listed, stamp = null, granted = emptySet(), hasRow = { true }, stampOf = { null }))
  }

  @Test
  fun isMissing_mediaStoreUriWithoutRow_isTrue() {
    assertTrue(isMissingContent(listed, stamp = null, granted = setOf(listed), hasRow = { false }, stampOf = { null }))
  }

  @Test
  fun isMissing_pickerUriWithRowButNoGrant_isTrue() {
    assertTrue(isMissingContent(picked, stamp = null, granted = emptySet(), hasRow = { true }, stampOf = { null }))
  }

  @Test
  fun isMissing_pickerUriWithGrantAndRow_isFalse() {
    assertFalse(isMissingContent(picked, stamp = null, granted = setOf(picked), hasRow = { true }, stampOf = { null }))
  }

  @Test
  fun isMissing_mediaStoreUriWithTheSameStamp_isFalse() {
    assertFalse(isMissingContent(listed, stamp = "5:9", granted = emptySet(), hasRow = { true }, stampOf = { "5:9" }))
  }

  @Test
  fun isMissing_mediaStoreUriWithAnotherStamp_isTrue() {
    assertTrue(isMissingContent(listed, stamp = "5:9", granted = emptySet(), hasRow = { true }, stampOf = { "6:9" }))
  }

  @Test
  fun isMissing_mediaStoreUriWithoutStamp_doesNotLookAtTheRowsStamp() {
    assertFalse(isMissingContent(listed, stamp = null, granted = emptySet(), hasRow = { true }, stampOf = { "6:9" }))
  }

  @Test
  fun videoStamp_joinsDateAddedAndSize() {
    assertEquals("5:9", videoStamp(dateAddedSeconds = 5, sizeBytes = 9))
  }
}
