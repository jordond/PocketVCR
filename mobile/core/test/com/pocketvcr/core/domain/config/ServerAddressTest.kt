package com.pocketvcr.core.domain.config

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ServerAddressTest {
  @Test
  fun parse_anHttpsAddress_isKept() {
    assertEquals("https://worker.example.com", ServerAddress.parse("https://worker.example.com")?.value)
  }

  @Test
  fun parse_anAddressWithAPort_isKept() {
    assertEquals("http://localhost:8787", ServerAddress.parse("http://localhost:8787")?.value)
  }

  @Test
  fun parse_spacesAndTrailingSlashes_areDropped() {
    assertEquals("https://worker.example.com", ServerAddress.parse("  https://worker.example.com// ")?.value)
  }

  @Test
  fun parse_noScheme_isNoAddress() {
    assertNull(ServerAddress.parse("worker.example.com"))
  }

  @Test
  fun parse_anotherScheme_isNoAddress() {
    assertNull(ServerAddress.parse("ftp://worker.example.com"))
  }

  @Test
  fun parse_noHost_isNoAddress() {
    assertNull(ServerAddress.parse("https://"))
    assertNull(ServerAddress.parse(""))
  }

  @Test
  fun parse_aPath_isNoAddress() {
    assertNull(ServerAddress.parse("https://worker.example.com/v1"))
  }

  @Test
  fun production_isTheApi() {
    assertEquals("https://api.pocketvcr.com", ServerAddress.Production.value)
  }
}
