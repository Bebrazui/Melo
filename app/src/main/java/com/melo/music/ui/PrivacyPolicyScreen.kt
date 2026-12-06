package com.melo.music.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Контактная почта для вопросов конфиденциальности. */
private const val CONTACT_EMAIL = "ttt793647@gmail.com"

/**
 * Политика конфиденциальности прямо в приложении (офлайн, без обращения в сеть).
 * Текст синхронизирован с сайтом privacy-melo.
 */
@Composable
fun PrivacyPolicyScreen(onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val cs = MaterialTheme.colorScheme
    Surface(modifier = Modifier.fillMaxSize(), color = cs.background) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 6.dp, end = 16.dp, top = 36.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = androidx.compose.ui.res.stringResource(com.melo.music.R.string.cd_prev), tint = cs.onBackground)
                }
                Text(androidx.compose.ui.res.stringResource(com.melo.music.R.string.pp_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = cs.onBackground, maxLines = 1)
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp),
            ) {
                Text(androidx.compose.ui.res.stringResource(com.melo.music.R.string.pp_updated), style = MaterialTheme.typography.bodySmall, color = cs.onBackground.copy(alpha = 0.65f))
                Spacer(Modifier.height(16.dp))

                Heading(androidx.compose.ui.res.stringResource(com.melo.music.R.string.pp_s1_title))
                Para(androidx.compose.ui.res.stringResource(com.melo.music.R.string.pp_s1_p1))

                Heading(androidx.compose.ui.res.stringResource(com.melo.music.R.string.pp_s2_title))
                Bullet(androidx.compose.ui.res.stringResource(com.melo.music.R.string.pp_s2_b1))
                Bullet(androidx.compose.ui.res.stringResource(com.melo.music.R.string.pp_s2_b2))
                Bullet(androidx.compose.ui.res.stringResource(com.melo.music.R.string.pp_s2_b3))
                Bullet(androidx.compose.ui.res.stringResource(com.melo.music.R.string.pp_s2_b4))
                Para(androidx.compose.ui.res.stringResource(com.melo.music.R.string.pp_s2_p1))

                Heading(androidx.compose.ui.res.stringResource(com.melo.music.R.string.pp_s3_title))
                Bullet(androidx.compose.ui.res.stringResource(com.melo.music.R.string.pp_s3_b1))
                Bullet(androidx.compose.ui.res.stringResource(com.melo.music.R.string.pp_s3_b2))
                Bullet(androidx.compose.ui.res.stringResource(com.melo.music.R.string.pp_s3_b3))
                Bullet(androidx.compose.ui.res.stringResource(com.melo.music.R.string.pp_s3_b4))

                Heading(androidx.compose.ui.res.stringResource(com.melo.music.R.string.pp_s4_title))
                Para(androidx.compose.ui.res.stringResource(com.melo.music.R.string.pp_s4_p1))
                Bullet(androidx.compose.ui.res.stringResource(com.melo.music.R.string.pp_s4_b1))
                Bullet(androidx.compose.ui.res.stringResource(com.melo.music.R.string.pp_s4_b2))
                Para(androidx.compose.ui.res.stringResource(com.melo.music.R.string.pp_s4_p2))

                Heading(androidx.compose.ui.res.stringResource(com.melo.music.R.string.pp_s5_title))
                Para(androidx.compose.ui.res.stringResource(com.melo.music.R.string.pp_s5_p1))
                Bullet(androidx.compose.ui.res.stringResource(com.melo.music.R.string.pp_s5_b1))
                Bullet(androidx.compose.ui.res.stringResource(com.melo.music.R.string.pp_s5_b2))
                Bullet(androidx.compose.ui.res.stringResource(com.melo.music.R.string.pp_s5_b3, CONTACT_EMAIL))

                Heading(androidx.compose.ui.res.stringResource(com.melo.music.R.string.pp_s6_title))
                Para(androidx.compose.ui.res.stringResource(com.melo.music.R.string.pp_s6_p1))

                Heading(androidx.compose.ui.res.stringResource(com.melo.music.R.string.pp_s7_title))
                Para(androidx.compose.ui.res.stringResource(com.melo.music.R.string.pp_s7_p1))

                Heading(androidx.compose.ui.res.stringResource(com.melo.music.R.string.pp_s8_title))
                Para(androidx.compose.ui.res.stringResource(com.melo.music.R.string.pp_s8_p1, CONTACT_EMAIL))

                Spacer(Modifier.height(40.dp))
            }
        }
    }
}

@Composable
private fun Heading(text: String) {
    Spacer(Modifier.height(22.dp))
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground)
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun Para(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f), lineHeight = MaterialTheme.typography.bodyMedium.lineHeight)
    Spacer(Modifier.height(10.dp))
}

@Composable
private fun Bullet(text: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Text("•  ", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f))
    }
}

@Composable
private fun Card(text: String) {
    Spacer(Modifier.height(12.dp))
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(16.dp),
        )
    }
    Spacer(Modifier.height(12.dp))
}
