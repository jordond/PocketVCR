package com.pocketvcr.app.di

import dev.zacsweers.metro.createGraph
import io.github.vinceglb.filekit.FileKit
import kotlinx.coroutines.cancel
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertSame

class AppGraphIdentityTest {
  private val graph = createGraph<PersistedStoresGraph>()

  @AfterTest
  fun tearDown() {
    graph.appScope.cancel()
  }

  @Test
  fun tapeLabels_askedTwice_isOneStore() = assertSame(graph.tapeLabels, graph.tapeLabels)

  @Test
  fun labelPictures_askedTwice_isOneStore() = assertSame(graph.labelPictures, graph.labelPictures)

  @Test
  fun partPictures_askedTwice_isOneStore() = assertSame(graph.partPictures, graph.partPictures)

  @Test
  fun tapeCopies_askedTwice_isOneStore() = assertSame(graph.tapeCopies, graph.tapeCopies)

  @Test
  fun persistedFactory_askedTwice_isOneFactory() = assertSame(graph.persistedFactory, graph.persistedFactory)

  companion object {
    private lateinit var directory: File

    /**
     * Points FileKit, which is set once for the process, at a throwaway directory, because the stores name
     * their directories when they are made. Nothing is written there: no store is asked to do anything.
     */
    @BeforeAll
    @JvmStatic
    fun pointFileKitAside() {
      directory = createTempDirectory("graph").toFile()
      FileKit.init(
        appId = "pocketvcr-graph-test",
        filesDir = directory.resolve("files"),
        cacheDir = directory.resolve("cache"),
      )
    }

    @AfterAll
    @JvmStatic
    fun deleteTheDirectory() {
      directory.deleteRecursively()
    }
  }
}
