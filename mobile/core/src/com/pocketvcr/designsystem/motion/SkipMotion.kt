package com.pocketvcr.designsystem.motion

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable

@Composable
@ReadOnlyComposable
internal fun skipMotion(): Boolean = LocalReducedMotion.current || LocalMotionFrozen.current
