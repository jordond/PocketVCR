package com.pocketvcr.feature.export.ui

import androidx.compose.runtime.Composable
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.ui.components.date
import com.pocketvcr.ui.components.toTapeDate
import kotlinx.datetime.TimeZone

/** The tape's name, or its date when it has none. */
@Composable
internal fun Tape.displayName(): String = name ?: shotAt.toTapeDate(TimeZone.currentSystemDefault()).date()
