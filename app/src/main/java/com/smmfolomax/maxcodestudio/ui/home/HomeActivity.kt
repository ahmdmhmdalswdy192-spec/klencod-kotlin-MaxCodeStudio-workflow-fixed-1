package com.smmfolomax.maxcodestudio.ui.home

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.smmfolomax.maxcodestudio.databinding.ActivityHomeBinding
import com.smmfolomax.maxcodestudio.ui.ai.AiAssistantActivity
import com.smmfolomax.maxcodestudio.ui.builds.BuildsActivity
import com.smmfolomax.maxcodestudio.ui.projects.CreateProjectActivity
import com.smmfolomax.maxcodestudio.ui.settings.SettingsActivity

class HomeActivity : AppCompatActivity() {
    private lateinit var binding: ActivityHomeBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityHomeBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.homeToolbar.setNavigationOnClickListener { finish() }
        binding.homeCreateProjectButton.setOnClickListener {
            startActivity(Intent(this, CreateProjectActivity::class.java))
        }
        binding.homeCreateProjectCard.setOnClickListener {
            startActivity(Intent(this, CreateProjectActivity::class.java))
        }
        binding.homeProjectsButton.setOnClickListener {
            startActivity(Intent(this, CreateProjectActivity::class.java))
        }
        binding.homeBuildsButton.setOnClickListener {
            startActivity(Intent(this, BuildsActivity::class.java))
        }
        binding.homeAiButton.setOnClickListener {
            startActivity(Intent(this, AiAssistantActivity::class.java))
        }
        binding.homeSettingsButton.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
    }
}
