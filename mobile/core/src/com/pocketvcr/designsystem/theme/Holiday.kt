package com.pocketvcr.designsystem.theme

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Turns on the holiday theme's print: lights, snow, snow caps and stickers. The app's root sets it from the season
 * and the Holidays switch, and a UI automation run never does.
 */
internal val LocalHoliday: ProvidableCompositionLocal<Boolean> = staticCompositionLocalOf { false }
