package com.pocketvcr.core.model.tape.shelf

import com.pocketvcr.core.model.tape.Tape

internal enum class ShelfOrder { RecentlyPlayed, DateShot, Name }

internal fun List<Tape>.sortedFor(order: ShelfOrder): List<Tape> =
  when (order) {
    ShelfOrder.RecentlyPlayed -> {
      sortedByDescending { it.lastPlayedAt ?: it.addedAt }
    }
    ShelfOrder.DateShot -> {
      sortedByDescending { it.shotAt }
    }
    ShelfOrder.Name -> {
      val (named, unnamed) = partition { it.name != null }
      named.sortedBy { it.name.orEmpty().lowercase() } + unnamed.sortedByDescending { it.addedAt }
    }
  }
