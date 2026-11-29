package com.pocketvcr.core.data.tape

import com.pocketvcr.core.model.tape.video.VideoRef
import kotlin.test.Test
import kotlin.test.assertEquals

class TapeMappersTest {
  // mobile/fixtures/build.ts writes this form by hand, so a change here needs the same change there.
  @Test
  fun keptVideo_toJson_keepsItsStoredForm() {
    assertEquals(
      """{"type":"com.pocketvcr.core.domain.tape.VideoRef.Kept","name":"lake.mp4"}""",
      VideoRef.Kept("lake.mp4").toJson(),
    )
  }

  // mobile/fixtures/prepare.ts writes this form by hand, so a change here needs the same change there.
  @Test
  fun fileVideo_toJson_keepsItsStoredForm() {
    assertEquals(
      """{"type":"com.pocketvcr.core.domain.tape.VideoRef.File","path":"/data/user/0/com.pocketvcr/files/videos/lake.mp4"}""",
      VideoRef.File("/data/user/0/com.pocketvcr/files/videos/lake.mp4").toJson(),
    )
  }

  @Test
  fun uriVideo_toJson_keepsItsStoredForm() {
    assertEquals(
      """{"type":"com.pocketvcr.core.domain.tape.VideoRef.Uri","uri":"content://media/video/7","stamp":"s1"}""",
      VideoRef.Uri("content://media/video/7", stamp = "s1").toJson(),
    )
  }

  @Test
  fun assetVideo_toJson_keepsItsStoredForm() {
    assertEquals(
      """{"type":"com.pocketvcr.core.domain.tape.VideoRef.Asset","id":"A1B2/L0/001"}""",
      VideoRef.Asset("A1B2/L0/001").toJson(),
    )
  }
}
