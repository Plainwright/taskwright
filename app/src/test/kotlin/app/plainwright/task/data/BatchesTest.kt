package app.plainwright.task.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BatchesTest {
    private fun ids(n: Int) = List(n) { "t$it" }

    @Test
    fun noIdsMeansNoQueries() {
        var calls = 0
        inBatches(emptyList()) { calls++ }
        assertEquals(0, calls)
    }

    @Test
    fun aFewIdsGoInOneQuery() {
        val seen = inBatches(ids(3)) { it }
        assertEquals(listOf(ids(3)), seen)
    }

    @Test
    fun manyIdsSplitIntoBatchesUnderTheLimit() {
        val seen = inBatches(ids(1201)) { it }
        assertEquals(listOf(500, 500, 201), seen.map { it.size })
        assertTrue(seen.all { it.size < 999 })
    }

    @Test
    fun everyIdIsUsedOnceInOrder() {
        val all = ids(1000)
        assertEquals(all, inBatches(all) { it }.flatten())
    }

    @Test
    fun exactlyOneBatchFull() {
        assertEquals(listOf(BATCH_SIZE), inBatches(ids(BATCH_SIZE)) { it.size })
    }
}
