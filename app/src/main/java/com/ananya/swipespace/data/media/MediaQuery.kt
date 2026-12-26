package com.ananya.swipespace.data.media

/**
 * Where the next page starts: "everything after this item" in largest-first order.
 * Using the last item's size and id (keyset paging) instead of a row number means pages stay
 * correct even if files are added or deleted between page loads.
 */
data class PageKey(val sizeBytes: Long, val id: Long)

/** SQL selection and its arguments for a MediaStore query. */
data class Selection(val sql: String, val args: Array<String>) {
    override fun equals(other: Any?) = other is Selection && sql == other.sql && args.contentEquals(other.args)
    override fun hashCode() = 31 * sql.hashCode() + args.contentHashCode()
}

/**
 * Builds the MediaStore query text. Plain Kotlin, so the logic is unit-tested without a phone.
 * Column names match MediaStore.Files.FileColumns.
 */
object MediaQuery {
    const val COL_ID = "_id"
    const val COL_SIZE = "_size"
    const val COL_MEDIA_TYPE = "media_type"
    const val COL_RELATIVE_PATH = "relative_path"

    /** Values of the media_type column (MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE / _VIDEO). */
    const val TYPE_IMAGE = 1
    const val TYPE_VIDEO = 3

    /** Largest first; ties broken by newest id so the order is always the same. */
    const val SORT_ORDER = "$COL_SIZE DESC, $COL_ID DESC"

    fun selection(filter: MediaFilter, after: PageKey? = null): Selection {
        val clauses = mutableListOf<String>()
        val args = mutableListOf<String>()

        when (filter) {
            MediaFilter.All -> clauses += "$COL_MEDIA_TYPE IN ($TYPE_IMAGE, $TYPE_VIDEO)"
            MediaFilter.Photos -> clauses += "$COL_MEDIA_TYPE = $TYPE_IMAGE"
            MediaFilter.Videos -> clauses += "$COL_MEDIA_TYPE = $TYPE_VIDEO"
            MediaFilter.Screenshots -> {
                clauses += "$COL_MEDIA_TYPE = $TYPE_IMAGE"
                clauses += "$COL_RELATIVE_PATH LIKE ?"
                args += "%Screenshots%"
            }
        }

        // Skips broken entries with no size, which would also confuse the paging below.
        clauses += "$COL_SIZE > 0"

        if (after != null) {
            clauses += "($COL_SIZE < ? OR ($COL_SIZE = ? AND $COL_ID < ?))"
            args += after.sizeBytes.toString()
            args += after.sizeBytes.toString()
            args += after.id.toString()
        }

        return Selection(clauses.joinToString(" AND "), args.toTypedArray())
    }
}
