package app.bekindrewind.core.platform.files

import app.bekindrewind.core.domain.library.LibraryAccess
import kotlin.test.Test
import kotlin.test.assertEquals

class LibraryAccessRulesTest {
  @Test
  fun libraryAccess_notDeclared_isPickerOnly() {
    assertEquals(LibraryAccess.PickerOnly, access(sdk = 34, declared = false, video = true))
  }

  @Test
  fun libraryAccess_api34VideoGranted_isFull() {
    assertEquals(LibraryAccess.Full, access(sdk = 34, video = true, userSelected = true))
  }

  @Test
  fun libraryAccess_api34OnlySelectedGranted_isLimited() {
    assertEquals(LibraryAccess.Limited, access(sdk = 34, userSelected = true))
  }

  @Test
  fun libraryAccess_api33VideoGranted_isFull() {
    assertEquals(LibraryAccess.Full, access(sdk = 33, video = true))
  }

  @Test
  fun libraryAccess_api30StorageGranted_isFull() {
    assertEquals(LibraryAccess.Full, access(sdk = 30, storage = true))
  }

  @Test
  fun libraryAccess_refusedAfterAsking_isNone() {
    assertEquals(LibraryAccess.None, access(sdk = 34, asked = true))
  }

  @Test
  fun libraryAccess_neverAsked_isPickerOnly() {
    assertEquals(LibraryAccess.PickerOnly, access(sdk = 34, asked = false))
  }

  @Test
  fun libraryAccess_api33UserSelectedOnly_isNotLimited() {
    assertEquals(LibraryAccess.PickerOnly, access(sdk = 33, userSelected = true))
  }

  private fun access(
    sdk: Int,
    declared: Boolean = true,
    video: Boolean = false,
    userSelected: Boolean = false,
    storage: Boolean = false,
    asked: Boolean = false,
  ) = libraryAccess(sdk, declared, video, userSelected, storage, asked)
}
