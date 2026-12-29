package com.clearblue.furrygamehub.ktext

/**
 * 等级曲线：纯算术，跟 Android 一点关系都没有，所以放在 Kotlin 模块里。
 *
 * 规则（用户定的口径，别改）：
 * - 1 级需要 10 点经验；
 * - 之后每一级的**原始值**都是 10 × 1.25^(level-1)，每级重新乘，不拿上一级取整后的数去乘；
 * - 显示时去掉小数，再把个位抹成 5：个位是 0 就留着（20 → 20），个位是 1~9 一律并成 5（12 → 15、18 → 15）；
 * - 最低 5，最高 100 级。
 *
 * 表在类加载时一次算好（1..99），之后 needFor 就是数组下标，不再每帧做 Math.pow。
 */
object LevelMath {

    const val MAX_LEVEL = 100

    /** NEED[lv] = 从 lv 升到 lv+1 需要多少；NEED[0] 用不到，留 0。 */
    private val NEED: LongArray = LongArray(MAX_LEVEL + 1).also { t ->
        for (lv in 0 until MAX_LEVEL) {
            var v = (10.0 * Math.pow(1.25, (lv - 1).toDouble())).toLong()
            val ones = v % 10L
            if (ones != 0L) v = v - ones + 5L
            if (v < 5L) v = 5L
            t[lv] = v
        }
    }

    /** 从 level 升到下一级要多少；满级返回 0。level < 1 时按曲线起点算，结果恒为 5。 */
    @JvmStatic
    fun needFor(level: Int): Long {
        if (level >= MAX_LEVEL) return 0L
        if (level < 1) return 5L
        return NEED[level]
    }

    /** 总经验换成等级，1 级起步，100 封顶。 */
    @JvmStatic
    fun levelOf(total: Long): Int {
        if (total <= 0L) return 1
        var left = total
        var lv = 1
        while (lv < MAX_LEVEL) {
            val need = NEED[lv]
            if (left < need) break
            left -= need
            lv++
        }
        return lv
    }

    /** 当前等级内已经攒了多少。 */
    @JvmStatic
    fun intoOf(total: Long): Long {
        if (total <= 0L) return 0L
        var left = total
        var lv = 1
        while (lv < MAX_LEVEL) {
            val need = NEED[lv]
            if (left < need) break
            left -= need
            lv++
        }
        return left
    }

    /** 到 level 级为止的累计经验（管理层直接把某号设成 N 级时用）。 */
    @JvmStatic
    fun totalForLevel(level: Int): Long {
        val cap = if (level < 1) 1 else if (level > MAX_LEVEL) MAX_LEVEL else level
        var sum = 0L
        for (i in 1 until cap) sum += NEED[i]
        return sum
    }
}
