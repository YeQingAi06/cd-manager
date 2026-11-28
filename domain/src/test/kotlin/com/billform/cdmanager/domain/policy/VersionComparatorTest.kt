package com.billform.cdmanager.domain.policy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 覆盖 T-84，契约见 docs/03-规格契约.md UC-13（R43）。
 */
class VersionComparatorTest {

    // T-84
    @Test
    fun `版本比较_逐段数值而非字符串`() {
        assertTrue(VersionComparator.compare("1.0.10", "1.0.9")!! > 0)
        assertTrue(VersionComparator.compare("1.1", "1.0.9")!! > 0)
        assertTrue(VersionComparator.compare("2.0", "1.9.9")!! > 0)
        assertTrue(VersionComparator.compare("1.0.0", "1.0.1")!! < 0)
    }

    // T-84：缺失段补 0
    @Test
    fun `版本比较_缺失段补零`() {
        assertEquals(0, VersionComparator.compare("1.0.0", "1.0")!!)
        assertEquals(0, VersionComparator.compare("1", "1.0.0")!!)
        assertTrue(VersionComparator.compare("1.0.1", "1")!! > 0)
    }

    // T-84：非法版本不可比较
    @Test
    fun `版本解析_非法输入返回null`() {
        assertNull(VersionComparator.parseVersion(""))
        assertNull(VersionComparator.parseVersion("   "))
        assertNull(VersionComparator.parseVersion("v1.0"))
        assertNull(VersionComparator.parseVersion("1.0.a"))
        assertNull(VersionComparator.parseVersion("1.0.0.0.0"))
        assertNull(VersionComparator.compare("1.0", "abc"))
    }
}
