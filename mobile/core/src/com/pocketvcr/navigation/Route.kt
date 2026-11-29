package com.pocketvcr.navigation

import androidx.navigation3.runtime.NavKey

/**
 * Seals the back stack's keys, so `screenOf` names every route with no `else`, and a new route does not
 * compile until it says which screen it counts as, or that it counts as none. The back stack and its entries
 * belong to the navigation library and hold [NavKey]s, so the host casts the top with `as? Route` before it is
 * counted.
 */
internal sealed interface Route : NavKey
