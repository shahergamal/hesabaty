package com.hesabaty.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.hesabaty.app.ui.AppViewModel
import com.hesabaty.app.ui.C
import com.hesabaty.app.ui.Panel

@Composable
fun SetupScreen(vm: AppViewModel, onDone: () -> Unit) {
    val ctx = LocalContext.current
    var denied by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        val ok = res[Manifest.permission.READ_SMS] == true ||
                ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED
        if (ok) {
            denied = false
            vm.importSms { finished = true }
        } else denied = true
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Spacer(Modifier.height(24.dp))
        Text("أهلًا بيك في حساباتي", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text(
            "التطبيق بيقرأ رسائل البنوك اللي بتوصلك بعد كل عملية، ويسجلها ويصنفها لوحده، ويفكرك بالتزاماتك.",
            fontSize = 15.sp, color = C.Muted, lineHeight = 24.sp
        )
        Panel {
            Text("محتاجين إذنين", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text("• قراءة الرسائل: رسائل البنوك بس، وأي رسالة تانية بتتجاهل.", fontSize = 13.sp, lineHeight = 21.sp)
            Text("• الإشعارات: عشان ننبهك بالحركات والالتزامات.", fontSize = 13.sp, lineHeight = 21.sp)
            Text("كل بياناتك بتفضل على موبايلك ومفيش أي حاجة بتطلع برّه.", fontSize = 12.sp, color = C.Green)
        }

        if (vm.importing) {
            Panel {
                CircularProgressIndicator(color = C.Green)
                Text(vm.importProgress, fontSize = 14.sp)
            }
        } else if (finished) {
            Panel {
                Text(vm.importProgress, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = C.Green)
                Text("من دلوقتي أي رسالة بنك توصلك هتتسجل لوحدها.", fontSize = 13.sp)
            }
            Button(
                onClick = onDone, modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = C.Green)
            ) { Text("يلا نبدأ", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
        } else {
            if (denied) {
                Text(
                    "من غير إذن الرسائل مش هنقدر نسجل الحركات. لو رفضته مرتين، فعّله من إعدادات الموبايل ← التطبيقات ← حساباتي ← الأذونات.",
                    color = C.Red, fontSize = 13.sp, lineHeight = 21.sp
                )
            }
            Button(
                onClick = {
                    val perms = mutableListOf(Manifest.permission.READ_SMS, Manifest.permission.RECEIVE_SMS)
                    if (Build.VERSION.SDK_INT >= 33) perms += Manifest.permission.POST_NOTIFICATIONS
                    launcher.launch(perms.toTypedArray())
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = C.Green)
            ) { Text("اسمح واقرأ رسائل آخر 3 شهور", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
        }
    }
}
