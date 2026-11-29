package com.pocketvcr.feature.membership.ui

import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.store.DisplayPrice
import com.pocketvcr.core.model.store.Ownership
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.core.model.store.StorePrices
import kotlinx.datetime.LocalDate

internal fun previewPrice(item: StoreItem = StoreItem.Card): DisplayPrice =
  when (item) {
    StoreItem.Card -> DisplayPrice("USD 4.99")
    StoreItem.OwnTheStore -> DisplayPrice("USD 14.99")
    is StoreItem.Bundle -> DisplayPrice("USD 4.99")
    is StoreItem.OfPack -> DisplayPrice("USD 1.99")
  }

internal fun previewPrices(): StorePrices = StorePrices(StoreItem.all.associateWith(::previewPrice))

internal fun previewMember(ownership: Ownership = Ownership()): Standing =
  Standing(hasCard = true, memberSince = LocalDate(2026, 11, 14), ownership = ownership)

internal fun previewOwner(): Standing =
  Standing(memberSince = LocalDate(2026, 11, 14), ownership = Ownership(ownsTheStore = true))

internal fun previewSomePacks(): Ownership = Ownership(packs = setOf(Pack.Combo))
