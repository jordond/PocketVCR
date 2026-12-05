package com.pocketvcr.core.model.membership

import com.pocketvcr.core.model.store.Ownership
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.PackKind
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StandingTest {
  private val membersPacks = listOf(Pack.MembersCase, Pack.MembersDeck)

  @Test
  fun owns_aMembersPackAsAGuest_isFalse() {
    assertTrue(membersPacks.none(Standing()::owns))
  }

  @Test
  fun owns_aMembersPackWithTheCard_isTrue() {
    assertTrue(membersPacks.all(Standing(hasCard = true)::owns))
  }

  @Test
  fun owns_aMembersPackWithTheStoreOwned_isTrue() {
    assertTrue(membersPacks.all(Standing(ownership = Ownership(ownsTheStore = true))::owns))
  }

  @Test
  fun owns_aMembersPackWithEveryBundleAndPack_isFalseWithoutTheCard() {
    val standing =
      Standing(ownership = Ownership(packs = Pack.entries.toSet(), bundles = PackKind.entries.toSet()))

    assertFalse(standing.owns(Pack.MembersDeck))
    assertFalse(standing.owns(Pack.MembersCase))
    assertTrue(standing.owns(Pack.EditBay))
  }
}
