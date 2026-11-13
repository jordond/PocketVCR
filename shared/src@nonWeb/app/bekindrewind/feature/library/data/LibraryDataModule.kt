package app.bekindrewind.feature.library.data

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.bekindrewind.core.di.AppScope
import app.bekindrewind.core.domain.tape.TapeRepository
import app.bekindrewind.core.platform.files.VideoAccess
import app.bekindrewind.core.platform.files.VideoIdentity
import app.bekindrewind.core.platform.media.LabelPictures
import app.bekindrewind.core.platform.media.TapeCopies
import app.bekindrewind.feature.library.data.db.TapeDatabase
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlin.time.Clock

/** The shelf on every platform that has one. Web has none. */
@BindingContainer
@ContributesTo(AppScope::class)
internal object LibraryDataModule {
  @Provides
  @SingleIn(AppScope::class)
  fun provideTapeDatabase(): TapeDatabase =
    tapeDatabaseBuilder()
      .setDriver(BundledSQLiteDriver())
      .setQueryCoroutineContext(Dispatchers.IO)
      .build()

  @Provides
  @SingleIn(AppScope::class)
  fun provideTapeRepository(
    database: TapeDatabase,
    access: VideoAccess,
    labels: LabelPictures,
    identity: VideoIdentity,
    copies: TapeCopies,
  ): TapeRepository = RoomTapeRepository(database.tapes(), access, labels, Clock.System, identity, copies)
}
