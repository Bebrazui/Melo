package com.melo.desktop.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.melo.desktop.audio.cache.AudioCacheManager
import com.melo.desktop.byedpi.ByeDpiManager
import com.melo.desktop.storage.DesktopStorage
import com.melo.desktop.storage.DpiEngine
import com.melo.desktop.ui.theme.MeloPrimary
import com.melo.desktop.ui.theme.MeloSurfaceVariant
import com.melo.desktop.zapret.ZapretManager
import com.melo.desktop.zapret.ZapretPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.melo.desktop.ui.components.AsyncCoverImage
import java.awt.Desktop
import java.io.File

@Composable
fun SettingsScreen(
    onOpenAuth: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val coroutineScope = rememberCoroutineScope()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(28.dp),
    ) {
        Text(
            text = "Настройки",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )

        Spacer(modifier = Modifier.height(20.dp))

        // ── Секция: Аккаунт и профиль ─────────────────────────────────────────
        var isAuthDialogVisible by remember { mutableStateOf(false) }
        val isYtLoggedIn = com.melo.desktop.auth.DesktopYouTubeAuthManager.isLoggedIn
        val userName = com.melo.desktop.auth.DesktopYouTubeAuthManager.accountName 
            ?: com.melo.desktop.auth.DesktopAuthManager.name 
            ?: "Гость"
        val userAvatar = com.melo.desktop.auth.DesktopYouTubeAuthManager.accountAvatarUrl
        val userHandle = com.melo.desktop.auth.DesktopYouTubeAuthManager.accountHandle
        val scope = rememberCoroutineScope()
        var isSyncing by remember { mutableStateOf(false) }
        var syncStatusMessage by remember { mutableStateOf<String?>(null) }

        Text(
            text = "Google / YouTube Music",
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = MeloPrimary,
        )

        Spacer(modifier = Modifier.height(12.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                .padding(20.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    if (isYtLoggedIn) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MeloPrimary),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (!userAvatar.isNullOrBlank()) {
                                AsyncCoverImage(
                                    url = userAvatar,
                                    modifier = Modifier.size(44.dp),
                                    shape = CircleShape,
                                )
                            } else {
                                Text(
                                    text = userName.take(1).uppercase(),
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF0A2012),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                    }

                    Column {
                        Text(
                            text = if (isYtLoggedIn) userName else "Google / YouTube Music",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (isYtLoggedIn) 
                                (syncStatusMessage ?: (userHandle ?: "Подключено"))
                                else "Войдите для синхронизации плейлистов",
                            fontSize = 12.sp,
                            color = if (isYtLoggedIn) MeloPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (isYtLoggedIn) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (isSyncing) return@Button
                                isSyncing = true
                                scope.launch {
                                    val res = com.melo.desktop.sync.DesktopYouTubeSyncManager.syncLibrary { msg ->
                                        syncStatusMessage = msg
                                    }
                                    isSyncing = false
                                    syncStatusMessage = if (res.error != null) res.error else "Синхронизировано: ${res.likedCount} лайков, ${res.playlistsCount} плейлистов"
                                }
                            },
                            enabled = !isSyncing,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MeloPrimary.copy(alpha = 0.25f)),
                        ) {
                            Text(
                                text = if (isSyncing) "Синхронизация..." else "Синхронизировать",
                                color = MeloPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                com.melo.desktop.auth.DesktopYouTubeAuthManager.logout()
                                syncStatusMessage = null
                            },
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text("Выйти", color = Color(0xFFEF4444), fontSize = 13.sp)
                        }
                    }
                } else {
                    Button(
                        onClick = { onOpenAuth?.invoke() ?: run { isAuthDialogVisible = true } },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MeloPrimary),
                    ) {
                        Text(
                            text = "Войти в аккаунт",
                            color = Color(0xFF0A2012),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        if (isAuthDialogVisible && onOpenAuth == null) {
            com.melo.desktop.ui.components.AuthDialog(
                onDismiss = { isAuthDialogVisible = false },
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // ── Секция: Обход блокировок (DPI) ───────────────────────────────────
        Text(
            text = "Обход блокировок",
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = MeloPrimary,
        )

        Spacer(modifier = Modifier.height(12.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                .padding(20.dp),
        ) {
            var selectedEngine by DesktopStorage.dpiEngine

            // 1. Автоматический выбор
            DpiEngineOptionRow(
                title = "Автоматически",
                subtitle = "Zapret (если запущен) → ByeDPI → Прямое подключение",
                selected = selectedEngine == DpiEngine.AUTO,
                onSelect = {
                    selectedEngine = DpiEngine.AUTO
                    DesktopStorage.saveSettings()
                },
            )

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                modifier = Modifier.padding(vertical = 12.dp),
            )

            // 2. Zapret (только Windows)
            if (ZapretManager.isWindows) {
                DpiEngineOptionRow(
                    title = "Запрет",
                    subtitle = "Системная фильтрация через WinDivert",
                    selected = selectedEngine == DpiEngine.ZAPRET,
                    onSelect = {
                        selectedEngine = DpiEngine.ZAPRET
                        DesktopStorage.saveSettings()
                    },
                )

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }

            // 3. ByeDPI
            DpiEngineOptionRow(
                title = "ByeDPI",
                subtitle = "Локальный SOCKS5 прокси без прав администратора",
                selected = selectedEngine == DpiEngine.BYEDPI,
                onSelect = {
                    selectedEngine = DpiEngine.BYEDPI
                    DesktopStorage.saveSettings()
                    coroutineScope.launch(Dispatchers.IO) {
                        if (!ByeDpiManager.isRunning()) {
                            ByeDpiManager.start(DesktopStorage.byedpiCmd.value)
                        }
                    }
                },
            )

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                modifier = Modifier.padding(vertical = 12.dp),
            )

            // 4. Отключено
            DpiEngineOptionRow(
                title = "Отключено",
                subtitle = "Прямое соединение без прокси и фильтрации",
                selected = selectedEngine == DpiEngine.DISABLED,
                onSelect = {
                    selectedEngine = DpiEngine.DISABLED
                    DesktopStorage.saveSettings()
                },
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // ── Секция: Интеграции ────────────────────────────────────────────────
        Text(
            text = "Интеграции",
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = MeloPrimary,
        )

        Spacer(modifier = Modifier.height(12.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                .padding(20.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Discord Rich Presence",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Отображать играющий трек, исполнителя и статус воспроизведения в вашем профиле Discord",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                var discordRpcEnabled by DesktopStorage.discordRpcEnabled
                Switch(
                    checked = discordRpcEnabled,
                    onCheckedChange = {
                        discordRpcEnabled = it
                        DesktopStorage.saveSettings()
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MeloPrimary,
                    ),
                )
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        // ── Секция: Кэш и данные ──────────────────────────────────────────────
        Text(
            text = "Хранилище и кэш",
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = MeloPrimary,
        )

        Spacer(modifier = Modifier.height(12.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            val meloDir = File(System.getProperty("user.home"), ".melo")
            var cacheSizeBytes by remember { mutableStateOf(AudioCacheManager.getCacheSizeBytes()) }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    Text(
                        text = "Кэш треков и обложек",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${cacheSizeBytes / (1024 * 1024)} МБ",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = MeloPrimary,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            AudioCacheManager.clearCache()
                            val cache = File(meloDir, "cache")
                            if (cache.exists()) cache.deleteRecursively()
                            cacheSizeBytes = 0L
                        },
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text("Очистить кэш", fontSize = 13.sp)
                    }

                    OutlinedButton(
                        onClick = {
                            try {
                                val audioDir = File(meloDir, "cache/audio")
                                audioDir.mkdirs()
                                if (Desktop.isDesktopSupported()) Desktop.getDesktop().open(audioDir)
                                else ProcessBuilder("explorer.exe", audioDir.absolutePath).start()
                            } catch (_: Exception) {}
                        },
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text("Открыть папку", fontSize = 13.sp)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        // ── Секция: О программе ───────────────────────────────────────────────
        Text(
            text = "О приложении",
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = MeloPrimary,
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            Text(
                text = "Версия приложения",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Melo Desktop 1.0.0",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DpiEngineOptionRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onSelect)
            .padding(vertical = 4.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(modifier = Modifier.width(16.dp))

        RadioButton(
            selected = selected,
            onClick = onSelect,
            colors = RadioButtonDefaults.colors(
                selectedColor = MeloPrimary,
                unselectedColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            ),
        )
    }
}
