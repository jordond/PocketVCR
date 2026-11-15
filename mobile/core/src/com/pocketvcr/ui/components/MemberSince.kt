package com.pocketvcr.ui.components

import androidx.compose.runtime.Composable
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.card_since
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

/** The month and year the card was bought, as it is handwritten on the card. */
@Composable
fun LocalDate.memberSinceText(): String = stringResource(Res.string.card_since, stringResource(month.short), year)
