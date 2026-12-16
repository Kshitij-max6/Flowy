package com.example.feature.security

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.ui.AccentTile
import com.example.core.ui.PremiumButton
import com.example.core.util.AppLockManager

// =============================================================================
// APP LOCK (premium redesign): one calm, centred screen on a solid background.
// Behaviour is unchanged: the system prompt opens on arrival, the button re-opens it, and if the
// device has no screen lock set up the app opens (as before).
// =============================================================================

@Composable
fun AppLockScreen(
    onUnlocked: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val lockLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            AppLockManager.unlock()
            onUnlocked()
        }
    }

    fun promptDeviceUnlock() {
        val intent = AppLockManager.createDeviceCredentialIntent(context)
        if (intent != null) {
            try {
                lockLauncher.launch(intent)
            } catch (e: Exception) {
                // Fallback unlock if device lacks keyguard setup
                AppLockManager.unlock()
                onUnlocked()
            }
        } else {
            // Direct unlock if no device security configured
            AppLockManager.unlock()
            onUnlocked()
        }
    }

    LaunchedEffect(Unit) {
        promptDeviceUnlock()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("app_lock_screen")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp)
        ) {
            AccentTile(icon = Icons.Default.Lock, size = 88.dp, corner = 28.dp, iconSize = 44.dp)
            Spacer(Modifier.height(28.dp))
            Text(
                text = "Flowly is locked",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Use your fingerprint, face or screen lock to open your ledger.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        PremiumButton(
            text = "Unlock Flowly",
            onClick = { promptDeviceUnlock() },
            leadingIcon = Icons.Default.Fingerprint,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 32.dp, vertical = 24.dp)
                .testTag("unlock_app_button")
        )
    }
}
