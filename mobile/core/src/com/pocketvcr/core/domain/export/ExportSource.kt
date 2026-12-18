package com.pocketvcr.core.domain.export

import com.pocketvcr.core.domain.tape.play.TapeAvailability
import com.pocketvcr.core.model.export.ExportFrom
import com.pocketvcr.core.model.export.exportFrom
import com.pocketvcr.core.model.tape.Tape

/**
 * Reads again which videos of [tape] are gone with their copy held, since those export only from the copies.
 */
internal suspend fun TapeAvailability.exportFrom(tape: Tape): ExportFrom = tape.exportFrom(lost(tape).copyOnly)
