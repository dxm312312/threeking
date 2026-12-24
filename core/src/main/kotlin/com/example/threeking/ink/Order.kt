package com.example.threeking.ink

/**
 * 城池治安。开局 70。征兵下降，安民上升。
 * 低于 50 时入金入粮减半。低于 40 时，城里忠诚动摇的人更容易离开。
 * 画面字库没有「巡」，所以巡察写成安民。
 */
object Order {
    const val START = 70
    const val MAX = 100
    const val RECRUIT_DROP = 8
    const val CALM_GAIN = 12
    const val LOW = 50
    const val LEAVE = 40
    const val LEAVE_EXTRA = 20

    fun afterRecruit(order: Int): Int = (order - RECRUIT_DROP).coerceAtLeast(0)

    fun afterCalm(order: Int): Int = (order + CALM_GAIN).coerceAtMost(MAX)

    fun income(amount: Int, order: Int): Int = if (order < LOW) amount / 2 else amount

    fun leaveChance(loyaltyScore: Int, order: Int): Int {
        val base = (40 - loyaltyScore) * 2
        return if (order < LEAVE) (base + LEAVE_EXTRA).coerceAtMost(100) else base
    }
}
