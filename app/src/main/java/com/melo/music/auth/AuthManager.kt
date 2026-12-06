package com.melo.music.auth

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.melo.music.map.AppwriteService
import com.melo.music.profile.ProfilesRepository
import io.appwrite.ID
import io.appwrite.services.Account
import io.appwrite.services.Functions
import org.json.JSONObject

/**
 * Аккаунты через Appwrite Auth: email/пароль, Google OAuth, анонимный («локально»).
 * Состояние реактивное для Compose.
 */
object AuthManager {

    const val GOOGLE_WEB_CLIENT_ID = "133460769451-6tlvgcim6h3f67l57kes4pfgkh37v8ms.apps.googleusercontent.com"
    private const val GOOGLE_FUNCTION_ID = "6a390c96003193681d8d"

    var email by mutableStateOf<String?>(null)
        private set
    var name by mutableStateOf<String?>(null)
        private set
    var avatarUrl by mutableStateOf<String?>(null)
        private set
    var bio by mutableStateOf<String?>(null)
        private set
    var isDeveloper by mutableStateOf(false)
        private set
    var isVerified by mutableStateOf(false)
        private set

    /** Вошёл в полноценный аккаунт (а не анонимно). */
    val loggedIn: Boolean get() = !email.isNullOrBlank()

    val userId: String? get() = AppwriteService.userId

    private fun account() = Account(AppwriteService.client)

    // Кэш своего профиля на диске: показываем мгновенно при старте, не ждём сервер.
    private var prefs: android.content.SharedPreferences? = null

    fun init(context: android.content.Context) {
        val p = context.applicationContext.getSharedPreferences("melo_self", android.content.Context.MODE_PRIVATE)
        prefs = p
        email = p.getString("email", null)
        name = p.getString("name", null)
        avatarUrl = p.getString("avatar", null)
        bio = p.getString("bio", null)
        isDeveloper = p.getBoolean("dev", false)
        isVerified = p.getBoolean("verified", false)
    }

    private fun cacheSelf() {
        prefs?.edit()?.apply {
            putString("email", email); putString("name", name)
            putString("avatar", avatarUrl); putString("bio", bio)
            putBoolean("dev", isDeveloper); putBoolean("verified", isVerified)
            apply()
        }
    }

    private suspend fun loadProfile(uid: String) {
        val p = ProfilesRepository.get(uid)
        avatarUrl = p?.avatarUrl
        bio = p?.bio
        isDeveloper = p?.isDeveloper ?: false
        isVerified = p?.isVerified ?: false
        if (!p?.name.isNullOrBlank()) name = p?.name
        cacheSelf()
    }

    /** Сохранить профиль (имя, аватар, описание) текущего пользователя. */
    suspend fun saveProfile(newName: String, newAvatarUrl: String?, newBio: String?): Result<Unit> = runCatching {
        val uid = AppwriteService.userId ?: error(com.melo.music.MeloApp.str(com.melo.music.R.string.err_no_session))
        val fallbackName = com.melo.music.MeloApp.str(com.melo.music.R.string.default_user_name)
        ProfilesRepository.upsert(uid, newName.trim().ifBlank { fallbackName }, newAvatarUrl, newBio?.trim())
        name = newName.trim().ifBlank { fallbackName }
        avatarUrl = newAvatarUrl
        bio = newBio?.trim()?.ifBlank { null }
        cacheSelf()
    }

    /** Удаляет текущую (обычно анонимную) сессию — иначе новый вход запрещён. */
    private suspend fun clearSession() {
        runCatching { account().deleteSession("current") }
    }

    /** Подтянуть текущего пользователя (у анонима email пустой). */
    suspend fun refresh() {
        val result = runCatching { account().get() }
        if (result.isFailure) {
            val err = result.exceptionOrNull()
            if (err is io.appwrite.exceptions.AppwriteException && err.code == 401) {
                clearLocalAuthState()
            }
            return
        }
        val u = result.getOrNull()
        email = u?.email?.ifBlank { null }
        name = u?.name?.ifBlank { null }
        avatarUrl = null
        bio = null
        AppwriteService.setUserId(u?.id)
        // Профиль (аватар/описание) — только для вошедших в аккаунт.
        if (loggedIn && u != null) {
            runCatching { ProfilesRepository.ensureDefault(u.id, u.name, null) }
            runCatching { loadProfile(u.id) }
        } else {
            cacheSelf()
        }
        // Включаем/выключаем облачную синхронизацию библиотеки по статусу входа.
        com.melo.music.sync.LibrarySync.onAuthChanged(loggedIn, u?.id)
    }

    private fun clearLocalAuthState() {
        com.melo.music.sync.LibrarySync.onAuthChanged(false, null)
        email = null
        name = null
        avatarUrl = null
        bio = null
        isDeveloper = false
        isVerified = false
        cacheSelf()
        AppwriteService.setUserId(null)
    }

    /**
     * Шаг 1 регистрации: создаёт аккаунт и отправляет 6-значный код на почту
     * (Appwrite Email OTP). Возвращает userId для подтверждения кода.
     */
    suspend fun startEmailRegister(email: String, password: String, name: String): Result<String> = runCatching {
        clearSession()
        account().create(ID.unique(), email.trim(), password, name.trim().ifBlank { null })
        val token = account().createEmailToken(ID.unique(), email.trim())
        token.userId
    }

    /** Шаг 2 регистрации: подтверждает код из письма и входит. */
    suspend fun confirmEmailCode(userId: String, code: String): Result<Unit> = runCatching {
        clearSession()
        account().createSession(userId, code.trim())
        refresh()
    }

    suspend fun login(email: String, password: String): Result<Unit> = runCatching {
        clearSession()
        account().createEmailPasswordSession(email.trim(), password)
        refresh()
    }

    /**
     * Меняет Google idToken (получен классическим Google Sign-In в активности)
     * на сессию Appwrite через нашу функцию (Custom Token). Без браузера.
     */
    suspend fun loginWithGoogleIdToken(
        idToken: String,
        photoUrl: String? = null,
        displayName: String? = null,
    ): Result<Unit> = runCatching {
        // android.util.Log.e("MeloAuth", "got idToken len=${idToken.length}, calling function $GOOGLE_FUNCTION_ID")
        val functions = Functions(AppwriteService.client)
        val exec = try {
            kotlinx.coroutines.withTimeout(35_000) {
                functions.createExecution(
                    functionId = GOOGLE_FUNCTION_ID,
                    body = JSONObject().put("idToken", idToken).toString(),
                )
            }
        } catch (e: Exception) {
            // android.util.Log.e("MeloAuth", "createExecution FAIL: ${e.javaClass.simpleName}: ${e.message}")
            throw if (e is kotlinx.coroutines.TimeoutCancellationException) {
                Exception(com.melo.music.MeloApp.str(com.melo.music.R.string.err_auth_server_unreachable))
            } else {
                e
            }
        }
        val resp = JSONObject(exec.responseBody.ifBlank { "{}" })
        if (!resp.optBoolean("ok")) error(resp.optString("error", com.melo.music.MeloApp.str(com.melo.music.R.string.err_function_failed, exec.status)))
        clearSession()
        account().createSession(resp.getString("userId"), resp.getString("secret"))
        refresh()
        // Подтягиваем аватар и имя из Google, если профиля ещё нет.
        AppwriteService.userId?.let { uid ->
            runCatching { ProfilesRepository.ensureDefault(uid, displayName, photoUrl) }
            runCatching { loadProfile(uid) }
        }
        // android.util.Log.e("MeloAuth", "google login OK, email=$email")
    }

    /** Локально завершает выход без ожидания сети, чтобы не смешивать аккаунты. */
    suspend fun logout(): Result<Unit> = runCatching {
        clearLocalAuthState()
        com.melo.music.sync.LibrarySync.clearLastSyncedUid()
        com.melo.music.playlists.PlaylistManager.clearCloudOnly()
        com.melo.music.favorites.FavoritesManager.clearCloudOnly()
        runCatching { account().deleteSession("current") }
        Unit
    }
}
