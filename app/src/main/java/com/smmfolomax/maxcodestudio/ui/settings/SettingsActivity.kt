package com.smmfolomax.maxcodestudio.ui.settings

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.smmfolomax.maxcodestudio.data.local.SecurePreferences
import com.smmfolomax.maxcodestudio.data.repository.AiAssistantRepository
import com.smmfolomax.maxcodestudio.data.repository.ProjectRepository
import com.smmfolomax.maxcodestudio.databinding.ActivitySettingsBinding

class SettingsActivity : AppCompatActivity() {
    private lateinit var binding: ActivitySettingsBinding
    private lateinit var securePreferences: SecurePreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        securePreferences = SecurePreferences(applicationContext)
        binding.settingsToolbar.setNavigationOnClickListener { finish() }

        binding.settingsOpenAiModelInput.setText(
            securePreferences.getString(AiAssistantRepository.PREF_OPENAI_MODEL, AiAssistantRepository.DEFAULT_MODEL)
        )

        binding.settingsSaveGitHubButton.setOnClickListener {
            val token = binding.settingsGitHubTokenInput.text?.toString()?.trim().orEmpty()
            if (token.isBlank()) {
                binding.settingsGitHubTokenLayout.error = "Enter a GitHub token"
                return@setOnClickListener
            }
            binding.settingsGitHubTokenLayout.error = null
            securePreferences.putString(ProjectRepository.PREF_GITHUB_TOKEN, token)
            binding.settingsGitHubTokenInput.setText("")
            Toast.makeText(this, "GitHub token saved securely", Toast.LENGTH_SHORT).show()
        }

        binding.settingsDisconnectGitHubButton.setOnClickListener {
            securePreferences.remove(ProjectRepository.PREF_GITHUB_TOKEN)
            binding.settingsGitHubTokenInput.setText("")
            Toast.makeText(this, "GitHub disconnected", Toast.LENGTH_SHORT).show()
        }

        binding.settingsSaveOpenAiButton.setOnClickListener {
            val key = binding.settingsOpenAiKeyInput.text?.toString()?.trim().orEmpty()
            val model = binding.settingsOpenAiModelInput.text?.toString()?.trim().orEmpty()
            if (key.isBlank()) {
                binding.settingsOpenAiKeyLayout.error = "Enter an OpenAI API key"
                return@setOnClickListener
            }
            if (model.isBlank()) {
                binding.settingsOpenAiModelLayout.error = "Enter a model name"
                return@setOnClickListener
            }
            binding.settingsOpenAiKeyLayout.error = null
            binding.settingsOpenAiModelLayout.error = null
            securePreferences.putString(AiAssistantRepository.PREF_OPENAI_API_KEY, key)
            securePreferences.putString(AiAssistantRepository.PREF_OPENAI_MODEL, model)
            binding.settingsOpenAiKeyInput.setText("")
            Toast.makeText(this, "OpenAI settings saved securely", Toast.LENGTH_SHORT).show()
        }

        binding.settingsClearOpenAiButton.setOnClickListener {
            securePreferences.remove(AiAssistantRepository.PREF_OPENAI_API_KEY)
            binding.settingsOpenAiKeyInput.setText("")
            Toast.makeText(this, "OpenAI key removed", Toast.LENGTH_SHORT).show()
        }
    }
}
