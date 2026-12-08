package com.inkshelf.feature.about
import com.inkshelf.core.ui.InkTrText


import android.app.Activity
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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

/** Java 页面通过这个工厂挂 ComposeView，避免在 Activity 里写 Compose 运行时。 */
object AboutViewFactory {
    @JvmStatic
    fun create(activity: Activity, version: String, dark: Boolean): View {
        val view = ComposeView(activity)
        view.setContent {
            InkTheme(dark) { AboutScreen(version) { activity.finish() } }
        }
        return view
    }
}

@Composable
fun AboutScreen(version: String, onBack: () -> Unit) {
    val c = LocalInkColors.current
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            InkTrText("‹", color = Color(c.primary), fontSize = 30.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.width(40.dp).clickable(onClick = onBack))
            InkTrText("关于墨阁", color = Color(c.text), fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
            InkTrText("墨阁 InkShelf", color = Color(c.text), fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            InkTrText("v$version · 独立、单机、无广告、无账号", color = Color(c.textSub), fontSize = 11.sp)
            Spacer(Modifier.height(14.dp))
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(c.surface))
                    .padding(horizontal = 15.dp, vertical = 14.dp)
            ) {
                InkTrText(
                    "墨阁（InkShelf）是一款独立的开源漫画阅读客户端，功能设计参考了开源项目 Mihon（Apache-2.0）与 Tachiyomi。\n\n" +
                        "本应用与 Mihon、Tachiyomi 官方无任何隶属或授权关系，不是其官方版本。\n\n" +
                        "本应用不提供、不托管、不分发任何漫画内容；所有内容均来自用户自行添加的本地文件或在线源。\n\n" +
                        "本应用完全免费、无广告、无账号、无服务器上传，书架、历史、统计与追踪 Token 全部只保存在本机。\n\n" +
                        "本应用使用 Apache-2.0 许可。界面与视觉为本项目独立实现；未直接复用 Mihon/Tachiyomi 的图标、截图、文案或配色。\n\n" +
                        "扩展安装需要系统允许“安装未知应用”。仓库未提供指纹时，墨阁只能校验 APK 自身信息，无法做来源强绑定。\n\n" +
                        "当前 $version：已接入 Compose 基础组件与多模块结构；MangaDex 为源码移植内置源，其他 Mihon 扩展仍需逐个移植，不能直接装载任意 APK。",
                    color = Color(c.textSub), fontSize = 13.sp, lineHeight = 21.sp
                )
            }
            Spacer(Modifier.height(14.dp))
            InkTrText("开源许可：Apache License 2.0\nhttps://www.apache.org/licenses/LICENSE-2.0",
                color = Color(c.textSub), fontSize = 11.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(26.dp))
        }
    }
}
