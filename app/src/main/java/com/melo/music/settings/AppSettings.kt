package com.melo.music.settings

import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.melo.music.playback.PlaybackService

/** Простые настройки приложения (реактивные для Compose). */
object AppSettings {

    private const val PREFS = "melo_settings"
    private const val KEY_KARAOKE = "karaoke_lyrics"
    private const val KEY_HAPTIC_FEEDBACK = "haptic_feedback"
    private const val KEY_AUTO_DOWNLOAD_FAVORITES = "auto_download_favorites"
    private const val KEY_VINYL_RECORD = "vinyl_record_mode"
    private const val KEY_UI_SCALE = "ui_scale"
    private const val KEY_SEEN_WELCOME = "seen_welcome"
    private const val KEY_LAUNCHER_ICON = "launcher_icon"
    private const val KEY_AUTO_UPDATE = "auto_update"
    private const val KEY_HIGH_REFRESH_RATE = "high_refresh_rate"
    private const val KEY_MORE_EFFECTS = "more_effects"
    private const val KEY_SOLID_BACKGROUND = "solid_background"
    private const val KEY_CROSSFADE_SEC = "crossfade_sec"
    private const val KEY_APP_LANGUAGE = "app_language"
    private const val KEY_LANGUAGE_CHOSEN = "language_chosen"

    private var prefs: SharedPreferences? = null

    /** Масштаб интерфейса (DPI) приложения (1.0f = 100%). */
    var uiScale by mutableFloatStateOf(1.0f)
        private set

    /** Караоке-подсветка текста: слова в активной строке загораются по времени. */
    var karaoke by mutableStateOf(false)
        private set

    /** Тактильный отклик и звуковой щелчок при нажатии кнопок. */
    var hapticFeedback by mutableStateOf(true)
        private set

    /** Автоматически скачивать избранные треки для офлайн-прослушивания. */
    var autoDownloadFavorites by mutableStateOf(false)
        private set

    /** Режим вращающейся виниловой пластинки вместо квадратной обложки в плеере. */
    var vinylRecord by mutableStateOf(false)
        private set

    /** Видел ли пользователь экран приветствия/входа. */
    var seenWelcome by mutableStateOf(false)
        private set

    /** Текущий id иконки лаунчера (ключ из [IconPreset]). */
    var launcherIcon by mutableStateOf(IconPreset.DEFAULT.id)
        private set

    /** Автообновление приложения и компонентов в фоне. */
    var autoUpdate by mutableStateOf(true)
        private set

    /** Высокая частота обновления экрана (120+ Гц) для максимальной плавности. */
    var highRefreshRate by mutableStateOf(true)
        private set

    /** Режим «Больше эффектов»: 3D-наклон, размытие и затухание карточек при скролле. */
    var moreEffects by mutableStateOf(false)
        private set

    /** Сплошной фон плеера без градиентов, размытия обложки и атмосферных эффектов. */
    var solidBackground by mutableStateOf(false)
        private set

    /** Длительность кроссфейда между треками в секундах (0 = выключен). */
    var crossfadeSeconds by mutableIntStateOf(4)
        private set

    /** Выбранный язык приложения: "system", "en" или "ru". */
    var appLanguage by mutableStateOf("system")
        private set

    /** Выбрал ли пользователь язык при первом запуске. */
    var hasChosenLanguage by mutableStateOf(false)
        private set

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        karaoke = prefs?.getBoolean(KEY_KARAOKE, false) ?: false
        hapticFeedback = prefs?.getBoolean(KEY_HAPTIC_FEEDBACK, true) ?: true
        autoDownloadFavorites = prefs?.getBoolean(KEY_AUTO_DOWNLOAD_FAVORITES, false) ?: false
        vinylRecord = prefs?.getBoolean(KEY_VINYL_RECORD, false) ?: false
        uiScale = prefs?.getFloat(KEY_UI_SCALE, 1.0f) ?: 1.0f
        seenWelcome = prefs?.getBoolean(KEY_SEEN_WELCOME, false) ?: false
        launcherIcon = prefs?.getString(KEY_LAUNCHER_ICON, IconPreset.DEFAULT.id) ?: IconPreset.DEFAULT.id
        autoUpdate = prefs?.getBoolean(KEY_AUTO_UPDATE, true) ?: true
        highRefreshRate = prefs?.getBoolean(KEY_HIGH_REFRESH_RATE, true) ?: true
        moreEffects = prefs?.getBoolean(KEY_MORE_EFFECTS, false) ?: false
        solidBackground = prefs?.getBoolean(KEY_SOLID_BACKGROUND, false) ?: false
        crossfadeSeconds = (prefs?.getInt(KEY_CROSSFADE_SEC, 4) ?: 4).coerceIn(0, 12)
        PlaybackService.crossfadeMs = crossfadeSeconds * 1000
        appLanguage = prefs?.getString(KEY_APP_LANGUAGE, "system") ?: "system"
        hasChosenLanguage = prefs?.getBoolean(KEY_LANGUAGE_CHOSEN, false) ?: false
    }

    fun updateAppLanguage(lang: String) {
        appLanguage = lang
        prefs?.edit()?.putString(KEY_APP_LANGUAGE, lang)?.apply()
    }

    fun setLanguageChosen(chosen: Boolean = true) {
        hasChosenLanguage = chosen
        prefs?.edit()?.putBoolean(KEY_LANGUAGE_CHOSEN, chosen)?.apply()
    }

    fun setSeenWelcome() {
        seenWelcome = true
        prefs?.edit()?.putBoolean(KEY_SEEN_WELCOME, true)?.apply()
    }

    fun updateKaraoke(value: Boolean) {
        karaoke = value
        prefs?.edit()?.putBoolean(KEY_KARAOKE, value)?.apply()
    }

    fun updateHapticFeedback(value: Boolean) {
        hapticFeedback = value
        prefs?.edit()?.putBoolean(KEY_HAPTIC_FEEDBACK, value)?.apply()
    }

    fun updateAutoDownloadFavorites(value: Boolean) {
        autoDownloadFavorites = value
        prefs?.edit()?.putBoolean(KEY_AUTO_DOWNLOAD_FAVORITES, value)?.apply()
    }

    fun updateVinylRecord(value: Boolean) {
        vinylRecord = value
        prefs?.edit()?.putBoolean(KEY_VINYL_RECORD, value)?.apply()
    }

    fun updateUiScale(value: Float) {
        val clamped = value.coerceIn(0.75f, 1.40f)
        uiScale = clamped
        prefs?.edit()?.putFloat(KEY_UI_SCALE, clamped)?.apply()
    }

    fun updateAutoUpdate(value: Boolean) {
        autoUpdate = value
        prefs?.edit()?.putBoolean(KEY_AUTO_UPDATE, value)?.apply()
    }

    fun updateHighRefreshRate(value: Boolean) {
        highRefreshRate = value
        prefs?.edit()?.putBoolean(KEY_HIGH_REFRESH_RATE, value)?.apply()
    }

    fun updateMoreEffects(value: Boolean) {
        moreEffects = value
        prefs?.edit()?.putBoolean(KEY_MORE_EFFECTS, value)?.apply()
    }

    fun updateSolidBackground(value: Boolean) {
        solidBackground = value
        prefs?.edit()?.putBoolean(KEY_SOLID_BACKGROUND, value)?.apply()
    }

    fun updateCrossfadeSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(0, 12)
        crossfadeSeconds = clamped
        PlaybackService.crossfadeMs = clamped * 1000
        prefs?.edit()?.putInt(KEY_CROSSFADE_SEC, clamped)?.apply()
    }

    /**
     * Переключить иконку лаунчера.
     * Вызывать из [Context], напр. из Activity.
     */
    fun switchIcon(context: Context, presetId: String) {
        val pm = context.packageManager
        val pkg = context.packageName

        // Отключаем основную activity (убираем из лаунчера).
        pm.setComponentEnabledSetting(
            ComponentName(pkg, "$pkg.MainActivity"),
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP,
        )

        // Отключаем ВСЕ алиасы.
        for (alias in IconPreset.entries) {
            if (alias == IconPreset.DEFAULT) continue
            pm.setComponentEnabledSetting(
                ComponentName(pkg, "$pkg.${alias.componentName}"),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
        }

        // Включаем выбранный алиас (или основную activity для DEFAULT).
        if (presetId == IconPreset.DEFAULT.id) {
            pm.setComponentEnabledSetting(
                ComponentName(pkg, "$pkg.MainActivity"),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP,
            )
        } else {
            val selected = IconPreset.entries.first { it.id == presetId }
            pm.setComponentEnabledSetting(
                ComponentName(pkg, "$pkg.${selected.componentName}"),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP,
            )
        }

        launcherIcon = presetId
        prefs?.edit()?.putString(KEY_LAUNCHER_ICON, presetId)?.apply()
    }
}

/** Набор встроенных иконок лаунчера. */
enum class IconPreset(
    val id: String,
    @androidx.annotation.StringRes val labelRes: Int,
    val componentName: String,
) {
    DEFAULT("default", com.melo.music.R.string.icon_preset_default, "MainActivity"),
    THORNS("thorns", com.melo.music.R.string.icon_preset_thorns, "LauncherAliasThorns"),
    INVERTED("inverted", com.melo.music.R.string.icon_preset_inverted, "LauncherAliasInverted"),
    IOS6("ios6", com.melo.music.R.string.icon_preset_ios6, "LauncherAliasIos6"),
    ;

    val label: String
        get() = com.melo.music.MeloApp.str(labelRes)
}
