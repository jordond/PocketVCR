package com.pocketvcr.testing

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope

/**
 * Every item [events] hands out from now on, in order, collected in the background for as long as
 * the test runs. A Model's events come as lists, so the lists are joined into one.
 */
internal fun <T> TestScope.collected(events: Flow<List<T>>): List<T> {
  val seen = mutableListOf<T>()
  backgroundScope.launch { events.collect { seen += it } }
  return seen
}
