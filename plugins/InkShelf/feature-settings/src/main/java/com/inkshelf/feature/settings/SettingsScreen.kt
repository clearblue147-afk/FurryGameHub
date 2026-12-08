package com.inkshelf.feature.settings
import com.inkshelf.core.ui.InkTrText


import android.app.Activity
import android.view.View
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

object SettingsViewFactory {
    @JvmStatic
    fun create(activity: Activity, data: SettingsData, dark: Boolean, onAction: java.util.function.Consumer<String>): View {
        val view = ComposeView(activity)
        view.setContent {
            InkTheme(dark) { SettingsScreen(data, { activity.finish() }, { onAction.accept(it) }) }
        }
        return view
    }
}

@Composable
private fun ThemeChip(label: String, on: Boolean, onClick: () -> Unit) {
    val c = LocalInkColors.current
    InkTrText(label, color = Color(if (on) c.onPrimary else c.text), fontSize = 12.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.clip(RoundedCornerShape(12.dp))
            .background(Color(if (on) c.primary else c.surfaceAlt))
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp))
}

@Composable
fun SettingsScreen(data: SettingsData, onBack: () -> Unit, onAction: (String) -> Unit) {
    val c = LocalInkColors.current
    val themes = listOf("浅色", "深色", "跟随系统", "纯黑")
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            InkTrText("‹", color = Color(c.primary), fontSize = 30.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.width(40.dp).clickable(onClick = onBack))
            InkTrText("设置", color = Color(c.text), fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
            Spacer(Modifier.height(4.dp))
            InkTrText("外观", color = Color(c.text), fontSize = 14.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 8.dp, bottom = 8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                themes.forEachIndexed { i, label ->
                    ThemeChip(label, i == data.themeIndex) { onAction("theme:$i") }
                }
            }
            Spacer(Modifier.height(14.dp))

            data.items.forEach { item ->
                if (item.section.isNotEmpty()) {
                    InkTrText(item.section, color = Color(c.text), fontSize = 14.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 8.dp, bottom = 8.dp))
                }
                Row(Modifier.fillMaxWidth().clickable(enabled = item.id.isNotEmpty()) { onAction(item.id) }
                    .padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        InkTrText(item.title, color = Color(if (item.danger) c.danger else c.text), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        if (item.sub != null && item.sub.isNotEmpty()) {
                            Spacer(Modifier.height(2.dp))
                            InkTrText(item.sub, color = Color(c.textSub), fontSize = 10.5.sp)
                        }
                    }
                    if (item.id.isNotEmpty()) InkTrText("›", color = Color(c.textSub), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(1.dp).fillMaxWidth().background(Color(c.divider)))
            }
            Spacer(Modifier.height(26.dp))
        }
    }
}
