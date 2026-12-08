package com.inkshelf.feature.history
import com.inkshelf.core.ui.InkTrText


import android.app.Activity
import android.widget.ImageView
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

object HistoryViewFactory {
    @JvmStatic
    fun create(activity: Activity, data: HistoryData, dark: Boolean, onAction: Consumer<String>): android.view.View {
        val view = ComposeView(activity)
        view.setContent {
            InkTheme(dark) { HistoryScreen(data, { activity.finish() }, { onAction.accept(it) }) }
        }
        return view
    }
}

@Composable
private fun Cover(url: String) {
    val c = LocalInkColors.current
    AndroidView(
        factory = { ctx ->
            ImageView(ctx).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                ImageLoader.load(ctx, this, url, c.surfaceAlt)
            }
        },
        modifier = Modifier.width(54.dp).height(72.dp).clip(RoundedCornerShape(10.dp))
    )
}

@Composable
fun HistoryScreen(data: HistoryData, onBack: () -> Unit, onAction: (String) -> Unit) {
    val c = LocalInkColors.current
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            InkTrText("‹", color = Color(c.primary), fontSize = 28.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.width(40.dp).clickable(onClick = onBack))
            InkTrText("阅读历史", color = Color(c.text), fontSize = 20.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f))
            if (data.rows.isNotEmpty())
                InkTrText("清空", color = Color(c.textSub), fontSize = 12.sp,
                    modifier = Modifier.clickable { onAction("clear") }.padding(8.dp))
        }
        if (data.rows.isEmpty()) {
            Column(Modifier.padding(18.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
                .background(Color(c.surface)).padding(15.dp)) {
                InkTrText("还没有阅读记录", color = Color(c.text), fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                InkTrText("打开任意本地条目后，这里会按时间显示。历史只在本机，不会上传。",
                    color = Color(c.textSub), fontSize = 12.sp)
            }
            return@Column
        }
        LazyColumn(Modifier.weight(1f).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(data.rows) { row ->
                if (row.day.isNotEmpty()) InkTrText(row.day, color = Color(c.textSub), fontSize = 12.sp,
                    fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(Color(c.surface)).clickable { onAction("open:" + row.id) }
                    .padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Cover(row.cover ?: "")
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        InkTrText(row.title, color = Color(c.text), fontSize = 14.sp, fontWeight = FontWeight.Bold,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                        InkTrText(row.time + " · 继续阅读", color = Color(c.textSub), fontSize = 10.5.sp)
                    }
                    InkTrText("›", color = Color(c.primary), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
