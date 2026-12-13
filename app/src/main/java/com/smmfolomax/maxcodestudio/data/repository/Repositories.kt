package com.smmfolomax.maxcodestudio.data.repository

import android.util.Base64
import com.smmfolomax.maxcodestudio.data.local.BuildDao
import com.smmfolomax.maxcodestudio.data.local.ChatMessageDao
import com.smmfolomax.maxcodestudio.data.local.ProjectDao
import com.smmfolomax.maxcodestudio.data.local.SecurePreferences
import com.smmfolomax.maxcodestudio.data.remote.GitHubApi
import com.smmfolomax.maxcodestudio.data.remote.OpenAiApi
import com.smmfolomax.maxcodestudio.data.remote.RetrofitProvider
import com.smmfolomax.maxcodestudio.domain.model.BuildEntity
import com.smmfolomax.maxcodestudio.domain.model.BuildStatus
import com.smmfolomax.maxcodestudio.domain.model.ChatMessageEntity
import com.smmfolomax.maxcodestudio.domain.model.GitHubContentRequest
import com.smmfolomax.maxcodestudio.domain.model.GitHubDispatchRequest
import com.smmfolomax.maxcodestudio.domain.model.OpenAiChatRequest
import com.smmfolomax.maxcodestudio.domain.model.OpenAiMessage
import com.smmfolomax.maxcodestudio.domain.model.ProjectEntity
import com.smmfolomax.maxcodestudio.domain.model.ProjectTemplate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

class ProjectRepository(
    private val projectDao: ProjectDao,
    private val buildDao: BuildDao,
    private val securePreferences: SecurePreferences,
    private val githubApi: GitHubApi = RetrofitProvider.github
) {
    companion object {
        const val PREF_GITHUB_TOKEN = "github_token"
        const val DEFAULT_WORKFLOW_FILE = "build-android.yml"
    }

    fun observeProjects() = projectDao.observeProjects()
    fun observeAllBuilds() = buildDao.observeAllBuilds()
    fun observeBuilds(projectId: String) = buildDao.observeBuilds(projectId)

    suspend fun getProject(projectId: String): ProjectEntity? =
        withContext(Dispatchers.IO) { projectDao.getProject(projectId) }

    suspend fun createProject(
        name: String,
        description: String,
        template: ProjectTemplate,
        owner: String? = null,
        repositoryName: String? = null,
        repositoryUrl: String? = null,
        branch: String = "main"
    ): ProjectEntity = withContext(Dispatchers.IO) {
        require(name.isNotBlank()) { "Project name cannot be blank." }
        val now = System.currentTimeMillis()
        val project = ProjectEntity(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            description = description.trim(),
            template = template,
            repositoryOwner = owner,
            repositoryName = repositoryName,
            repositoryUrl = repositoryUrl,
            defaultBranch = branch.ifBlank { "main" },
            createdAt = now,
            updatedAt = now
        )
        projectDao.insertProject(project)
        project
    }

    suspend fun saveProject(project: ProjectEntity) = withContext(Dispatchers.IO) {
        projectDao.insertProject(project.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteProject(projectId: String) = withContext(Dispatchers.IO) {
        projectDao.deleteProject(projectId)
    }

    fun saveGitHubToken(token: String) {
        require(token.isNotBlank()) { "GitHub token cannot be blank." }
        securePreferences.putString(PREF_GITHUB_TOKEN, token.trim())
    }

    fun clearGitHubToken() = securePreferences.remove(PREF_GITHUB_TOKEN)

    fun hasGitHubToken(): Boolean = !securePreferences.getString(PREF_GITHUB_TOKEN).isNullOrBlank()

    suspend fun listGitHubRepositories() = withContext(Dispatchers.IO) {
        githubApi.getUserRepositories(authHeader(), perPage = 100)
    }

    suspend fun uploadTextFile(
        owner: String,
        repository: String,
        path: String,
        content: String,
        commitMessage: String,
        branch: String = "main",
        existingSha: String? = null
    ) = withContext(Dispatchers.IO) {
        require(owner.isNotBlank() && repository.isNotBlank() && path.isNotBlank())
        val encoded = Base64.encodeToString(content.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        githubApi.uploadRepositoryFile(
            owner = owner,
            repo = repository,
            path = path,
            authorization = authHeader(),
            request = GitHubContentRequest(
                message = commitMessage.ifBlank { "Add $path via MaxCode Studio" },
                content = encoded,
                branch = branch,
                sha = existingSha
            )
        )
    }

    suspend fun uploadFile(
        owner: String,
        repository: String,
        remotePath: String,
        file: File,
        commitMessage: String,
        branch: String = "main",
        existingSha: String? = null
    ) = withContext(Dispatchers.IO) {
        if (!file.exists() || !file.isFile || !file.canRead()) {
            throw IOException("The selected file does not exist or cannot be read.")
        }
        val encoded = Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
        githubApi.uploadRepositoryFile(
            owner = owner,
            repo = repository,
            path = remotePath,
            authorization = authHeader(),
            request = GitHubContentRequest(
                message = commitMessage.ifBlank { "Upload ${file.name} via MaxCode Studio" },
                content = encoded,
                branch = branch,
                sha = existingSha
            )
        )
    }

    suspend fun uploadTemplateFiles(
        owner: String,
        repository: String,
        template: ProjectTemplate,
        projectName: String,
        branch: String = "main"
    ): List<String> = withContext(Dispatchers.IO) {
        val files = templateFiles(template, projectName)
        files.forEach { (path, content) ->
            uploadTextFile(
                owner = owner,
                repository = repository,
                path = path,
                content = content,
                commitMessage = "Add ${template.name} starter file $path",
                branch = branch
            )
        }
        files.keys.toList()
    }

    suspend fun dispatchBuildWorkflow(
        owner: String,
        repository: String,
        workflowFile: String = DEFAULT_WORKFLOW_FILE,
        branch: String = "main",
        projectPath: String = "."
    ) = withContext(Dispatchers.IO) {
        val response = githubApi.dispatchWorkflow(
            owner = owner,
            repo = repository,
            workflowId = workflowFile,
            authorization = authHeader(),
            request = GitHubDispatchRequest(
                ref = branch,
                inputs = mapOf("project_path" to projectPath)
            )
        )
        if (!response.isSuccessful) {
            throw IOException("GitHub workflow dispatch failed with HTTP ${response.code()}.")
        }
    }

    suspend fun createBuildRecord(projectId: String): BuildEntity = withContext(Dispatchers.IO) {
        val build = BuildEntity(
            id = UUID.randomUUID().toString(),
            projectId = projectId,
            status = BuildStatus.QUEUED,
            startedAt = System.currentTimeMillis()
        )
        buildDao.insertBuild(build)
        build
    }

    suspend fun updateBuild(build: BuildEntity) = withContext(Dispatchers.IO) {
        buildDao.updateBuild(build)
    }

    private fun authHeader(): String {
        val token = securePreferences.getString(PREF_GITHUB_TOKEN)
            ?: throw IllegalStateException("Connect a GitHub token before using GitHub features.")
        if (token.isBlank()) throw IllegalStateException("Connect a GitHub token before using GitHub features.")
        return "Bearer $token"
    }

    private fun templateFiles(template: ProjectTemplate, projectName: String): Map<String, String> {
        val safeName = projectName.trim().replace(Regex("[^A-Za-z0-9_-]"), "")
            .ifBlank { "MaxCodeProject" }
        return when (template) {
            ProjectTemplate.ANDROID_KOTLIN -> mapOf(
                "README.md" to "# $projectName\n\nAndroid Kotlin starter generated by MaxCode Studio.\n",
                "settings.gradle" to "pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }\ndependencyResolutionManagement { repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS); repositories { google(); mavenCentral() } }\nrootProject.name = \"$safeName\"\ninclude ':app'\n",
                "build.gradle" to "plugins { id 'com.android.application' version '8.7.3' apply false; id 'org.jetbrains.kotlin.android' version '2.0.21' apply false }\n",
                "app/build.gradle" to "plugins { id 'com.android.application'; id 'org.jetbrains.kotlin.android' }\nandroid { namespace 'com.example.$safeName'; compileSdk 35; defaultConfig { applicationId 'com.example.$safeName'; minSdk 24; targetSdk 35; versionCode 1; versionName '1.0' } }\ndependencies { implementation 'androidx.core:core-ktx:1.15.0'; implementation 'com.google.android.material:material:1.12.0' }\n",
                "app/src/main/AndroidManifest.xml" to "<?xml version=\"1.0\" encoding=\"utf-8\"?><manifest xmlns:android=\"http://schemas.android.com/apk/res/android\"><application android:theme=\"@android:style/Theme.Material.NoActionBar\" android:label=\"$projectName\"><activity android:name=\".MainActivity\" android:exported=\"true\"><intent-filter><action android:name=\"android.intent.action.MAIN\"/><category android:name=\"android.intent.category.LAUNCHER\"/></intent-filter></activity></application></manifest>\n",
                "app/src/main/java/com/example/$safeName/MainActivity.kt" to "package com.example.$safeName\n\nimport android.app.Activity\nimport android.os.Bundle\nimport android.widget.TextView\n\nclass MainActivity : Activity() {\n    override fun onCreate(savedInstanceState: Bundle?) {\n        super.onCreate(savedInstanceState)\n        setContentView(TextView(this).apply { text = \"$projectName\"; textSize = 24f })\n    }\n}\n"
            )
            ProjectTemplate.ANDROID_JAVA -> mapOf(
                "README.md" to "# $projectName\n\nAndroid Java starter generated by MaxCode Studio.\n",
                "settings.gradle" to "pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }\ndependencyResolutionManagement { repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS); repositories { google(); mavenCentral() } }\nrootProject.name = \"$safeName\"\ninclude ':app'\n",
                "build.gradle" to "plugins { id 'com.android.application' version '8.7.3' apply false }\n",
                "app/build.gradle" to "plugins { id 'com.android.application' }\nandroid { namespace 'com.example.$safeName'; compileSdk 35; defaultConfig { applicationId 'com.example.$safeName'; minSdk 24; targetSdk 35; versionCode 1; versionName '1.0' } }\ndependencies { implementation 'androidx.appcompat:appcompat:1.7.0'; implementation 'com.google.android.material:material:1.12.0' }\n",
                "app/src/main/AndroidManifest.xml" to "<?xml version=\"1.0\" encoding=\"utf-8\"?><manifest xmlns:android=\"http://schemas.android.com/apk/res/android\"><application android:theme=\"@style/Theme.AppCompat.Light.NoActionBar\" android:label=\"$projectName\"><activity android:name=\".MainActivity\" android:exported=\"true\"><intent-filter><action android:name=\"android.intent.action.MAIN\"/><category android:name=\"android.intent.category.LAUNCHER\"/></intent-filter></activity></application></manifest>\n",
                "app/src/main/java/com/example/$safeName/MainActivity.java" to "package com.example.$safeName;\n\nimport android.app.Activity;\nimport android.os.Bundle;\nimport android.widget.TextView;\n\npublic class MainActivity extends Activity {\n    @Override\n    protected void onCreate(Bundle savedInstanceState) {\n        super.onCreate(savedInstanceState);\n        TextView label = new TextView(this);\n        label.setText(\"$projectName\");\n        label.setTextSize(24f);\n        setContentView(label);\n    }\n}\n"
            )
            ProjectTemplate.FLUTTER -> mapOf(
                "README.md" to "# $projectName\n\nFlutter starter generated by MaxCode Studio.\n",
                "pubspec.yaml" to "name: ${safeName.lowercase()}\ndescription: Flutter starter created with MaxCode Studio.\npublish_to: 'none'\nversion: 1.0.0+1\nenvironment:\n  sdk: '>=3.3.0 <4.0.0'\ndependencies:\n  flutter:\n    sdk: flutter\ndev_dependencies:\n  flutter_test:\n    sdk: flutter\nflutter:\n  uses-material-design: true\n",
                "lib/main.dart" to "import 'package:flutter/material.dart';\n\nvoid main() => runApp(const MaxCodeApp());\n\nclass MaxCodeApp extends StatelessWidget {\n  const MaxCodeApp({super.key});\n  @override\n  Widget build(BuildContext context) => MaterialApp(\n    title: '$projectName',\n    theme: ThemeData(colorScheme: ColorScheme.fromSeed(seedColor: Colors.indigo), useMaterial3: true),\n    home: Scaffold(appBar: AppBar(title: const Text('$projectName')), body: const Center(child: Text('Welcome to MaxCode Studio'))),\n  );\n}\n",
                "android/README.md" to "Run flutter create . in the checked-out project to generate platform scaffolding when Flutter SDK is available.\n"
            )
            ProjectTemplate.REACT_NATIVE -> mapOf(
                "README.md" to "# $projectName\n\nReact Native starter generated by MaxCode Studio.\n",
                "package.json" to "{\n  \"name\": \"${safeName.lowercase()}\",\n  \"version\": \"1.0.0\",\n  \"private\": true,\n  \"scripts\": {\"start\": \"react-native start\", \"android\": \"react-native run-android\"},\n  \"dependencies\": {\"react\": \"18.3.1\", \"react-native\": \"0.ystable\"},\n  \"devDependencies\": {}\n}\n",
                "index.js" to "import {AppRegistry} from 'react-native';\nimport App from './App';\nimport {name as appName} from './app.json';\nAppRegistry.registerComponent(appName, () => App);\n",
                "app.json" to "{ \"name\": \"$safeName\", \"displayName\": \"$projectName\" }\n",
                "App.js" to "import React from 'react';\nimport {SafeAreaView, Text, StyleSheet} from 'react-native';\nexport default function App() { return <SafeAreaView style={styles.container}><Text style={styles.title}>$projectName</Text><Text>Created with MaxCode Studio</Text></SafeAreaView>; }\nconst styles = StyleSheet.create({container:{flex:1,alignItems:'center',justifyContent:'center'},title:{fontSize:24,fontWeight:'bold'}});\n"
            )
        }
    }
}

class AiAssistantRepository(
    private val chatMessageDao: ChatMessageDao,
    private val securePreferences: SecurePreferences,
    private val openAiApi: OpenAiApi = RetrofitProvider.openAi
) {
    companion object {
    const val PREF_OPENAI_API_KEY = "openai_api_key"
    const val PREF_OPENAI_MODEL = "openai_model"
    const val DEFAULT_MODEL = "gpt-4o-mini"
    }

    fun observeConversation() = chatMessageDao.observeMessages()

    fun saveApiKey(apiKey: String) {
        require(apiKey.isNotBlank()) { "OpenAI API key cannot be blank." }
        securePreferences.putString(PREF_OPENAI_API_KEY, apiKey.trim())
    }

    fun clearApiKey() = securePreferences.remove(PREF_OPENAI_API_KEY)

    fun saveModel(model: String) {
        require(model.isNotBlank()) { "Model name cannot be blank." }
        securePreferences.putString(PREF_OPENAI_MODEL, model.trim())
    }

    fun getModel(): String = securePreferences.getString(PREF_OPENAI_MODEL, DEFAULT_MODEL) ?: DEFAULT_MODEL

    suspend fun sendMessage(
        userText: String,
        systemPrompt: String = "You are MaxCode Studio's helpful programming assistant. Provide accurate, secure, practical coding guidance."
    ): String = withContext(Dispatchers.IO) {
        require(userText.isNotBlank()) { "Message cannot be blank." }
        val apiKey = securePreferences.getString(PREF_OPENAI_API_KEY)
            ?: throw IllegalStateException("Set an OpenAI API key in settings first.")
        if (apiKey.isBlank()) throw IllegalStateException("Set an OpenAI API key in settings first.")

        val userMessage = ChatMessageEntity(
            id = java.util.UUID.randomUUID().toString(),
            role = "user",
            content = userText.trim()
        )
        chatMessageDao.insertMessage(userMessage)

        val history = chatMessageDao.observeMessages()
        val requestMessages = mutableListOf(OpenAiMessage(role = "system", content = systemPrompt))
        requestMessages.add(OpenAiMessage(role = "user", content = userText.trim()))

        val response = openAiApi.createChatCompletion(
            authorization = "Bearer $apiKey",
            request = OpenAiChatRequest(
                model = getModel(),
                messages = requestMessages,
                temperature = 0.7,
                maxTokens = 2048,
                stream = false
            )
        )
        val answer = response.choices.firstOrNull()?.message?.content
            ?: throw IOException("OpenAI returned an empty completion.")
        chatMessageDao.insertMessage(
            ChatMessageEntity(
                id = java.util.UUID.randomUUID().toString(),
                role = "assistant",
                content = answer,
                model = response.model ?: getModel()
            )
        )
        answer
    }

    suspend fun clearConversation() = withContext(Dispatchers.IO) {
        chatMessageDao.clearMessages()
    }
}
