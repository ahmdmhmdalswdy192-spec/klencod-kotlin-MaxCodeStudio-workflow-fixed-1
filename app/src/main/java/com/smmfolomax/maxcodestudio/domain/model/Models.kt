package com.smmfolomax.maxcodestudio.domain.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.google.gson.annotations.SerializedName

enum class ProjectTemplate {
    ANDROID_KOTLIN,
    ANDROID_JAVA,
    FLUTTER,
    REACT_NATIVE
}

enum class BuildStatus {
    QUEUED,
    IN_PROGRESS,
    SUCCESS,
    FAILURE,
    CANCELLED
}

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String = "",
    val template: ProjectTemplate,
    val repositoryOwner: String? = null,
    val repositoryName: String? = null,
    val repositoryUrl: String? = null,
    val defaultBranch: String = "main",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "builds")
data class BuildEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val workflowRunId: Long? = null,
    val status: BuildStatus = BuildStatus.QUEUED,
    val apkDownloadUrl: String? = null,
    val artifactName: String? = null,
    val commitSha: String? = null,
    val startedAt: Long? = null,
    val completedAt: Long? = null,
    val logUrl: String? = null,
    val message: String? = null
)

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey val id: String,
    val role: String,
    val content: String,
    val createdAt: Long = System.currentTimeMillis(),
    val model: String? = null
)

data class GitHubRepository(
    val id: Long,
    val name: String,
    @SerializedName("full_name") val fullName: String,
    @SerializedName("html_url") val htmlUrl: String,
    @SerializedName("default_branch") val defaultBranch: String = "main",
    @SerializedName("private") val isPrivate: Boolean = false
)

data class GitHubUser(
    val login: String,
    val id: Long,
    @SerializedName("avatar_url") val avatarUrl: String? = null
)

data class GitHubWorkflowRun(
    val id: Long,
    @SerializedName("name") val name: String? = null,
    @SerializedName("workflow_id") val workflowId: Long? = null,
    @SerializedName("head_branch") val headBranch: String? = null,
    @SerializedName("head_sha") val headSha: String? = null,
    @SerializedName("run_number") val runNumber: Int? = null,
    @SerializedName("status") val status: String,
    @SerializedName("conclusion") val conclusion: String? = null,
    @SerializedName("html_url") val htmlUrl: String,
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("updated_at") val updatedAt: String? = null
)

data class WorkflowRunsResponse(
    @SerializedName("total_count") val totalCount: Int,
    @SerializedName("workflow_runs") val workflowRuns: List<GitHubWorkflowRun>
)

data class GitHubDispatchRequest(
    @SerializedName("ref") val ref: String,
    @SerializedName("inputs") val inputs: Map<String, String> = emptyMap()
)

data class GitHubContentRequest(
    val message: String,
    val content: String,
    val branch: String? = null,
    val sha: String? = null
)

data class GitHubContentResponse(
    val content: GitHubContent? = null,
    val commit: GitHubCommit? = null
)

data class GitHubContent(
    val name: String,
    val path: String,
    val sha: String,
    @SerializedName("download_url") val downloadUrl: String? = null
)

data class GitHubCommit(
    val sha: String,
    val message: String? = null
)

data class OpenAiMessage(
    val role: String,
    val content: String
)

data class OpenAiChatRequest(
    val model: String,
    val messages: List<OpenAiMessage>,
    val temperature: Double = 0.7,
    @SerializedName("max_tokens") val maxTokens: Int = 2048,
    val stream: Boolean = false
)

data class OpenAiChatResponse(
    val id: String? = null,
    val choices: List<OpenAiChoice> = emptyList(),
    val model: String? = null,
    val usage: OpenAiUsage? = null
)

data class OpenAiChoice(
    val index: Int = 0,
    val message: OpenAiMessage? = null,
    @SerializedName("finish_reason") val finishReason: String? = null
)

data class OpenAiUsage(
    @SerializedName("prompt_tokens") val promptTokens: Int? = null,
    @SerializedName("completion_tokens") val completionTokens: Int? = null,
    @SerializedName("total_tokens") val totalTokens: Int? = null
)

data class ApiError(
    val message: String,
    val code: Int? = null
)
