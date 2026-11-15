package com.pocketvcr.feature.membership.ui

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest

/** What the tests of the store's Models share: the main dispatcher and a list of a Model's events. */
@OptIn(ExperimentalCoroutinesApi::class)
abstract class MembershipModelTest {
  private val dispatcher = StandardTestDispatcher()

  @BeforeTest
  fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  protected fun test(body: suspend TestScope.() -> Unit) = runTest(dispatcher) { body() }

  protected fun <T> TestScope.collected(events: Flow<List<T>>): List<T> {
    val seen = mutableListOf<T>()
    backgroundScope.launch { events.collect { seen += it } }
    return seen
  }
}
