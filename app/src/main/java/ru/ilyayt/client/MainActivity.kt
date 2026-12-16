package ru.ilyayt.client

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { IlyaClientApp() }
    }
}

@Composable
private fun IlyaClientApp() {
    val dark = isSystemInDarkTheme()
    val context = androidx.compose.ui.platform.LocalContext.current
    val scheme = if (android.os.Build.VERSION.SDK_INT >= 31) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else if (dark) darkColorScheme() else lightColorScheme()
    MaterialTheme(colorScheme = scheme) { Surface(Modifier.fillMaxSize()) { ClientScreen() } }
}

@Composable
private fun ClientScreen() {
    var address by remember { mutableStateOf("") }
    var servers by remember { mutableStateOf(listOf<String>()) }
    var selected by remember { mutableIntStateOf(-1) }
    var demoConnected by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Добавьте адрес профиля, чтобы он появился в списке.") }

    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Shield, contentDescription = null,
                tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
            Spacer(Modifier.width(12.dp))
            Column {
                Text("ИльяYT Client", style = MaterialTheme.typography.headlineSmall)
                Text("Менеджер профилей", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        OutlinedTextField(
            value = address, onValueChange = { address = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Ссылка или адрес профиля") },
            placeholder = { Text("https://… или vless://…") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
        )
        Button(onClick = {
            val value = address.trim()
            if (value.startsWith("https://") || value.startsWith("vless://")) {
                if (value !in servers) {
                    servers = servers + value
                    selected = servers.lastIndex
                    message = "Профиль добавлен локально. Сетевой импорт не выполняется."
                } else message = "Этот профиль уже есть в списке."
                address = ""
            } else message = "Введите адрес, начинающийся с https:// или vless://"
        }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Добавить профиль")
        }
        Text("Сохранённые профили", style = MaterialTheme.typography.titleMedium)
        if (servers.isEmpty()) {
            Text("Пока нет профилей.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(servers.indices.toList()) { index ->
                    Card(onClick = { selected = index }, colors = CardDefaults.cardColors(
                        containerColor = if (selected == index) MaterialTheme.colorScheme.secondaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant
                    )) {
                        Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected == index, onClick = { selected = index })
                            Text(servers[index].take(48), modifier = Modifier.weight(1f), maxLines = 1)
                            IconButton(onClick = {
                                servers = servers.filterIndexed { i, _ -> i != index }
                                selected = when {
                                    servers.isEmpty() -> -1
                                    selected == index -> 0
                                    selected > index -> selected - 1
                                    else -> selected
                                }
                                demoConnected = false
                            }) { Icon(Icons.Default.Delete, contentDescription = "Удалить профиль") }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Button(onClick = {
            if (selected < 0) message = "Сначала добавьте и выберите профиль."
            else {
                demoConnected = !demoConnected
                message = if (demoConnected) "Демо включено. VPN-туннель не создаётся."
                else "Демо выключено."
            }
        }, modifier = Modifier.fillMaxWidth().height(56.dp), enabled = selected >= 0) {
            Text(if (demoConnected) "Отключить (демо)" else "Подключиться (демо)")
        }
        Text(message, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            "Демо-версия: профили хранятся только в памяти приложения. Загрузка подписок и реальное VPN-подключение не реализованы.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
