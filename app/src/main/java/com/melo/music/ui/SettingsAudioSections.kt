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
internal fun SpatialAudioSection() {
    var enabled by remember { mutableStateOf(EqualizerManager.isSpatialEnabled()) }
    var strength by remember { mutableIntStateOf(EqualizerManager.getSpatialStrength()) }
    val cs = MaterialTheme.colorScheme
    val cardBg = cs.surfaceContainer
    val cardBorder: BorderStroke? = null
    val titleColor = cs.onSurface
    val subtitleColor = cs.onSurfaceVariant
    val trackInactive = cs.surfaceContainerHighest

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = cardBg,
        border = cardBorder,
        modifier = Modifier
            .fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Surface(
                    shape = CircleShape,
                    color = cs.primaryContainer,
                    modifier = Modifier.size(46.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Headphones,
                            contentDescription = null,
                            tint = cs.onPrimaryContainer,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        androidx.compose.ui.res.stringResource(com.melo.music.R.string.audio_3d_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                        fontWeight = FontWeight.Bold,
                        color = titleColor,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        androidx.compose.ui.res.stringResource(if (enabled) com.melo.music.R.string.audio_3d_on else com.melo.music.R.string.audio_disabled),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (enabled) cs.primary else subtitleColor,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = {
                        ClickFeedback.play()
                        enabled = it
                        EqualizerManager.setSpatialEnabled(it)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = cs.onPrimary,
                        checkedTrackColor = cs.primary,
                    ),
                )
            }

            AnimatedVisibility(
                visible = enabled,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column {
                    Spacer(Modifier.height(18.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            androidx.compose.ui.res.stringResource(com.melo.music.R.string.audio_3d_depth),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = titleColor,
                            modifier = Modifier.weight(1f),
                        )
                        Surface(
                            shape = CircleShape,
                            color = cs.primaryContainer.copy(alpha = 0.7f),
                        ) {
                            Text(
                                "${strength / 10}%",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = cs.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    Slider(
                        value = strength.toFloat(),
                        onValueChange = {
                            strength = it.toInt()
                            EqualizerManager.setSpatialStrength(strength)
                        },
                        valueRange = 0f..1000f,
                        colors = SliderDefaults.colors(
                            thumbColor = cs.primary,
                            activeTrackColor = cs.primary,
                            inactiveTrackColor = trackInactive,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
internal fun CrystalAudioSection() {
    var enabled by remember { mutableStateOf(EqualizerManager.isCrystalEnabled()) }
    var intensity by remember { mutableIntStateOf(EqualizerManager.getCrystalIntensity()) }
    var space by remember { mutableIntStateOf(EqualizerManager.getCrystalSpace()) }
    val cs = MaterialTheme.colorScheme
    val cardBg = cs.surfaceContainer
    val cardBorder: BorderStroke? = null
    val titleColor = cs.onSurface
    val subtitleColor = cs.onSurfaceVariant
    val trackInactive = cs.surfaceContainerHighest

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = cardBg,
        border = cardBorder,
        modifier = Modifier
            .fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Surface(
                    shape = CircleShape,
                    color = cs.primaryContainer,
                    modifier = Modifier.size(46.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = androidx.compose.ui.res.painterResource(com.melo.music.R.drawable.ic_pure_acoustic),
                            contentDescription = null,
                            tint = cs.onPrimaryContainer,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Melo PureAcoustic",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                        fontWeight = FontWeight.Bold,
                        color = titleColor,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        androidx.compose.ui.res.stringResource(if (enabled) com.melo.music.R.string.audio_pure_on else com.melo.music.R.string.audio_pure_off),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (enabled) cs.primary else subtitleColor,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = {
                        ClickFeedback.play()
                        enabled = it
                        EqualizerManager.setCrystalEnabled(it)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = cs.onPrimary,
                        checkedTrackColor = cs.primary,
                    ),
                )
            }

            AnimatedVisibility(
                visible = enabled,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column {
                    Spacer(Modifier.height(18.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            androidx.compose.ui.res.stringResource(com.melo.music.R.string.audio_pure_intensity),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = titleColor,
                            modifier = Modifier.weight(1f),
                        )
                        Surface(
                            shape = CircleShape,
                            color = cs.primaryContainer.copy(alpha = 0.7f),
                        ) {
                            Text(
                                "$intensity%",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = cs.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    Slider(
                        value = intensity.toFloat(),
                        onValueChange = {
                            intensity = it.toInt()
                            EqualizerManager.setCrystalIntensity(intensity)
                        },
                        valueRange = 0f..100f,
                        colors = SliderDefaults.colors(
                            thumbColor = cs.primary,
                            activeTrackColor = cs.primary,
                            inactiveTrackColor = trackInactive,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Spacer(Modifier.height(14.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            androidx.compose.ui.res.stringResource(com.melo.music.R.string.audio_pure_space),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = titleColor,
                            modifier = Modifier.weight(1f),
                        )
                        Surface(
                            shape = CircleShape,
                            color = cs.primaryContainer.copy(alpha = 0.7f),
                        ) {
                            Text(
                                "$space%",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = cs.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    Slider(
                        value = space.toFloat(),
                        onValueChange = {
                            space = it.toInt()
                            EqualizerManager.setCrystalSpace(space)
                        },
                        valueRange = 0f..100f,
                        colors = SliderDefaults.colors(
                            thumbColor = cs.primary,
                            activeTrackColor = cs.primary,
                            inactiveTrackColor = trackInactive,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Spacer(Modifier.height(4.dp))
                    Text(
                        androidx.compose.ui.res.stringResource(com.melo.music.R.string.audio_pure_desc),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = subtitleColor,
                        lineHeight = 16.sp,
                    )
                }
            }
        }
    }
}

@Composable
internal fun BassBoostSection() {
    var enabled by remember { mutableStateOf(EqualizerManager.isBassBoostEnabled()) }
    var strength by remember { mutableIntStateOf(EqualizerManager.getBassBoostStrength()) }
    val cs = MaterialTheme.colorScheme
    val cardBg = cs.surfaceContainer
    val cardBorder: BorderStroke? = null
    val titleColor = cs.onSurface
    val subtitleColor = cs.onSurfaceVariant
    val trackInactive = cs.surfaceContainerHighest

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = cardBg,
        border = cardBorder,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Surface(
                    shape = CircleShape,
                    color = cs.primaryContainer,
                    modifier = Modifier.size(46.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = cs.onPrimaryContainer,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        androidx.compose.ui.res.stringResource(com.melo.music.R.string.fx_bass_boost),
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                        fontWeight = FontWeight.Bold,
                        color = titleColor,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        androidx.compose.ui.res.stringResource(if (enabled) com.melo.music.R.string.audio_bass_on else com.melo.music.R.string.audio_bass_off),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (enabled) cs.primary else subtitleColor,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = {
                        ClickFeedback.play()
                        enabled = it
                        EqualizerManager.setBassBoostEnabled(it)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = cs.onPrimary,
                        checkedTrackColor = cs.primary,
                    ),
                )
            }

            AnimatedVisibility(
                visible = enabled,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column {
                    Spacer(Modifier.height(18.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            androidx.compose.ui.res.stringResource(com.melo.music.R.string.audio_bass_strength),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = titleColor,
                            modifier = Modifier.weight(1f),
                        )
                        Surface(
                            shape = CircleShape,
                            color = cs.primaryContainer.copy(alpha = 0.7f),
                        ) {
                            Text(
                                "$strength%",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = cs.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    Slider(
                        value = strength.toFloat(),
                        onValueChange = {
                            strength = it.toInt()
                            EqualizerManager.setBassBoostStrength(strength)
                        },
                        valueRange = 10f..100f,
                        colors = SliderDefaults.colors(
                            thumbColor = cs.primary,
                            activeTrackColor = cs.primary,
                            inactiveTrackColor = trackInactive,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Spacer(Modifier.height(4.dp))
                    Text(
                        androidx.compose.ui.res.stringResource(com.melo.music.R.string.audio_bass_desc),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = subtitleColor,
                        lineHeight = 16.sp,
                    )
                }
            }
        }
    }
}

@Composable
internal fun GainReverbSection() {
    var gain by remember { mutableIntStateOf(EqualizerManager.getGain()) }
    var reverb by remember { mutableIntStateOf(EqualizerManager.getReverbPreset()) }
    val cs = MaterialTheme.colorScheme
    val cardBg = cs.surfaceContainer
    val cardBorder: BorderStroke? = null
    val titleColor = cs.onSurface
    val trackInactive = cs.surfaceContainerHighest

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = cardBg,
        border = cardBorder,
        modifier = Modifier
            .fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            // ── Усиление (Gain) ──
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Surface(
                    shape = CircleShape,
                    color = cs.primaryContainer,
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.VolumeUp,
                            contentDescription = null,
                            tint = cs.onPrimaryContainer,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    androidx.compose.ui.res.stringResource(com.melo.music.R.string.audio_gain),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = titleColor,
                )
                Spacer(Modifier.weight(1f))
                Surface(
                    shape = CircleShape,
                    color = cs.primaryContainer.copy(alpha = 0.7f),
                ) {
                    Text(
                        "+${gain / 100} dB",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = cs.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            Slider(
                value = gain.toFloat(),
                onValueChange = {
                    gain = it.toInt()
                    EqualizerManager.setGain(gain)
                },
                valueRange = 0f..EqualizerManager.MAX_GAIN_MB.toFloat(),
                colors = SliderDefaults.colors(
                    thumbColor = cs.primary,
                    activeTrackColor = cs.primary,
                    inactiveTrackColor = trackInactive,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(18.dp))

            // ── Реверберация (Reverb) ──
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Surface(
                    shape = CircleShape,
                    color = cs.primaryContainer,
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Waves,
                            contentDescription = null,
                            tint = cs.onPrimaryContainer,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    androidx.compose.ui.res.stringResource(com.melo.music.R.string.audio_space),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = titleColor,
                )
                Spacer(Modifier.weight(1f))
                Surface(
                    shape = CircleShape,
                    color = cs.primaryContainer.copy(alpha = 0.7f),
                ) {
                    Text(
                        EqualizerManager.reverbPresetNames.getOrElse(reverb) { androidx.compose.ui.res.stringResource(com.melo.music.R.string.action_off) },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = cs.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            Slider(
                value = reverb.toFloat(),
                onValueChange = {
                    reverb = Math.round(it)
                    EqualizerManager.setReverbPreset(reverb)
                },
                valueRange = 0f..EqualizerManager.reverbPresetNames.lastIndex.toFloat(),
                steps = EqualizerManager.reverbPresetNames.size - 2,
                colors = SliderDefaults.colors(
                    thumbColor = cs.primary,
                    activeTrackColor = cs.primary,
                    inactiveTrackColor = trackInactive,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
internal fun EqualizerSection() {
    var enabled by remember { mutableStateOf(EqualizerManager.isEnabled()) }
    var selectedPreset by remember { mutableIntStateOf(EqualizerManager.getPreset()) }
    val bandCount = EqualizerManager.bandCount
    val bandRange = EqualizerManager.bandLevelRange
    val frequencies = EqualizerManager.bandFrequencies
    val presets = EqualizerManager.presetNames
    val cs = MaterialTheme.colorScheme
    val cardBg = cs.surfaceContainer
    val cardBorder: BorderStroke? = null
    val subCardBg = cs.surfaceContainerHigh
    val subCardBorder: BorderStroke? = null
    val titleColor = cs.onSurface
    val subtitleColor = cs.onSurfaceVariant
    val trackInactive = cs.surfaceContainerHighest

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = cardBg,
        border = cardBorder,
        modifier = Modifier
            .fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Surface(
                    shape = CircleShape,
                    color = cs.primaryContainer,
                    modifier = Modifier.size(46.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = cs.onPrimaryContainer,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        androidx.compose.ui.res.stringResource(com.melo.music.R.string.audio_eq_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                        fontWeight = FontWeight.Bold,
                        color = titleColor,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        androidx.compose.ui.res.stringResource(if (enabled) com.melo.music.R.string.audio_eq_on else com.melo.music.R.string.audio_disabled),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (enabled) cs.primary else subtitleColor,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = {
                        ClickFeedback.play()
                        enabled = it
                        EqualizerManager.setEnabled(it)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = cs.onPrimary,
                        checkedTrackColor = cs.primary,
                    ),
                )
            }

            AnimatedVisibility(
                visible = enabled,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column {
                    Spacer(Modifier.height(18.dp))

                    Text(
                        androidx.compose.ui.res.stringResource(com.melo.music.R.string.audio_eq_presets),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = titleColor,
                    )
                    Spacer(Modifier.height(10.dp))

                    // Горизонтальный скролл пресетов в виде тактильных пилюль
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        presets.forEachIndexed { index, name ->
                            val isSelected = selectedPreset == index
                            Surface(
                                shape = CircleShape,
                                color = if (isSelected) cs.primary else subCardBg,
                                border = if (isSelected) BorderStroke(1.dp, cs.primary) else subCardBorder,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        selectedPreset = index
                                        EqualizerManager.setPreset(index)
                                    },
                            ) {
                                Text(
                                    text = name,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) cs.onPrimary else titleColor,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(18.dp))

                    // Полосы частот
                    if (bandCount > 0) {
                        val levels = remember(enabled, selectedPreset) {
                            (0 until bandCount).map { EqualizerManager.getBandLevel(it).toInt() }
                        }
                        var bandLevels by remember(enabled, selectedPreset) { mutableStateOf(levels) }

                        Text(
                            androidx.compose.ui.res.stringResource(com.melo.music.R.string.audio_eq_bands),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = titleColor,
                        )
                        Spacer(Modifier.height(10.dp))

                        bandLevels.forEachIndexed { index, level ->
                            val freq = frequencies.getOrElse(index) { 0 }
                            val freqLabel = if (freq >= 1000) "${freq / 1000} kHz" else "$freq Hz"
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            ) {
                                Text(
                                    freqLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = subtitleColor,
                                    modifier = Modifier.width(56.dp),
                                )
                                Slider(
                                    value = level.toFloat(),
                                    onValueChange = { newLevel ->
                                        bandLevels = bandLevels.toMutableList().apply { set(index, newLevel.toInt()) }
                                    },
                                    onValueChangeFinished = {
                                        EqualizerManager.setBandLevel(index, bandLevels[index].toShort())
                                    },
                                    valueRange = bandRange[0].toFloat()..bandRange[1].toFloat(),
                                    colors = SliderDefaults.colors(
                                        thumbColor = cs.primary,
                                        activeTrackColor = cs.primary,
                                        inactiveTrackColor = trackInactive,
                                    ),
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    "${bandLevels[index] / 100} dB",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = cs.primary,
                                    modifier = Modifier.width(46.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

