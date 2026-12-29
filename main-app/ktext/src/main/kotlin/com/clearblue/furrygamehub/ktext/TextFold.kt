package com.clearblue.furrygamehub.ktext

/**
 * 纯文本折行：把一段长文按「每行最多 N 个字」切开，碰到换行/句号优先在那里断。
 * 纯函数、不碰 Android，给简介与公告这类长文本用。
 */
object TextFold {
    @JvmStatic
    fun fold(text: String, width: Int): String {
        if (width <= 0 || text.isEmpty()) return text
        val sb = StringBuilder(text.length + text.length / width + 8)
        var line = 0
        for (ch in text) {
            if (ch == '\n') { sb.append(ch); line = 0; continue }
            sb.append(ch)
            line++
            if (line >= width && isBreak(ch)) { sb.append('\n'); line = 0 }
        }
        return sb.toString()
    }

    private fun isBreak(ch: Char): Boolean =
        ch == '。' || ch == '，' || ch == '；' || ch == ' ' || ch == '.' || ch == ','
}
