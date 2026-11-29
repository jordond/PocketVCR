package com.pocketvcr.core.domain.look

internal fun interface SeedGenerator {
  fun next(): Int
}
