package com.pocketvcr.feature.library.data

import com.pocketvcr.core.domain.tape.VideoRef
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
}
