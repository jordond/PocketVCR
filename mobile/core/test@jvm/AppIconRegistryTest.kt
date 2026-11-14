package com.pocketvcr

import com.pocketvcr.core.domain.appicon.AppIcon
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val Manifest = "mobile/android/src/AndroidManifest.xml"
private val Densities = listOf("mdpi", "hdpi", "xhdpi", "xxhdpi", "xxxhdpi")
private val AlternateNames = Regex("""ASSETCATALOG_COMPILER_ALTERNATE_APPICON_NAMES = "([^"]*)";""")
private val Filename = Regex(""""filename"\s*:\s*"([^"]+)"""")
private val Drawable = Regex("""android:drawable="@(\w+)/(\w+)"""")

/**
 * A shipped alias or iOS icon name is permanent, and nothing else fails when the manifest,
 * the Xcode project or the art drifts from [AppIcon]: the app loses its launcher entry, or iOS
 * refuses the switch without saying so.
 */
class AppIconRegistryTest {
  private val root = repositoryRoot()
  private val manifest = parse(File(root, Manifest))
  private val res = File(root, "mobile/android/res")
  private val assets = File(root, "mobile/ios/src/Assets.xcassets")

  @Test
  fun everyShippedIcon_staysInTheRegistry_underItsShippedNames() {
    val registry = AppIcon.entries.map { Shipped(it.id, it.androidAlias, it.iosName) }.toSet()

    val missing = Shipped.All - registry

    assertTrue(missing.isEmpty(), "shipped icons are permanent, restore $missing")
  }

  @Test
  fun everyIcon_hasALauncherAlias_thatTargetsMainActivity() {
    AppIcon.entries.forEach { icon ->
      val alias = requireNotNull(alias(icon)) { "no activity-alias .${icon.androidAlias}" }
      assertEquals(".MainActivity", alias.getAttribute("android:targetActivity"), icon.id)
      assertEquals("true", alias.getAttribute("android:exported"), icon.id)
      assertTrue(alias.hasLauncherFilter(), "${icon.androidAlias} has no MAIN/LAUNCHER filter")
    }
    assertEquals(AppIcon.entries.size, aliases().size)
  }

  @Test
  fun aliases_inTheManifest_enableOnlyTheDefault() {
    val enabled = aliases().filter { it.getAttribute("android:enabled") == "true" }.map { it.androidName() }

    assertEquals(listOf(".${AppIcon.Default.androidAlias}"), enabled)
  }

  @Test
  fun mainActivity_isExported_andHasNoLauncherFilter() {
    val main = manifest.elements("activity").single { it.androidName() == ".MainActivity" }

    assertFalse(main.hasLauncherFilter(), "LAUNCHER on .MainActivity shows a second icon beside the alias")
    assertEquals("true", main.getAttribute("android:exported"))
  }

  @Test
  fun everyAlias_hasItsAdaptiveIcon_andEveryLayer() {
    AppIcon.entries.forEach { icon ->
      val name = requireNotNull(alias(icon)).getAttribute("android:icon").removePrefix("@mipmap/")
      assertEquals(if (icon == AppIcon.Default) "ic_launcher" else "ic_launcher_${icon.id}", name)
      val adaptive = File(res, "mipmap-anydpi-v26/$name.xml")
      assertTrue(adaptive.isFile, "missing adaptive icon $name")
      val layers = Drawable.findAll(adaptive.readText()).map { it.groupValues[1] to it.groupValues[2] }.toList()
      assertEquals(3, layers.size, "$name needs a background, a foreground and a monochrome layer")
      layers.forEach { (kind, layer) -> assertTrue(hasResource(kind, layer), "$name names a missing @$kind/$layer") }
    }
  }

  @Test
  fun bothBuildConfigurations_listExactlyTheAlternateIosNames() {
    val project = File(root, "mobile/ios/module.xcodeproj/project.pbxproj").readText()

    val listed = AlternateNames.findAll(project).map { it.groupValues[1].split(' ').toSet() }.toList()

    val expected = AppIcon.entries.mapNotNull { it.iosName }.toSet()
    assertEquals(listOf(expected, expected), listed)
  }

  @Test
  fun everyIosIcon_hasAnIconSet_withAllThreeImages() {
    AppIcon.entries.map { it.iosName ?: "AppIcon" }.forEach { name ->
      val set = File(assets, "$name.appiconset")
      val contents = File(set, "Contents.json")
      assertTrue(contents.isFile, "missing $name.appiconset")
      val images = Filename.findAll(contents.readText()).map { it.groupValues[1] }.toList()
      assertEquals(3, images.size, "$name needs any, dark and tinted")
      images.forEach { assertTrue(File(set, it).isFile, "$name.appiconset lists a missing $it") }
    }
  }

  private fun hasResource(
    kind: String,
    name: String,
  ): Boolean =
    when (kind) {
      "mipmap" -> Densities.all { File(res, "mipmap-$it/$name.webp").isFile }
      "color" -> File(res, "values/$name.xml").isFile
      "drawable" -> File(res, "drawable/$name.xml").isFile
      else -> false
    }

  private fun alias(icon: AppIcon): Element? = aliases().firstOrNull { it.androidName() == ".${icon.androidAlias}" }

  private fun aliases(): List<Element> = manifest.elements("activity-alias")

  private fun Element.androidName(): String = getAttribute("android:name")

  private fun Element.elements(tag: String): List<Element> {
    val nodes = getElementsByTagName(tag)
    return (0 until nodes.length).map { nodes.item(it) as Element }
  }

  private fun Element.hasLauncherFilter(): Boolean =
    elements("intent-filter").any { filter ->
      filter.elements("action").any { it.androidName() == "android.intent.action.MAIN" } &&
        filter.elements("category").any { it.androidName() == "android.intent.category.LAUNCHER" }
    }

  private fun parse(file: File): Element =
    DocumentBuilderFactory
      .newInstance()
      .newDocumentBuilder()
      .parse(file)
      .documentElement

  private data class Shipped(
    val id: String,
    val androidAlias: String,
    val iosName: String?,
  ) {
    companion object {
      /** Append only: a name is frozen once it is on main, because any release can carry it. */
      val All =
        setOf(
          Shipped("rental", "IconRental", null),
          Shipped("blank_tape", "IconBlankTape", "AppIcon-BlankTape"),
          Shipped("stripes", "IconStripes", "AppIcon-Stripes"),
          Shipped("late_night", "IconLateNight", "AppIcon-LateNight"),
          Shipped("blue_screen", "IconBlueScreen", "AppIcon-BlueScreen"),
          Shipped("staff_pick", "IconStaffPick", "AppIcon-StaffPick"),
        )
    }
  }
}

internal fun repositoryRoot(): File {
  val start = File(System.getProperty("user.dir").orEmpty()).absoluteFile
  return requireNotNull(generateSequence(start) { it.parentFile }.firstOrNull { File(it, Manifest).isFile }) {
    "no $Manifest above $start"
  }
}
