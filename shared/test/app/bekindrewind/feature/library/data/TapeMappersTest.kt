package app.bekindrewind.feature.library.data

import app.bekindrewind.core.domain.tape.VideoRef
import kotlin.test.Test
import kotlin.test.assertEquals

class TapeMappersTest {
  // fixtures/build.ts writes this form by hand, so a change here needs the same change there.
  @Test
  fun keptVideo_toJson_keepsItsStoredForm() {
    assertEquals(
      """{"type":"app.bekindrewind.core.domain.tape.VideoRef.Kept","name":"lake.mp4"}""",
      VideoRef.Kept("lake.mp4").toJson(),
    )
  }

  // fixtures/prepare.ts writes this form by hand, so a change here needs the same change there.
  @Test
  fun fileVideo_toJson_keepsItsStoredForm() {
    assertEquals(
      """{"type":"app.bekindrewind.core.domain.tape.VideoRef.File","path":"/data/user/0/app.bekindrewind/files/videos/lake.mp4"}""",
      VideoRef.File("/data/user/0/app.bekindrewind/files/videos/lake.mp4").toJson(),
    )
  }
}
