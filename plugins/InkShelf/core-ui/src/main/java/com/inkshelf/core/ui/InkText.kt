package com.inkshelf.core.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

@Composable
fun InkTitle(text: String, size: TextUnit = 26.sp, modifier: Modifier = Modifier) {
    val c = LocalInkColors.current
    InkTrText(text = text, color = Color(c.text), fontSize = size, fontWeight = FontWeight.Bold, modifier = modifier)
}

@Composable
fun InkSub(text: String, size: TextUnit = 11.sp, modifier: Modifier = Modifier) {
    val c = LocalInkColors.current
    InkTrText(text = text, color = Color(c.textSub), fontSize = size, modifier = modifier)
}
