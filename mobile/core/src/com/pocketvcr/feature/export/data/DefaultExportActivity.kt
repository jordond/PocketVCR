package com.pocketvcr.feature.export.data

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.export.ExportActivity
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
internal class DefaultExportActivity : ExportActivity {
  private val state = MutableStateFlow(false)

  override val writing: StateFlow<Boolean> = state

  override fun setWriting(writing: Boolean) {
    state.value = writing
  }
}
