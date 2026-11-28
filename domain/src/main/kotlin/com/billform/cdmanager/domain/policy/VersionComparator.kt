package com.billform.cdmanager.domain.policy

/**
 * 版本号比较（R43）。
 *
 * 版本号形如 `1.0.10`，按 `.` 分段转数值后**逐段比较**（不是字符串比较），
 * 缺失段补 0：`1.0.10 > 1.0.9`、`1.1 > 1.0.9`、`2.0 > 1.9.9`、`1.0.0 == 1.0`。
 */
object VersionComparator {

    private const val MAX_SEGMENTS = 4

    /** 解析点分版本号；含非数字段、段数超限或为空时返回 null。 */
    fun parseVersion(raw: String): List<Int>? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val parts = trimmed.split('.')
        if (parts.size > MAX_SEGMENTS) return null
        val segments = parts.map { part ->
            if (part.isEmpty() || part.length > 5 || !part.all { it.isDigit() }) return null
            part.toInt()
        }
        return segments
    }

    /** 逐段数值比较，缺失段补 0；返回负数 / 0 / 正数。 */
    fun compareVersions(a: List<Int>, b: List<Int>): Int {
        val size = maxOf(a.size, b.size)
        for (index in 0 until size) {
            val left = a.getOrElse(index) { 0 }
            val right = b.getOrElse(index) { 0 }
            val diff = left - right
            if (diff != 0) return diff
        }
        return 0
    }

    /** 便捷入口：任一版本号无法解析时返回 null（调用方据此跳过该文件）。 */
    fun compare(a: String, b: String): Int? {
        val left = parseVersion(a) ?: return null
        val right = parseVersion(b) ?: return null
        return compareVersions(left, right)
    }
}
