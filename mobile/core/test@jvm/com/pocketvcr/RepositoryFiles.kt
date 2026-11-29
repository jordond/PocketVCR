package com.pocketvcr

import java.io.File

private const val CoreModuleName = "core"
private const val ModuleFile = "module.yaml"
internal const val AndroidManifest = "mobile/android/src/AndroidManifest.xml"

/**
 * The shared module's directory, for the tests that read the repository's own files. A test runs
 * in the module's directory or one above it, depending on what started it, so it is looked for
 * from there upwards.
 */
internal val coreModule: File by lazy {
  val start = File(System.getProperty("user.dir").orEmpty()).absoluteFile
  val module =
    generateSequence(start) { it.parentFile }
      .flatMap { sequenceOf(it, File(it, CoreModuleName)) }
      .firstOrNull { it.name == CoreModuleName && File(it, ModuleFile).isFile && File(it, "src").isDirectory }
  requireNotNull(module) { "no $CoreModuleName module above $start" }
}

/**
 * The repository's root, found from the test's directory upwards by the Android manifest it
 * holds.
 */
internal fun repositoryRoot(): File {
  val start = File(System.getProperty("user.dir").orEmpty()).absoluteFile
  return requireNotNull(generateSequence(start) { it.parentFile }.firstOrNull { File(it, AndroidManifest).isFile }) {
    "no $AndroidManifest above $start"
  }
}
