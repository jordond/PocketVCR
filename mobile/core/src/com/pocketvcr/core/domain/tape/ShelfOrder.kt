package com.pocketvcr.core.domain.tape

/** How the shelf is sorted. */
enum class ShelfOrder { RecentlyPlayed, DateShot, Name }

fun List<Tape>.sortedFor(order: ShelfOrder): List<Tape> =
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
