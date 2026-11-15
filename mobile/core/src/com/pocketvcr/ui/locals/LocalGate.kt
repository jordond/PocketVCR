package com.pocketvcr.ui.locals

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import com.pocketvcr.core.domain.membership.Gate

/** Opens the members-only sheet for a gate. It does nothing where no host provides it, as in a preview. */
val LocalGate: ProvidableCompositionLocal<(Gate) -> Unit> = staticCompositionLocalOf { {} }
