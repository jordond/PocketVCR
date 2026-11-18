package com.pocketvcr.core.platform.files

import com.pocketvcr.core.domain.tape.VideoRef
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.test.runTest
import okio.Buffer
import okio.ByteString
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

private val TapeDate = Instant.parse("2024-07-06T10:00:00Z")
private const val ExportMoment = 3_900_000_000L

/** [TapeDate] on an MP4's clock, which counts from 1904. */
private const val TapeDateOnTheMp4Clock = 3_803_104_800L

/** A box: its size, its type and [body]. */
private fun box(
  type: String,
  body: ByteString,
): ByteString =
  Buffer()
    .writeInt(8 + body.size)
    .writeUtf8(type)
    .write(body)
    .readByteString()

private fun boxes(vararg children: ByteString): ByteString =
  Buffer()
    .apply {
      children.forEach { write(it) }
    }.readByteString()

/** A header with short dates: version 0, its flags, made, changed, and [rest]. */
private fun shortDated(
  type: String,
  rest: Int = 20,
): ByteString =
  box(
    type,
    Buffer()
      .writeInt(0)
      .writeInt(ExportMoment.toInt())
      .writeInt(ExportMoment.toInt())
      .write(ByteArray(rest))
      .readByteString(),
  )

/** A header with long dates: version 1, its flags, made, changed, and [rest]. */
private fun longDated(
  type: String,
  rest: Int = 20,
): ByteString =
  box(
    type,
    Buffer()
      .writeInt(1 shl 24)
      .writeLong(ExportMoment)
      .writeLong(ExportMoment)
      .write(ByteArray(rest))
      .readByteString(),
  )

private val Media = box("mdat", ByteString.of(*ByteArray(64) { it.toByte() }))

private val Movie =
  boxes(
    box("ftyp", ByteString.of(*"isom".encodeToByteArray())),
    box(
      "moov",
      boxes(
        shortDated("mvhd"),
        box("trak", boxes(longDated("tkhd"), box("mdia", boxes(shortDated("mdhd"), box("hdlr", ByteString.of(0)))))),
        box("trak", boxes(shortDated("tkhd"), box("mdia", boxes(longDated("mdhd"))))),
      ),
    ),
    Media,
  )

/** A box with a 64-bit size: size 1, its type, the real size and [body]. */
private fun largeBox(
  type: String,
  body: ByteString,
  size: Long = 16L + body.size,
): ByteString =
  Buffer()
    .writeInt(1)
    .writeUtf8(type)
    .writeLong(size)
    .write(body)
    .readByteString()

/** A box with size 0, which runs to the end of the file. */
private fun boxToTheEnd(
  type: String,
  body: ByteString,
): ByteString =
  Buffer()
    .writeInt(0)
    .writeUtf8(type)
    .write(body)
    .readByteString()

private val Headers =
  boxes(shortDated("mvhd"), box("trak", boxes(longDated("tkhd"), box("mdia", boxes(shortDated("mdhd"))))))

private const val CreationDateKey = "com.apple.quicktime.creationdate"
private const val IphoneDate = "2023-05-14T14:23:11-0700"
private const val Make = "Apple"

/** A full box body: version 0, no flags, and [rest]. */
private fun full(rest: ByteString): ByteString = Buffer().writeInt(0).write(rest).readByteString()

/**
 * The movie's metadata as media3 copies an iPhone video's into an export: a handler, the [keys],
 * and one UTF-8 item for each, typed by the key's 1-based index. With [versioned], it is a full box.
 */
private fun metadata(
  keys: List<Pair<String, String>>,
  versioned: Boolean = false,
): ByteString {
  val names = Buffer().writeInt(keys.size)
  keys.forEach { (key, _) -> names.writeInt(8 + key.length).writeUtf8("mdta").writeUtf8(key) }
  val items = Buffer()
  keys.forEachIndexed { index, (_, value) ->
    val data =
      box(
        "data",
        Buffer()
          .writeInt(1)
          .writeInt(0)
          .writeUtf8(value)
          .readByteString(),
      )
    items.writeInt(8 + data.size).writeInt(index + 1).write(data)
  }
  val children =
    boxes(
      box(
        "hdlr",
        full(
          Buffer()
            .writeInt(0)
            .writeUtf8("mdta")
            .write(ByteArray(13))
            .readByteString(),
        ),
      ),
      box("keys", full(names.readByteString())),
      box("ilst", items.readByteString()),
    )
  return box("meta", if (versioned) full(children) else children)
}

private fun movieWith(meta: ByteString): ByteString =
  boxes(box("ftyp", ByteString.of(*"isom".encodeToByteArray())), box("moov", boxes(Headers, meta)), Media)

@OptIn(ExperimentalUuidApi::class)
class Mp4DatesTest {
  private val fileSystem = FileSystem.SYSTEM
  private val root: Path = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "mp4-dates-${Uuid.random()}"
  private val file: Path = root / "tape.mp4"

  @AfterTest
  fun deleteRoot() = fileSystem.deleteRecursively(root)

  private fun written(bytes: ByteString): Path {
    fileSystem.createDirectories(root)
    fileSystem.write(file) { write(bytes) }
    return file
  }

  private fun stamp(at: Instant = TapeDate): Boolean = fileSystem.openReadWrite(file).use { it.stampMp4Dates(at) }

  /** Every made and changed time in the headers of the movie, in the order they are in the file. */
  private fun dates(): List<Long> {
    val bytes = fileSystem.read(file) { readByteString() }
    val found = mutableListOf<Long>()
    for (type in listOf("mvhd", "tkhd", "mdhd")) {
      var at = bytes.indexOf(ByteString.of(*type.encodeToByteArray()))
      while (at >= 0) {
        val body = Buffer().write(bytes.substring(at + 4))
        val long = body.readInt() ushr 24 == 1
        repeat(2) { found += if (long) body.readLong() else body.readInt().toUInt().toLong() }
        at = bytes.indexOf(ByteString.of(*type.encodeToByteArray()), at + 1)
      }
    }
    return found
  }

  @Test
  fun stampMp4Dates_aMovie_writesTheTapesDateInEveryHeaderShortOrLong() {
    written(Movie)

    assertTrue(stamp())

    assertEquals(List(10) { TapeDateOnTheMp4Clock }, dates())
  }

  @Test
  fun stampMp4Dates_aMovie_movesNothingElse() {
    written(Movie)

    stamp()

    val bytes = fileSystem.read(file) { readByteString() }
    assertEquals(Movie.size, bytes.size)
    assertEquals(Media, bytes.substring(bytes.size - Media.size))
  }

  @Test
  fun stampMp4Dates_aFileThatIsNoMovie_writesNothing() {
    val text = ByteString.of(*"not a movie at all, only words".encodeToByteArray())
    written(text)

    assertFalse(stamp())

    assertEquals(text, fileSystem.read(file) { readByteString() })
  }

  @Test
  fun stampMp4Dates_aMovieCutShortInItsHeader_doesNotThrowOrWritePastIt() {
    val cut = Movie.substring(0, Movie.indexOf(ByteString.of(*"mvhd".encodeToByteArray())) + 6)
    written(cut)

    assertFalse(stamp())

    assertEquals(cut, fileSystem.read(file) { readByteString() })
  }

  @Test
  fun date_ofAnExport_isTheTapesDateAndAFileThatIsNoMovieIsLeftAsItIs() =
    runTest {
      val folder = ExportFolder(root / "exports", SystemDirectories(FileSystem.SYSTEM), Dispatchers.IO)
      val movie = folder.newOutput("movie") as VideoRef.File
      fileSystem.write(movie.path.toPath()) { write(Movie) }
      val other = folder.newOutput("other") as VideoRef.File
      fileSystem.write(other.path.toPath()) { writeUtf8("video") }

      folder.date(movie, TapeDate)
      folder.date(other, TapeDate)
      folder.date(VideoRef.File((root / "gone.mp4").toString()), TapeDate)

      fileSystem.write(file) { write(fileSystem.read(movie.path.toPath()) { readByteString() }) }
      assertEquals(List(10) { TapeDateOnTheMp4Clock }, dates())
      assertEquals("video", fileSystem.read(other.path.toPath()) { readUtf8() })
    }

  /** The UTF-8 value written for [key] in the file. */
  private fun valueOf(
    key: String,
    width: Int,
  ): String {
    val bytes = fileSystem.read(file) { readByteString() }
    val keys = bytes.indexOf(ByteString.of(*"keys".encodeToByteArray()))
    val names = Buffer().write(bytes.substring(keys + 8))
    val count = names.readInt()
    val index =
      (1..count).first {
        names.readInt().let { size ->
          names.skip(4)
          names.readUtf8(size - 8L)
        } == key
      }
    val items = bytes.indexOf(ByteString.of(*"ilst".encodeToByteArray()))
    var at = items + 4
    while (true) {
      val item = Buffer().write(bytes.substring(at, at + 8))
      val size = item.readInt()
      if (item.readInt() == index) return bytes.substring(at + 8 + 16, at + 8 + 16 + width).utf8()
      at += size
    }
  }

  @Test
  fun stampMp4Dates_anIphoneCreationDate_isTheTapesDateAtTheSameLength() {
    val movie = movieWith(metadata(listOf("com.apple.quicktime.make" to Make, CreationDateKey to IphoneDate)))
    written(movie)

    assertTrue(stamp())

    assertEquals("2024-07-06T10:00:00+0000", valueOf(CreationDateKey, IphoneDate.length))
    assertEquals(Make, valueOf("com.apple.quicktime.make", Make.length))
    assertEquals(movie.size, fileSystem.metadata(file).size!!.toInt())
    assertEquals(List(6) { TapeDateOnTheMp4Clock }, dates())
  }

  @Test
  fun stampMp4Dates_aCreationDateInAVersionedMetadataBox_isTheTapesDate() {
    written(movieWith(metadata(listOf(CreationDateKey to "2023-05-14T21:23:11Z"), versioned = true)))

    stamp()

    assertEquals("2024-07-06T10:00:00Z", valueOf(CreationDateKey, 20))
  }

  @Test
  fun stampMp4Dates_aCreationDateTooShortForADate_isLeftBlank() {
    written(movieWith(metadata(listOf(CreationDateKey to "2023"))))

    stamp()

    assertEquals("    ", valueOf(CreationDateKey, 4))
  }

  @Test
  fun isoDateOfLength_isTheTapesDateInUtcAtEveryLengthThatHoldsOne() {
    val at = Instant.parse("2024-07-06T10:00:00.123456Z")
    val dates = (8..30).associateWith { isoDateOfLength(at, it) }

    assertEquals("2024-07-06", dates[10])
    assertEquals("2024-07-06T10:00Z", dates[17])
    assertEquals("2024-07-06T10:00:00Z", dates[20])
    assertEquals("2024-07-06T10:00+0000", dates[21])
    assertEquals("2024-07-06T10:00:00+00", dates[22])
    assertEquals("2024-07-06T10:00:00.12Z", dates[23])
    assertEquals("2024-07-06T10:00:00+0000", dates[24])
    assertEquals("2024-07-06T10:00:00+00:00", dates[25])
    assertEquals("2024-07-06T10:00:00.123456000Z", dates[30])
    assertEquals(listOf(8, 9, 11, 12, 13, 14, 15, 16, 18), dates.filterValues { it == null }.keys.sorted())
    dates.forEach { (length, date) -> if (date != null) assertEquals(length, date.length) }
  }

  @Test
  fun stampMp4Dates_aMovieAfterItsMediaWithA64BitSize_isDated() {
    written(
      boxes(
        box("ftyp", ByteString.of(*"isom".encodeToByteArray())),
        largeBox("mdat", ByteString.of(*ByteArray(64))),
        largeBox("moov", Headers),
      ),
    )

    assertTrue(stamp())

    assertEquals(List(6) { TapeDateOnTheMp4Clock }, dates())
  }

  @Test
  fun stampMp4Dates_aLastMovieOfSizeZero_runsToTheEndAndIsDated() {
    written(boxes(box("ftyp", ByteString.of(*"isom".encodeToByteArray())), Media, boxToTheEnd("moov", Headers)))

    assertTrue(stamp())

    assertEquals(List(6) { TapeDateOnTheMp4Clock }, dates())
  }

  @Test
  fun stampMp4Dates_a64BitSizeNearTheLargest_stopsWithoutWrappingPastTheEnd() {
    val movie =
      boxes(
        box("ftyp", ByteString.of(*"isom".encodeToByteArray())),
        largeBox("free", ByteString.EMPTY, size = Long.MAX_VALUE - 4),
        box("moov", Headers),
      )
    written(movie)

    assertFalse(stamp())

    assertEquals(movie, fileSystem.read(file) { readByteString() })
  }
}
