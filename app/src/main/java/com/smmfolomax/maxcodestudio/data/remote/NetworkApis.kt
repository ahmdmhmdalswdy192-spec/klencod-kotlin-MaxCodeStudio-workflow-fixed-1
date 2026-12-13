package com.smmfolomax.maxcodestudio.data.remote

import com.smmfolomax.maxcodestudio.domain.model.GitHubContentRequest
import com.smmfolomax.maxcodestudio.domain.model.GitHubContentResponse
import com.smmfolomax.maxcodestudio.domain.model.GitHubDispatchRequest
import com.smmfolomax.maxcodestudio.domain.model.GitHubRepository
import com.smmfolomax.maxcodestudio.domain.model.GitHubUser
import com.smmfolomax.maxcodestudio.domain.model.OpenAiChatRequest
import com.smmfolomax.maxcodestudio.domain.model.OpenAiChatResponse
import com.smmfolomax.maxcodestudio.domain.model.WorkflowRunsResponse
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.PUT

interface GitHubApi {
    @GET("user")
    suspend fun getAuthenticatedUser(
        @Header("Authorization") authorization: String,
        @Header("Accept") accept: String = "application/vnd.github+json"
    ): GitHubUser

    @GET("user/repos")
    suspend fun getUserRepositories(
        @Header("Authorization") authorization: String,
        @Query("per_page") perPage: Int = 100,
        @Query("sort") sort: String = "updated"
    ): List<GitHubRepository>

    @POST("repos/{owner}/{repo}/actions/workflows/{workflow_id}/dispatches")
    suspend fun dispatchWorkflow(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("workflow_id") workflowId: String,
        @Header("Authorization") authorization: String,
        @Body request: GitHubDispatchRequest
    ): Response<Unit>

    @GET("repos/{owner}/{repo}/actions/runs")
    suspend fun getWorkflowRuns(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Header("Authorization") authorization: String,
        @Query("per_page") perPage: Int = 20,
        @Query("branch") branch: String? = null
    ): WorkflowRunsResponse

    @PUT("repos/{owner}/{repo}/contents/{path}")
    suspend fun uploadRepositoryFile(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("path", encoded = true) path: String,
        @Header("Authorization") authorization: String,
        @Body request: GitHubContentRequest
    ): GitHubContentResponse
}

interface OpenAiApi {
    @Headers("Content-Type: application/json")
    @POST("chat/completions")
    suspend fun createChatCompletion(
        @Header("Authorization") authorization: String,
        @Body request: OpenAiChatRequest
    ): OpenAiChatResponse
}

object RetrofitProvider {
    private const val GITHUB_BASE_URL = "https://api.github.com/"
    private const val OPENAI_BASE_URL = "https://api.openai.com/v1/"

    val github: GitHubApi by lazy {
        Retrofit.Builder()
            .baseUrl(GITHUB_BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(GitHubApi::class.java)
    }

    val openAi: OpenAiApi by lazy {
        Retrofit.Builder()
            .baseUrl(OPENAI_BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(OpenAiApi::class.java)
    }
}
