package com.pocketvcr.core.data.config

import com.pocketvcr.core.model.app.ServerAddress
import com.pocketvcr.core.platform.app.FakeAppInfo
import com.pocketvcr.core.platform.storage.MemoryPersistedFactory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private const val FileName = "config_server"

private const val Local = "https://worker.example.com"

class DefaultApiServerTest {
  private val persisted = MemoryPersistedFactory()

  private fun stored() = persisted.create(FileName, ChosenServer.serializer(), ChosenServer())

  private fun server(debug: Boolean) = DefaultApiServer(FakeAppInfo(isDebugBuild = debug), persisted)

  @Test
  fun address_inAReleaseBuildWithAnAddressStored_isProduction() =
    runTest {
      stored().update { ChosenServer(Local) }
      val server = server(debug = false)

      assertEquals(ServerAddress.Production, server.address())
      assertNull(server.chosen.first())
    }

  @Test
  fun choose_inAReleaseBuild_writesNothing() =
    runTest {
      val server = server(debug = false)

      server.choose(ServerAddress.parse(Local))

      assertNull(stored().data.first().url)
      assertEquals(ServerAddress.Production, server.address())
    }

  @Test
  fun choose_inADevelopmentBuild_isKeptAndAsked() =
    runTest {
      val server = server(debug = true)

      server.choose(ServerAddress.parse("$Local/"))

      assertEquals(Local, stored().data.first().url)
      assertEquals(Local, server.address().value)
    }

  @Test
  fun choose_production_dropsTheAddress() =
    runTest {
      stored().update { ChosenServer(Local) }
      val server = server(debug = true)

      server.choose(null)

      assertNull(stored().data.first().url)
      assertEquals(ServerAddress.Production, server.address())
    }

  @Test
  fun address_aStoredAddressWithATrailingSlash_hasNone() =
    runTest {
      stored().update { ChosenServer("$Local//") }

      assertEquals(Local, server(debug = true).address().value)
    }

  @Test
  fun address_aStoredValueThatIsNotAnAddress_isProduction() =
    runTest {
      stored().update { ChosenServer("not an address") }

      assertEquals(ServerAddress.Production, server(debug = true).address())
    }
}
