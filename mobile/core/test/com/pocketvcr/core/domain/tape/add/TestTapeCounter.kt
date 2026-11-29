package com.pocketvcr.core.domain.tape.add

import com.pocketvcr.core.data.analytics.Analytics
import com.pocketvcr.core.data.analytics.NoAnalytics
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.model.library.LibraryAccess
import kotlinx.coroutines.CoroutineScope

/**
 * For a test that is not about the counts: [analytics] is nothing unless given.
 */
internal fun tapeCounter(
  repository: TapeRepository,
  scope: CoroutineScope,
  analytics: Analytics = NoAnalytics,
  access: LibraryAccess = LibraryAccess.Full,
) = TapeCounter(analytics, repository, { access }, scope)
