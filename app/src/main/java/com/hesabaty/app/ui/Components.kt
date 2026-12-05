package com.hesabaty.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hesabaty.app.data.Txn
import com.hesabaty.app.logic.CATEGORY_COLORS
import com.hesabaty.app.logic.UNCATEGORIZED
import com.hesabaty.app.logic.money
import com.hesabaty.app.logic.timeLabel

object C {
    val Green = Color(0xFF0F6E56)
    val Dark = Color(0xFF0F3D31)
    val Mint = Color(0xFFB9D3C9)
    val Bg = Color(0xFFF4F6F3)
    val Line = Color(0xFFE3E7E4)
    val Ink = Color(0xFF12201B)
    val Muted = Color(0xFF5B6762)
    val Red = Color(0xFFB4471B)
    val RedBg = Color(0xFFFCEBDD)
    val GreenBg = Color(0xFFE7F1EC)
    val Amber = Color(0xFFE0A43A)
}

@Composable
fun HesabatyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = C.Green, onPrimary = Color.White, secondary = C.Red,
            background = C.Bg, surface = Color.White, onSurface = C.Ink, onBackground = C.Ink,
            surfaceVariant = Color(0xFFE6EBE8), outline = Color(0xFFD5DDD8)
        ),
        content = content
    )
}

fun catColor(cat: String?): Color = Color(CATEGORY_COLORS[cat ?: UNCATEGORIZED] ?: 0xFF8FA39A)

@Composable
fun Panel(modifier: Modifier = Modifier, padding: Int = 16, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        border = BorderStroke(1.dp, C.Line)
    ) {
        Column(Modifier.padding(padding.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
fun SectionHeader(title: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        if (action != null) {
            Text(
                action, color = C.Green, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onAction).padding(8.dp)
            )
        }
    }
}

@Composable
fun StatBox(label: String, value: String, color: Color = C.Ink, modifier: Modifier = Modifier) {
    Surface(modifier, shape = RoundedCornerShape(14.dp), color = Color.White, border = BorderStroke(1.dp, C.Line)) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(label, fontSize = 11.sp, color = C.Muted)
            Text(value, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = color, maxLines = 1)
        }
    }
}

@Composable
fun CatBadge(cat: String?, size: Int = 40) {
    val c = catColor(cat)
    Box(
        Modifier.size(size.dp).clip(RoundedCornerShape(12.dp)).background(c.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        Text((cat ?: "؟").take(1), color = c, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
}

@Composable
fun TxnRow(t: Txn, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CatBadge(t.category)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(t.merchant, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${t.category ?: UNCATEGORIZED} · ${t.bank} · ${timeLabel(t.time)}",
                fontSize = 12.sp, color = C.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            if (t.category == null && !t.internal) {
                Text("اضغط واختار التصنيف", fontSize = 11.sp, color = C.Red, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            "‎" + (if (t.isIncome) "+" else "-") + money(t.amount),
            fontSize = 14.sp, fontWeight = FontWeight.Bold,
            color = when {
                t.internal -> C.Muted
                t.isIncome -> C.Green
                else -> C.Red
            }
        )
    }
}

@Composable
fun ProgressLine(fraction: Float, color: Color, modifier: Modifier = Modifier, track: Color = Color(0xFFEEF1EE)) {
    Box(modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(track)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(6.dp).background(color))
    }
}

@Composable
fun ChoiceChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = if (selected) C.Green else Color.White,
        border = BorderStroke(1.dp, if (selected) C.Green else Color(0xFFD5DDD8))
    ) {
        Text(
            label,
            color = if (selected) Color.White else C.Ink,
            fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

@Composable
fun EmptyNote(text: String) {
    Text(text, color = C.Muted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp))
}
