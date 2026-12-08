package com.inkshelf.feature.detail
import com.inkshelf.core.ui.InkTrText


import android.widget.ImageView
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.inkshelf.core.ui.InkTheme
import com.inkshelf.core.ui.LocalInkColors
import com.inkshelf.reader.ImageLoader
import java.util.function.Consumer
import android.app.Activity

object BookDetailViewFactory {
    @JvmStatic
    fun create(activity: Activity, data: BookDetailData, dark: Boolean, onAction: Consumer<String>): android.view.View {
        val view = ComposeView(activity)
        view.setContent {
            InkTheme(dark) { BookDetailScreen(data, { activity.finish() }, { onAction.accept(it) }) }
        }
        return view
    }
}

@Composable
private fun InkButton(label: String, primary: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = LocalInkColors.current
    InkTrText(label, color = Color(if (primary) c.onPrimary else c.text), fontSize = 13.sp, fontWeight = FontWeight.Bold,
        maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = modifier.clip(RoundedCornerShape(12.dp))
            .background(Color(if (primary) c.primary else c.surfaceAlt))
            .clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 12.dp),
        textAlign = androidx.compose.ui.text.style.TextAlign.Center)
}

@Composable
private fun Cover(url: String) {
    val c = LocalInkColors.current
    val ctx = LocalContext.current
    AndroidView(
        factory = { context ->
            ImageView(context).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                ImageLoader.load(context, this, url, c.surfaceAlt)
            }
        },
        modifier = Modifier.width(100.dp).height(136.dp).clip(RoundedCornerShape(12.dp))
    )
}

@Composable
fun BookDetailScreen(data: BookDetailData, onBack: () -> Unit, onAction: (String) -> Unit) {
    val c = LocalInkColors.current
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            InkTrText("‹", color = Color(c.primary), fontSize = 28.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.width(40.dp).clickable(onClick = onBack))
            InkTrText("详情", color = Color(c.text), fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        LazyColumn(Modifier.weight(1f).padding(horizontal = 18.dp)) {
            item {
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.Top) {
                    Cover(data.cover ?: "")
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        InkTrText(data.title, color = Color(c.text), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(3.dp))
                        InkTrText(data.source + " · " + data.chapterCount + " 章 · " + data.totalPages + " 页",
                            color = Color(c.textSub), fontSize = 11.sp)
                        if (data.author.isNotEmpty()) InkTrText("作者：" + data.author, color = Color(c.textSub), fontSize = 11.sp)
                        if (data.meta.isNotEmpty()) InkTrText(data.meta, color = Color(c.primary), fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                        if (data.trackLine.isNotEmpty()) InkTrText(data.trackLine, color = Color(c.textSub), fontSize = 10.5.sp)
                        Spacer(Modifier.height(8.dp))
                        InkTrText(data.progressText, color = Color(c.primary), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
                if (data.desc.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    InkTrText("简介", color = Color(c.text), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(5.dp))
                    InkTrText(data.desc, color = Color(c.textSub), fontSize = 11.5.sp, lineHeight = 18.sp)
                }
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    InkButton("继续阅读", true, Modifier.weight(1f)) { onAction("continue") }
                    InkButton("从头开始", false, Modifier.weight(1f)) { onAction("restart") }
                    InkButton(data.cacheLabel, false, Modifier.weight(1f)) { onAction("cache_current") }
                }
                Spacer(Modifier.height(8.dp))
                InkButton("缓存全部章节", false, Modifier.fillMaxWidth()) { onAction("cache_all") }
                Spacer(Modifier.height(8.dp))
                InkButton(if (data.trackLine.isEmpty()) "绑定 AniList 追踪" else "AniList 追踪 · " + data.trackLine.replace("AniList · ", ""),
                    false, Modifier.fillMaxWidth()) { onAction("track") }
                if (data.mangaDex) {
                    Spacer(Modifier.height(8.dp))
                    InkButton("检查更新", false, Modifier.fillMaxWidth()) { onAction("refresh") }
                }
                Spacer(Modifier.height(18.dp))
                InkTrText("章节目录", color = Color(c.text), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
            }
            if (data.chapters.isEmpty()) {
                item { InkTrText("这本还没有章节", color = Color(c.textSub), fontSize = 11.sp) }
            } else {
                items(data.chapters.size) { index ->
                    val ch = data.chapters[index]
                    Row(Modifier.fillMaxWidth().clickable { onAction("chapter:$index") }
                        .padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            InkTrText(ch.title, color = Color(c.text), fontSize = 13.5.sp,
                                fontWeight = if (ch.current) FontWeight.Bold else FontWeight.Normal)
                            InkTrText(ch.pageText + if (ch.read) " · 已读" else "", color = Color(c.textSub), fontSize = 10.sp)
                        }
                        InkTrText("›", color = Color(c.textSub), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(1.dp).fillMaxWidth().background(Color(c.divider)))
                }
            }
            if (data.path.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(16.dp))
                    InkTrText((if (data.mangaDex) "在线地址：" else "本地路径：") + data.path, color = Color(c.textSub), fontSize = 9.5.sp)
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}
