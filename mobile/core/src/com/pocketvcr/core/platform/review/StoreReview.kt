package com.pocketvcr.core.platform.review

import androidx.compose.runtime.Composable
import kotlinx.coroutines.flow.Flow

/**
 * Asks the store for its rating dialog on each of [requests]. The store decides whether it shows,
 * and never says. It does nothing on desktop and web, which have no store dialog.
 */
@Composable
expect fun StoreReviewEffect(requests: Flow<Unit>)
