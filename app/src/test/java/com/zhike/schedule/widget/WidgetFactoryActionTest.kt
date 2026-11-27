package com.zhike.schedule.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * 列表 adapter action 的守卫。
 *
 * 系统判断两个 RemoteAdapter 服务意图是否相同走 `Intent.filterEquals`，
 * 而它【忽略 extras】—— 只靠 extras 区分时，启动器会把多个列表绑到同一个工厂
 * 实例上（v0.7 的「周课表渲染成日课表样式 / 过一段时间卡正在加载」就是这么来的）。
 * 所以 kind、widgetId、重建代数三者任一不同，action 就必须不同。
 *
 * 同一条规则也是「手动更新一定生效」的基础：代数 +1 → action 变 → 系统重绑新工厂。
 */
class WidgetFactoryActionTest {

    @Test
    fun `同参数得到同一个 action`() {
        assertEquals(
            widgetFactoryAction("week", 7, 3),
            widgetFactoryAction("week", 7, 3)
        )
    }

    @Test
    fun `kind 不同则 action 不同`() {
        assertNotEquals(
            widgetFactoryAction("week", 7, 0),
            widgetFactoryAction("day", 7, 0)
        )
    }

    @Test
    fun `widgetId 不同则 action 不同`() {
        assertNotEquals(
            widgetFactoryAction("week", 7, 0),
            widgetFactoryAction("week", 8, 0)
        )
    }

    @Test
    fun `重建代数不同则 action 不同`() {
        assertNotEquals(
            widgetFactoryAction("week", 7, 0),
            widgetFactoryAction("week", 7, 1)
        )
    }

    @Test
    fun `action 前缀稳定，重建代数只落在尾段`() {
        // 代数必须只在尾部变化，前缀固定 —— 否则「+1 只改代数」这个前提不成立，
        // 将来有人把代数拼到中间就可能顺带改掉 kind 段的语义
        assertEquals(
            "com.zhike.schedule.widget.factory.week.7",
            widgetFactoryAction("week", 7, 42).substringBeforeLast(".")
        )
    }
}
