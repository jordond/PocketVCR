package com.pocketvcr.ui.locals

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import com.pocketvcr.core.domain.analytics.Analytics
import com.pocketvcr.core.domain.analytics.NoAnalytics

/** The usage counts, for what only the screen sees: which screen is up, a sheet shown, a promo in view. */
val LocalAnalytics: ProvidableCompositionLocal<Analytics> = staticCompositionLocalOf { NoAnalytics }
