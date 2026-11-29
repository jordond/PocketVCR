package com.pocketvcr.core.model.membership

import com.pocketvcr.core.model.store.Ownership
import kotlinx.datetime.LocalDate

internal enum class StandingPreset {
  Guest,
  Member,
  Owner,
  ;

  fun standing(today: LocalDate): Standing =
    when (this) {
      Guest -> Standing()
      Member -> Standing(hasCard = true, memberSince = today)
      Owner -> Standing(memberSince = today, ownership = Ownership(ownsTheStore = true))
    }
}
