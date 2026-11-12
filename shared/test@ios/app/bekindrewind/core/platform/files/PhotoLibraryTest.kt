package app.bekindrewind.core.platform.files

import app.bekindrewind.core.domain.library.LibraryAccess
import platform.Photos.PHAuthorizationStatusAuthorized
import platform.Photos.PHAuthorizationStatusDenied
import platform.Photos.PHAuthorizationStatusLimited
import platform.Photos.PHAuthorizationStatusNotDetermined
import platform.Photos.PHAuthorizationStatusRestricted
import kotlin.test.Test
import kotlin.test.assertEquals

class PhotoLibraryTest {
  @Test
  fun libraryAccess_authorizedStatus_isFull() {
    assertEquals(LibraryAccess.Full, libraryAccessOf(PHAuthorizationStatusAuthorized))
  }

  @Test
  fun libraryAccess_limitedStatus_isLimited() {
    assertEquals(LibraryAccess.Limited, libraryAccessOf(PHAuthorizationStatusLimited))
  }

  @Test
  fun libraryAccess_notDeterminedStatus_isPickerOnly() {
    assertEquals(LibraryAccess.PickerOnly, libraryAccessOf(PHAuthorizationStatusNotDetermined))
  }

  @Test
  fun libraryAccess_deniedStatus_isNone() {
    assertEquals(LibraryAccess.None, libraryAccessOf(PHAuthorizationStatusDenied))
  }

  @Test
  fun libraryAccess_restrictedStatus_isNone() {
    assertEquals(LibraryAccess.None, libraryAccessOf(PHAuthorizationStatusRestricted))
  }

  @Test
  fun pageRange_offsetPastEnd_isEmpty() {
    assertEquals(emptyList(), pageRange(offset = 10, size = 5, total = 10).toList())
  }

  @Test
  fun pageRange_lastPartialPage_stopsAtTotal() {
    assertEquals(listOf(8, 9), pageRange(offset = 8, size = 5, total = 10).toList())
  }

  @Test
  fun pageRange_firstPage_startsAtZero() {
    assertEquals(listOf(0, 1, 2), pageRange(offset = 0, size = 3, total = 10).toList())
  }
}
