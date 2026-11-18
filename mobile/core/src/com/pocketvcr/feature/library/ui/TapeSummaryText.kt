package com.pocketvcr.feature.library.ui

import androidx.compose.runtime.Composable
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.sleeve_being_made
import com.pocketvcr.resources.sleeve_missing
import com.pocketvcr.resources.sleeve_ready
import com.pocketvcr.resources.sleeve_uncopied
import com.pocketvcr.resources.sleeve_videos
import com.pocketvcr.ui.components.TapeDate
import com.pocketvcr.ui.components.date
import com.pocketvcr.ui.components.moment
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SleeveLine.text(): String =
  when (this) {
    SleeveLine.BeingMade -> stringResource(Res.string.sleeve_being_made)
    is SleeveLine.Videos -> stringResource(Res.string.sleeve_videos, count)
    is SleeveLine.Ready -> stringResource(Res.string.sleeve_ready, ready, of)
    is SleeveLine.Missing -> stringResource(Res.string.sleeve_missing, missing, of)
    is SleeveLine.Uncopied -> stringResource(Res.string.sleeve_uncopied, uncopied, of)
  }

/** The second line of [tape]'s sleeve, made [made]: what its videos are doing, or for a tape of one when it was made. */
@Composable
internal fun TapeSummary.secondLine(
  tape: Tape,
  made: TapeDate,
): String = line?.text() ?: if (tape.name == null) made.moment() else made.date()

/** Videos gone from the tape, or whose copy failed, are said in the danger colour. */
internal val TapeSummary.secondLineDanger: Boolean
  get() = line is SleeveLine.Missing || line is SleeveLine.Uncopied
