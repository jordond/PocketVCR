package app.bekindrewind.core.domain.tape

/** How the shelf is sorted. */
enum class ShelfOrder { RecentlyPlayed, DateShot, Name }

/** Date shot is when the tape was added until the recorded date can be read. */
fun List<Tape>.sortedFor(order: ShelfOrder): List<Tape> =
  when (order) {
    ShelfOrder.RecentlyPlayed -> {
      sortedByDescending { it.lastPlayedAt ?: it.addedAt }
    }
    ShelfOrder.DateShot -> {
      sortedByDescending { it.addedAt }
    }
    ShelfOrder.Name -> {
      val (named, unnamed) = partition { it.name != null }
      named.sortedBy { it.name!!.lowercase() } + unnamed.sortedByDescending { it.addedAt }
    }
  }
