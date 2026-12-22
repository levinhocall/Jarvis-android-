package com.jarvis.assistant.ui.chat

import android.os.Bundle
import com.jarvis.assistant.automation.agent.SerializedActionExecutor
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.jarvis.assistant.automation.command.LocalRequest
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.jarvis.assistant.JarvisApp
import com.jarvis.assistant.background.JarvisConversationService
import com.jarvis.assistant.databinding.FragmentChatBinding
import com.jarvis.assistant.ui.home.MainActivity
import com.jarvis.assistant.ui.home.MainViewModel
import kotlinx.coroutines.launch

class ChatFragment : Fragment() {

    private var approvalDialog: AlertDialog? = null
    private var approval: SearchApproval? = null

    private fun cancelApproval() {
        approval?.invalidate()
        approval = null
        approvalDialog?.dismiss()
        approvalDialog = null
    }

    private var local = true
    private var lastSubmission = -1000L
    private var _binding: FragmentChatBinding? = null
    private val binding get() = _binding!!
    private val viewModel: MainViewModel get() = (requireActivity() as MainActivity).viewModel

    private val chatAdapter = JarvisChatAdapter(
        onEditUserMessage = { text ->
            binding.etMessageInput.setText(text)
            binding.etMessageInput.setSelection(text.length)
            binding.etMessageInput.requestFocus()
        }
    )

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentChatBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        com.jarvis.assistant.util.ThemeManager.applyDynamicBackground(binding.root)

        // Setup Chat List
        binding.rvChatMessages.layoutManager = LinearLayoutManager(requireContext()).apply {
            stackFromEnd = true
        }
        binding.rvChatMessages.adapter = chatAdapter

        // Send Message
        binding.btnSendMessage.setOnClickListener {
            sendMessage()
        }

        // New Chat / Clear
        binding.btnChatNew.setOnClickListener {
            AlertDialog.Builder(requireContext())
                .setTitle("New Conversation")
                .setMessage("Start a new conversation and clear current history?")
                .setPositiveButton("New Chat") { _, _ ->
                    JarvisApp.instance.chatRepository.clearHistory()
                    _binding?.let { b ->
                        b.etMessageInput.text?.clear()
                        b.localReceipt.visibility = View.GONE
                    }
                }
                .setNegativeButton("Cancel", null)
                .show()
        }

        // Back / Menu
        binding.btnChatMenu.setOnClickListener {
            (activity as? MainActivity)?.selectTab(MainActivity.TAB_HOME)
        }

        binding.chipPersona.setOnClickListener {
            AlertDialog.Builder(requireContext()).setTitle("Local commands")
                .setMessage(LocalActions.HELP + "\n\nUse “YouTube pe Ghost Builds search karo” for results. Live sends text to the active Gemini session.")
                .setPositiveButton("OK", null).show()
        }
        binding.chipMode.setOnClickListener {
            local = !local
            binding.localReceipt.visibility = View.GONE
            renderMode()
        }
        binding.btnStopTask.setOnClickListener { cancelApproval(); showLocal(LocalRequest.Stop) }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                JarvisConversationService.connectionStatus.collect { renderMode() }
            }
        }
        renderMode()
        observeChatTurns()
    }

    private fun renderMode() {
        val b = _binding ?: return
        b.modeLabel.text = if (local) "Local" else "Live"
        b.tvChatSubtitle.text = when {
            local -> "On device"
            JarvisConversationService.connectionStatus.value == "LIVE" -> "Gemini Live"
            else -> "Live disconnected"
        }
        b.etMessageInput.hint = if (local) "Try status, time or help" else "Message Gemini Live"
        b.btnSendMessage.contentDescription = if (local) "Run local command" else "Send to Gemini Live"
    }

    private fun showLocal(request: LocalRequest) {
        val b = _binding ?: return
        b.localReceipt.text = LocalActions.run(requireActivity(), request)
        b.localReceipt.visibility = View.VISIBLE
    }

    private fun sendMessage() {
        val b = _binding ?: return
        val draft = b.etMessageInput.text?.toString().orEmpty()
        val text = draft.trim()
        if (text.isBlank()) return
        val request = LocalRequest.parse(text)
        if (request == LocalRequest.Stop) {
            showLocal(request)
            b.etMessageInput.text?.clear()
            return
        }
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastSubmission < 600L) return
        lastSubmission = now
        if (local) {
            if (request is LocalRequest.Search) {
                cancelApproval()
                val ticket = SearchApproval(draft, SerializedActionExecutor.generation(), now)
                approval = ticket
                val dialog = AlertDialog.Builder(requireContext()).setTitle("Search YouTube?")
                    .setMessage("Share this query with YouTube or your browser? Confirm within 30 seconds.\n\n" + request.topic)
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Search") { _, _ ->
                        if (_binding !== b || approval !== ticket) return@setPositiveButton
                        val visible = local && isResumed && !isHidden && b.root.isShown
                        if (ticket.consume(b.etMessageInput.text?.toString().orEmpty(),
                                SerializedActionExecutor.generation(), android.os.SystemClock.elapsedRealtime(), visible)) {
                            showLocal(request)
                        } else {
                            b.localReceipt.text = "Search expired. Review your draft and try again."
                            b.localReceipt.visibility = View.VISIBLE
                        }
                    }.create()
                dialog.setOnDismissListener {
                    ticket.invalidate()
                    if (approval === ticket) {
                        approvalDialog = null
                        approval = null
                    }
                }
                approvalDialog = dialog
                dialog.show()
            } else {
                showLocal(request)
            }
            return
        }
        if (JarvisConversationService.sendTextMessage(text)) {
            b.etMessageInput.text?.clear()
            b.localReceipt.visibility = View.GONE
        } else {
            b.localReceipt.text = "Draft kept. Start a Live session or switch to Local."
            b.localReceipt.visibility = View.VISIBLE
        }
    }

    private fun observeChatTurns() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.chatTurns.collect { turns ->
                    val target = _binding ?: return@collect
                    chatAdapter.submitList(turns) {
                        if (_binding === target && turns.isNotEmpty()) {
                            target.rvChatMessages.smoothScrollToPosition(turns.size - 1)
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (_binding != null) {
            com.jarvis.assistant.util.ThemeManager.applyDynamicBackground(binding.root)
        }
    }

    override fun onPause() {
        cancelApproval()
        super.onPause()
    }

    override fun onHiddenChanged(hidden: Boolean) {
        if (hidden) cancelApproval()
        super.onHiddenChanged(hidden)
        if (!hidden && _binding != null) {
            binding.root.visibility = View.VISIBLE
            com.jarvis.assistant.util.ThemeManager.applyDynamicBackground(binding.root)
        } else if (hidden && _binding != null) {
            binding.root.visibility = View.GONE
        }
    }

    override fun onDestroyView() {
        cancelApproval()
        _binding?.rvChatMessages?.adapter = null
        _binding = null
        super.onDestroyView()
    }
}
