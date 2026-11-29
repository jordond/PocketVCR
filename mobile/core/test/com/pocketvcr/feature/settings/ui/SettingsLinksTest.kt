package com.pocketvcr.feature.settings.ui

import com.pocketvcr.core.platform.app.ExternalLink
import kotlin.test.Test
import kotlin.test.assertEquals

class SettingsLinksTest {
  @Test
  fun percentEncode_unreserved_isLeftAlone() {
    assertEquals("AZaz09-._~", percentEncode("AZaz09-._~"))
  }

  @Test
  fun percentEncode_spaceAndPunctuation_areEscaped() {
    assertEquals("a%20b%2Bc%26d%3D%3F%24%3A", percentEncode("a b+c&d=?$:"))
  }

  @Test
  fun percentEncode_newlineAndNonAscii_areEscapedAsUtf8() {
    assertEquals("%0A%C3%A9", percentEncode("\né"))
  }

  @Test
  fun mailLink_subjectAndBody_areFilledIn() {
    assertEquals(
      ExternalLink(
        "mailto:privacy@pocketvcr.com?subject=Delete%20my%20PocketVCR%20data" +
          "&body=Support%20ID%3A%20%24RCAnonymousID%3Aabc",
      ),
      mailLink(PrivacyEmail, "Delete my PocketVCR data", "Support ID: \$RCAnonymousID:abc"),
    )
  }
}
