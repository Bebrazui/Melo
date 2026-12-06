@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.melo.music.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** Публичный адрес политики конфиденциальности (см. репозиторий privacy-melo). */
const val PRIVACY_URL = "https://bebrazui.github.io/privacy-melo/privacy"

/**
 * Экран приветствия/входа: email+пароль, Google, Telegram (скоро), «продолжить локально».
 * Один и тот же экран для первого запуска и для входа из вкладки «Аккаунт».
 *
 * @param showGoogle показывать кнопку «Войти через Google». В RuStore — false.
 */
@Composable
fun WelcomeScreen(
    onLogin: suspend (email: String, password: String) -> Result<Unit>,
    onStartRegister: suspend (email: String, password: String, name: String) -> Result<String>,
    onConfirmCode: suspend (userId: String, code: String) -> Result<Unit>,
    onGoogle: suspend () -> Result<Unit>,
    onYouTubeLogin: () -> Unit = {},
    onLocal: () -> Unit,
    onSuccess: () -> Unit,
    onClose: (() -> Unit)? = null,
    showGoogle: Boolean = true,
) {
    onClose?.let { BackHandler(onBack = it) }
    val scope = rememberCoroutineScope()

    var showPrivacy by remember { mutableStateOf(false) }
    var register by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var codeStep by remember { mutableStateOf(false) }
    var pendingUserId by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun submit() {
        if (busy) return
        error = null
        // Шаг подтверждения кода из письма.
        if (codeStep) {
            if (code.isBlank()) { error = com.melo.music.MeloApp.str(com.melo.music.R.string.auth_enter_code_prompt); return }
            busy = true
            scope.launch {
                val r = onConfirmCode(pendingUserId, code)
                busy = false
                r.onSuccess { onSuccess() }.onFailure { error = it.message ?: com.melo.music.MeloApp.str(com.melo.music.R.string.auth_invalid_code) }
            }
            return
        }
        if (email.isBlank() || password.length < 8) {
            error = com.melo.music.MeloApp.str(com.melo.music.R.string.auth_email_password_min)
            return
        }
        if (register) {
            busy = true
            scope.launch {
                val r = onStartRegister(email, password, name)
                busy = false
                r.onSuccess { pendingUserId = it; codeStep = true }
                    .onFailure { error = it.message ?: com.melo.music.MeloApp.str(com.melo.music.R.string.auth_register_failed) }
            }
        } else {
            val lock = com.melo.music.auth.LoginGuard.lockedRemainingMs()
            if (lock > 0) {
                error = com.melo.music.MeloApp.str(com.melo.music.R.string.auth_too_many_attempts_wait, formatRemaining(lock))
                return
            }
            busy = true
            scope.launch {
                val r = onLogin(email, password)
                busy = false
                r.onSuccess { com.melo.music.auth.LoginGuard.reset(); onSuccess() }
                    .onFailure {
                        com.melo.music.auth.LoginGuard.recordFailure()
                        val rem = com.melo.music.auth.LoginGuard.lockedRemainingMs()
                        error = if (rem > 0) {
                            com.melo.music.MeloApp.str(com.melo.music.R.string.auth_too_many_attempts_locked, formatRemaining(rem))
                        } else {
                            it.message ?: com.melo.music.MeloApp.str(com.melo.music.R.string.auth_login_failed)
                        }
                    }
            }
        }
    }

    val cs = MaterialTheme.colorScheme

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "Melo",
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = cs.onBackground,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                androidx.compose.ui.res.stringResource(
                    when {
                        codeStep -> com.melo.music.R.string.auth_title_confirm_email
                        register -> com.melo.music.R.string.auth_title_create_account
                        else -> com.melo.music.R.string.auth_title_welcome_back
                    }
                ),
                style = MaterialTheme.typography.bodyLarge,
                color = cs.onBackground.copy(alpha = 0.65f),
            )
            Spacer(Modifier.height(28.dp))

            if (codeStep) {
                Text(
                    androidx.compose.ui.res.stringResource(com.melo.music.R.string.auth_code_sent_to, email),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onBackground.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.filter { c -> c.isDigit() }.take(6) },
                    label = { Text(androidx.compose.ui.res.stringResource(com.melo.music.R.string.auth_code_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                if (register) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(androidx.compose.ui.res.stringResource(com.melo.music.R.string.auth_name_optional)) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(12.dp))
                }
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(androidx.compose.ui.res.stringResource(com.melo.music.R.string.auth_password_label)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            error?.let {
                Spacer(Modifier.height(10.dp))
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            Spacer(Modifier.height(18.dp))
            Button(
                onClick = { submit() },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(16.dp),
            ) {
                if (busy) {
                    LoadingIndicator(modifier = Modifier.size(24.dp), color = cs.onPrimary)
                } else {
                    Text(
                        androidx.compose.ui.res.stringResource(
                            when {
                                codeStep -> com.melo.music.R.string.auth_btn_confirm
                                register -> com.melo.music.R.string.auth_btn_register
                                else -> com.melo.music.R.string.auth_btn_login
                            }
                        ),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            if (codeStep) {
                TextButton(onClick = { codeStep = false; code = ""; error = null }) {
                    Text(androidx.compose.ui.res.stringResource(com.melo.music.R.string.auth_change_email), color = cs.primary)
                }
            } else {
                TextButton(onClick = { register = !register; error = null }) {
                    Text(
                        androidx.compose.ui.res.stringResource(if (register) com.melo.music.R.string.auth_have_account else com.melo.music.R.string.auth_no_account),
                        color = cs.primary,
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            if (showGoogle) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f).height(1.dp).background(cs.outlineVariant.copy(alpha = 0.4f)))
                    Text(
                        androidx.compose.ui.res.stringResource(com.melo.music.R.string.auth_or),
                        color = cs.onSurfaceVariant.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Box(Modifier.weight(1f).height(1.dp).background(cs.outlineVariant.copy(alpha = 0.4f)))
                }
                Spacer(Modifier.height(14.dp))

                OutlinedButton(
                    onClick = {
                        if (busy) return@OutlinedButton
                        busy = true; error = null
                        scope.launch {
                            val r = onGoogle()
                            busy = false
                            r.onSuccess { onSuccess() }
                                .onFailure { error = it.message ?: com.melo.music.MeloApp.str(com.melo.music.R.string.auth_google_failed) }
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Icon(Icons.Rounded.Cloud, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(androidx.compose.ui.res.stringResource(com.melo.music.R.string.auth_btn_google))
                }

                Spacer(Modifier.height(10.dp))

                OutlinedButton(
                    onClick = onYouTubeLogin,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text(androidx.compose.ui.res.stringResource(com.melo.music.R.string.auth_btn_youtube), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                }

                Spacer(Modifier.height(22.dp))
            }
            TextButton(onClick = onLocal, enabled = !busy) {
                Text(androidx.compose.ui.res.stringResource(com.melo.music.R.string.auth_btn_local), color = cs.onBackground.copy(alpha = 0.55f))
            }

            Spacer(Modifier.height(14.dp))
            val consentPrefix = androidx.compose.ui.res.stringResource(com.melo.music.R.string.auth_consent_prefix)
            val consentPolicy = androidx.compose.ui.res.stringResource(com.melo.music.R.string.auth_consent_policy)
            val consent = buildAnnotatedString {
                withStyle(SpanStyle(color = cs.onBackground.copy(alpha = 0.5f))) {
                    append(consentPrefix)
                }
                withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary)) {
                    append(consentPolicy)
                }
            }
            Text(
                consent,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .clickable { showPrivacy = true },
            )
        }
    }

    if (showPrivacy) {
        PrivacyPolicyScreen(onClose = { showPrivacy = false })
    }
}

private fun formatRemaining(ms: Long): String {
    val totalMin = (ms / 60000).toInt()
    val h = totalMin / 60
    val m = totalMin % 60
    return if (h > 0) com.melo.music.MeloApp.str(com.melo.music.R.string.time_hours_min, h, m) else com.melo.music.MeloApp.str(com.melo.music.R.string.time_min, m)
}
