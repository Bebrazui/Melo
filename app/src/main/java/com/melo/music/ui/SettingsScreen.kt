package com.melo.music.ui

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.ui.graphics.luminance
import com.melo.music.ui.theme.bouncyOverscroll
import com.melo.music.ui.theme.m3ePress
import com.melo.music.ui.theme.pressScale
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.VpnLock
import androidx.compose.material.icons.rounded.Waves
import android.content.Intent
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.runtime.rememberCoroutineScope
import com.melo.music.update.UpdateActivity
import com.melo.music.update.UpdateManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.melo.music.byedpi.ByeDpiProxy
import com.melo.music.ui.sound.ClickFeedback
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.melo.music.audio.EqualizerManager
import com.melo.music.settings.AppSettings
import com.melo.music.settings.IconPreset

@Composable
fun SettingsScreen(
    scGetId: () -> String?,
    onScSetManual: suspend (String) -> Boolean,
    onScRefresh: suspend () -> String?,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val cs = MaterialTheme.colorScheme
    val cardBg = cs.surfaceContainer
    val cardBorder: BorderStroke? = null
    val subCardBg = cs.surfaceContainerHigh
    val subCardBorder: BorderStroke? = null
    val titleColor = cs.onSurface
    val subtitleColor = cs.onSurfaceVariant
    val trackInactive = cs.surfaceContainerHighest
    val settingsContext = LocalContext.current
    val settingsScope = rememberCoroutineScope()
    var isSettingsSyncing by remember { mutableStateOf(false) }
    var settingsSyncMsg by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .bouncyOverscroll()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        // Выразительная шапка (Material 3 Expressive Header)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 36.dp, bottom = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = subCardBg,
                border = subCardBorder,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onBack),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = androidx.compose.ui.res.stringResource(com.melo.music.R.string.cd_prev),
                        tint = cs.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(Modifier.width(16.dp))
            Text(
                androidx.compose.ui.res.stringResource(com.melo.music.R.string.settings_title),
                style = MaterialTheme.typography.displaySmall.copy(
                    fontSize = 30.sp,
                    letterSpacing = (-0.5).sp,
                ),
                fontWeight = FontWeight.Black,
                color = cs.onBackground,
            )
        }

        // ── 🌐 Google / YouTube Music Аккаунт (Bento Card) ──────
        var showGoogleLoginSheet by remember { mutableStateOf(false) }
        val isYtLoggedIn = com.melo.music.auth.YouTubeAccountManager.isLoggedIn

        LaunchedEffect(isYtLoggedIn) {
            if (isYtLoggedIn && (com.melo.music.auth.YouTubeAccountManager.accountName == null || com.melo.music.auth.YouTubeAccountManager.accountAvatarUrl == null || com.melo.music.auth.YouTubeAccountManager.accountEmail == null)) {
                com.melo.music.auth.YouTubeAccountManager.fetchAccountDetails()
            }
        }

        val ytName = com.melo.music.auth.YouTubeAccountManager.accountName
        val ytEmail = com.melo.music.auth.YouTubeAccountManager.accountEmail
        val ytAvatar = com.melo.music.auth.YouTubeAccountManager.accountAvatarUrl

        val authName = com.melo.music.auth.AuthManager.name
        val authEmail = com.melo.music.auth.AuthManager.email
        val authAvatar = com.melo.music.auth.AuthManager.avatarUrl

        val displayName = if (isYtLoggedIn) {
            ytName ?: authName ?: ytEmail?.substringBefore("@") ?: authEmail?.substringBefore("@") ?: androidx.compose.ui.res.stringResource(com.melo.music.R.string.default_google_account)
        } else {
            "YouTube Music / Google"
        }

        val displayEmail = if (isYtLoggedIn) {
            ytEmail ?: authEmail ?: androidx.compose.ui.res.stringResource(com.melo.music.R.string.settings_connected)
        } else {
            androidx.compose.ui.res.stringResource(com.melo.music.R.string.settings_login_sub)
        }

        val displayAvatar = if (isYtLoggedIn) (ytAvatar ?: authAvatar) else null

        Surface(
            shape = RoundedCornerShape(28.dp),
            color = cardBg,
            border = cardBorder,
            modifier = Modifier
                .fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (isYtLoggedIn) cs.primaryContainer else subCardBg,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isYtLoggedIn && !displayAvatar.isNullOrBlank()) {
                                coil.compose.AsyncImage(
                                    model = displayAvatar,
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                                    contentScale = ContentScale.Crop,
                                )
                            } else {
                                Text(
                                    text = if (isYtLoggedIn) {
                                        displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "G"
                                    } else "G",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Black,
                                    color = if (isYtLoggedIn) cs.onPrimaryContainer else cs.onSurface,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            displayName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = titleColor,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            displayEmail,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isYtLoggedIn) cs.primary else subtitleColor,
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (isYtLoggedIn) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = cs.primaryContainer,
                            modifier = Modifier
                                .m3ePress(pressedScale = 0.92f, defaultRadius = 14.dp, pressedRadius = 8.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    if (isSettingsSyncing) return@clickable
                                    ClickFeedback.play()
                                    isSettingsSyncing = true
                                    settingsScope.launch {
                                        val res = com.melo.music.sync.YouTubeSyncManager.syncLibrary(settingsContext) {
                                            settingsSyncMsg = it
                                        }
                                        isSettingsSyncing = false
                                        settingsSyncMsg = if (res.error != null) res.error else settingsContext.getString(com.melo.music.R.string.yt_sync_result, res.likedCount, res.playlistsCount)
                                    }
                                },
                        ) {
                            Text(
                                text = if (isSettingsSyncing) (settingsSyncMsg ?: androidx.compose.ui.res.stringResource(com.melo.music.R.string.settings_syncing)) else androidx.compose.ui.res.stringResource(com.melo.music.R.string.settings_sync_btn),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = cs.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            )
                        }

                        Spacer(Modifier.width(8.dp))

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = subCardBg,
                            modifier = Modifier
                                .m3ePress(pressedScale = 0.92f, defaultRadius = 14.dp, pressedRadius = 8.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    ClickFeedback.play()
                                    com.melo.music.auth.YouTubeAccountManager.logout()
                                },
                        ) {
                            Text(
                                text = androidx.compose.ui.res.stringResource(com.melo.music.R.string.action_logout),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = cs.onSurface,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            )
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = cs.primaryContainer,
                            modifier = Modifier.clickable {
                                ClickFeedback.play()
                                showGoogleLoginSheet = true
                            },
                        ) {
                            Text(
                                text = androidx.compose.ui.res.stringResource(com.melo.music.R.string.btn_sign_in_account),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = cs.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }
        }

        if (showGoogleLoginSheet) {
            com.melo.music.ui.auth.GoogleLoginBottomSheet(
                onDismiss = { showGoogleLoginSheet = false },
                onSuccess = {
                    showGoogleLoginSheet = false
                    settingsScope.launch {
                        com.melo.music.sync.YouTubeSyncManager.syncLibrary(settingsContext)
                    }
                },
            )
        }

        Spacer(Modifier.height(16.dp))

        // ── 🎛️ Эквалайзер (Bento Card) ───────────────────────────
        EqualizerSection()

        Spacer(Modifier.height(16.dp))

        // ── 🎧 Пространственный звук 3D (Bento Card) ──────────────
        SpatialAudioSection()

        Spacer(Modifier.height(16.dp))

        // ── ✨ Кристальный звук (Melo Crystal Audio™ Super-Resolution) ─
        CrystalAudioSection()

        Spacer(Modifier.height(16.dp))

        // ── 💥 Лютый Басс Буст (Monster Bass Boost™) ──────────────
        BassBoostSection()

        Spacer(Modifier.height(16.dp))

        // ── 🔊 Усиление и Реверберация (Bento Card) ──────────────
        GainReverbSection()

        Spacer(Modifier.height(16.dp))

        // ── Язык приложения ─────────────────────────────────────
        val currentAppLang = com.melo.music.settings.AppSettings.appLanguage
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = cardBg,
            border = cardBorder,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    androidx.compose.ui.res.stringResource(com.melo.music.R.string.settings_language_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = titleColor,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    androidx.compose.ui.res.stringResource(com.melo.music.R.string.settings_language_sub),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                androidx.compose.foundation.layout.FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val systemLabel = androidx.compose.ui.res.stringResource(com.melo.music.R.string.lang_system)
                    val langs = listOf(
                        com.melo.music.util.LocaleHelper.LANG_SYSTEM to systemLabel,
                        com.melo.music.util.LocaleHelper.LANG_EN to "English",
                        com.melo.music.util.LocaleHelper.LANG_RU to "Русский",
                        com.melo.music.util.LocaleHelper.LANG_ES to "Español",
                        com.melo.music.util.LocaleHelper.LANG_FR to "Français",
                        com.melo.music.util.LocaleHelper.LANG_HI to "हिन्दी",
                    )
                    langs.forEach { (code, label) ->
                        val active = currentAppLang == code
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) cs.primary else cs.surfaceContainerHigh,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    if (!active) {
                                        ClickFeedback.play()
                                        com.melo.music.settings.AppSettings.updateAppLanguage(code)
                                        com.melo.music.settings.AppSettings.setLanguageChosen(true)
                                        (settingsContext as? android.app.Activity)?.recreate()
                                    }
                                },
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (active) cs.onPrimary else cs.onSurface,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // ── Кроссфейд треков ─────────────────────────────────────
        val crossfadeSec = com.melo.music.settings.AppSettings.crossfadeSeconds
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = cardBg,
            border = cardBorder,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = cs.primaryContainer,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Waves,
                                contentDescription = null,
                                tint = cs.onPrimaryContainer,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            androidx.compose.ui.res.stringResource(com.melo.music.R.string.settings_crossfade_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = titleColor,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            androidx.compose.ui.res.stringResource(com.melo.music.R.string.settings_crossfade_sub),
                            style = MaterialTheme.typography.bodySmall,
                            color = subtitleColor,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (crossfadeSec == 0) androidx.compose.ui.res.stringResource(com.melo.music.R.string.action_off) else androidx.compose.ui.res.stringResource(com.melo.music.R.string.settings_sec_short, crossfadeSec),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = cs.primary,
                    )
                }

                Spacer(Modifier.height(14.dp))

                Slider(
                    value = crossfadeSec.toFloat(),
                    onValueChange = {
                        com.melo.music.settings.AppSettings.updateCrossfadeSeconds(kotlin.math.round(it).toInt())
                    },
                    onValueChangeFinished = {
                        ClickFeedback.play()
                    },
                    valueRange = 0f..12f,
                    steps = 11,
                    colors = SliderDefaults.colors(
                        thumbColor = cs.primary,
                        activeTrackColor = cs.primary,
                        inactiveTrackColor = trackInactive,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        // ── 🎤 Тексты и Караоке (Bento Card) ─────────────────────
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = cardBg,
            border = cardBorder,
            modifier = Modifier
                .fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = cs.primaryContainer,
                    modifier = Modifier.size(46.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Lyrics,
                            contentDescription = null,
                            tint = cs.onPrimaryContainer,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        androidx.compose.ui.res.stringResource(com.melo.music.R.string.settings_karaoke_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = titleColor,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        androidx.compose.ui.res.stringResource(com.melo.music.R.string.settings_karaoke_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = subtitleColor,
                    )
                }
                Switch(
                    checked = AppSettings.karaoke,
                    onCheckedChange = {
                        ClickFeedback.play()
                        AppSettings.updateKaraoke(it)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = cs.onPrimary,
                        checkedTrackColor = cs.primary,
                    ),
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        // ── 📳 Тактильный отклик и щелчок (Bento Card) ────────────
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = cardBg,
            border = cardBorder,
            modifier = Modifier
                .fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = cs.primaryContainer,
                    modifier = Modifier.size(46.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Vibration,
                            contentDescription = null,
                            tint = cs.onPrimaryContainer,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        androidx.compose.ui.res.stringResource(com.melo.music.R.string.settings_haptic_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = titleColor,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        androidx.compose.ui.res.stringResource(com.melo.music.R.string.settings_haptic_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = subtitleColor,
                    )
                }
                Switch(
                    checked = com.melo.music.settings.AppSettings.hapticFeedback,
                    onCheckedChange = {
                        com.melo.music.settings.AppSettings.updateHapticFeedback(it)
                        if (it) ClickFeedback.play()
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = cs.onPrimary,
                        checkedTrackColor = cs.primary,
                    ),
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        // ── 📥 Автозагрузка избранного (Bento Card) ───────────────
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = cardBg,
            border = cardBorder,
            modifier = Modifier
                .fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = cs.primaryContainer,
                    modifier = Modifier.size(46.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.DownloadForOffline,
                            contentDescription = null,
                            tint = cs.onPrimaryContainer,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        androidx.compose.ui.res.stringResource(com.melo.music.R.string.settings_auto_dl_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = titleColor,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        androidx.compose.ui.res.stringResource(com.melo.music.R.string.settings_auto_dl_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = subtitleColor,
                    )
                }
                Switch(
                    checked = com.melo.music.settings.AppSettings.autoDownloadFavorites,
                    onCheckedChange = {
                        com.melo.music.settings.AppSettings.updateAutoDownloadFavorites(it)
                        ClickFeedback.play()
                        if (it) {
                            com.melo.music.offline.TrackDownloader.downloadAll(
                                settingsContext,
                                com.melo.music.favorites.FavoritesManager.getAll(),
                            )
                        }
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = cs.onPrimary,
                        checkedTrackColor = cs.primary,
                    ),
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        // ── 💿 Виниловая пластинка (Bento Card) ───────────────────
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = cardBg,
            border = cardBorder,
            modifier = Modifier
                .fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .padding(20.dp)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = cs.primaryContainer,
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Album,
                            contentDescription = null,
                            tint = cs.onPrimaryContainer,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        androidx.compose.ui.res.stringResource(com.melo.music.R.string.settings_vinyl_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = titleColor,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        androidx.compose.ui.res.stringResource(com.melo.music.R.string.settings_vinyl_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = subtitleColor,
                    )
                }
                Switch(
                    checked = com.melo.music.settings.AppSettings.vinylRecord,
                    onCheckedChange = {
                        ClickFeedback.play()
                        com.melo.music.settings.AppSettings.updateVinylRecord(it)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = cs.onPrimary,
                        checkedTrackColor = cs.primary,
                    ),
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        // ── ⚡ Высокая частота обновления (120+ Гц) (Bento Card) ────
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = cardBg,
            border = cardBorder,
            modifier = Modifier
                .fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .padding(20.dp)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = cs.primaryContainer,
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = cs.onPrimaryContainer,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        androidx.compose.ui.res.stringResource(com.melo.music.R.string.settings_smooth_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = titleColor,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        if (com.melo.music.settings.AppSettings.highRefreshRate)
                            androidx.compose.ui.res.stringResource(com.melo.music.R.string.settings_smooth_on)
                        else
                            androidx.compose.ui.res.stringResource(com.melo.music.R.string.settings_smooth_off),
                        style = MaterialTheme.typography.bodySmall,
                        color = subtitleColor,
                    )
                }
                Switch(
                    checked = com.melo.music.settings.AppSettings.highRefreshRate,
                    onCheckedChange = {
                        ClickFeedback.play()
                        com.melo.music.settings.AppSettings.updateHighRefreshRate(it)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = cs.onPrimary,
                        checkedTrackColor = cs.primary,
                    ),
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        // ── 🌀 Больше эффектов (3D наклон, размытие и затухание) (Bento Card) ──
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = cardBg,
            border = cardBorder,
            modifier = Modifier
                .fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .padding(20.dp)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = cs.primaryContainer,
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Waves,
                            contentDescription = null,
                            tint = cs.onPrimaryContainer,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        androidx.compose.ui.res.stringResource(com.melo.music.R.string.settings_more_fx_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = titleColor,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        if (com.melo.music.settings.AppSettings.moreEffects)
                            androidx.compose.ui.res.stringResource(com.melo.music.R.string.settings_more_fx_on)
                        else
                            androidx.compose.ui.res.stringResource(com.melo.music.R.string.settings_more_fx_off),
                        style = MaterialTheme.typography.bodySmall,
                        color = subtitleColor,
                    )
                }
                Switch(
                    checked = com.melo.music.settings.AppSettings.moreEffects,
                    onCheckedChange = {
                        ClickFeedback.play()
                        com.melo.music.settings.AppSettings.updateMoreEffects(it)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = cs.onPrimary,
                        checkedTrackColor = cs.primary,
                    ),
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        // ── 🎨 Сплошной фон без эффектов и градиентов (Bento Card) ──
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = cardBg,
            border = cardBorder,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = cs.primaryContainer,
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.AspectRatio,
                            contentDescription = null,
                            tint = cs.onPrimaryContainer,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        androidx.compose.ui.res.stringResource(com.melo.music.R.string.settings_solid_bg_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = titleColor,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        if (com.melo.music.settings.AppSettings.solidBackground)
                            androidx.compose.ui.res.stringResource(com.melo.music.R.string.settings_solid_bg_on)
                        else
                            androidx.compose.ui.res.stringResource(com.melo.music.R.string.settings_solid_bg_off),
                        style = MaterialTheme.typography.bodySmall,
                        color = subtitleColor,
                    )
                }
                Switch(
                    checked = com.melo.music.settings.AppSettings.solidBackground,
                    onCheckedChange = {
                        ClickFeedback.play()
                        com.melo.music.settings.AppSettings.updateSolidBackground(it)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = cs.onPrimary,
                        checkedTrackColor = cs.primary,
                    ),
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        // ── 🚀 Обновления приложения (Bento Card) ──────────────────
        val context = LocalContext.current
        val coroutineScope = rememberCoroutineScope()
        var isCheckingUpdates by remember { mutableStateOf(false) }
        var updateStatusText by remember { mutableStateOf(UpdateManager.lastCheckStatus) }

        Surface(
            shape = RoundedCornerShape(28.dp),
            color = cardBg,
            border = cardBorder,
            modifier = Modifier
                .fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = cs.primaryContainer,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.SystemUpdate,
                                contentDescription = null,
                                tint = cs.onPrimaryContainer,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            androidx.compose.ui.res.stringResource(com.melo.music.R.string.settings_updates_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = titleColor,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            androidx.compose.ui.res.stringResource(com.melo.music.R.string.settings_updates_sub),
                            style = MaterialTheme.typography.bodySmall,
                            color = subtitleColor,
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = androidx.compose.ui.res.stringResource(com.melo.music.R.string.settings_version_info, com.melo.music.BuildConfig.VERSION_NAME, com.melo.music.BuildConfig.VERSION_CODE),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = subtitleColor,
                        )
                        updateStatusText?.let { status ->
                            Text(
                                text = status,
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.primary.copy(alpha = 0.85f),
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = cs.primaryContainer,
                        modifier = Modifier.clickable {
                            ClickFeedback.play()
                            isCheckingUpdates = true
                            coroutineScope.launch {
                                val res = UpdateManager.checkForUpdates(context, manual = true)
                                isCheckingUpdates = false
                                updateStatusText = UpdateManager.lastCheckStatus
                                if (res != null) {
                                    val intent = Intent(context, UpdateActivity::class.java)
                                    context.startActivity(intent)
                                }
                            }
                        },
                    ) {
                        Text(
                            text = androidx.compose.ui.res.stringResource(if (isCheckingUpdates) com.melo.music.R.string.settings_checking else com.melo.music.R.string.settings_check_btn),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = cs.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }

        // ── 🛡️ Обход блокировок (ByeDPI) — скрыт в сборке RuStore ──
        if (com.melo.music.BuildConfig.FLAVOR != "ruStore") {
            Spacer(Modifier.height(16.dp))
            var byedpiActive by remember { mutableStateOf(ByeDpiProxy.isEnabled()) }
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = cardBg,
                border = cardBorder,
                modifier = Modifier
                    .fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .padding(20.dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = cs.primaryContainer,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.VpnLock,
                                contentDescription = null,
                                tint = cs.onPrimaryContainer,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            androidx.compose.ui.res.stringResource(com.melo.music.R.string.settings_byedpi_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = titleColor,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            if (byedpiActive)
                                androidx.compose.ui.res.stringResource(com.melo.music.R.string.settings_byedpi_on)
                            else
                                androidx.compose.ui.res.stringResource(com.melo.music.R.string.settings_byedpi_off),
                            style = MaterialTheme.typography.bodySmall,
                            color = subtitleColor,
                        )
                    }
                    Switch(
                        checked = byedpiActive,
                        onCheckedChange = {
                            ClickFeedback.play()
                            byedpiActive = it
                            ByeDpiProxy.setEnabled(it)
                            if (it) {
                                coroutineScope.launch(Dispatchers.IO) { ByeDpiProxy.start() }
                            } else {
                                ByeDpiProxy.stop()
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = cs.onPrimary,
                            checkedTrackColor = cs.primary,
                        ),
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // ── 🔍 Масштаб интерфейса (DPI) ──────────────────────────
        val currentScale = com.melo.music.settings.AppSettings.uiScale
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = cardBg,
            border = cardBorder,
            modifier = Modifier
                .fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = cs.primaryContainer,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.AspectRatio,
                                contentDescription = null,
                                tint = cs.onPrimaryContainer,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            androidx.compose.ui.res.stringResource(com.melo.music.R.string.settings_ui_scale_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = titleColor,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            androidx.compose.ui.res.stringResource(com.melo.music.R.string.settings_ui_scale_sub),
                            style = MaterialTheme.typography.bodySmall,
                            color = subtitleColor,
                        )
                    }
                    Text(
                        "${kotlin.math.round(currentScale * 100).toInt()}%",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = cs.primary,
                    )
                }

                Spacer(Modifier.height(14.dp))

                Slider(
                    value = currentScale,
                    onValueChange = {
                        com.melo.music.settings.AppSettings.updateUiScale(it)
                    },
                    onValueChangeFinished = {
                        ClickFeedback.play()
                    },
                    valueRange = 0.75f..1.35f,
                    colors = SliderDefaults.colors(
                        thumbColor = cs.primary,
                        activeTrackColor = cs.primary,
                        inactiveTrackColor = trackInactive,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(6.dp))

                // Быстрые пресеты
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                        "85%" to 0.85f,
                        "100%" to 1.00f,
                        "115%" to 1.15f,
                        "130%" to 1.30f,
                    ).forEach { (label, presetScale) ->
                        val isSelected = kotlin.math.abs(currentScale - presetScale) < 0.03f
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) cs.primary else subCardBg,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    ClickFeedback.play()
                                    com.melo.music.settings.AppSettings.updateUiScale(presetScale)
                                }
                                .padding(vertical = 8.dp),
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isSelected) cs.onPrimary else titleColor,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // ── 🎨 Иконка приложения (Bento Card) ────────────────────
        IconPickerSection()

        Spacer(Modifier.height(16.dp))

        Spacer(Modifier.height(36.dp))
    }
}

@Composable
private fun IconPickerSection() {
    val context = LocalContext.current
    var current by remember { mutableStateOf(AppSettings.launcherIcon) }
    val cs = MaterialTheme.colorScheme
    val cardBg = cs.surfaceContainer
    val cardBorder: BorderStroke? = null
    val subCardBg = cs.surfaceContainerHigh
    val subCardBorder: BorderStroke? = null
    val titleColor = cs.onSurface
    val subtitleColor = cs.onSurfaceVariant

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = cardBg,
        border = cardBorder,
        modifier = Modifier
            .fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                androidx.compose.ui.res.stringResource(com.melo.music.R.string.settings_icon_title),
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                fontWeight = FontWeight.Bold,
                color = titleColor,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                androidx.compose.ui.res.stringResource(com.melo.music.R.string.settings_icon_sub),
                style = MaterialTheme.typography.bodySmall,
                color = subtitleColor,
            )

            Spacer(Modifier.height(18.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            ) {
                IconPreset.entries.forEach { preset ->
                    val isSelected = current == preset.id
                    val iconRes = when (preset) {
                        IconPreset.DEFAULT -> com.melo.music.R.drawable.ic_preview_classic
                        IconPreset.THORNS -> com.melo.music.R.drawable.ic_preview_thorns
                        IconPreset.INVERTED -> com.melo.music.R.drawable.ic_preview_inverted
                        IconPreset.IOS6 -> com.melo.music.R.drawable.ic_preview_ios6
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                if (!isSelected) {
                                    AppSettings.switchIcon(context, preset.id)
                                    current = preset.id
                                }
                            }
                            .padding(4.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(68.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = if (isSelected) cs.primaryContainer else subCardBg,
                                border = if (isSelected) BorderStroke(2.dp, cs.primary) else null,
                                modifier = Modifier.size(64.dp),
                            ) {
                                Image(
                                    painter = androidx.compose.ui.res.painterResource(iconRes),
                                    contentDescription = preset.label,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(20.dp)),
                                )
                            }
                            if (isSelected) {
                                Surface(
                                    shape = CircleShape,
                                    color = cs.primary,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .align(Alignment.BottomEnd),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = cs.onPrimary,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            preset.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) cs.primary else titleColor,
                        )
                    }
                }
            }

            if (current != IconPreset.DEFAULT.id) {
                Spacer(Modifier.height(12.dp))
                Text(
                    androidx.compose.ui.res.stringResource(com.melo.music.R.string.settings_icon_toast),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.primary.copy(alpha = 0.8f),
                )
            }
        }
    }
}

