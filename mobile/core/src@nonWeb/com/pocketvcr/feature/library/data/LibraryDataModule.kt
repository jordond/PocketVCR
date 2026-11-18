package com.pocketvcr.feature.library.data

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.tape.TapeRepository
import com.pocketvcr.core.platform.files.VideoAccess
import com.pocketvcr.core.platform.files.VideoIdentity
import com.pocketvcr.core.platform.media.LabelPictures
import com.pocketvcr.core.platform.media.PartPictures
import com.pocketvcr.core.platform.media.TapeCopies
import com.pocketvcr.feature.library.data.db.TapeDatabase
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlin.time.Clock

/**
 * The shelf on every platform that has one. Web has none. The downgrade fallback is there
 * because test devices hold a version 5 database from before the schema was squashed to version 1
 *, which Room would otherwise refuse to open.
 */
@BindingContainer
@ContributesTo(AppScope::class)
internal object LibraryDataModule {
  @Provides
  @SingleIn(AppScope::class)
  fun provideTapeDatabase(): TapeDatabase =
    tapeDatabaseBuilder()
      .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
      .setDriver(BundledSQLiteDriver())
      .setQueryCoroutineContext(Dispatchers.IO)
      .build()

  @Provides
  @SingleIn(AppScope::class)
  fun provideTapeRepository(
    database: TapeDatabase,
    access: VideoAccess,
    labels: LabelPictures,
    partPictures: PartPictures,
    identity: VideoIdentity,
    copies: TapeCopies,
  ): TapeRepository = RoomTapeRepository(database.tapes(), access, labels, partPictures, Clock.System, identity, copies)
}
