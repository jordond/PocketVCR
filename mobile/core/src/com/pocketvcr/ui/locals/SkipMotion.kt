package com.pocketvcr.ui.locals

import androidx.compose.runtime.Composable

/** Whether motion that only plays for show is skipped: motion is reduced, or frozen for a screenshot. */
@Composable
internal fun rememberSkipMotion(): Boolean = LocalReducedMotion.current || LocalMotionFrozen.current
