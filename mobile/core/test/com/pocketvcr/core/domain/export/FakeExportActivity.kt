package com.pocketvcr.core.domain.export

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

internal class FakeExportActivity : ExportActivity {
  private val state = MutableStateFlow(false)
  override val writing: StateFlow<Boolean> = state

  override fun setWriting(writing: Boolean) {
    state.value = writing
  }
}
