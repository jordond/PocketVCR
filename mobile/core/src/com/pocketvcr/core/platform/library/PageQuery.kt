package com.pocketvcr.core.platform.library

private const val ApiPagedQueries = 30

/**
 * [limit] and [offset] are null where they ride on [sortOrder].
 */
internal data class PageQuery(
  val selection: String?,
  val sortOrder: String,
  val limit: Int?,
  val offset: Int?,
)

/**
 * Before API 30 a query has no limit or offset of its own.
 */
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
