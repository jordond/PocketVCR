package com.pocketvcr.core.model.crash

import kotlin.test.Test
import kotlin.test.assertEquals

class ReportScrubTest {
  @Test
  fun text_androidPath_keepsOnlyTheExtension() {
    assertEquals(
      "open failed: <file>.mp4 (No such file)",
      ReportScrub.text("open failed: /storage/emulated/0/DCIM/Camera/VID_2026.mp4 (No such file)"),
    )
  }

  @Test
  fun text_iosPath_keepsOnlyTheExtension() {
    assertEquals(
      "cannot read <file>.mov",
      ReportScrub.text("cannot read /var/mobile/Containers/Data/Application/0BC4/tmp/clip.mov"),
    )
  }

  @Test
  fun text_contentUriWithoutExtension_isAFile() {
    assertEquals("source <file> failed", ReportScrub.text("source content://media/external/video/media/1234 failed"))
  }

  @Test
  fun text_fileUri_keepsTheExtension() {
    assertEquals("at <file>.m4v", ReportScrub.text("at file:///private/var/mobile/tape.m4v"))
  }

  @Test
  fun text_sentencePunctuationAfterAPath_isKept() {
    assertEquals("missing <file>.mp4.", ReportScrub.text("missing /data/user/0/com.pocketvcr/files/a.mp4."))
  }

  @Test
  fun text_withoutPaths_isUnchanged() {
    val text = "Decoder c2.android.avc.decoder failed with 0x80001001 after 1/2 frames"
    assertEquals(text, ReportScrub.text(text))
  }

  @Test
  fun text_aWebAddress_isNotAPath() {
    val text = "GET https://api.pocketvcr.com/v1/config failed"
    assertEquals(text, ReportScrub.text(text))
  }

  @Test
  fun text_twoPaths_areBothScrubbed() {
    assertEquals("copy <file>.mp4 to <file>.mp4", ReportScrub.text("copy /a/b/in.mp4 to /c/d/out.mp4"))
  }
}
