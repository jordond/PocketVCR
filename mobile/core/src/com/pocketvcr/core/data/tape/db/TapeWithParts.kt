package com.pocketvcr.core.data.tape.db

import androidx.room3.Embedded
import androidx.room3.Relation

internal data class TapeWithParts(
  @Embedded val tape: TapeEntity,
  @Relation(parentColumns = ["id"], entityColumns = ["tapeId"]) val parts: List<TapePartEntity>,
)
