package com.inkshelf.feature.bookmarks
import com.inkshelf.core.ui.InkTrText


import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.inkshelf.core.ui.InkTheme
import com.inkshelf.core.ui.LocalInkColors
import java.util.function.Consumer

object BookmarksViewFactory {
    @JvmStatic
    fun create(activity: Activity, data: BookmarkData, dark: Boolean, onAction: Consumer<String>): android.view.View {
        val view = ComposeView(activity)
        view.setContent {
            InkTheme(dark) { BookmarksScreen(data, { activity.finish() }, { onAction.accept(it) }) }
        }
        return view
    }
}

@Composable
fun BookmarksScreen(data: BookmarkData, onBack: () -> Unit, onAction: (String) -> Unit) {
    val c = LocalInkColors.current
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            InkTrText("‹", color = Color(c.primary), fontSize = 28.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.width(40.dp).clickable(onClick = onBack))
            InkTrText("书签", color = Color(c.text), fontSize = 20.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f))
            if (data.rows.isNotEmpty())
                InkTrText("清空", color = Color(c.textSub), fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { onAction("clear") }.padding(8.dp))
        }
        if (data.rows.isEmpty()) {
            Column(Modifier.padding(18.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
                .background(Color(c.surface)).padding(15.dp)) {
                InkTrText("还没有书签", color = Color(c.text), fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                InkTrText("阅读器右上角点「书签」，会把当前章节和页码记录在这里。",
                    color = Color(c.textSub), fontSize = 11.sp)
            }
            return@Column
        }
        LazyColumn(Modifier.weight(1f).padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(data.rows) { row ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(Color(c.surface)).clickable { onAction("open:" + row.at) }
                    .padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        InkTrText(row.title, color = Color(c.text), fontSize = 14.sp, fontWeight = FontWeight.Bold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        InkTrText(row.chapterTitle + " · 第 " + (row.page + 1) + " 页",
                            color = Color(c.primary), fontSize = 10.5.sp)
                        InkTrText(row.time, color = Color(c.textSub), fontSize = 9.5.sp)
                    }
                    InkTrText("×", color = Color(c.textSub), fontSize = 16.sp,
                        modifier = Modifier.clickable { onAction("delete:" + row.at) }.padding(8.dp))
                }
            }
        }
    }
}
