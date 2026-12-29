package com.clearblue.furrygamehub.ktext

/**
 * 按「字符」安全截断。
 *
 * 原来各处写的是 `s.subSequence(0, max)`：它按 UTF-16 码元切，一个 emoji（代理对）
 * 被从中间切开就成了半个字符，界面上显示成一个方块或乱码；
 * 组合式 emoji（肤色/家庭）还会切掉后面的修饰符。
 * 这里按码点计数，遇到代理对整体保留，绝不切半个。
 */
object Grapheme {

    /** 最多保留 max 个码点；超出部分直接丢弃。 */
    @JvmStatic
    fun safeCut(text: CharSequence?, max: Int): CharSequence {
        if (text == null || max <= 0) return ""
        if (text.length <= max) return text
        var count = 0
        var i = 0
        while (i < text.length && count < max) {
            val c = text[i]
            if (Character.isHighSurrogate(c) && i + 1 < text.length
                && Character.isLowSurrogate(text[i + 1])) {
                i += 2
            } else {
                i += 1
            }
            count++
        }
        return text.subSequence(0, i)
    }

    /** 码点个数（emoji 算 1 个），用于「最多 N 个字」这类提示。 */
    @JvmStatic
    fun count(text: CharSequence?): Int = text?.let { Character.codePointCount(it, 0, it.length) } ?: 0

    /** 是否超长。 */
    @JvmStatic
    fun tooLong(text: CharSequence?, max: Int): Boolean = count(text) > max
}
