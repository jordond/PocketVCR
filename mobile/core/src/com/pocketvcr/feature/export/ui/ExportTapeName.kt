package com.pocketvcr.feature.export.ui

import androidx.compose.runtime.Composable
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.ui.copy.date
import com.pocketvcr.ui.copy.toTapeDate
import kotlinx.datetime.TimeZone

@Composable
internal fun Tape.displayName(): String = name ?: shotAt.toTapeDate(TimeZone.currentSystemDefault()).date()
