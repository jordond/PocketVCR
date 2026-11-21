package com.pocketvcr.core.domain.store

import com.pocketvcr.core.domain.config.StoreTarget
import com.pocketvcr.coreModule
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * contract/catalog.json at the repo root, which packages/shared reads to check a promo's target, is
 * what [Pack] and [StoreItem.all] say. A pack added here and not there fails this test
 * (docs/api.md, "The contract"). The repo root is two above this module's directory.
 */
class CatalogContractTest {
  private val file = File(coreModule, "../../contract/catalog.json").canonicalFile

  @Test
  fun catalog_isPackAndStoreItem() {
    assertEquals(catalog(), Json.parseToJsonElement(file.readText()), "$file differs from Pack and StoreItem.all")
  }

  @Test
  fun catalog_storeItemsPacks_areTheSoldOnes() {
    assertEquals(
      Pack.entries.filterNot { it.included },
      StoreItem.all.filterIsInstance<StoreItem.OfPack>().map { it.pack },
    )
  }
}

/** The kind as targets write it: `kind:<key>`. */
private val PackKind.key: String get() = StoreTarget.Category(this).text.removePrefix("kind:")

private fun catalog(): JsonElement =
  buildJsonObject {
    putJsonArray("kinds") { PackKind.entries.forEach { add(it.key) } }
    putJsonArray("packs") {
      Pack.entries.forEach { pack ->
        addJsonObject {
          put("name", pack.name)
          put("kind", pack.kind.key)
          put("included", pack.included)
          put("available", pack.available)
          put("product", pack.product?.value)
        }
      }
    }
    putJsonArray("items") {
      StoreItem.all.filterNot { it is StoreItem.OfPack }.forEach { item ->
        addJsonObject {
          put("target", item.target.text)
          put("product", item.product.value)
        }
      }
    }
  }

private val StoreItem.target: StoreTarget
  get() =
    when (this) {
      StoreItem.Card -> StoreTarget.Card
      StoreItem.OwnTheStore -> StoreTarget.OwnTheStore
      is StoreItem.Bundle -> StoreTarget.Bundle(kind)
      is StoreItem.OfPack -> StoreTarget.OfPack(pack)
    }
