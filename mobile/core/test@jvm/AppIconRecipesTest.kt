package com.pocketvcr

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.pocketvcr.core.domain.appicon.AppIcon
import com.pocketvcr.ui.components.AppIconColors
import com.pocketvcr.ui.components.GroundBand
import com.pocketvcr.ui.components.colors
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.float
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

private const val Rgb = 0xFFFFFF

/**
 * The icon colours exist twice: in `brand/app-icons/recipes.json` for the generator, and in Kotlin for
 * the picker's tiles. This holds the picker to what the home screen shows.
 */
class AppIconRecipesTest {
  private val recipes =
    Json
      .parseToJsonElement(
        File(repositoryRoot(), "brand/app-icons/recipes.json").readText(),
      ).jsonObject
  private val defaults = recipes.getValue("defaults").jsonObject
  private val icons = recipes.getValue("icons").jsonArray.map { it.jsonObject }

  @Test
  fun recipes_inTheGenerator_areTheRegistryInItsOrder() {
    assertEquals(AppIcon.entries.map { it.id }, icons.map { it.string("id") })
    assertEquals(AppIcon.entries.map { it.androidAlias }, icons.map { it.string("alias") })
    assertEquals(AppIcon.entries.map { it.iosName }, icons.map { it.stringOrNull("ios") })
  }

  @Test
  fun tileColours_forEveryIcon_areTheGeneratorsLightColours() {
    AppIcon.entries.zip(icons).forEach { (icon, recipe) ->
      val light = recipe.getValue("light").jsonObject
      val expected = defaults.strings() + light.getValue("colours").jsonObject.strings()

      assertEquals(expected, icon.colors.named(), icon.id)
      assertEquals(light.getValue("ground").bands(), icon.colors.ground, icon.id)
    }
  }

  private fun AppIconColors.named(): Map<String, String> =
    mapOf(
      "shell" to shell,
      "raised" to raised,
      "detail" to detail,
      "emboss" to emboss,
      "seam" to seam,
      "slot" to slot,
      "pack" to pack,
      "packEdge" to packEdge,
      "hub" to hub,
      "label" to label,
      "marker" to marker,
      "stripe" to stripe,
      "accent" to accent,
      "outline" to outline,
      "shadow" to shadow,
    ).mapValues { it.value.hex() }

  private fun JsonElement.bands(): List<GroundBand> =
    when (this) {
      is JsonPrimitive -> {
        listOf(GroundBand(content.color()))
      }
      is JsonArray -> {
        map { band ->
          val (colour, start, end) = band.jsonArray
          GroundBand(colour.jsonPrimitive.content.color(), start.jsonPrimitive.float, end.jsonPrimitive.float)
        }
      }
      else -> {
        error("a ground is a colour or a list of bands")
      }
    }

  private fun JsonObject.strings(): Map<String, String> = mapValues { it.value.jsonPrimitive.content }

  private fun JsonObject.string(key: String): String = getValue(key).jsonPrimitive.content

  private fun JsonObject.stringOrNull(key: String): String? =
    getValue(key)
      .takeIf {
        it !is JsonNull
      }?.jsonPrimitive
      ?.content

  private fun Color.hex(): String = "#" + (toArgb() and Rgb).toString(16).padStart(6, '0')

  private fun String.color(): Color = Color(removePrefix("#").toLong(16) or 0xFF000000)
}
