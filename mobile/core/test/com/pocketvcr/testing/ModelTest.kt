package com.pocketvcr.testing

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest

/**
 * Base for the tests of a Model. Provides a test dispatcher that stands in for the main one, which a Model's scope
 * runs on, and [test], which runs a body on that dispatcher.
 */
abstract class ModelTest {
  protected val dispatcher = StandardTestDispatcher()

  // Stands in for the app's scope, on the same scheduler as the test.
  protected val appScope = CoroutineScope(dispatcher)

  @BeforeTest
  fun setUpMain() = Dispatchers.setMain(dispatcher)

  @AfterTest
  fun tearDownMain() = Dispatchers.resetMain()

  protected open fun test(body: suspend TestScope.() -> Unit): TestResult = runTest(dispatcher) { body() }
}
