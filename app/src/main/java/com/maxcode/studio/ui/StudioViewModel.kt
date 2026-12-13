package com.maxcode.studio.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import android.database.sqlite.SQLiteException
import com.maxcode.studio.data.StudioRepository
import com.maxcode.studio.data.local.ProjectEntity
import com.maxcode.studio.data.local.StudioDatabase
import com.maxcode.studio.data.remote.WorkflowRunDto
import com.maxcode.studio.data.security.TokenStore
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import retrofit2.HttpException

data class StudioUiState(
    val token: String = "",
    val isBusy: Boolean = false,
    val message: String? = null,
    val activeProject: String? = null,
    val latestRun: WorkflowRunDto? = null,
    val downloadedApk: File? = null
)

class StudioViewModel(application: Application) : AndroidViewModel(application) {
    private val database = StudioDatabase.getInstance(application)
    private val repository = StudioRepository(
        application,
        database.projectDao(),
        TokenStore(application)
    )

    val projects: StateFlow<List<ProjectEntity>> = repository.projects.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    private val mutableState = MutableStateFlow(
        StudioUiState(token = repository.storedToken())
    )
    val state: StateFlow<StudioUiState> = mutableState.asStateFlow()

    fun updateToken(value: String) {
        mutableState.value = mutableState.value.copy(token = value, message = null)
    }

    fun saveTokenAndLoadRepositories() {
        execute("Loading repositories") {
            repository.saveToken(mutableState.value.token)
            val repositories = repository.refreshRepositories()
            "Loaded ${repositories.size} repositories."
        }
    }

    fun refreshRepositories() {
        execute("Refreshing repositories") {
            val repositories = repository.refreshRepositories()
            "Loaded ${repositories.size} repositories."
        }
    }

    fun dispatchBuild(project: ProjectEntity) {
        execute("Starting build for ${project.fullName}") {
            repository.dispatchBuild(project)
            mutableState.value = mutableState.value.copy(
                activeProject = project.fullName,
                latestRun = null,
                downloadedApk = null
            )
            "Build workflow dispatched for ${project.fullName}. Refresh its run status in a moment."
        }
    }

    fun refreshLatestRun(project: ProjectEntity) {
        execute("Checking workflow run") {
            val run = repository.latestRun(project)
            mutableState.value = mutableState.value.copy(
                activeProject = project.fullName,
                latestRun = run,
                downloadedApk = null
            )
            if (run == null) "No workflow runs were found for ${project.fullName}."
            else "Latest run #${run.runNumber}: ${run.status}${run.conclusion?.let { " ($it)" } ?: ""}."
        }
    }

    fun downloadApk(project: ProjectEntity) {
        val run = mutableState.value.latestRun
            ?.takeIf { mutableState.value.activeProject == project.fullName }
        if (run == null) {
            mutableState.value = mutableState.value.copy(
                message = "Refresh the workflow status for this repository first."
            )
            return
        }

        execute("Downloading APK") {
            val apk = repository.downloadLatestApk(project, run)
            mutableState.value = mutableState.value.copy(downloadedApk = apk)
            "APK downloaded: ${apk.name}"
        }
    }

    private fun execute(operation: String, action: suspend () -> String) {
        if (mutableState.value.isBusy) return
        viewModelScope.launch {
            mutableState.value = mutableState.value.copy(isBusy = true, message = operation)
            try {
                val message = action()
                mutableState.value = mutableState.value.copy(message = message)
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: IOException) {
                showFailure(exception)
            } catch (exception: HttpException) {
                showFailure(exception)
            } catch (exception: IllegalArgumentException) {
                showFailure(exception)
            } catch (exception: IllegalStateException) {
                showFailure(exception)
            } catch (exception: SQLiteException) {
                showFailure(exception)
            } catch (exception: SecurityException) {
                showFailure(exception)
            } finally {
                mutableState.value = mutableState.value.copy(isBusy = false)
            }
        }
    }

    private fun showFailure(exception: Exception) {
        mutableState.value = mutableState.value.copy(
            message = exception.message?.takeIf(String::isNotBlank)
                ?: "The operation failed. Check your connection and GitHub permissions."
        )
    }

    class Factory(private val application: Application) :
        androidx.lifecycle.ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(StudioViewModel::class.java))
            return StudioViewModel(application) as T
        }
    }
}
