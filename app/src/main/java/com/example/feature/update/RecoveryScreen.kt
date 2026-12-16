package com.example.feature.update

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.safety.DatabaseSafety
import com.example.core.ui.AccentTile
import com.example.core.ui.PremiumButton
import com.example.core.ui.PremiumButtonStyle
import com.example.core.ui.PremiumConfirmSheet
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Shown instead of crashing when the database cannot be opened after an update.
 * Calm and single-purpose: reassure first, then three clear choices.
 * Nothing here deletes the user's data.
 */
@Composable
fun RecoveryScreen() {
    val context = LocalContext.current
    val updateVm = activityUpdateViewModel()
    val updateState by updateVm.state.collectAsState()
    var status by remember { mutableStateOf<String?>(null) }
    var confirmRestore by remember { mutableStateOf(false) }

    val backupTime = remember { DatabaseSafety.preUpdateBackupTime(context) }
    val hasBackup = remember { DatabaseSafety.hasPreUpdateBackup(context) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri: Uri? ->
        if (uri != null) {
            status = if (DatabaseSafety.exportRawDatabase(context, uri)) "Your data was exported to the file you chose."
            else "Export failed. Try a different location."
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        AccentTile(icon = Icons.Default.Shield, size = 80.dp, corner = 26.dp, iconSize = 40.dp)
        Spacer(Modifier.height(24.dp))
        Text(
            text = "Flowly needs a moment",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "After the last update, your data file couldn't be opened. Your data has not been deleted. Choose how to continue.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(32.dp))

        PremiumButton(
            text = if (updateState.checking) "Looking…" else "Look for a fix",
            onClick = { updateVm.checkNow() },
            loading = updateState.checking,
            leadingIcon = Icons.Default.Search
        )
        Text(
            text = "Checks whether a newer version of Flowly repairs this.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 16.dp)
        )

        val whenText = backupTime?.let { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(it)) }
        PremiumButton(
            text = if (hasBackup) "Restore the saved copy" else "No saved copy available",
            onClick = { confirmRestore = true },
            enabled = hasBackup,
            style = PremiumButtonStyle.Tinted,
            leadingIcon = Icons.Default.Restore
        )
        if (hasBackup && whenText != null) {
            Text(
                text = "Saved $whenText, before the update.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
            )
        }
        Spacer(Modifier.height(12.dp))

        PremiumButton(
            text = "Export my data as a file",
            onClick = { exportLauncher.launch("flowly-data-export.db") },
            style = PremiumButtonStyle.Tinted,
            leadingIcon = Icons.Default.FileDownload
        )

        status?.let {
            Spacer(Modifier.height(20.dp))
            Text(
                text = it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )
        }
    }

    if (confirmRestore) {
        PremiumConfirmSheet(
            title = "Restore saved copy?",
            message = "This replaces the current data file with the copy saved before the update. The current file is kept aside, not deleted.",
            confirmText = "Restore",
            danger = false,
            icon = Icons.Default.Restore,
            onConfirm = {
                confirmRestore = false
                if (DatabaseSafety.restorePreUpdateBackup(context)) DatabaseSafety.restartApp(context)
                else status = "Couldn't restore the saved copy."
            },
            onDismiss = { confirmRestore = false }
        )
    }
    AppUpdateHost(updateVm)
}
