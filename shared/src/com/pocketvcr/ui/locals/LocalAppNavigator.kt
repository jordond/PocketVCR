package com.pocketvcr.ui.locals

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import com.pocketvcr.ui.navigation.AppNavigator

val LocalAppNavigator: ProvidableCompositionLocal<AppNavigator> =
  compositionLocalOf { error("No AppNavigator provided") }
