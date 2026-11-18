package com.pocketvcr.feature.settings.ui

import com.pocketvcr.core.platform.app.Link

/** The legal pages on the site. */
internal val PrivacyPolicyLink = Link("https://pocketvcr.com/privacy")
internal val TermsLink = Link("https://pocketvcr.com/terms")

/** Where privacy requests go. */
internal const val PrivacyEmail = "privacy@pocketvcr.com"

/** A `mailto:` link to [to] with the subject and body filled in. */
internal fun mailLink(
  to: String,
  subject: String,
  body: String,
): Link = Link("mailto:$to?subject=${percentEncode(subject)}&body=${percentEncode(body)}")

private const val Unreserved = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~"
private const val HexDigits = "0123456789ABCDEF"
private const val HighNibble = 4
private const val LowNibble = 0x0F
private const val ByteMask = 0xFF

/**
 * Encodes [text] for a URI query as RFC 3986 asks, a space as `%20`: mail apps read `+` as a plus
 * sign, and there is no common URL encoder in Kotlin.
 */
internal fun percentEncode(text: String): String =
  buildString {
    text.encodeToByteArray().forEach { byte ->
      val char = (byte.toInt() and ByteMask).toChar()
      if (char in Unreserved) {
        append(char)
      } else {
        val value = byte.toInt() and ByteMask
        append('%')
        append(HexDigits[value shr HighNibble])
        append(HexDigits[value and LowNibble])
      }
    }
  }
