package com.pocketvcr.ui.locals

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf

val LocalMotionFrozen: ProvidableCompositionLocal<Boolean> = staticCompositionLocalOf { false }
