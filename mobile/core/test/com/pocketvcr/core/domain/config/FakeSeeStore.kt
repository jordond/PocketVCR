package com.pocketvcr.core.domain.config

internal class FakeSeeStore : SeeStore {
  var opened = 0

  override suspend fun invoke() {
    opened++
  }
}
