package com.pocketvcr.core.model.app

import kotlin.jvm.JvmInline

/**
 * Has a scheme, a host and perhaps a port, and never a trailing slash.
 */
@JvmInline
internal value class ServerAddress private constructor(
  val value: String,
) {
  companion object {
    val Production: ServerAddress = ServerAddress("https://api.pocketvcr.com")

    /**
     * Gives null for text that is not an `http` or `https` address with a host.
     */
    fun parse(text: String): ServerAddress? {
      val trimmed = text.trim().trimEnd('/')
      val host = listOf("https://", "http://").firstNotNullOfOrNull { trimmed.afterPrefix(it) }
      return if (host.isNullOrEmpty() || host.any { it.isWhitespace() || it == '/' }) null else ServerAddress(trimmed)
    }

    private fun String.afterPrefix(prefix: String): String? =
      if (startsWith(prefix, ignoreCase = true)) substring(prefix.length) else null
  }
}
