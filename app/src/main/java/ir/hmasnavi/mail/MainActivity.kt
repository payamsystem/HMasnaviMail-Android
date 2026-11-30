package ir.hmasnavi.mail

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalLayoutDirection
import kotlinx.coroutines.launch
import org.json.JSONObject

private val Ink = Color(0xFF101820)
private val Teal = Color(0xFF176B73)
private val modules = listOf(
    Module("امروز", "index", Icons.Default.Home), Module("ایمیل", "mail", Icons.Default.Email),
    Module("تقویم", "calendar", Icons.Default.CalendarMonth), Module("کارها", "tasks", Icons.Default.CheckCircle),
    Module("یادداشت‌ها", "notes", Icons.Default.StickyNote2), Module("مخاطبین", "contacts", Icons.Default.Contacts),
    Module("پروژه‌ها", "projects", Icons.Default.Folder), Module("مالی", "finance", Icons.Default.AccountBalanceWallet),
    Module("بدهی و طلب", "debts", Icons.Default.Payments), Module("اشتراک‌ها", "subs", Icons.Default.Autorenew),
    Module("گزارش مالی", "finance_reports", Icons.Default.BarChart), Module("اهداف", "goals", Icons.Default.Flag),
    Module("عادت‌ها", "habits", Icons.Default.Repeat), Module("سلامت", "health", Icons.Default.Favorite),
    Module("کتابخانه", "library", Icons.Default.LocalLibrary), Module("فایل‌ها", "files", Icons.Default.AttachFile),
    Module("تایم‌ترکر", "timer", Icons.Default.Timer), Module("سفرها", "trips", Icons.Default.Flight),
    Module("جستجو", "search", Icons.Default.Search), Module("تنظیمات", "settings", Icons.Default.Settings)
)
data class Module(val title: String, val key: String, val icon: ImageVector)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme(colorScheme = darkColorScheme(primary = Teal, background = Ink, surface = Color(0xFF1B2730))) {
                    MailApp()
                }
            }
        }
    }
}

@Composable fun MailApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var token by remember { mutableStateOf(SecureTokenStore.read(context)) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<Module?>(null) }
    var counts by remember { mutableStateOf<JSONObject?>(null) }

    fun loadOverview(activeToken: String) {
        scope.launch {
            runCatching { Api.overview(activeToken) }
                .onSuccess { counts = it.optJSONObject("counts") }
                .onFailure { error = it.message ?: "دریافت اطلاعات داشبورد ناموفق بود." }
        }
    }

    LaunchedEffect(token) {
        val current = token
        if (current != null) loadOverview(current)
    }

    if (token == null) {
        Column(Modifier.fillMaxSize().background(Ink).padding(24.dp), verticalArrangement = Arrangement.Center) {
            Text("میزکار من", style = MaterialTheme.typography.headlineLarge, color = Color.White)
            Text("ورود امن به حساب", color = Color.LightGray, modifier = Modifier.padding(top = 8.dp, bottom = 28.dp))
            OutlinedTextField(username, { username = it }, label = { Text("نام کاربری") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(password, { password = it }, label = { Text("رمز عبور") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
            if (error.isNotBlank()) Text(error, color = Color(0xFFFF8A80), modifier = Modifier.padding(top = 10.dp))
            Button(onClick = {
                scope.launch {
                    busy = true; error = ""
                    runCatching { Api.login(username.trim(), password) }
                        .onSuccess { newToken -> SecureTokenStore.save(context, newToken); token = newToken; password = "" }
                        .onFailure { error = it.message ?: "خطا در اتصال" }
                    busy = false
                }
            }, enabled = !busy && username.isNotBlank() && password.isNotBlank(), modifier = Modifier.fillMaxWidth().padding(top = 20.dp)) {
                if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Text("ورود")
            }
            Text("اتصال امن به mail.hmasnavi.ir", color = Color.Gray, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 20.dp))
        }
    } else {
        Column(Modifier.fillMaxSize().background(Ink)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(selected?.title ?: "میزکار من", color = Color.White, style = MaterialTheme.typography.headlineSmall)
                    Text("mail.hmasnavi.ir", color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                }
                TextButton(onClick = {
                    val oldToken = token
                    token = null; counts = null; selected = null; error = ""
                    SecureTokenStore.clear(context)
                    if (oldToken != null) scope.launch { runCatching { Api.logout(oldToken) } }
                }) { Text("خروج") }
            }
            if (selected == null) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("همه بخش‌ها", color = Color.LightGray, modifier = Modifier.weight(1f))
                    TextButton(onClick = { token?.let { loadOverview(it) } }) { Text("به‌روزرسانی") }
                }
                if (error.isNotBlank()) Text(error, color = Color(0xFFFF8A80), modifier = Modifier.padding(horizontal = 20.dp))
                val summary = listOf("contacts" to "مخاطب", "events" to "رویداد", "tasks" to "کار", "notes" to "یادداشت")
                if (counts != null) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        summary.forEach { (key, label) ->
                            Card(Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = Color(0xFF1B2730))) {
                                Column(Modifier.padding(10.dp)) {
                                    Text(counts!!.optInt(key).toString(), color = Color.White, style = MaterialTheme.typography.titleLarge)
                                    Text(label, color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
                LazyVerticalGrid(columns = GridCells.Fixed(2), contentPadding = PaddingValues(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(modules) { m ->
                        Card(Modifier.fillMaxWidth().height(112.dp).clickable { selected = m }, colors = CardDefaults.cardColors(containerColor = Color(0xFF1B2730)), shape = RoundedCornerShape(18.dp)) {
                            Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
                                Icon(m.icon, null, tint = Color(0xFF62C5C6))
                                Text(m.title, color = Color.White, style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
                }
            } else {
                Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(selected!!.icon, null, tint = Color(0xFF62C5C6), modifier = Modifier.size(52.dp))
                    Spacer(Modifier.height(16.dp)); Text(selected!!.title, color = Color.White, style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.height(8.dp)); Text("این بخش در نسخه فعلی هنوز به API عملیاتی متصل نشده است.", color = Color.LightGray)
                    Spacer(Modifier.height(24.dp)); OutlinedButton(onClick = { selected = null }) { Text("بازگشت به همه بخش‌ها") }
                }
            }
        }
    }
}
