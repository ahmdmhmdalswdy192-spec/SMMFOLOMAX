package com.maxcode.studio.data

import android.content.Context
import com.maxcode.studio.data.local.ProjectDao
import com.maxcode.studio.data.local.ProjectEntity
import com.maxcode.studio.data.remote.ArtifactDto
import com.maxcode.studio.data.remote.GitHubApi
import com.maxcode.studio.data.remote.GitHubRepositoryDto
import com.maxcode.studio.data.remote.WorkflowDispatchRequest
import com.maxcode.studio.data.remote.WorkflowRunDto
import com.maxcode.studio.data.security.TokenStore
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.zip.ZipInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.ResponseBody
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class StudioRepository(
    context: Context,
    private val projectDao: ProjectDao,
    private val tokenStore: TokenStore
) {
    private val appContext = context.applicationContext
    private val api: GitHubApi = Retrofit.Builder()
        .baseUrl("https://api.github.com/")
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(GitHubApi::class.java)

    val projects: Flow<List<ProjectEntity>> = projectDao.observeProjects()

    fun storedToken(): String = tokenStore.readToken()

    fun saveToken(token: String) {
        require(token.isNotBlank()) { "Enter a GitHub token first." }
        tokenStore.saveToken(token)
    }

    suspend fun refreshRepositories(): List<ProjectEntity> {
        val repositories = api.listRepositories(authorizationHeader())
            .map { it.toEntity() }
        projectDao.upsertAll(repositories)
        return repositories
    }

    suspend fun dispatchBuild(project: ProjectEntity) {
        api.dispatchWorkflow(
            authorization = authorizationHeader(),
            owner = project.owner,
            repo = project.name,
            workflowId = "build-android.yml",
            request = WorkflowDispatchRequest(ref = project.defaultBranch)
        )
    }

    suspend fun latestRun(project: ProjectEntity): WorkflowRunDto? =
        api.listWorkflowRuns(
            authorization = authorizationHeader(),
            owner = project.owner,
            repo = project.name
        ).workflowRuns.firstOrNull()

    suspend fun downloadLatestApk(project: ProjectEntity, run: WorkflowRunDto): File {
        require(run.status == "completed") { "The build is not finished yet." }
        require(run.conclusion == "success") {
            "The latest workflow run did not succeed (${run.conclusion ?: "unknown"})."
        }

        val artifacts = api.listArtifacts(
            authorization = authorizationHeader(),
            owner = project.owner,
            repo = project.name,
            runId = run.id
        ).artifacts
        val artifact = artifacts.firstOrNull {
            it.name == ARTIFACT_NAME && !it.isExpired
        } ?: artifacts.firstOrNull { !it.isExpired }
            ?: throw IOException("No downloadable, unexpired artifact was found for this run.")

        val body = api.downloadArtifact(
            authorization = authorizationHeader(),
            owner = project.owner,
            repo = project.name,
            artifactId = artifact.id
        )
        return extractApk(body, artifact)
    }

    private fun authorizationHeader(): String {
        val token = tokenStore.readToken()
        require(token.isNotBlank()) { "Save a GitHub token before using GitHub features." }
        return "Bearer $token"
    }

    private suspend fun extractApk(body: ResponseBody, artifact: ArtifactDto): File =
        withContext(Dispatchers.IO) {
            val apkDirectory = File(appContext.cacheDir, "apks")
            if (!apkDirectory.exists() && !apkDirectory.mkdirs()) {
                throw IOException("Unable to create the APK cache directory.")
            }

            var apkCount = 0
            var result: File? = null
            var temporary: File? = null
            try {
                ZipInputStream(body.byteStream()).use { zip ->
                    var entry = zip.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory && entry.name.endsWith(".apk", ignoreCase = true)) {
                            apkCount += 1
                            if (apkCount > 1) {
                                throw IOException("The workflow artifact contains multiple APK files.")
                            }

                            val fileName = entry.name.substringAfterLast('/').takeIf {
                                it.isNotBlank() && it != "." && it != ".."
                            } ?: throw IOException("The APK in the workflow artifact has an invalid name.")
                            val target = File(apkDirectory, "${artifact.id}-$fileName")
                            val part = File(apkDirectory, "${artifact.id}-$fileName.part")
                            temporary = part
                            FileOutputStream(part).use { output ->
                                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                                var total = 0L
                                while (true) {
                                    val count = zip.read(buffer)
                                    if (count < 0) break
                                    total += count
                                    if (total > MAX_APK_BYTES) {
                                        throw IOException("The APK exceeds the 512 MiB download limit.")
                                    }
                                    output.write(buffer, 0, count)
                                }
                            }
                            if (target.exists() && !target.delete()) {
                                throw IOException("Unable to replace the previously downloaded APK.")
                            }
                            if (!part.renameTo(target)) {
                                throw IOException("Unable to finalize the downloaded APK.")
                            }
                            temporary = null
                            result = target
                        }
                        zip.closeEntry()
                        entry = zip.nextEntry
                    }
                }
            } finally {
                temporary?.delete()
            }

            result ?: throw IOException("The workflow artifact did not contain an APK.")
        }

    private fun GitHubRepositoryDto.toEntity() = ProjectEntity(
        fullName = fullName,
        name = name,
        owner = owner.login,
        htmlUrl = htmlUrl,
        defaultBranch = defaultBranch,
        isPrivate = isPrivate,
        language = language,
        topics = topics
    )

    companion object {
        private const val ARTIFACT_NAME = "maxcode-studio-debug-apk"
        private const val MAX_APK_BYTES = 512L * 1024L * 1024L
    }
}
