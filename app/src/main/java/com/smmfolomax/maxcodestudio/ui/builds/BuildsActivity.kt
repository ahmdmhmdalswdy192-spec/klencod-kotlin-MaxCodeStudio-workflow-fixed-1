package com.smmfolomax.maxcodestudio.ui.builds

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.textview.MaterialTextView
import com.smmfolomax.maxcodestudio.data.local.MaxCodeDatabase
import com.smmfolomax.maxcodestudio.data.local.SecurePreferences
import com.smmfolomax.maxcodestudio.data.repository.ProjectRepository
import com.smmfolomax.maxcodestudio.databinding.ActivityBuildsBinding
import com.smmfolomax.maxcodestudio.domain.model.BuildEntity
import com.smmfolomax.maxcodestudio.util.ApkInstaller
import kotlinx.coroutines.launch
import java.io.File

class BuildsActivity : AppCompatActivity() {
    private lateinit var binding: ActivityBuildsBinding
    private lateinit var repository: ProjectRepository
    private val apkFiles = mutableListOf<File>()
    private lateinit var adapter: BuildLibraryAdapter

    private val selectApkLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let { selected ->
            try {
                val name = queryName(selected) ?: "downloaded.apk"
                val target = File(getExternalFilesDir("apks") ?: filesDir, name)
                target.parentFile?.mkdirs()
                contentResolver.openInputStream(selected)?.use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                } ?: throw IllegalStateException("Unable to read selected APK.")
                refreshApkLibrary()
                Toast.makeText(this, "APK added to library", Toast.LENGTH_SHORT).show()
            } catch (exception: Exception) {
                Toast.makeText(this, exception.message ?: "Could not import APK", Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityBuildsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val db = MaxCodeDatabase.getInstance(applicationContext)
        repository = ProjectRepository(db.projectDao(), db.buildDao(), SecurePreferences(applicationContext))
        adapter = BuildLibraryAdapter(
            onInstall = { file -> runCatching { ApkInstaller.installApk(this, file) }.onFailure { showError(it) } },
            onShare = { file -> runCatching { ApkInstaller.shareApk(this, file) }.onFailure { showError(it) } }
        )
        binding.buildsRecyclerView.layoutManager = LinearLayoutManager(this)
        binding.buildsRecyclerView.adapter = adapter
        binding.buildsToolbar.setNavigationOnClickListener { finish() }
        binding.buildsRefreshButton.setOnClickListener {
            refreshApkLibrary()
            loadBuildHistory()
        }
        binding.buildProjectFilterLayout.visibility = View.GONE
        refreshApkLibrary()
        loadBuildHistory()
    }

    private fun refreshApkLibrary() {
        apkFiles.clear()
        val roots = listOfNotNull(getExternalFilesDir("apks"), File(filesDir, "apks"))
        roots.forEach { root ->
            if (root.exists()) root.walkTopDown().filter { it.isFile && it.extension.equals("apk", true) }.forEach {
                if (it !in apkFiles) apkFiles.add(it)
            }
        }
        adapter.submitApks(apkFiles.toList())
        binding.buildsEmptyText.visibility = if (apkFiles.isEmpty()) View.VISIBLE else View.GONE
        binding.buildsEmptyText.text = if (apkFiles.isEmpty()) "No APK files found. Import one or download a build artifact." else ""
    }

    private fun loadBuildHistory() {
        lifecycleScope.launch {
            repository.observeAllBuilds().collect { records ->
                adapter.submitBuilds(records)
            }
        }
    }

    private fun queryName(uri: Uri): String? {
        contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val column = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (column >= 0) return cursor.getString(column)
                }
            }
        return null
    }

    private fun showError(throwable: Throwable) {
        Toast.makeText(this, throwable.message ?: "Action failed", Toast.LENGTH_LONG).show()
    }

    class BuildLibraryAdapter(
        private val onInstall: (File) -> Unit,
        private val onShare: (File) -> Unit
    ) : RecyclerView.Adapter<BuildLibraryAdapter.ItemViewHolder>() {
        private val apkItems = mutableListOf<File>()
        private val buildItems = mutableListOf<BuildEntity>()

        fun submitApks(items: List<File>) {
            apkItems.clear()
            apkItems.addAll(items)
            notifyDataSetChanged()
        }

        fun submitBuilds(items: List<BuildEntity>) {
            buildItems.clear()
            buildItems.addAll(items)
            notifyDataSetChanged()
        }

        override fun getItemCount(): Int = apkItems.size

        override fun onCreateViewHolder(parent: android.view.ViewGroup, viewType: Int): ItemViewHolder {
            val card = MaterialCardView(parent.context).apply {
                radius = 18f
                useCompatPadding = true
                layoutParams = RecyclerView.LayoutParams(
                    RecyclerView.LayoutParams.MATCH_PARENT,
                    RecyclerView.LayoutParams.WRAP_CONTENT
                )
            }
            val container = android.widget.LinearLayout(parent.context).apply {
                orientation = android.widget.LinearLayout.VERTICAL
                setPadding(24, 18, 24, 18)
            }
            val title = MaterialTextView(parent.context).apply { textSize = 17f }
            val path = MaterialTextView(parent.context).apply { textSize = 12f }
            val actions = android.widget.LinearLayout(parent.context).apply {
                orientation = android.widget.LinearLayout.HORIZONTAL
            }
            val install = MaterialButton(parent.context).apply { text = "Install" }
            val share = MaterialButton(parent.context).apply { text = "Share" }
            actions.addView(install, android.widget.LinearLayout.LayoutParams(0, -2, 1f))
            actions.addView(share, android.widget.LinearLayout.LayoutParams(0, -2, 1f))
            container.addView(title)
            container.addView(path)
            container.addView(actions)
            card.addView(container)
            return ItemViewHolder(card, title, path, install, share)
        }

        override fun onBindViewHolder(holder: ItemViewHolder, position: Int) {
            val file = apkItems[position]
            holder.title.text = file.name
            holder.path.text = file.absolutePath
            holder.install.setOnClickListener { onInstall(file) }
            holder.share.setOnClickListener { onShare(file) }
        }

        class ItemViewHolder(
            itemView: View,
            val title: MaterialTextView,
            val path: MaterialTextView,
            val install: MaterialButton,
            val share: MaterialButton
        ) : RecyclerView.ViewHolder(itemView)
    }
}
