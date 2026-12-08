package com.inkshelf.feature.online
import com.inkshelf.core.ui.InkTrText


import android.app.Activity
import android.widget.ImageView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.inkshelf.core.ui.InkTheme
import com.inkshelf.core.ui.LocalInkColors
import com.inkshelf.reader.ImageLoader
import java.util.function.Consumer

object OnlineViewFactory {
    @JvmStatic
    fun create(activity: Activity, data: OnlineData, dark: Boolean, onAction: Consumer<String>): android.view.View {
        val view = ComposeView(activity)
        view.setContent {
            InkTheme(dark) { OnlineScreen(data, { activity.finish() }, { onAction.accept(it) }) }
        }
        return view
    }
}

private data class Lang(val code: String, val label: String)

private val LANGS = listOf(
    Lang("", "全部"),
    Lang("zh", "中文"),
    Lang("en", "英文"),
    Lang("ja", "日语"),
    Lang("ko", "韩语"),
    Lang("es", "西班牙语"),
    Lang("fr", "法语"),
    Lang("de", "德语"),
    Lang("it", "意大利语"),
    Lang("pt", "葡萄牙语"),
    Lang("ru", "俄语"),
    Lang("id", "印尼语"),
    Lang("th", "泰语"),
    Lang("vi", "越南语"),
    Lang("ar", "阿拉伯语")
)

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
        modifier = Modifier.width(64.dp).height(90.dp).clip(RoundedCornerShape(10.dp))
    )
}

@Composable
private fun PageButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    val c = LocalInkColors.current
    InkTrText(text, color = Color(if (enabled) c.primary else c.textSub), fontSize = 12.sp, fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        modifier = Modifier.clip(RoundedCornerShape(10.dp))
            .background(Color(c.surfaceAlt))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp))
}

@Composable
private fun Pager(data: OnlineData, onAction: (String) -> Unit) {
    val c = LocalInkColors.current
    var pageInput by remember(data.page) { mutableStateOf(data.page.toString()) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        PageButton("上一页", data.page > 1 && !data.loading) { onAction("page:" + (data.page - 1)) }
        Spacer(Modifier.width(8.dp))
        InkTrText("第 ${data.page} / ${data.totalPages} 页", color = Color(c.textSub), fontSize = 10.5.sp,
            modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
        Box(Modifier.width(48.dp).height(34.dp).clip(RoundedCornerShape(10.dp))
            .background(Color(c.surfaceAlt)), contentAlignment = Alignment.Center) {
            if (pageInput.isEmpty()) InkTrText("页", color = Color(c.textSub), fontSize = 10.sp)
            BasicTextField(value = pageInput,
                onValueChange = { pageInput = it.filter { ch -> ch.isDigit() }.take(5) },
                textStyle = TextStyle(color = Color(c.text), fontSize = 12.sp, textAlign = TextAlign.Center),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onAction("page:" + pageInput) }),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp))
        }
        Spacer(Modifier.width(6.dp))
        PageButton("跳转", !data.loading && pageInput.isNotEmpty()) { onAction("page:" + pageInput) }
        Spacer(Modifier.width(6.dp))
        PageButton("下一页", data.page < data.totalPages && !data.loading) { onAction("page:" + (data.page + 1)) }
    }
}

@Composable
private fun LangChips(data: OnlineData, onAction: (String) -> Unit) {
    val c = LocalInkColors.current
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (lang in LANGS) {
            val selected = data.language == lang.code
            InkTrText(lang.label, color = Color(if (selected) c.onPrimary else c.textSub), fontSize = 10.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                modifier = Modifier.clip(RoundedCornerShape(20.dp))
                    .background(Color(if (selected) c.primary else c.surfaceAlt))
                    .clickable(enabled = !data.loading) { onAction("lang:" + lang.code) }
                    .padding(horizontal = 11.dp, vertical = 7.dp))
        }
    }
}

@Composable
fun OnlineScreen(data: OnlineData, onBack: () -> Unit, onAction: (String) -> Unit) {
    val c = LocalInkColors.current
    var query by remember { mutableStateOf(data.query ?: "") }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            InkTrText("‹", color = Color(c.primary), fontSize = 28.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.width(40.dp).clickable(onClick = onBack))
            InkTrText("在线搜索", color = Color(c.text), fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(Color(c.surfaceAlt))
                .padding(horizontal = 12.dp, vertical = 10.dp)) {
                if (query.isEmpty()) InkTrText("输入标题，留空看热门", color = Color(c.textSub), fontSize = 13.sp)
                BasicTextField(value = query, onValueChange = { query = it },
                    textStyle = TextStyle(color = Color(c.text), fontSize = 13.sp), singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onAction("search:" + query.trim()) }),
                    modifier = Modifier.fillMaxWidth())
            }
            Spacer(Modifier.width(6.dp))
            InkTrText("最新", color = Color(c.primary), fontSize = 12.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable { onAction("latest") }.padding(8.dp))
            Spacer(Modifier.width(4.dp))
            InkTrText("搜索", color = Color(c.onPrimary), fontSize = 12.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Color(c.primary))
                    .clickable { onAction("search:" + query.trim()) }.padding(horizontal = 16.dp, vertical = 10.dp))
        }
        InkTrText(data.status ?: "", color = Color(c.textSub), fontSize = 10.5.sp,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 5.dp))
        LangChips(data, onAction)
        Pager(data, onAction)
        if (data.loading) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = Color(c.primary), modifier = Modifier.size(26.dp))
                    Spacer(Modifier.height(10.dp))
                    InkTrText(data.loadingText ?: "正在加载…", color = Color(c.textSub), fontSize = 11.sp)
                }
            }
            return@Column
        }
        if (data.rows.isEmpty()) {
            Column(Modifier.padding(18.dp)) {
                InkTrText("还没有结果", color = Color(c.text), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                InkTrText("内容由 MangaDex 公共 API 提供，墨阁不内置任何漫画。", color = Color(c.textSub), fontSize = 11.sp)
            }
            return@Column
        }
        LazyColumn(Modifier.weight(1f).padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(data.rows) { row ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(c.surface))
                    .clickable { onAction("detail:" + row.id) }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Cover(row.cover ?: "")
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        InkTrText(row.title, color = Color(c.text), fontSize = 14.sp, fontWeight = FontWeight.Bold,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (!row.author.isNullOrEmpty()) InkTrText(row.author, color = Color(c.primary), fontSize = 10.sp)
                        if (!row.languages.isNullOrEmpty()) InkTrText(row.languages, color = Color(c.textSub), fontSize = 9.5.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (!row.desc.isNullOrEmpty()) InkTrText(row.desc, color = Color(c.textSub), fontSize = 10.sp,
                            maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                    }
                    InkTrText("简介", color = Color(c.primary), fontSize = 10.5.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 6.dp))
                }
            }
        }
    }
}
