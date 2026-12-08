package com.inkshelf.feature.stats
import com.inkshelf.core.ui.InkTrText


import android.app.Activity
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.inkshelf.core.ui.InkTheme
import com.inkshelf.core.ui.LocalInkColors

object StatsViewFactory {
    @JvmStatic
    fun create(activity: Activity, data: StatsData, dark: Boolean, onReset: Runnable): View {
        val view = ComposeView(activity)
        view.setContent {
            InkTheme(dark) { StatsScreen(data, { activity.finish() }, { onReset.run() }) }
        }
        return view
    }
}

private fun duration(ms: Long): String {
    val min = ms / 60000
    if (min < 60) return "$min 分钟"
    return "${min / 60} 小时 ${min % 60} 分"
}

@Composable
private fun Section(title: String) {
    val c = LocalInkColors.current
    InkTrText(title, color = Color(c.text), fontSize = 14.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
}

@Composable
private fun Panel(content: @Composable () -> Unit) {
    val c = LocalInkColors.current
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(c.surface))
        .padding(horizontal = 14.dp, vertical = 12.dp)) { content() }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    val c = LocalInkColors.current
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(Color(c.surface)).padding(12.dp)) {
        InkTrText(value, color = Color(c.primary), fontSize = 17.sp, fontWeight = FontWeight.Bold)
        InkTrText(label, color = Color(c.textSub), fontSize = 10.sp)
    }
}

@Composable
fun StatsScreen(data: StatsData, onBack: () -> Unit, onReset: () -> Unit) {
    val c = LocalInkColors.current
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            InkTrText("‹", color = Color(c.primary), fontSize = 30.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.width(40.dp).clickable(onClick = onBack))
            InkTrText("阅读统计", color = Color(c.text), fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(c.surface)).padding(16.dp)) {
                InkTrText(duration(data.totalMs), color = Color(c.primary), fontSize = 26.sp, fontWeight = FontWeight.Bold)
                InkTrText("累计阅读时长 · 已读 ${data.chapters} 次 · 书架 ${data.libraryCount} 本",
                    color = Color(c.textSub), fontSize = 11.5.sp)
            }

            Section("最近 7 天")
            val max = maxOf(1L, data.days.maxOfOrNull { it.ms } ?: 1L)
            Panel {
                Row(Modifier.fillMaxWidth().height(130.dp), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom) {
                    data.days.forEach { day ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            val h = maxOf(3, (day.ms * 100L / max).toInt())
                            Box(Modifier.width(18.dp).height(h.dp).clip(RoundedCornerShape(8.dp))
                                .background(Color(if (day.ms > 0) c.primary else c.surfaceAlt)))
                            Spacer(Modifier.height(4.dp))
                            InkTrText(day.label, color = Color(c.textSub), fontSize = 9.sp)
                        }
                    }
                }
            }

            Section("本周 / 本月 / 连续")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatCard("本周", duration(data.weekMs), Modifier.weight(1f))
                StatCard("本月", duration(data.monthMs), Modifier.weight(1f))
                StatCard("连续阅读", "${data.streakDays} 天", Modifier.weight(1f))
            }

            Section("按本排行")
            Panel {
                if (data.books.isEmpty()) InkTrText("还没有按本阅读时长。翻几页再回来。", color = Color(c.textSub), fontSize = 11.sp)
                data.books.forEachIndexed { i, book ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        InkTrText("${i + 1}. ${book.title}", color = Color(c.text), fontSize = 12.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f))
                        InkTrText(duration(book.ms), color = Color(c.primary), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Section("按图源")
            Panel {
                if (data.sources.isEmpty()) InkTrText("还没有图源阅读数据。", color = Color(c.textSub), fontSize = 11.sp)
                data.sources.forEach { row ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        InkTrText(row.name, color = Color(c.text), fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        InkTrText(duration(row.ms), color = Color(c.textSub), fontSize = 11.sp)
                    }
                }
            }

            InkTrText("重置统计", color = Color(c.danger), fontSize = 13.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 8.dp)
                    .clip(RoundedCornerShape(12.dp)).background(Color(c.surfaceAlt))
                    .clickable(onClick = onReset).padding(vertical = 12.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Spacer(Modifier.height(26.dp))
        }
    }
}
