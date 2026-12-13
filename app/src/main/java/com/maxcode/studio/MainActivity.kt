package com.maxcode.studio

import android.content.ActivityNotFoundException
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.maxcode.studio.data.local.ProjectEntity
import com.maxcode.studio.installer.ApkInstaller
import com.maxcode.studio.ui.StudioViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: StudioViewModel by viewModels {
        StudioViewModel.Factory(application)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                val state by viewModel.state.collectAsStateWithLifecycle()
                val projects by viewModel.projects.collectAsStateWithLifecycle()
                StudioScreen(
                    state = state,
                    projects = projects,
                    onTokenChange = viewModel::updateToken,
                    onSaveToken = viewModel::saveTokenAndLoadRepositories,
                    onRefreshRepositories = viewModel::refreshRepositories,
                    onBuild = viewModel::dispatchBuild,
                    onRefreshRun = viewModel::refreshLatestRun,
                    onDownload = viewModel::downloadApk
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudioScreen(
    state: com.maxcode.studio.ui.StudioUiState,
    projects: List<ProjectEntity>,
    onTokenChange: (String) -> Unit,
    onSaveToken: () -> Unit,
    onRefreshRepositories: () -> Unit,
    onBuild: (ProjectEntity) -> Unit,
    onRefreshRun: (ProjectEntity) -> Unit,
    onDownload: (ProjectEntity) -> Unit
) {
    val context = LocalContext.current

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(title = { Text("MaxCode Studio") })
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "Connect GitHub, run a repository's Android workflow, then download its APK.",
                style = MaterialTheme.typography.bodyMedium
            )

            OutlinedTextField(
                value = state.token,
                onValueChange = onTokenChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("GitHub personal access token") },
                supportingText = {
                    Text("The token is stored encrypted on this device.")
                },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onSaveToken,
                    enabled = !state.isBusy && state.token.isNotBlank(),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Save & load")
                }
                OutlinedButton(
                    onClick = onRefreshRepositories,
                    enabled = !state.isBusy,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Refresh")
                }
            }

            if (state.isBusy) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator()
                    Text(state.message ?: "Working…")
                }
            } else {
                state.message?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            }

            state.downloadedApk?.let { apk ->
                Button(
                    onClick = {
                        try {
                            val started = ApkInstaller.install(context, apk)
                            if (!started) {
                                Toast.makeText(
                                    context,
                                    "Allow installs from this app in Settings, then tap Install APK again.",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        } catch (exception: IllegalArgumentException) {
                            Toast.makeText(
                                context,
                                exception.message ?: "The APK file is invalid.",
                                Toast.LENGTH_LONG
                            ).show()
                        } catch (exception: ActivityNotFoundException) {
                            Toast.makeText(
                                context,
                                "No package installer is available on this device.",
                                Toast.LENGTH_LONG
                            ).show()
                        } catch (exception: SecurityException) {
                            Toast.makeText(
                                context,
                                exception.message ?: "Permission to open the APK installer was denied.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Install downloaded APK")
                }
                OutlinedButton(
                    onClick = {
                        try {
                            ApkInstaller.share(context, apk)
                        } catch (exception: IllegalArgumentException) {
                            Toast.makeText(
                                context,
                                exception.message ?: "The APK file is invalid.",
                                Toast.LENGTH_LONG
                            ).show()
                        } catch (exception: ActivityNotFoundException) {
                            Toast.makeText(
                                context,
                                "No app is available to share the APK.",
                                Toast.LENGTH_LONG
                            ).show()
                        } catch (exception: SecurityException) {
                            Toast.makeText(
                                context,
                                exception.message ?: "Permission to share the APK was denied.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Share downloaded APK")
                }
            }

            Text("Repositories", style = MaterialTheme.typography.titleLarge)
            if (projects.isEmpty()) {
                Text("No repositories saved yet. Add a token and load repositories.")
            } else {
                projects.forEach { project ->
                    RepositoryCard(
                        project = project,
                        state = state,
                        onBuild = onBuild,
                        onRefreshRun = onRefreshRun,
                        onDownload = onDownload
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun RepositoryCard(
    project: ProjectEntity,
    state: com.maxcode.studio.ui.StudioUiState,
    onBuild: (ProjectEntity) -> Unit,
    onRefreshRun: (ProjectEntity) -> Unit,
    onDownload: (ProjectEntity) -> Unit
) {
    val run = state.latestRun.takeIf { state.activeProject == project.fullName }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(project.fullName, style = MaterialTheme.typography.titleMedium)
            Text(
                buildString {
                    append(if (project.isPrivate) "Private" else "Public")
                    append(" · branch ")
                    append(project.defaultBranch)
                    project.language?.let {
                        append(" · ")
                        append(it)
                    }
                },
                style = MaterialTheme.typography.bodySmall
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onBuild(project) },
                    enabled = !state.isBusy,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Build")
                }
                OutlinedButton(
                    onClick = { onRefreshRun(project) },
                    enabled = !state.isBusy,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Run status")
                }
            }

            if (run != null) {
                Text(
                    "Run #${run.runNumber}: ${run.status}" +
                        (run.conclusion?.let { " ($it)" } ?: ""),
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedButton(
                    onClick = { onDownload(project) },
                    enabled = !state.isBusy && run.status == "completed" &&
                        run.conclusion == "success",
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Download APK")
                }
            }
        }
    }
}
