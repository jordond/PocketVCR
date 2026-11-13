package app.bekindrewind.feature.settings.data

internal class FakeLicenceFiles(
  files: Map<String, String> = emptyMap(),
) : LicenceFiles {
  private val files = files.toMutableMap()
  val reads = mutableListOf<String>()

  fun add(
    path: String,
    body: String,
  ) {
    files[path] = body
  }

  override suspend fun read(path: String): ByteArray {
    reads += path
    return files[path]?.encodeToByteArray() ?: error("No file $path")
  }
}
