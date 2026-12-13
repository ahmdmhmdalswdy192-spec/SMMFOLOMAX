package com.maxcode.studio.data.remote

import com.google.gson.annotations.SerializedName

data class GitHubRepositoryDto(
    val name: String,
    @SerializedName("full_name") val fullName: String,
    val owner: GitHubOwnerDto,
    @SerializedName("html_url") val htmlUrl: String,
    @SerializedName("default_branch") val defaultBranch: String,
    @SerializedName("private") val isPrivate: Boolean,
    val language: String?,
    val topics: List<String> = emptyList()
)

data class GitHubOwnerDto(val login: String)

data class WorkflowDispatchRequest(val ref: String)

data class WorkflowRunsResponse(
    @SerializedName("workflow_runs") val workflowRuns: List<WorkflowRunDto>
)

data class WorkflowRunDto(
    val id: Long,
    val name: String?,
    val status: String,
    val conclusion: String?,
    @SerializedName("html_url") val htmlUrl: String,
    @SerializedName("run_number") val runNumber: Int
)

data class ArtifactsResponse(val artifacts: List<ArtifactDto>)

data class ArtifactDto(
    val id: Long,
    val name: String,
    @SerializedName("expired") val isExpired: Boolean
)
