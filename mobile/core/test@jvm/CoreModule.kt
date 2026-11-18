package com.pocketvcr

import java.io.File

private const val CoreModuleName = "core"
private const val ModuleFile = "module.yaml"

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

/** Every module of the app, the shared one among them. */
internal fun appModules(): List<File> =
  coreModule.parentFile
    .listFiles { module -> File(module, ModuleFile).isFile }
    .orEmpty()
    .toList()

/** The Kotlin files of [module]'s own sources, for every platform. */
internal fun kotlinSources(module: File = coreModule): List<File> =
  module
    .listFiles { file -> file.isDirectory && (file.name == "src" || file.name.startsWith("src@")) }
    .orEmpty()
    .flatMap { root -> root.walkTopDown().filter { it.extension == "kt" }.toList() }
