package com.inkshelf.feature.extensions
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

object ExtensionsViewFactory {
    @JvmStatic
    fun create(activity: Activity, data: ExtensionData, dark: Boolean, onAction: Consumer<String>): android.view.View {
        val view = ComposeView(activity)
        view.setContent {
            InkTheme(dark) { ExtensionsScreen(data, { activity.finish() }, { onAction.accept(it) }) }
        }
        return view
    }
}

@Composable
private fun Action(label: String, primary: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = LocalInkColors.current
    InkTrText(label, color = Color(if (primary) c.onPrimary else c.text), fontSize = 12.sp, fontWeight = FontWeight.Bold,
        maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = modifier.clip(RoundedCornerShape(12.dp))
            .background(Color(if (primary) c.primary else c.surfaceAlt))
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 11.dp),
        textAlign = androidx.compose.ui.text.style.TextAlign.Center)
}

@Composable
fun ExtensionsScreen(data: ExtensionData, onBack: () -> Unit, onAction: (String) -> Unit) {
    val c = LocalInkColors.current
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            InkTrText("‹", color = Color(c.primary), fontSize = 28.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.width(40.dp).clickable(onClick = onBack))
            InkTrText("扩展宿主", color = Color(c.text), fontSize = 20.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f))
            InkTrText("重扫", color = Color(c.textSub), fontSize = 12.sp,
                modifier = Modifier.clickable { onAction("rescan") }.padding(8.dp))
        }
        InkTrText("宿主 API + 独立 DexClassLoader；已装 ${data.installedCount} 个扩展，加载 ${data.sourceCount} 个源，失败 ${data.failedCount} 个。",
            color = Color(c.textSub), fontSize = 10.5.sp, modifier = Modifier.padding(horizontal = 18.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Action("重新扫描", true, Modifier.weight(1f)) { onAction("rescan") }
            Action("选择 APK 试加载", false, Modifier.weight(1f)) { onAction("pick") }
        }
        if (data.adhocName.isNotEmpty()) {
            InkTrText(data.adhocName + " · " + data.adhocStatus, color = Color(c.primary), fontSize = 10.5.sp,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 2.dp))
        }
        if (data.rows.isEmpty()) {
            Column(Modifier.padding(18.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
                .background(Color(c.surface)).padding(15.dp)) {
                InkTrText("还没有已加载的扩展", color = Color(c.text), fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                InkTrText("先用系统安装器安装 Tachiyomi/Mihon 扩展 APK，或点“选择 APK 试加载”直接从文件加载。扩展必须有 tachiyomi.extension.class 元数据。",
                    color = Color(c.textSub), fontSize = 11.sp)
            }
            return@Column
        }
        LazyColumn(Modifier.weight(1f).padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(data.rows) { row ->
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(Color(c.surface)).clickable { onAction("open:" + row.key) }.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        InkTrText(if (row.ok) "●" else "×", color = Color(if (row.ok) c.primary else 0xFFD9534F.toInt()),
                            fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(8.dp))
                        InkTrText(row.title, color = Color(c.text), fontSize = 14.sp, fontWeight = FontWeight.Bold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    }
                    if (row.subtitle.isNotEmpty()) InkTrText(row.subtitle, color = Color(c.textSub), fontSize = 10.sp,
                        modifier = Modifier.padding(top = 3.dp))
                    if (row.detail.isNotEmpty()) InkTrText(row.detail, color = Color(c.primary), fontSize = 10.sp,
                        modifier = Modifier.padding(top = 5.dp))
                    if (row.error != null && row.error.isNotEmpty()) InkTrText(row.error,
                        color = Color(0xFFD9534F.toInt()), fontSize = 10.sp, modifier = Modifier.padding(top = 5.dp))
                }
            }
        }
    }
}
