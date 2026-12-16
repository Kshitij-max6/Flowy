package com.example.feature.update

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.BuildConfig
import com.example.core.ui.PremiumButton
import com.example.core.ui.PremiumButtonStyle
import com.example.core.ui.PremiumCard
import com.example.core.ui.PremiumProgressBar
import com.example.core.ui.PremiumSheet
import com.example.core.ui.SheetHeader
import com.example.ui.theme.ExpenseRed
import java.util.Locale

// =============================================================================
// APP UPDATES (premium redesign): the update pop-up is now a bottom sheet.
//   * a required update cannot be dismissed; an optional one offers Later and Skip
//   * nothing about checking, downloading, verifying or installing has changed
// =============================================================================

/** One shared instance for the whole activity, so Settings and the pop-up see the same state. */
@Composable
fun activityUpdateViewModel(): UpdateViewModel {
    val activity = LocalContext.current as ComponentActivity
    return viewModel(viewModelStoreOwner = activity)
}

/** Put once near the root of the app. Checks daily and shows the pop-up once per version. */
@Composable
fun AppUpdateHost(viewModel: UpdateViewModel = activityUpdateViewModel()) {
    val state by viewModel.state.collectAsState()
    LaunchedEffect(Unit) { viewModel.autoCheck() }

    val info = state.available
    if (state.showPrompt && info != null) {
        val required = info.required
        PremiumSheet(onDismiss = { if (!required && !state.downloading) viewModel.later() }) {
            SheetHeader(
                title = if (required) "Required update" else "Update available",
                subtitle = "Flowly ${info.versionName} is ready  ·  you have ${BuildConfig.VERSION_NAME}"
            )
            if (required) {
                Text(
                    text = "This is an important update and must be installed to keep using Flowly.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ExpenseRed,
                    modifier = Modifier.padding(start = 4.dp, bottom = 12.dp)
                )
            }
            if (info.notes.isNotBlank()) {
                PremiumCard(modifier = Modifier.fillMaxWidth(), corner = 20.dp) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Text(
                            text = "What is new",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = info.notes.take(600),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
            if (state.downloading) {
                Spacer(Modifier.height(16.dp))
                PremiumProgressBar(progress = state.progress, color = MaterialTheme.colorScheme.primary, height = 8.dp)
                Text(
                    text = String.format(Locale.getDefault(), "Downloading  ·  %.0f%%", state.progress * 100f),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            state.message?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = ExpenseRed,
                    modifier = Modifier.padding(start = 4.dp, top = 12.dp)
                )
            }
            Text(
                text = "A safety copy of your data is saved before installing.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, top = 12.dp)
            )
            Spacer(Modifier.height(18.dp))
            if (state.readyFile != null) {
                PremiumButton(
                    text = "Install",
                    onClick = { viewModel.install() },
                    leadingIcon = Icons.Default.Download,
                    modifier = Modifier.testTag("update_install")
                )
            } else {
                PremiumButton(
                    text = if (state.downloading) "Downloading…" else "Update",
                    onClick = { viewModel.startDownload() },
                    enabled = !state.downloading,
                    loading = state.downloading,
                    leadingIcon = Icons.Default.Download,
                    modifier = Modifier.testTag("update_download")
                )
            }
            if (!required && !state.downloading) {
                PremiumButton(text = "Later", onClick = { viewModel.later() }, style = PremiumButtonStyle.Plain)
                PremiumButton(text = "Skip this version", onClick = { viewModel.skip() }, style = PremiumButtonStyle.Plain)
            }
        }
    } else if (state.manual && state.message != null && !state.showPrompt) {
        PremiumSheet(onDismiss = { viewModel.dismissMessage() }) {
            SheetHeader(title = "App updates", subtitle = state.message)
            Spacer(Modifier.height(18.dp))
            PremiumButton(text = "OK", onClick = { viewModel.dismissMessage() })
        }
    }
}
