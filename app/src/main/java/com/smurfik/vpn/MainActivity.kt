package com.smurfik.vpn

import android.os.Bundle
import android.net.VpnService
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Purple = Color(0xFF9B42FF)
private val Bg = Color(0xFF090611)
private val Panel = Color(0xFF1A102C)
private val Muted = Color(0xFFB8A9D0)

class MainActivity : ComponentActivity() {
    private var configText: String? = null
    private var tunnelConnected by mutableStateOf(false)
    private val tunnelController by lazy { WireGuardController(applicationContext) }

    private val configPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                val text = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: throw IllegalStateException("Не удалось прочитать файл")
                openFileOutput("wireguard.conf", MODE_PRIVATE).use { it.write(text.toByteArray(Charsets.UTF_8)) }
                configText = text
                Toast.makeText(this, "Конфигурация импортирована", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(this, "Ошибка импорта: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private val vpnPermission = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) startTunnel()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configText = try { openFileInput("wireguard.conf").bufferedReader().use { it.readText() } } catch (_: Exception) { null }
        setContent {
            SmurfikApp(
                connected = tunnelConnected,
                configLoaded = configText != null,
                onToggleConnection = ::toggleConnection,
                onImportConfig = { configPicker.launch(arrayOf("application/octet-stream", "text/plain", "application/x-wireguard")) }
            )
        }
    }

    private fun toggleConnection() {
        if (tunnelConnected) {
            lifecycleScope.launch(Dispatchers.IO) {
                try {
                    tunnelController.disconnect()
                    runOnUiThread { tunnelConnected = false }
                } catch (e: Exception) {
                    runOnUiThread { Toast.makeText(this@MainActivity, "Не удалось отключить: ${e.message}", Toast.LENGTH_LONG).show() }
                }
            }
            return
        }
        if (configText.isNullOrBlank()) {
            Toast.makeText(this, "Сначала импортируйте WireGuard .conf в настройках", Toast.LENGTH_LONG).show()
            return
        }
        val permissionIntent = VpnService.prepare(this)
        if (permissionIntent != null) vpnPermission.launch(permissionIntent) else startTunnel()
    }

    private fun startTunnel() {
        val text = configText ?: return
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                tunnelController.connect(text)
                runOnUiThread { tunnelConnected = true }
            } catch (e: Exception) {
                runOnUiThread { Toast.makeText(this@MainActivity, "Ошибка WireGuard: ${e.message}", Toast.LENGTH_LONG).show() }
            }
        }
    }
}

@Composable
private fun SmurfikApp(
    connected: Boolean,
    configLoaded: Boolean,
    onToggleConnection: () -> Unit,
    onImportConfig: () -> Unit
) {
    var connected by remember { mutableStateOf(false) }
    var country by remember { mutableStateOf("Германия") }
    var tab by remember { mutableStateOf(0) }
    val countries = listOf("Германия", "Нидерланды", "Франция", "Польша")

    MaterialTheme(colorScheme = darkColorScheme(primary = Purple, background = Bg, surface = Panel)) {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF120823), Bg, Color(0xFF0D0618))))) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 22.dp)) {
                Row(Modifier.fillMaxWidth().padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(54.dp).background(Brush.linearGradient(listOf(Purple, Color(0xFF4A168D))), RoundedCornerShape(17.dp)), contentAlignment = Alignment.Center) {
                        Text("S", fontSize = 34.sp, fontWeight = FontWeight.Black, color = Color.White)
                    }
                    Column(Modifier.weight(1f).padding(start = 14.dp)) {
                        Text("smurfik VPN", fontSize = 25.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Text("Быстро. Безопасно. Анонимно.", fontSize = 12.sp, color = Muted)
                    }
                    Icon(Icons.Default.Settings, null, tint = Muted, modifier = Modifier.size(28.dp).clickable { tab = 2 })
                }
                Spacer(Modifier.height(24.dp))
                if (tab == 0) {
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.size(228.dp).border(2.dp, Purple.copy(alpha = .55f), CircleShape).padding(12.dp)
                                .background(Brush.radialGradient(listOf(Color(0xFF3B1765), Color(0xFF170D2B))), CircleShape)
                                .border(2.dp, Purple, CircleShape).clickable { onToggleConnection() },
                                contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.PowerSettingsNew, null, tint = Color.White, modifier = Modifier.size(76.dp))
                            }
                            Spacer(Modifier.height(22.dp))
                            Text(if (connected) "Подключено" else "Не подключен", fontSize = 26.sp, color = Color.White, fontWeight = FontWeight.SemiBold)
                            Text(if (connected) "Защищённое соединение активно" else "Нажмите для подключения", color = Muted, fontSize = 15.sp)
                        }
                    }
                    Card(colors = CardDefaults.cardColors(containerColor = Panel.copy(alpha = .92f)), shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth().clickable { country = countries[(countries.indexOf(country) + 1) % countries.size] }) {
                        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(flag(country), fontSize = 34.sp)
                            Column(Modifier.weight(1f).padding(start = 16.dp)) {
                                Text(country, color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Medium)
                                Text("●  " + (if (country == "Германия") "24" else "38") + " мс", color = Purple, fontSize = 14.sp)
                            }
                            Icon(Icons.Default.ExpandMore, null, tint = Muted)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Card(colors = CardDefaults.cardColors(containerColor = Panel.copy(alpha = .85f)), shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(18.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                            Column { Text("↓  0.0 Мбит/с", color = Color.White, fontSize = 16.sp); Text("Скачать", color = Muted) }
                            Column { Text("↑  0.0 Мбит/с", color = Color.White, fontSize = 16.sp); Text("Загрузить", color = Muted) }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Card(colors = CardDefaults.cardColors(containerColor = Panel.copy(alpha = .85f)), shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Security, null, tint = Purple, modifier = Modifier.size(38.dp))
                            Column(Modifier.padding(start = 14.dp)) {
                                Text("Ваш IP-адрес", color = Muted, fontSize = 14.sp)
                                Text(if (connected) "Будет назначен сервером" else "Не подключён", color = Color.White, fontSize = 17.sp)
                            }
                        }
                    }
                } else {
                    Column(Modifier.weight(1f).padding(top = 30.dp)) {
                        Text(if (tab == 1) "Серверы" else "Настройки", fontSize = 28.sp, color = Color.White, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(20.dp))
                        if (tab == 1) countries.forEach { name ->
                            Card(Modifier.fillMaxWidth().padding(bottom = 10.dp).clickable { country = name; tab = 0 }, colors = CardDefaults.cardColors(containerColor = Panel)) {
                                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(flag(name), fontSize = 30.sp); Text(name, Modifier.weight(1f).padding(start = 14.dp), color = Color.White, fontSize = 18.sp)
                                    if (name == country) Text("✓", color = Purple, fontSize = 22.sp)
                                }
                            }
                        } else {
                            Text("smurfik VPN  •  версия 1.1", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(12.dp))
                            Text(if (configLoaded) "WireGuard-конфигурация загружена. Можно подключаться с главного экрана." else "Импортируйте конфигурацию WireGuard (.conf), полученную от вашего VPN-сервера.", color = Muted, fontSize = 15.sp)
                            Spacer(Modifier.height(18.dp))
                            Button(onClick = onImportConfig, modifier = Modifier.fillMaxWidth()) {
                                Text(if (configLoaded) "Заменить конфигурацию .conf" else "Импортировать .conf")
                            }
                            Spacer(Modifier.height(10.dp))
                            Text("Конфигурация хранится в приватной папке приложения. Не передавайте файл и приватный ключ другим людям.", color = Muted, fontSize = 12.sp)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalArrangement = Arrangement.SpaceAround) {
                    NavItem("Главная", Icons.Default.Home, tab == 0) { tab = 0 }
                    NavItem("Серверы", Icons.Default.Dns, tab == 1) { tab = 1 }
                    NavItem("Настройки", Icons.Default.Settings, tab == 2) { tab = 2 }
                }
            }
        }
    }
}

@Composable
private fun NavItem(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, selected: Boolean, onClick: () -> Unit) {
    Column(Modifier.clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, tint = if (selected) Purple else Muted, modifier = Modifier.size(25.dp))
        Text(label, color = if (selected) Purple else Muted, fontSize = 12.sp)
    }
}

private fun flag(country: String) = when (country) {
    "Германия" -> "🇩🇪"
    "Нидерланды" -> "🇳🇱"
    "Франция" -> "🇫🇷"
    else -> "🇵🇱"
}
