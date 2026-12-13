package com.maxcode.studio.data.remote

import okhttp3.ResponseBody
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming

interface GitHubApi {
    @GET("user/repos")
    suspend fun listRepositories(
        @Header("Authorization") authorization: String,
        @Header("X-GitHub-Api-Version") apiVersion: String = "2022-11-28",
        @Query("sort") sort: String = "updated",
        @Query("per_page") perPage: Int = 100
    ): List<GitHubRepositoryDto>

    @POST("repos/{owner}/{repo}/actions/workflows/{workflowId}/dispatches")
    suspend fun dispatchWorkflow(
        @Header("Authorization") authorization: String,
        @Header("X-GitHub-Api-Version") apiVersion: String = "2022-11-28",
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("workflowId") workflowId: String,
        @Body request: WorkflowDispatchRequest
    )

    @GET("repos/{owner}/{repo}/actions/runs")
    suspend fun listWorkflowRuns(
        @Header("Authorization") authorization: String,
        @Header("X-GitHub-Api-Version") apiVersion: String = "2022-11-28",
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("per_page") perPage: Int = 10
    ): WorkflowRunsResponse

    @GET("repos/{owner}/{repo}/actions/runs/{runId}/artifacts")
    suspend fun listArtifacts(
        @Header("Authorization") authorization: String,
        @Header("X-GitHub-Api-Version") apiVersion: String = "2022-11-28",
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("runId") runId: Long
    ): ArtifactsResponse

    @Streaming
    @GET("repos/{owner}/{repo}/actions/artifacts/{artifactId}/{archiveFormat}")
    suspend fun downloadArtifact(
        @Header("Authorization") authorization: String,
        @Header("X-GitHub-Api-Version") apiVersion: String = "2022-11-28",
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("artifactId") artifactId: Long,
        @Path("archiveFormat") archiveFormat: String = "zip"
    ): ResponseBody
}
