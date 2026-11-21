package com.pocketvcr.core.domain.config

class FakeSeeStore : SeeStore {
  /** How many times a page of the store said it was opened. */
  var opened = 0

  override suspend fun invoke() {
    opened++
  }
}
