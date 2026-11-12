package app.bekindrewind.feature.gallery.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** A development route: the kit gallery is not part of the product. */
@Serializable
internal data object KitGalleryRoute : NavKey
