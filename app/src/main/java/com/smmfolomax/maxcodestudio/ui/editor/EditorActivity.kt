package com.smmfolomax.maxcodestudio.ui.editor

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.smmfolomax.maxcodestudio.data.local.MaxCodeDatabase
import com.smmfolomax.maxcodestudio.data.local.SecurePreferences
import com.smmfolomax.maxcodestudio.data.repository.ProjectRepository
import com.smmfolomax.maxcodestudio.databinding.ActivityEditorBinding
import com.smmfolomax.maxcodestudio.domain.model.ProjectEntity
import com.smmfolomax.maxcodestudio.domain.model.ProjectTemplate
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException

class EditorActivity : AppCompatActivity() {
    companion object {
        const val EXTRA_PROJECT_ID = "project_id"
        const val EXTRA_PROJECT_NAME = "project_name"
        const val EXTRA_TEMPLATE = "project_template"
        const val EXTRA_FILE_PATH = "file_path"
    }

    private lateinit var binding: ActivityEditorBinding
    private lateinit var repository: ProjectRepository
    private var currentProject: ProjectEntity? = null
    private var currentFile: File? = null
    private val openTabs = mutableListOf<File>()
    private var activeTabIndex = -1

    private val openFileLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let { loadUriIntoEditor(it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityEditorBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val db = MaxCodeDatabase.getInstance(applicationContext)
        repository = ProjectRepository(db.projectDao(), db.buildDao(), SecurePreferences(applicationContext))
        binding.editorToolbar.setNavigationOnClickListener { finish() }
        binding.editorToolbar.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                android.R.id.home -> { finish(); true }
                else -> false
            }
        }

        binding.editorSaveButton.setOnClickListener { saveCurrentFile() }
        binding.editorUploadButton.setOnClickListener { uploadCurrentFile() }
        binding.editorBuildButton.setOnClickListener { dispatchBuild() }

        val projectId = intent.getStringExtra(EXTRA_PROJECT_ID)
        val projectName = intent.getStringExtra(EXTRA_PROJECT_NAME) ?: "Untitled"
        lifecycleScope.launch {
            currentProject = projectId?.let { repository.getProject(it) }
            val project = currentProject
            binding.editorToolbar.title = project?.name ?: projectName
            val requestedPath = intent.getStringExtra(EXTRA_FILE_PATH)
            if (!requestedPath.isNullOrBlank()) {
                openProjectFile(File(requestedPath))
            } else if (project != null) {
                val initial = starterFileFor(project.template)
                openProjectFile(initial)
            } else {
                binding.editorFilePathText.text = "No project selected — use Open file"
                binding.editorCodeInput.setText("")
            }
        }
    }

    private fun projectWorkspace(): File {
        val id = currentProject?.id ?: intent.getStringExtra(EXTRA_PROJECT_ID) ?: "standalone"
        return File(filesDir, "workspace/$id").apply { mkdirs() }
    }

    private fun starterFileFor(template: ProjectTemplate): File {
        val workspace = projectWorkspace()
        val relative = when (template) {
            ProjectTemplate.ANDROID_KOTLIN -> "MainActivity.kt"
            ProjectTemplate.ANDROID_JAVA -> "MainActivity.java"
            ProjectTemplate.FLUTTER -> "main.dart"
            ProjectTemplate.REACT_NATIVE -> "App.js"
        }
        return File(workspace, relative).also { file ->
            if (!file.exists()) {
                file.parentFile?.mkdirs()
                file.writeText(starterSource(template, currentProject?.name ?: "New Project"))
            }
        }
    }

    private fun starterSource(template: ProjectTemplate, name: String): String = when (template) {
        ProjectTemplate.ANDROID_KOTLIN -> "package generated\n\nimport android.app.Activity\nimport android.os.Bundle\nimport android.widget.TextView\n\nclass MainActivity : Activity() {\n    override fun onCreate(savedInstanceState: Bundle?) {\n        super.onCreate(savedInstanceState)\n        setContentView(TextView(this).apply { text = \"$name\" })\n    }\n}\n"
        ProjectTemplate.ANDROID_JAVA -> "package generated;\n\nimport android.app.Activity;\nimport android.os.Bundle;\nimport android.widget.TextView;\n\npublic class MainActivity extends Activity {\n    @Override public void onCreate(Bundle savedInstanceState) {\n        super.onCreate(savedInstanceState);\n        TextView view = new TextView(this);\n        view.setText(\"$name\");\n        setContentView(view);\n    }\n}\n"
        ProjectTemplate.FLUTTER -> "import 'package:flutter/material.dart';\n\nvoid main() => runApp(const MaterialApp(home: Scaffold(body: Center(child: Text('$name')))));\n"
        ProjectTemplate.REACT_NATIVE -> "import React from 'react';\nimport {Text, View} from 'react-native';\nexport default function App() { return <View><Text>$name</Text></View>; }\n"
    }

    private fun openProjectFile(file: File) {
        try {
            val canonical = file.canonicalFile
            if (!canonical.exists()) {
                canonical.parentFile?.mkdirs()
                canonical.createNewFile()
            }
            currentFile = canonical
            if (canonical !in openTabs) openTabs.add(canonical)
            activeTabIndex = openTabs.indexOf(canonical)
            binding.editorFilePathText.text = canonical.absolutePath
            binding.editorCodeInput.setText(canonical.readText())
        } catch (exception: IOException) {
            Toast.makeText(this, exception.message ?: "Unable to open file", Toast.LENGTH_LONG).show()
        }
    }

    private fun saveCurrentFile() {
        val file = currentFile
        if (file == null) {
            openFileLauncher.launch(arrayOf("*/*"))
            return
        }
        try {
            file.parentFile?.mkdirs()
            file.writeText(binding.editorCodeInput.text?.toString().orEmpty())
            Toast.makeText(this, "Saved ${file.name}", Toast.LENGTH_SHORT).show()
        } catch (exception: IOException) {
            Toast.makeText(this, exception.message ?: "Unable to save file", Toast.LENGTH_LONG).show()
        }
    }

    private fun loadUriIntoEditor(uri: Uri) {
        try {
            val text = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: throw IOException("Cannot read selected document.")
            val name = queryDisplayName(uri) ?: "opened_file.txt"
            val local = File(projectWorkspace(), "imports/$name")
            local.parentFile?.mkdirs()
            local.writeText(text)
            openProjectFile(local)
        } catch (exception: Exception) {
            Toast.makeText(this, exception.message ?: "Unable to import file", Toast.LENGTH_LONG).show()
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (index >= 0) return cursor.getString(index)
                }
            }
        return null
    }

    private fun uploadCurrentFile() {
        val project = currentProject
        val file = currentFile
        if (project?.repositoryOwner.isNullOrBlank() || project?.repositoryName.isNullOrBlank()) {
            Toast.makeText(this, "Set GitHub owner and repository for this project first.", Toast.LENGTH_LONG).show()
            return
        }
        if (file == null) {
            Toast.makeText(this, "Open a file first.", Toast.LENGTH_SHORT).show()
            return
        }
        lifecycleScope.launch {
            try {
                saveCurrentFile()
                repository.uploadFile(
                    owner = project!!.repositoryOwner!!,
                    repository = project.repositoryName!!,
                    remotePath = file.name,
                    file = file,
                    commitMessage = "Update ${file.name} from MaxCode Studio",
                    branch = project.defaultBranch
                )
                Toast.makeText(this@EditorActivity, "File uploaded to GitHub", Toast.LENGTH_LONG).show()
            } catch (exception: Exception) {
                Toast.makeText(this@EditorActivity, exception.message ?: "Upload failed", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun dispatchBuild() {
        val project = currentProject
        if (project?.repositoryOwner.isNullOrBlank() || project?.repositoryName.isNullOrBlank()) {
            Toast.makeText(this, "Configure a GitHub repository before starting a cloud build.", Toast.LENGTH_LONG).show()
            return
        }
        lifecycleScope.launch {
            try {
                saveCurrentFile()
                repository.dispatchBuildWorkflow(
                    owner = project!!.repositoryOwner!!,
                    repository = project.repositoryName!!,
                    branch = project.defaultBranch
                )
                repository.createBuildRecord(project.id)
                Toast.makeText(this@EditorActivity, "GitHub Actions workflow dispatched", Toast.LENGTH_LONG).show()
            } catch (exception: Exception) {
                Toast.makeText(this@EditorActivity, exception.message ?: "Build dispatch failed", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun switchTab(index: Int) {
        if (index !in openTabs.indices) return
        saveCurrentFile()
        openProjectFile(openTabs[index])
    }
}
