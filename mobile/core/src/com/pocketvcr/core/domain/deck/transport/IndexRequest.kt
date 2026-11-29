package com.pocketvcr.core.domain.deck.transport

internal sealed interface IndexRequest {
  data object Forward : IndexRequest

  data object Back : IndexRequest

  class To(
    val part: Int,
  ) : IndexRequest
}
