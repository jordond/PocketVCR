package com.pocketvcr.ui.copy

import androidx.compose.runtime.Composable
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.card_since
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun LocalDate.memberSinceText(): String =
  stringResource(Res.string.card_since, stringResource(month.short), year)
