package app.plainwright.task.data

/**
 * How many ids go into one database query. Android 9 to 11 allow at most 999 values in one query, so "Select all"
 * on a thousand tasks would otherwise crash; 500 leaves room for the query's other values.
 */
const val BATCH_SIZE = 500

/** Runs [each] on [ids] a batch at a time, in order, and returns every batch's result. No ids, no queries. */
inline fun <R> inBatches(ids: List<String>, size: Int = BATCH_SIZE, each: (List<String>) -> R): List<R> =
    ids.chunked(size).map(each)
