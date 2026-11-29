package com.pocketvcr.core.model.library

internal enum class LibraryAccess {
  Full,

  Limited,

  // The platform or the user gives no listing, and the system picker is the way in.
  PickerOnly,

  None,
}
