package com.smmfolomax.maxcodestudio.ui.ai

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.textview.MaterialTextView
import com.smmfolomax.maxcodestudio.data.local.MaxCodeDatabase
import com.smmfolomax.maxcodestudio.data.local.SecurePreferences
import com.smmfolomax.maxcodestudio.data.repository.AiAssistantRepository
import com.smmfolomax.maxcodestudio.databinding.ActivityAiAssistantBinding
import com.smmfolomax.maxcodestudio.domain.model.ChatMessageEntity
import kotlinx.coroutines.launch

class AiAssistantActivity : AppCompatActivity() {
    private lateinit var binding: ActivityAiAssistantBinding
    private lateinit var repository: AiAssistantRepository
    private lateinit var adapter: MessageAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAiAssistantBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val dao = MaxCodeDatabase.getInstance(applicationContext).chatMessageDao()
        repository = AiAssistantRepository(dao, SecurePreferences(applicationContext))
        adapter = MessageAdapter()
        binding.aiMessagesRecyclerView.layoutManager = LinearLayoutManager(this).apply {
            stackFromEnd = true
        }
        binding.aiMessagesRecyclerView.adapter = adapter
        binding.aiToolbar.setNavigationOnClickListener { finish() }
        binding.aiSendButton.setOnClickListener { sendMessage() }

        lifecycleScope.launch {
            repository.observeConversation().collect { messages ->
                adapter.submit(messages)
                if (messages.isNotEmpty()) binding.aiMessagesRecyclerView.scrollToPosition(messages.lastIndex)
            }
        }
    }

    private fun sendMessage() {
        val prompt = binding.aiMessageInput.text?.toString()?.trim().orEmpty()
        if (prompt.isBlank()) {
            binding.aiMessageInputLayout.error = "Enter a message"
            return
        }
        binding.aiMessageInputLayout.error = null
        binding.aiMessageInput.setText("")
        binding.aiResponseProgress.visibility = View.VISIBLE
        binding.aiSendButton.isEnabled = false
        lifecycleScope.launch {
            try {
                repository.sendMessage(prompt)
            } catch (exception: Exception) {
                Toast.makeText(
                    this@AiAssistantActivity,
                    exception.message ?: "AI request failed",
                    Toast.LENGTH_LONG
                ).show()
            } finally {
                binding.aiResponseProgress.visibility = View.GONE
                binding.aiSendButton.isEnabled = true
            }
        }
    }

    class MessageAdapter : RecyclerView.Adapter<MessageAdapter.MessageHolder>() {
        private val messages = mutableListOf<ChatMessageEntity>()

        fun submit(items: List<ChatMessageEntity>) {
            messages.clear()
            messages.addAll(items)
            notifyDataSetChanged()
        }

        override fun getItemCount(): Int = messages.size

        override fun onCreateViewHolder(parent: android.view.ViewGroup, viewType: Int): MessageHolder {
            val text = MaterialTextView(parent.context).apply {
                textSize = 15f
                setPadding(20, 14, 20, 14)
                layoutParams = RecyclerView.LayoutParams(
                    RecyclerView.LayoutParams.MATCH_PARENT,
                    RecyclerView.LayoutParams.WRAP_CONTENT
                )
            }
            return MessageHolder(text)
        }

        override fun onBindViewHolder(holder: MessageHolder, position: Int) {
            val message = messages[position]
            holder.text.text = "${message.role.uppercase()}\n\n${message.content}"
        }

        class MessageHolder(val text: MaterialTextView) : RecyclerView.ViewHolder(text)
    }
}
