package com.melo.music.audio

import android.content.Context
import android.content.SharedPreferences
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.PresetReverb
import android.media.audiofx.Virtualizer

/**
 * Аудио-эффекты: эквалайзер + усиление (gain) + реверберация (reverb) + пространственный звук 3D (spatial audio) + Лютый Басс Буст.
 * Обёртка над android.media.audiofx.*. Привязывается к audioSessionId плеера,
 * сохраняет настройки в SharedPreferences.
 */
object EqualizerManager {

    private const val PREFS = "melo_equalizer"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_PRESET = "preset"
    private const val KEY_BANDS = "bands"
    private const val KEY_GAIN = "gain_mb"
    private const val KEY_REVERB = "reverb_preset"
    private const val KEY_SPATIAL = "spatial_audio"
    private const val KEY_SPATIAL_STRENGTH = "spatial_strength"
    private const val KEY_CRYSTAL = "crystal_audio"
    private const val KEY_CRYSTAL_INTENSITY = "crystal_intensity"
    private const val KEY_CRYSTAL_SPACE = "crystal_space"
    private const val KEY_BASS_BOOST = "bass_boost_enabled"
    private const val KEY_BASS_BOOST_STRENGTH = "bass_boost_strength"

    /** Максимальное усиление (мДб) = +20 dB. */
    const val MAX_GAIN_MB = 2000

    /** Названия пресетов реверберации (индекс = значение PresetReverb.PRESET_*). */
    val reverbPresetNames: Array<String>
        get() = arrayOf(
            com.melo.music.MeloApp.str(com.melo.music.R.string.reverb_none),
            com.melo.music.MeloApp.str(com.melo.music.R.string.reverb_small_room),
            com.melo.music.MeloApp.str(com.melo.music.R.string.reverb_medium_room),
            com.melo.music.MeloApp.str(com.melo.music.R.string.reverb_large_room),
            com.melo.music.MeloApp.str(com.melo.music.R.string.reverb_medium_hall),
            com.melo.music.MeloApp.str(com.melo.music.R.string.reverb_large_hall),
            com.melo.music.MeloApp.str(com.melo.music.R.string.reverb_plate),
        )

    private var prefs: SharedPreferences? = null
    private var equalizer: Equalizer? = null
    private var loudness: LoudnessEnhancer? = null
    private var virtualizer: Virtualizer? = null
    private var insertReverb: PresetReverb? = null
    private var bassBoost: BassBoost? = null

    // Реверберация — ГЛОБАЛЬНЫЙ вспомогательный (auxiliary) эффект на сессии 0.
    // Плеер шлёт в него звук через setAuxEffectInfo (вставка insert-реверба
    // на сессию плеера не работает стабильно на многих устройствах).
    private var auxReverb: PresetReverb? = null

    /** Уровень посыла в реверб, когда он включён. */
    private const val REVERB_SEND_LEVEL = 0.9f

    /** Сервис подписывается сюда, чтобы переприменить aux-эффект к активному плееру. */
    var onReverbChanged: (() -> Unit)? = null

    /** Количество полос эквалайзера (определяется после привязки). */
    var bandCount: Int = 0
        private set

    /** Диапазон LEVEL (в мДб) для каждой полосы. */
    var bandLevelRange: ShortArray = shortArrayOf()
        private set

    /** Частоты полос (в мГц). */
    var bandFrequencies: IntArray = intArrayOf()
        private set

    /** Названия встроенных пресетов. */
    var presetNames: Array<String> = arrayOf()
        private set

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        // Глобальный aux-реверб создаём один раз. Сессия 0 = output mix.
        try {
            val rv = PresetReverb(1, 0)
            rv.preset = (prefs?.getInt(KEY_REVERB, 0) ?: 0).toShort()
            rv.enabled = true // всегда включён; «нет реверба» = preset NONE / send 0.
            auxReverb = rv
        } catch (e: Exception) {
            com.melo.music.util.FileLog.w("EqualizerManager", "PresetReverb init failed: ${e.message}")
            auxReverb = null
        }
    }

    /**
     * Привязать эквалайзер, реверберацию и пространственный звук к сессии плеера. Вызывать при старте воспроизведения.
     */
    @Synchronized
    fun attach(audioSessionId: Int) {
        release()
        try {
            val eq = Equalizer(0, audioSessionId)
            bandCount = eq.numberOfBands.toInt()
            bandLevelRange = shortArrayOf(eq.bandLevelRange[0], eq.bandLevelRange[1])
            bandFrequencies = IntArray(bandCount) { eq.getCenterFreq(it.toShort()) / 1000 }
            presetNames = Array(eq.numberOfPresets.toInt()) { eq.getPresetName(it.toShort()) }

            // Восстанавливаем сохранённое состояние.
            val enabled = prefs?.getBoolean(KEY_ENABLED, false) ?: false
            eq.enabled = enabled

            val savedPreset = prefs?.getInt(KEY_PRESET, -1) ?: -1
            if (savedPreset in 0 until eq.numberOfPresets) {
                eq.usePreset(savedPreset.toShort())
            } else {
                val savedBands = loadBandLevels()
                if (savedBands.size == bandCount) {
                    for (i in 0 until bandCount) {
                        eq.setBandLevel(i.toShort(), savedBands[i])
                    }
                }
            }
            equalizer = eq
        } catch (e: Exception) {
            com.melo.music.util.FileLog.w("EqualizerManager", "Equalizer attach failed: ${e.message}")
            equalizer = null
        }

        // ── Усиление (gain) — insert-эффект на сессии плеера ──
        try {
            val le = LoudnessEnhancer(audioSessionId)
            val gain = prefs?.getInt(KEY_GAIN, 0) ?: 0
            le.setTargetGain(gain)
            le.enabled = gain > 0
            loudness = le
        } catch (e: Exception) {
            com.melo.music.util.FileLog.w("EqualizerManager", "LoudnessEnhancer attach failed: ${e.message}")
            loudness = null
        }

        // ── Системный Virtualizer отключен: пространственный звук целиком считает MeloDspAudioProcessor ──
        virtualizer?.release()
        virtualizer = null

        // ── Прямая реверберация (Insert PresetReverb на сессии) ──
        try {
            val ir = PresetReverb(0, audioSessionId)
            val p = prefs?.getInt(KEY_REVERB, 0) ?: 0
            if (p > 0) {
                ir.preset = p.toShort()
                ir.enabled = true
            } else {
                ir.enabled = false
            }
            insertReverb = ir
        } catch (e: Exception) {
            com.melo.music.util.FileLog.w("EqualizerManager", "PresetReverb attach failed: ${e.message}")
            insertReverb = null
        }

        // ── Лютый Басс Буст (Hardware BassBoost на сессии) ──
        try {
            val bb = BassBoost(0, audioSessionId)
            val bbEnabled = isBassBoostEnabled()
            val factor = (getBassBoostStrength() / 100f).coerceIn(0.1f, 1.0f)
            if (bb.strengthSupported) {
                bb.setStrength((1000 * factor).toInt().toShort())
            }
            bb.enabled = bbEnabled
            bassBoost = bb
        } catch (e: Exception) {
            com.melo.music.util.FileLog.w("EqualizerManager", "BassBoost attach failed: ${e.message}")
            bassBoost = null
        }
    }

    @Synchronized
    fun release() {
        equalizer?.release()
        equalizer = null
        loudness?.release()
        loudness = null
        virtualizer?.release()
        virtualizer = null
        insertReverb?.release()
        insertReverb = null
        bassBoost?.release()
        bassBoost = null
        // auxReverb НЕ освобождаем — он глобальный, живёт всё время.
    }

    private val dspProcessors = java.util.concurrent.CopyOnWriteArrayList<MeloDspAudioProcessor>()

    fun registerDsp(dsp: MeloDspAudioProcessor) {
        dspProcessors.add(dsp)
        syncDsp(dsp)
    }

    fun unregisterDsp(dsp: MeloDspAudioProcessor) {
        dspProcessors.remove(dsp)
    }

    private fun syncDsp(dsp: MeloDspAudioProcessor) {
        dsp.spatialEnabled = isSpatialEnabled()
        dsp.spatialStrength = (getSpatialStrength() / 1000f).coerceIn(0f, 1f)
        dsp.reverbPreset = getReverbPreset()
        dsp.gainFactor = 1.0f + (getGain() / 1000f) * 0.75f
        dsp.eqEnabled = isEnabled()
        dsp.crystalEnabled = isCrystalEnabled()
        dsp.crystalIntensity = (getCrystalIntensity() / 100f).coerceIn(0f, 1f)
        dsp.crystalSpace = (getCrystalSpace() / 100f).coerceIn(0f, 1f)
        dsp.bassBoostEnabled = isBassBoostEnabled()
        dsp.bassBoostStrength = (getBassBoostStrength() / 100f).coerceIn(0.1f, 1.0f)
        val levels = loadBandLevels()
        for (i in 0 until 5) {
            val db = if (i < levels.size) levels[i] / 100f else 0f
            dsp.setBandGain(i, db)
        }
    }

    // ── Лютый Басс Буст (Monster Bass Boost™) ──────────────────────────────────

    fun isBassBoostEnabled(): Boolean = prefs?.getBoolean(KEY_BASS_BOOST, false) ?: false

    fun getBassBoostStrength(): Int = prefs?.getInt(KEY_BASS_BOOST_STRENGTH, 85) ?: 85

    @Synchronized
    fun setBassBoostEnabled(enabled: Boolean) {
        val factor = (getBassBoostStrength() / 100f).coerceIn(0.1f, 1.0f)
        bassBoost?.let {
            runCatching {
                if (enabled && it.strengthSupported) {
                    it.setStrength((1000 * factor).toInt().toShort())
                }
                it.enabled = enabled
            }
        }
        for (d in dspProcessors) {
            d.bassBoostEnabled = enabled
            d.bassBoostStrength = factor
        }
        prefs?.edit()?.putBoolean(KEY_BASS_BOOST, enabled)?.apply()
    }

    @Synchronized
    fun setBassBoostStrength(strength: Int) {
        val s = strength.coerceIn(10, 100)
        val factor = (s / 100f).coerceIn(0.1f, 1.0f)
        bassBoost?.let {
            runCatching {
                if (it.strengthSupported) {
                    it.setStrength((1000 * factor).toInt().toShort())
                }
            }
        }
        for (d in dspProcessors) {
            d.bassBoostStrength = factor
        }
        prefs?.edit()?.putInt(KEY_BASS_BOOST_STRENGTH, s)?.apply()
    }

    /** Применяет басс-буст и его силу только для текущего трека, не перезаписывая глобальные настройки. */
    @Synchronized
    fun applyTrackBassBoost(enabled: Boolean, strength: Int) {
        val s = strength.coerceIn(10, 100)
        val factor = (s / 100f).coerceIn(0.1f, 1.0f)
        bassBoost?.let {
            runCatching {
                if (enabled && it.strengthSupported) {
                    it.setStrength((1000 * factor).toInt().toShort())
                }
                it.enabled = enabled
            }
        }
        for (d in dspProcessors) {
            d.bassBoostEnabled = enabled
            d.bassBoostStrength = factor
        }
    }

    @Synchronized
    fun setCrushAmount(amount: Float) {
        val clamped = amount.coerceIn(0f, 1f)
        for (d in dspProcessors) {
            d.crushAmount = clamped
        }
    }

    @Synchronized
    fun setNoteShiftSeed(seed: Long) {
        for (d in dspProcessors) {
            d.noteShiftSeed = seed
        }
    }

    // ── Кристальный звук (Crystal Audio™ Super-Resolution) ───────────────────

    fun isCrystalEnabled(): Boolean = prefs?.getBoolean(KEY_CRYSTAL, false) ?: false

    fun getCrystalIntensity(): Int = prefs?.getInt(KEY_CRYSTAL_INTENSITY, 65) ?: 65

    fun getCrystalSpace(): Int = prefs?.getInt(KEY_CRYSTAL_SPACE, 50) ?: 50

    @Synchronized
    fun setCrystalEnabled(enabled: Boolean) {
        for (d in dspProcessors) d.crystalEnabled = enabled
        prefs?.edit()?.putBoolean(KEY_CRYSTAL, enabled)?.apply()
    }

    @Synchronized
    fun setCrystalIntensity(intensity: Int) {
        val i = intensity.coerceIn(0, 100)
        for (d in dspProcessors) d.crystalIntensity = (i / 100f).coerceIn(0f, 1f)
        prefs?.edit()?.putInt(KEY_CRYSTAL_INTENSITY, i)?.apply()
    }

    @Synchronized
    fun setCrystalSpace(space: Int) {
        val s = space.coerceIn(0, 100)
        for (d in dspProcessors) d.crystalSpace = (s / 100f).coerceIn(0f, 1f)
        prefs?.edit()?.putInt(KEY_CRYSTAL_SPACE, s)?.apply()
    }

    // ── Пространственный звук 3D (Spatial Audio) ──────────────────────────────

    fun isSpatialEnabled(): Boolean = prefs?.getBoolean(KEY_SPATIAL, false) ?: false

    fun getSpatialStrength(): Int = prefs?.getInt(KEY_SPATIAL_STRENGTH, 850) ?: 850

    @Synchronized
    fun setSpatialEnabled(enabled: Boolean) {
        virtualizer?.let { runCatching { it.enabled = enabled } }
        for (d in dspProcessors) d.spatialEnabled = enabled
        prefs?.edit()?.putBoolean(KEY_SPATIAL, enabled)?.apply()
    }

    @Synchronized
    fun setSpatialStrength(strength: Int) {
        val s = strength.coerceIn(0, 1000)
        virtualizer?.let {
            runCatching {
                if (it.strengthSupported) it.setStrength(s.toShort())
            }
        }
        for (d in dspProcessors) d.spatialStrength = (s / 1000f).coerceIn(0f, 1f)
        prefs?.edit()?.putInt(KEY_SPATIAL_STRENGTH, s)?.apply()
    }

    // ── Усиление (gain) ───────────────────────────────────────────────────────

    /** Текущее усиление в мДб (0…[MAX_GAIN_MB]). */
    fun getGain(): Int = prefs?.getInt(KEY_GAIN, 0) ?: 0

    @Synchronized
    fun setGain(mb: Int) {
        val v = mb.coerceIn(0, MAX_GAIN_MB)
        loudness?.let {
            runCatching {
                it.setTargetGain(v)
                it.enabled = v > 0
            }
        }
        for (d in dspProcessors) d.gainFactor = 1.0f + (v / 1000f) * 0.75f
        prefs?.edit()?.putInt(KEY_GAIN, v)?.apply()
    }

    // ── Реверберация ──────────────────────────────────────────────────────────

    /** Текущий пресет реверберации (0 = выкл). */
    fun getReverbPreset(): Int = prefs?.getInt(KEY_REVERB, 0) ?: 0

    /** Id aux-эффекта реверба (0 = нет эффекта) — для player.setAuxEffectInfo. */
    fun reverbEffectId(): Int = auxReverb?.id ?: 0

    /** Уровень посыла в реверб (0 если выключен). */
    fun reverbSendLevel(): Float = if (getReverbPreset() > 0) REVERB_SEND_LEVEL else 0f

    @Synchronized
    fun setReverbPreset(preset: Int) {
        val p = preset.coerceIn(0, reverbPresetNames.lastIndex)
        insertReverb?.let {
            runCatching {
                if (p > 0) {
                    it.preset = p.toShort()
                    it.enabled = true
                } else {
                    it.enabled = false
                }
            }
        }
        auxReverb?.let {
            runCatching { it.preset = p.toShort() }
        }
        for (d in dspProcessors) d.reverbPreset = p
        prefs?.edit()?.putInt(KEY_REVERB, p)?.apply()
        // Сервис переустановит aux-send на активном плеере (0 ↔ полный).
        onReverbChanged?.invoke()
    }

    fun isEnabled(): Boolean = prefs?.getBoolean(KEY_ENABLED, false) ?: false

    @Synchronized
    fun setEnabled(enabled: Boolean) {
        equalizer?.enabled = enabled
        for (d in dspProcessors) d.eqEnabled = enabled
        prefs?.edit()?.putBoolean(KEY_ENABLED, enabled)?.apply()
    }

    @Synchronized
    fun setPreset(presetIndex: Int) {
        val eq = equalizer
        if (eq != null && presetIndex in 0 until eq.numberOfPresets) {
            eq.usePreset(presetIndex.toShort())
            saveBandLevels()
        }
        prefs?.edit()?.putInt(KEY_PRESET, presetIndex)?.apply()
        val levels = loadBandLevels()
        for (d in dspProcessors) {
            for (i in 0 until 5) {
                val db = if (i < levels.size) levels[i] / 100f else 0f
                d.setBandGain(i, db)
            }
        }
    }

    @Synchronized
    fun setBandLevel(band: Int, level: Short) {
        equalizer?.let {
            if (band in 0 until bandCount) {
                it.setBandLevel(band.toShort(), level)
            }
        }
        for (d in dspProcessors) {
            d.setBandGain(band, level / 100f)
        }
        prefs?.edit()?.putInt(KEY_PRESET, -1)?.apply() // Сброс пресета
        saveBandLevels()
    }

    fun getBandLevel(band: Int): Short =
        equalizer?.getBandLevel(band.toShort()) ?: 0

    fun getPreset(): Int {
        val eq = equalizer ?: return -1
        return try {
            val saved = prefs?.getInt(KEY_PRESET, -1) ?: -1
            if (saved in 0 until eq.numberOfPresets) saved else -1
        } catch (_: Exception) {
            -1
        }
    }

    private fun saveBandLevels() {
        val eq = equalizer
        val levels = if (eq != null && bandCount > 0) {
            ShortArray(bandCount) { eq.getBandLevel(it.toShort()) }
        } else {
            ShortArray(5) { 0 }
        }
        val json = levels.joinToString(",")
        prefs?.edit()?.putString(KEY_BANDS, json)?.apply()
    }

    private fun loadBandLevels(): ShortArray {
        val json = prefs?.getString(KEY_BANDS, null) ?: return shortArrayOf(0, 0, 0, 0, 0)
        return try {
            json.split(",").map { it.trim().toShort() }.toShortArray()
        } catch (_: Exception) {
            shortArrayOf(0, 0, 0, 0, 0)
        }
    }
}
