package com.pocketvcr.core.platform.media

import com.pocketvcr.kotlinSources
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val OneInstance = "@SingleIn(AppScope::class)"
private val WritingMember = Regex("""\bprivate val writing = (Mutex\(\)|mutableSetOf\b)""")

/**
 * A store that keeps what it is writing now (`writing`) sweeps the files it is not writing. Two of
 * one store would each sweep the other's aside files mid-write, so the app has one of each: the
 * class, or every function that provides it, is [OneInstance].
 */
class OneWritingStoreTest {
  @Test
  fun everyStoreThatKeepsWhatItWrites_isOneForTheApp() {
    val stores = kotlinSources().filter { file -> file.readLines().any { WritingMember.containsMatchIn(it) } }
    assertTrue(stores.any { it.name == "StoredPartPictures.kt" }, "the scan did not reach StoredPartPictures.kt")

    val offenders = stores.filterNot(::isOneForTheApp).map { it.name }.sorted()

    assertEquals(emptyList(), offenders, "provide a store that keeps what it writes $OneInstance")
  }

  private fun isOneForTheApp(file: File): Boolean {
    val lines = file.readLines().map(String::trim)
    val provides = lines.indices.filter { lines[it] == "@Provides" }
    if (provides.isEmpty()) return lines.any { it == OneInstance }
    return provides.all { at -> lines.getOrNull(at - 1) == OneInstance || lines.getOrNull(at + 1) == OneInstance }
  }
}
