package com.hesabaty.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hesabaty.app.logic.dayLabel
import com.hesabaty.app.logic.timeLabel
import com.hesabaty.app.ui.AppViewModel
import com.hesabaty.app.ui.C
import com.hesabaty.app.ui.EmptyNote
import com.hesabaty.app.ui.Panel
import java.time.LocalDate
import kotlin.math.roundToInt

@Composable
private fun TopRow(title: String, onBack: () -> Unit, action: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "رجوع") }
        Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        action?.invoke()
    }
}

@Composable
fun AlertsScreen(vm: AppViewModel, onBack: () -> Unit) {
    val alerts by vm.alerts.collectAsState()
    Column(Modifier.fillMaxSize()) {
        TopRow("التنبيهات", onBack) {
            if (alerts.isNotEmpty()) TextButton(onClick = { vm.clearAlerts() }) { Text("مسح الكل", color = C.Red) }
        }
        LazyColumn(
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (alerts.isEmpty()) item { EmptyNote("مفيش تنبيهات لسه.") }
            items(alerts, key = { it.id }) { a ->
                val (bg, accent) = when (a.kind) {
                    "budget", "late", "uncat" -> C.RedBg to C.Red
                    "paid", "weekly" -> C.GreenBg to C.Green
                    "reminder" -> Color(0xFFFFF3D6) to Color(0xFF8A5A00)
                    else -> Color.White to C.Ink
                }
                Surface(shape = RoundedCornerShape(16.dp), color = bg, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row {
                            Text(a.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = accent, modifier = Modifier.weight(1f))
                            Text("${dayLabel(a.time)} ${timeLabel(a.time)}", fontSize = 11.sp, color = C.Muted)
                        }
                        Text(a.body, fontSize = 13.sp, lineHeight = 20.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(vm: AppViewModel, onBack: () -> Unit, onAccounts: () -> Unit) {
    val ctx = LocalContext.current
    var day by remember { mutableStateOf(vm.cycleDay.toFloat()) }
    var senders by remember { mutableStateOf(vm.customSendersText()) }

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri: Uri? ->
        if (uri != null) vm.exportCsv(uri) { ok ->
            Toast.makeText(ctx, if (ok) "اتحفظ الملف، تقدر تفتحه في إكسل" else "حصلت مشكلة في الحفظ", Toast.LENGTH_LONG).show()
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        TopRow("الإعدادات", onBack)
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {

            Button(
                onClick = onAccounts, modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = C.Green)
            ) { Text("الحسابات والخزن والأرصدة الافتتاحية") }

            Panel {
                Text("يوم بداية الدورة (يوم نزول الراتب)", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text("كل الحسابات والميزانية بتتحسب من اليوم ده لنفس اليوم الشهر اللي بعده.", fontSize = 12.sp, color = C.Muted)
                Text("يوم ${day.roundToInt()}", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = C.Green)
                Slider(
                    value = day, onValueChange = { day = it }, valueRange = 1f..28f, steps = 26,
                    onValueChangeFinished = { vm.updateCycleDay(day.roundToInt()) },
                    colors = SliderDefaults.colors(thumbColor = C.Green, activeTrackColor = C.Green)
                )
            }

            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("إشعار مع كل حركة", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text("تنبيهات الالتزامات والميزانية بتوصلك في كل الأحوال.", fontSize = 12.sp, color = C.Muted)
                    }
                    Switch(
                        checked = vm.notifyEach, onCheckedChange = { vm.updateNotifyEach(it) },
                        colors = SwitchDefaults.colors(checkedTrackColor = C.Green)
                    )
                }
            }

            Panel {
                Text("بنوك أو مرسلين إضافيين", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(
                    "لو بنكك بيبعت باسم مش متعرف عليه، اكتب اسم المرسل زي ما بيظهر في الرسائل، وبعده = واسم البنك. كل واحد في سطر. مثال:\nMyBank=بنكي",
                    fontSize = 12.sp, color = C.Muted, lineHeight = 18.sp
                )
                OutlinedTextField(
                    senders, { senders = it }, minLines = 3, modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("SenderName=اسم البنك") }
                )
                OutlinedButton(onClick = {
                    vm.saveCustomSenders(senders)
                    Toast.makeText(ctx, "اتحفظ. اعمل «إعادة قراءة الرسائل» عشان نطبقه على القديم.", Toast.LENGTH_LONG).show()
                }) { Text("حفظ") }
            }

            Panel {
                Text("الرسائل والبيانات", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text("إعادة القراءة بتجيب أي رسائل بنك من آخر 3 شهور ما اتسجلتش، ومش بتكرر اللي اتسجل.", fontSize = 12.sp, color = C.Muted)
                Button(
                    onClick = { vm.importSms() }, enabled = !vm.importing,
                    colors = ButtonDefaults.buttonColors(containerColor = C.Green), modifier = Modifier.fillMaxWidth()
                ) { Text(if (vm.importing) "جاري القراءة..." else "إعادة قراءة الرسائل") }
                if (vm.importProgress.isNotEmpty()) Text(vm.importProgress, fontSize = 12.sp, color = C.Muted)
                OutlinedButton(
                    onClick = { exporter.launch("حساباتي-${LocalDate.now()}.csv") },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("تصدير كل الحركات لملف إكسل (CSV)") }
                OutlinedButton(
                    onClick = {
                        ctx.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("أذونات التطبيق") }
            }

            Panel {
                Text("تحديث التطبيق", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                val version = try {
                    ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: ""
                } catch (e: Exception) { "" }
                Text("النسخة الحالية: $version", fontSize = 12.sp, color = C.Muted)
                Text("التحديث بيتثبت فوق النسخة الحالية، وبياناتك مش بتتمسح.", fontSize = 12.sp, color = C.Muted)
                Button(
                    onClick = {
                        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://hesabaty-production.up.railway.app/hesabaty.apk")))
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = C.Green), modifier = Modifier.fillMaxWidth()
                ) { Text("نزّل آخر نسخة") }
            }

            Text(
                "كل بياناتك محفوظة على موبايلك بس. التطبيق مالوش اتصال بالإنترنت أصلًا.",
                fontSize = 12.sp, color = C.Muted
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}
