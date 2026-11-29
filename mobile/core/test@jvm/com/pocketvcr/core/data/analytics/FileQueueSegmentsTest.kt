package com.pocketvcr.core.data.analytics

import kotlinx.serialization.json.JsonObject
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toOkioPath
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val Head = BatchHead("id", "android", "1.0", "7", "16", "SM-F966B", "en", "phone", debug = false)

private fun event(id: String) = QueuedEvent(id, "copy_saved", "session", 5, "guest", JsonObject(emptyMap()))

class FileSegmentsTest {
  private val root: Path = Files.createTempDirectory("usage").toFile().toOkioPath()
  private val directory = root / "queue"
  private val files = FileSystem.SYSTEM
  private val segments = FileQueueSegments(files, directory)

  @AfterTest
  fun cleanUp() {
    files.deleteRecursively(root)
  }

  @Test
  fun list_withNoDirectory_isEmpty() {
    assertEquals(emptyList(), segments.list())
  }

  @Test
  fun write_thenRead_givesTheBatchBack() {
    val ref = assertNotNull(segments.write(Head, listOf(event("a"), event("b")), at = 100))

    assertEquals(QueueSegment(Head, listOf(event("a"), event("b"))), segments.read(ref))
    assertEquals(2, ref.events)
    assertEquals(100, ref.writtenAt)
    assertTrue(ref.bytes > 0)
  }

  @Test
  fun write_eachTime_isAFileOfItsOwn_andNothingIsRewritten() {
    val first = assertNotNull(segments.write(Head, listOf(event("a")), at = 100))
    val before = files.metadata(directory / first.name).lastModifiedAtMillis

    segments.write(Head, listOf(event("b")), at = 100)
    segments.write(Head, listOf(event("c")), at = 50)

    assertEquals(3, files.list(directory).size)
    assertEquals(before, files.metadata(directory / first.name).lastModifiedAtMillis)
  }

  @Test
  fun list_isOldestFirst_andSurvivesANewInstance() {
    segments.write(Head, listOf(event("b")), at = 200)
    segments.write(Head, listOf(event("a")), at = 100)
    segments.write(Head, listOf(event("c")), at = 200)

    val listed = FileQueueSegments(files, directory).list()

    assertEquals(listOf(100L, 200L, 200L), listed.map { it.writtenAt })
    assertEquals(listOf("a", "b", "c"), listed.map { checkNotNull(segments.read(it)).events.single().id })
  }

  @Test
  fun list_skipsAFileThatIsNotASegment() {
    segments.write(Head, listOf(event("a")), at = 100)
    files.write(directory / "notes.txt") { writeUtf8("x") }

    assertEquals(1, segments.list().size)
  }

  @Test
  fun read_ofASegmentCutShort_skipsItsLastLine() {
    val ref = assertNotNull(segments.write(Head, listOf(event("a"), event("b")), at = 100))
    val path = directory / ref.name
    val whole = files.read(path) { readUtf8() }
    files.write(path) { writeUtf8(whole.dropLast(20)) }

    assertEquals(listOf("a"), checkNotNull(segments.read(ref)).events.map { it.id })
  }

  @Test
  fun read_ofASegmentWithNoHead_isNull() {
    val ref = assertNotNull(segments.write(Head, listOf(event("a")), at = 100))
    files.write(directory / ref.name) { writeUtf8("{\"inst") }

    assertNull(segments.read(ref))
  }

  @Test
  fun delete_removesThatSegmentAlone() {
    val first = assertNotNull(segments.write(Head, listOf(event("a")), at = 100))
    val second = assertNotNull(segments.write(Head, listOf(event("b")), at = 200))

    segments.delete(first)
    segments.delete(first)

    assertEquals(listOf(second.name), segments.list().map { it.name })
  }

  @Test
  fun clear_removesTheDirectory_andAWriteMakesItAgain() {
    segments.write(Head, listOf(event("a")), at = 100)

    segments.clear()
    assertFalse(files.exists(directory))
    segments.clear()

    assertNotNull(segments.write(Head, listOf(event("b")), at = 200))
    assertEquals(1, segments.list().size)
  }

  @Test
  fun write_ofNothing_writesNothing() {
    assertNull(segments.write(Head, emptyList(), at = 100))
    assertFalse(files.exists(directory))
  }
}
