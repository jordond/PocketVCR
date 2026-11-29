package com.pocketvcr.core.data.tape

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.pocketvcr.core.data.tape.db.TapeDatabase
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.di.IoDispatcher
import com.pocketvcr.core.platform.media.copies.TapeCopies
import com.pocketvcr.core.platform.media.pictures.LabelPictures
import com.pocketvcr.core.platform.media.pictures.PartPictures
import com.pocketvcr.core.platform.video.VideoAccess
import com.pocketvcr.core.platform.video.VideoIdentity
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineDispatcher
import kotlin.time.Clock

@BindingContainer
@ContributesTo(AppScope::class)
internal object LibraryDataBindings {
  @Provides
  @SingleIn(AppScope::class)
  fun provideTapeDatabase(
    @IoDispatcher io: CoroutineDispatcher,
  ): TapeDatabase =
    tapeDatabaseBuilder()
      // Test devices hold a version 5 database from before the schema was squashed to version 1, which
      // Room would otherwise refuse to open.
      .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
      .setDriver(BundledSQLiteDriver())
      .setQueryCoroutineContext(io)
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
    clock: Clock,
    onOffer: VideosOnOffer,
  ): TapeRepository =
    RoomTapeRepository(database.tapes(), access, labels, partPictures, clock, identity, copies, onOffer)
}
