package ru.ilyayt.client

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.Base64

private data class ServerProfile(val name: String, val link: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { IlyaClientApp() }
    }
}

@Composable
private fun IlyaClientApp() {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val scheme = if (android.os.Build.VERSION.SDK_INT >= 31) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else if (dark) darkColorScheme() else lightColorScheme()
    MaterialTheme(colorScheme = scheme) { Surface(Modifier.fillMaxSize()) { ClientScreen() } }
}

@Composable
private fun ClientScreen() {
    var subscriptionUrl by remember { mutableStateOf("") }
    var servers by remember { mutableStateOf(listOf<ServerProfile>()) }
    var selected by remember { mutableIntStateOf(-1) }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Добавьте HTTPS-ссылку на подписку.") }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Shield, contentDescription = null,
                tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
            Spacer(Modifier.width(12.dp))
            Column {
                Text("ИльяYT Client", style = MaterialTheme.typography.headlineSmall)
                Text("Импорт VLESS-подписки", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        OutlinedTextField(
            value = subscriptionUrl,
            onValueChange = { subscriptionUrl = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("HTTPS-ссылка на подписку") },
            placeholder = { Text("https://…") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            enabled = !loading
        )
        Button(
            onClick = {
                scope.launch {
                    loading = true
                    message = "Загружаю подписку…"
                    try {
                        val imported = withContext(Dispatchers.IO) {
                            loadVlessSubscription(subscriptionUrl.trim())
                        }
                        val merged = (servers + imported).distinctBy { it.link }
                        servers = merged
                        if (selected < 0 && merged.isNotEmpty()) selected = 0
                        message = "Импортировано профилей: ${imported.size}"
                        subscriptionUrl = ""
                    } catch (e: Exception) {
                        message = e.message ?: "Не удалось импортировать подписку."
                    } finally {
                        loading = false
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !loading && subscriptionUrl.startsWith("https://")
        ) {
            if (loading) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
            } else {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
            }
            Text(if (loading) "Загрузка…" else "Загрузить подписку")
        }

        Text("Серверы", style = MaterialTheme.typography.titleMedium)
        if (servers.isEmpty()) {
            Text("Пока нет импортированных VLESS-серверов.",
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(servers) { index, server ->
                    Card(
                        onClick = { selected = index },
                        colors = CardDefaults.cardColors(
                            containerColor = if (selected == index)
                                MaterialTheme.colorScheme.secondaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected == index, onClick = { selected = index })
                            Text(server.name, modifier = Modifier.weight(1f), maxLines = 1)
                            IconButton(onClick = {
                                servers = servers.filterIndexed { i, _ -> i != index }
                                selected = when {
                                    servers.isEmpty() -> -1
                                    selected == index -> 0
                                    selected > index -> selected - 1
                                    else -> selected
                                }
                            }) {
                                Icon(Icons.Default.Delete, contentDescription = "Удалить профиль")
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.weight(1f))
        Button(
            onClick = {
                message = if (selected >= 0)
                    "Профиль выбран. VPN-ядро ещё не подключено — трафик через VPN не идёт."
                else "Сначала импортируйте подписку и выберите сервер."
            },
            modifier = Modifier.fillMaxWidth().height(54.dp),
            enabled = selected >= 0
        ) {
            Text("Выбрать сервер")
        }
        Text(message, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            "Сейчас реализован HTTPS-импорт и разбор VLESS-ссылок. Реальное VPN-подключение ещё не реализовано.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun loadVlessSubscription(subscriptionUrl: String): List<ServerProfile> {
    require(subscriptionUrl.startsWith("https://", ignoreCase = true)) {
        "Разрешены только HTTPS-ссылки."
    }
    val body = downloadHttps(subscriptionUrl)
    val decoded = decodeSubscription(body)
    val profiles = decoded.lineSequence()
        .map { it.trim() }
        .filter { it.startsWith("vless://", ignoreCase = true) }
        .map { link ->
            val fragment = link.substringAfter('#', "")
            val label = if (fragment.isNotBlank()) Uri.decode(fragment) else {
                Uri.parse(link).host ?: "VLESS-сервер"
            }
            ServerProfile(label.take(80), link)
        }
        .toList()
    require(profiles.isNotEmpty()) {
        "В подписке не найдены VLESS-профили. Возможно, формат подписки другой."
    }
    return profiles
}

private fun downloadHttps(initialUrl: String): String {
    var currentUrl = URL(initialUrl)
    repeat(5) {
        require(currentUrl.protocol.equals("https", ignoreCase = true)) {
            "Перенаправление на незащищённый HTTP запрещено."
        }
        val connection = (currentUrl.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15000
            readTimeout = 20000
            instanceFollowRedirects = false
            setRequestProperty("User-Agent", "IlyaYT-Client/1.0")
            setRequestProperty("Accept", "text/plain, */*")
        }
        try {
            val status = connection.responseCode
            if (status in 300..399) {
                val location = connection.getHeaderField("Location")
                    ?: error("Сервер вернул перенаправление без адреса.")
                currentUrl = URL(currentUrl, location)
                return@repeat
            }
            require(status in 200..299) { "Ошибка загрузки подписки: HTTP $status" }
            require(connection.contentLengthLong <= 2L * 1024L * 1024L) {
                "Файл подписки слишком большой (лимит 2 МБ)."
            }
            val bytes = connection.inputStream.use { input ->
                val output = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var total = 0
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    require(total <= 2 * 1024 * 1024) { "Файл подписки превышает 2 МБ." }
                    output.write(buffer, 0, count)
                }
                output.toByteArray()
            }
            return String(bytes, Charsets.UTF_8)
        } finally {
            connection.disconnect()
        }
    }
    error("Слишком много перенаправлений при загрузке подписки.")
}

private fun decodeSubscription(raw: String): String {
    if (raw.contains("vless://", ignoreCase = true)) return raw
    val compact = raw.filterNot { it.isWhitespace() }
    val padded = compact + "=".repeat((4 - compact.length % 4) % 4)
    val bytes = try {
        Base64.getDecoder().decode(padded)
    } catch (_: IllegalArgumentException) {
        try {
            Base64.getUrlDecoder().decode(padded)
        } catch (_: IllegalArgumentException) {
            error("Не удалось распознать формат подписки (ожидался текст или Base64).")
        }
    }
    return String(bytes, Charsets.UTF_8)
}
