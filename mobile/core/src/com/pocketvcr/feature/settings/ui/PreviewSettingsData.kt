package com.pocketvcr.feature.settings.ui

import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.store.DisplayPrice
import kotlinx.datetime.LocalDate

internal fun previewCardHolder(): Standing = Standing(hasCard = true, memberSince = LocalDate(2026, 11, 14))

internal fun previewPackPrice(): DisplayPrice = DisplayPrice("USD 1.99")
