package com.pocketvcr.core.domain.store

import com.pocketvcr.core.data.membership.MembershipRepository
import com.pocketvcr.core.model.store.Pack

/**
 * None where nothing is sold, so a chooser lists only what is owned.
 */
internal val MembershipRepository.selling: Set<Pack>
  get() = if (storeOpen) stocked.filterNotTo(mutableSetOf()) { it.included } else emptySet()
