package app.bekindrewind.core.platform.files

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PageQueryTest {
  @Test
  fun pageQuery_belowApi30_putsLimitInTheSortOrder() {
    val query = pageQuery(sdk = 29, selection = "s", order = "_id DESC", offset = 20, size = 10)

    assertEquals("_id DESC LIMIT 10 OFFSET 20", query.sortOrder)
    assertNull(query.limit)
    assertNull(query.offset)
  }

  @Test
  fun pageQuery_api30_usesBundleArgs() {
    val query = pageQuery(sdk = 30, selection = "s", order = "_id DESC", offset = 20, size = 10)

    assertEquals("_id DESC", query.sortOrder)
    assertEquals(10, query.limit)
    assertEquals(20, query.offset)
    assertEquals("s", query.selection)
  }
}
