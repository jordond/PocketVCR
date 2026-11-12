package app.bekindrewind.ui.locals

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import app.bekindrewind.ui.navigation.AppNavigator

val LocalAppNavigator: ProvidableCompositionLocal<AppNavigator> =
  compositionLocalOf { error("No AppNavigator provided") }
