package com.v2ray.ang.ui.mobile.compose

import android.text.format.Formatter
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.v2ray.ang.R
import com.v2ray.ang.vm.CheckUpdateViewModel
import com.v2ray.ang.vm.UpdateDownloadState
import kotlin.math.roundToInt

@Composable
fun UpdateDialog(viewModel: CheckUpdateViewModel) {
    val context = LocalContext.current
    val showDialog by viewModel.showUpdateDialog.collectAsStateWithLifecycle()
    val result by viewModel.updateResult.collectAsStateWithLifecycle()
    val downloadState by viewModel.downloadState.collectAsStateWithLifecycle()

    if (!showDialog || result == null) return
    val update = result!!
    val state = downloadState
    val isBusy = state is UpdateDownloadState.Resolving || state is UpdateDownloadState.Downloading

    LaunchedEffect(state) {
        if (state is UpdateDownloadState.Ready) {
            viewModel.installDownloaded(context)
        }
    }

    val closeDialog = {
        if (state is UpdateDownloadState.Ready) viewModel.resetDownload()
        viewModel.dismissUpdateDialog()
        Unit
    }

    AlertDialog(
        onDismissRequest = { if (!isBusy) closeDialog() },
        title = {
            val title = when (state) {
                is UpdateDownloadState.Downloading -> stringResource(R.string.update_downloading_title)
                is UpdateDownloadState.Ready -> stringResource(R.string.update_download_ready_title)
                else -> stringResource(R.string.update_new_version_found, update.latestVersion ?: "")
            }
            Text(title)
        },
        text = {
            when (state) {
                UpdateDownloadState.Resolving -> {
                    Column {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.update_download_resolving),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                is UpdateDownloadState.Downloading -> DownloadingContent(state)

                is UpdateDownloadState.Ready -> Text(
                    text = stringResource(R.string.update_download_ready_hint),
                    style = MaterialTheme.typography.bodyMedium
                )

                is UpdateDownloadState.Failed -> {
                    Column {
                        val failedText = state.message ?: stringResource(R.string.update_download_failed_generic)
                        if (state.apkInvalid) {
                            // Verification failure prompt doubles as the retry action.
                            Text(
                                text = failedText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.retryDownload(context) }
                                    .padding(vertical = 4.dp)
                            )
                        } else {
                            Text(
                                text = failedText,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        TextButton(
                            onClick = { closeDialog(); viewModel.openInBrowser(context) },
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text(stringResource(R.string.update_open_browser))
                        }
                    }
                }

                UpdateDownloadState.Idle -> {
                    Column {
                        val scrollState = rememberScrollState()
                        Text(
                            text = update.releaseNotes.orEmpty(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .verticalScroll(scrollState)
                                .verticalScrollbar(scrollState)
                        )
                        Spacer(Modifier.height(6.dp))
                        TextButton(
                            onClick = { viewModel.openInBrowser(context) },
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text(stringResource(R.string.update_open_browser))
                        }
                    }
                }
            }
        },
        confirmButton = {
            when (state) {
                UpdateDownloadState.Resolving, is UpdateDownloadState.Downloading -> {
                    TextButton(onClick = { viewModel.cancelDownload() }) {
                        Text(stringResource(R.string.update_cancel_download))
                    }
                }

                is UpdateDownloadState.Ready -> {
                    TextButton(onClick = { viewModel.installDownloaded(context) }) {
                        Text(stringResource(R.string.update_install_now))
                    }
                }

                is UpdateDownloadState.Failed -> {
                    TextButton(onClick = { viewModel.retryDownload(context) }) {
                        Text(stringResource(R.string.update_retry))
                    }
                }

                UpdateDownloadState.Idle -> {
                    TextButton(onClick = {
                        update.downloadUrl?.let { viewModel.startDownload(context, it) }
                    }) {
                        Text(stringResource(R.string.update_now))
                    }
                }
            }
        },
        dismissButton = {
            if (!isBusy) {
                TextButton(onClick = { closeDialog() }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    )
}

@Composable
private fun DownloadingContent(state: UpdateDownloadState.Downloading) {
    val context = LocalContext.current
    Column {
        if (state.total > 0) {
            LinearProgressIndicator(
                progress = { state.progress },
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(10.dp))
        val text = if (state.total > 0) {
            stringResource(
                R.string.update_download_progress,
                (state.progress * 100).roundToInt(),
                Formatter.formatFileSize(context, state.downloaded),
                Formatter.formatFileSize(context, state.total)
            )
        } else {
            stringResource(
                R.string.update_download_progress_unknown,
                Formatter.formatFileSize(context, state.downloaded)
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall
        )
        if (state.speedBytesPerSec > 0) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(
                    R.string.update_download_speed,
                    Formatter.formatFileSize(context, state.speedBytesPerSec)
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
