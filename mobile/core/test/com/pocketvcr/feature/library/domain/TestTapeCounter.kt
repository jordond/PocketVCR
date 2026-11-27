package com.pocketvcr.feature.library.domain

import com.pocketvcr.core.domain.analytics.Analytics
import com.pocketvcr.core.domain.analytics.NoAnalytics
import com.pocketvcr.core.domain.library.LibraryAccess
import com.pocketvcr.core.domain.tape.TapeRepository
import kotlinx.coroutines.CoroutineScope

/** A counter for a test that is not about the counts: it counts into [analytics], which is nothing unless given. */
internal fun tapeCounter(
  repository: TapeRepository,
  scope: CoroutineScope,
  analytics: Analytics = NoAnalytics,
  access: LibraryAccess = LibraryAccess.Full,
) = TapeCounter(analytics, repository, { access }, scope)
