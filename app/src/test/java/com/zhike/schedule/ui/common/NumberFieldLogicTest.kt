package com.zhike.schedule.ui.common

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 数字输入框的落值规则守卫。
 *
 * 对应的线上 bug（v1.0.1）：输入框只在失焦时把值上报给弹窗，而点「保存」不会
 * 让输入框失焦 —— 于是「改周次 → 保存 → 没变」。修复后每输入一个可解析的数字
 * 就上报一次，这里钉住两条不变式：
 *
 * 1. 输入期间的中间态不会被静默改成别的数（"1" 就是 1，不会变 "11"）
 * 2. 最终落库值永远在合法区间内，且留空回落到原值
 */
class NumberFieldLogicTest {

    @Test
    fun `digitsOf keeps only digits and caps at two chars`() {
        assertEquals("8", digitsOf("8"))
        assertEquals("12", digitsOf("12"))
        assertEquals("12", digitsOf("123"))
        assertEquals("16", digitsOf("1 6"))
        assertEquals("", digitsOf(""))
        assertEquals("", digitsOf("abc"))
    }

    @Test
    fun `typing a single digit stays that digit`() {
        // 旧实现的病根：删空后立刻回填默认值，"2" 会变成 "12"
        assertEquals(2, settleDigits("2", fallback = 16, range = 1..40))
        assertEquals(8, settleDigits("8", fallback = 16, range = 1..40))
    }

    @Test
    fun `empty text falls back to the value on entry`() {
        assertEquals(16, settleDigits("", fallback = 16, range = 1..40))
        assertEquals(16, settleDigits(null, fallback = 16, range = 1..40))
    }

    @Test
    fun `out of range is clamped into range`() {
        assertEquals(1, settleDigits("0", fallback = 5, range = 1..40))
        assertEquals(40, settleDigits("99", fallback = 5, range = 1..40))
        assertEquals(3, settleDigits("9", fallback = 3, range = 1..3))
    }

    @Test
    fun `empty range does not throw`() {
        assertEquals(7, settleDigits("8", fallback = 7, range = 5..1))
    }
}
