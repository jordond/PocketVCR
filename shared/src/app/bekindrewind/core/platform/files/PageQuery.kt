package app.bekindrewind.core.platform.files

internal const val ApiPagedQueries = 30

/** One page of a MediaStore query. [limit] and [offset] are null where they are part of [sortOrder]. */
internal data class PageQuery(
  val selection: String?,
  val sortOrder: String,
  val limit: Int?,
  val offset: Int?,
)

/** Before API 30 a query has no limit or offset of its own, so they ride on the sort order. */
internal fun pageQuery(
  sdk: Int,
  selection: String?,
  order: String,
  offset: Int,
  size: Int,
): PageQuery =
  if (sdk >= ApiPagedQueries) {
    PageQuery(selection, order, limit = size, offset = offset)
  } else {
    PageQuery(selection, "$order LIMIT $size OFFSET $offset", limit = null, offset = null)
  }
