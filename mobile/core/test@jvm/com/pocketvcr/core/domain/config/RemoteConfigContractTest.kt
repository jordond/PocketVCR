package com.pocketvcr.core.domain.config

import com.pocketvcr.coreModule
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val ExpectedSuffix = ".expected.json"
private const val SchemaFile = "schema.json"
private const val DefaultFile = "default.json"

/** The kinds of awkward document the contract holds a fixture for. */
private val AwkwardFixtures =
  listOf(
    "empty.json",
    "full.json",
    "later-schema.json",
    "malformed.json",
    "not-an-object.json",
    "nulls.json",
    "unknown-audience.json",
    "unknown-keys.json",
    "unknown-placement.json",
    "unknown-tag.json",
    "unknown-target.json",
    "wrong-type.json",
  )

/** The document as the app keeps it: every default written, an absent optional left out. */
private val Written =
  Json {
    encodeDefaults = true
    explicitNulls = false
  }

/**
 * The served document's contract with packages/shared (docs/api.md, "The contract"): every fixture
 * in contract/remote-config/ at the repo root reads as its `.expected.json`, which the zod schema's
 * test asserts too. The repo root is two above this module's directory.
 */
class RemoteConfigContractTest {
  private val directory = File(coreModule, "../../contract/remote-config").canonicalFile

  private val fixtures: List<File>
    get() =
      directory
        .listFiles { file ->
          file.extension == "json" && !file.name.endsWith(ExpectedSuffix) && file.name != SchemaFile
        }.orEmpty()
        .sortedBy { it.name }

  @Test
  fun contract_hasEveryAwkwardFixture() {
    assertTrue(directory.isDirectory, "no $directory")
    assertEquals(
      (AwkwardFixtures + DefaultFile).sorted(),
      fixtures.map { it.name }.filter { it in AwkwardFixtures || it == DefaultFile },
    )
  }

  @Test
  fun contract_everyFixture_readsAsItsExpectedOutcome() {
    fixtures.forEach { fixture ->
      val expected = File(directory, fixture.nameWithoutExtension + ExpectedSuffix)
      assertTrue(expected.isFile, "${fixture.name} has no ${expected.name}")

      assertEquals(
        Json.parseToJsonElement(expected.readText()),
        RemoteConfig.parse(fixture.readText()).outcome(),
        fixture.name,
      )
    }
  }

  @Test
  fun contract_theDefault_isTheAppsOwn() {
    assertEquals(
      Json.parseToJsonElement(File(directory, DefaultFile).readText()),
      Written.encodeToJsonElement(RemoteConfig.serializer(), RemoteConfig()),
    )
  }
}

/**
 * What the app reads of a document: the document itself, each placement's switch and the promos
 * it can name. Null for a document that cannot be read at all.
 */
private fun RemoteConfig?.outcome(): JsonElement =
  if (this == null) {
    JsonNull
  } else {
    buildJsonObject {
      put("document", Written.encodeToJsonElement(RemoteConfig.serializer(), this@outcome))
      putJsonObject("placements") {
        Placement.entries.forEach { put(it.key, store.enabled(it)) }
      }
      putJsonArray("promos") {
        store.promos.mapNotNull { it.read() }.forEach { read ->
          addJsonObject {
            put("id", read.promo.id.value)
            put("target", read.target.text)
            put("tag", read.tag.key)
            put("audience", read.audience.key)
          }
        }
      }
    }
  }
