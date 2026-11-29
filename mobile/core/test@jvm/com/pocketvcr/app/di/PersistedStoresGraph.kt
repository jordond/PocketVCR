package com.pocketvcr.app.di

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.tape.sleeve.TapeLabels
import com.pocketvcr.core.platform.media.copies.TapeCopies
import com.pocketvcr.core.platform.media.pictures.LabelPictures
import com.pocketvcr.core.platform.media.pictures.PartPictures
import com.pocketvcr.core.platform.storage.PersistedFactory
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metrox.viewmodel.ViewModelGraph
import kotlinx.coroutines.CoroutineScope

/**
 * Builds the app's scope from everything the app contributes to it, as [AppGraph] is, with a way in to each
 * store that writes what it keeps. Such a store sweeps the files it is not writing, or keeps a persisted
 * value in memory, so two of one would sweep each other's files mid-write or hand out values the other has
 * not seen: the graph must give one of each. Add a new store that writes a file here, with its case in
 * `AppGraphIdentityTest`. [appScope] lets a test cancel what the stores started.
 */
@SingleIn(AppScope::class)
@DependencyGraph(AppScope::class)
internal interface PersistedStoresGraph : ViewModelGraph {
  val tapeLabels: TapeLabels
  val labelPictures: LabelPictures
  val partPictures: PartPictures
  val tapeCopies: TapeCopies
  val persistedFactory: PersistedFactory
  val appScope: CoroutineScope
}
