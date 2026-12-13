package com.smmfolomax.maxcodestudio.ui.projects

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.smmfolomax.maxcodestudio.data.local.MaxCodeDatabase
import com.smmfolomax.maxcodestudio.data.local.SecurePreferences
import com.smmfolomax.maxcodestudio.data.repository.ProjectRepository
import com.smmfolomax.maxcodestudio.databinding.ActivityCreateProjectBinding
import com.smmfolomax.maxcodestudio.domain.model.ProjectTemplate
import com.smmfolomax.maxcodestudio.ui.editor.EditorActivity
import kotlinx.coroutines.launch

class CreateProjectActivity : AppCompatActivity() {
    private lateinit var binding: ActivityCreateProjectBinding
    private lateinit var repository: ProjectRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCreateProjectBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val database = MaxCodeDatabase.getInstance(applicationContext)
        repository = ProjectRepository(
            projectDao = database.projectDao(),
            buildDao = database.buildDao(),
            securePreferences = SecurePreferences(applicationContext)
        )

        binding.createProjectToolbar.setNavigationOnClickListener { finish() }
        binding.createProjectSubmitButton.setOnClickListener { createProject() }
    }

    private fun createProject() {
        val name = binding.projectNameInput.text?.toString()?.trim().orEmpty()
        if (name.isBlank()) {
            binding.projectNameLayout.error = "Enter a project name"
            binding.projectNameInput.requestFocus()
            return
        }
        binding.projectNameLayout.error = null

        val template = when (binding.projectTemplateGroup.checkedRadioButtonId) {
            binding.templateJavaRadio.id -> ProjectTemplate.ANDROID_JAVA
            binding.templateFlutterRadio.id -> ProjectTemplate.FLUTTER
            binding.templateReactNativeRadio.id -> ProjectTemplate.REACT_NATIVE
            else -> ProjectTemplate.ANDROID_KOTLIN
        }
        val owner = binding.githubOwnerInput.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }
        val repo = binding.githubRepositoryInput.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }
        val branch = binding.githubBranchInput.text?.toString()?.trim().orEmpty().ifBlank { "main" }

        lifecycleScope.launch {
            try {
                val project = repository.createProject(
                    name = name,
                    description = binding.projectDescriptionInput.text?.toString().orEmpty(),
                    template = template,
                    owner = owner,
                    repositoryName = repo,
                    repositoryUrl = if (owner != null && repo != null) "https://github.com/$owner/$repo" else null,
                    branch = branch
                )
                Toast.makeText(this@CreateProjectActivity, "Project created", Toast.LENGTH_SHORT).show()
                startActivity(Intent(this@CreateProjectActivity, EditorActivity::class.java).apply {
                    putExtra(EditorActivity.EXTRA_PROJECT_ID, project.id)
                    putExtra(EditorActivity.EXTRA_PROJECT_NAME, project.name)
                    putExtra(EditorActivity.EXTRA_TEMPLATE, project.template.name)
                })
                finish()
            } catch (exception: Exception) {
                Toast.makeText(
                    this@CreateProjectActivity,
                    exception.message ?: "Could not create project",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }
}
