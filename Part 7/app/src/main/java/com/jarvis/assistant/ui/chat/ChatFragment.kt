package com.jarvis.assistant.ui.chat

import android.os.Bundle
import com.jarvis.assistant.automation.accessibility.JarvisAccessibilityService
import kotlinx.coroutines.flow.first
import android.net.Uri
import android.view.WindowManager
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.jarvis.assistant.vision.SharedImageReader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.withTimeoutOrNull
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

    private var handoffJob: Job? = null
    private var imageDialog: AlertDialog? = null
    private var imageJob: Job? = null
    private var chosenImage: Uri? = null
    private val picker = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && local && !isHidden && _binding != null) {
            chosenImage = uri
            if (isResumed) reviewImage()
        }
    }

    private fun clearImage() {
        chosenImage = null
        imageJob?.cancel()
        imageJob = null
        imageDialog?.dismiss()
        imageDialog = null
        _binding?.let { b ->
            b.btnReadImage.isEnabled = true
            if (b.localReceipt.text == "Reading image on this phone…") b.localReceipt.visibility = View.GONE
        }
    }

    private fun reviewImage() {
        val image = chosenImage ?: return
        chosenImage = null
        if (!local || isHidden || _binding == null) return
        imageDialog = AlertDialog.Builder(requireContext())
            .setTitle("Read text on this phone")
            .setMessage("Choose the main language. Use a JPG, PNG or WebP up to 12 MB. The preview stays separate from chat. Avoid private images.")
            .setPositiveButton("English") { _, _ -> scan(image, false) }
            .setNeutralButton("हिन्दी") { _, _ -> scan(image, true) }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun scan(uri: Uri, hindi: Boolean) {
        val b = _binding ?: return
        if (!isResumed || isHidden || !local || imageJob?.isActive == true) return
        val resolver = requireContext().applicationContext.contentResolver
        val generation = SerializedActionExecutor.generation()
        b.btnReadImage.isEnabled = false
        b.localReceipt.visibility = View.VISIBLE
        b.localReceipt.text = "Reading image on this phone…"
        imageJob = viewLifecycleOwner.lifecycleScope.launch {
            val result = try {
                withTimeoutOrNull(30000L) { SharedImageReader.read(resolver, uri, hindi) }
                    ?: "Scan timed out. Try a smaller crop."
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                "Could not read this image. Choose a JPG, PNG or WebP up to 12 MB."
            } finally {
                if (_binding === b) {
                    b.btnReadImage.isEnabled = true
                    b.localReceipt.visibility = View.GONE
                }
            }
            if (_binding !== b || !isResumed || isHidden || !local ||
                SerializedActionExecutor.generation() != generation) return@launch
            val dialog = AlertDialog.Builder(requireContext())
                .setTitle("On-device preview")
                .setMessage(result)
                .setPositiveButton("Close", null)
                .create()
            dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            imageDialog = dialog
            dialog.setOnDismissListener { if (imageDialog === dialog) imageDialog = null }
            dialog.show()
        }
    }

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
                    handoffJob?.cancel()
                    clearImage()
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
        binding.btnReadImage.setOnClickListener {
            handoffJob?.cancel()
            if (local && isResumed && !isHidden) {
                try {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                } catch (_: android.content.ActivityNotFoundException) {
                    binding.localReceipt.visibility = View.VISIBLE
                    binding.localReceipt.text = "No image picker available."
                }
            }
        }
        binding.chipMode.setOnClickListener {
            handoffJob?.cancel()
            clearImage()
            local = !local
            binding.localReceipt.visibility = View.GONE
            renderMode()
        }
        binding.btnStopTask.setOnClickListener { cancelApproval(); clearImage(); showLocal(LocalRequest.Stop) }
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
        b.btnReadImage.visibility = if (local) View.VISIBLE else View.GONE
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
        handoffJob?.cancel()
        val previous = JarvisAccessibilityService.uiChanges.value.revision
        val generation = SerializedActionExecutor.generation()
        val started = android.os.SystemClock.elapsedRealtime()
        val connection = JarvisAccessibilityService.instance
        var pending: SettingsHandoff? = null
        val initial = LocalActions.run(requireActivity(), request) { owner, label ->
            if (connection != null) pending = SettingsHandoff(owner, label, previous, generation, started)
        }
        b.localReceipt.visibility = View.VISIBLE
        val check = pending
        if (check == null) {
            b.localReceipt.text = initial
            return
        }
        b.localReceipt.text = check.receipt(SettingsHandoff.Result.WAIT)
        // Wait only for a short-lived package event. Never read settings, screen text or controls.
        handoffJob = viewLifecycleOwner.lifecycleScope.launch {
            fun valid() = connection === JarvisAccessibilityService.instance &&
                generation == SerializedActionExecutor.generation()
            var result = SettingsHandoff.Result.WAIT
            val remaining = (SettingsHandoff.TIMEOUT - (android.os.SystemClock.elapsedRealtime() - started))
                .coerceAtLeast(0L)
            val observed = withTimeoutOrNull(remaining) {
                JarvisAccessibilityService.uiChanges.first { event ->
                    result = check.evaluate(valid(), SerializedActionExecutor.generation(),
                        android.os.SystemClock.elapsedRealtime(), event.revision, event.packageName,
                        event.eventType == android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED)
                    result != SettingsHandoff.Result.WAIT
                }
            }
            if (_binding === b && local) {
                b.localReceipt.text = check.receipt(when {
                    !valid() -> SettingsHandoff.Result.INVALIDATED
                    observed == null -> SettingsHandoff.Result.EXPIRED
                    else -> result
                })
            }
        }
    }

    private fun sendMessage() {
        val b = _binding ?: return
        val draft = b.etMessageInput.text?.toString().orEmpty()
        val text = draft.trim()
        if (text.isBlank()) return
        val request = LocalRequest.parse(text)
        if (request == LocalRequest.Stop) {
            clearImage()
            showLocal(request)
            b.etMessageInput.text?.clear()
            return
        }
        val now = android.os.SystemClock.elapsedRealtime()
        if (imageJob?.isActive == true || now - lastSubmission < 600L) return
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
        reviewImage()
        if (_binding != null) {
            com.jarvis.assistant.util.ThemeManager.applyDynamicBackground(binding.root)
        }
    }

    override fun onPause() {
        cancelApproval()
        clearImage()
        super.onPause()
    }

    override fun onHiddenChanged(hidden: Boolean) {
        if (hidden) {
            handoffJob?.cancel()
            clearImage()
            cancelApproval()
        }
        super.onHiddenChanged(hidden)
        if (!hidden && _binding != null) {
            binding.root.visibility = View.VISIBLE
            com.jarvis.assistant.util.ThemeManager.applyDynamicBackground(binding.root)
        } else if (hidden && _binding != null) {
            binding.root.visibility = View.GONE
        }
    }

    override fun onDestroyView() {
        handoffJob?.cancel()
        handoffJob = null
        clearImage()
        cancelApproval()
        _binding?.rvChatMessages?.adapter = null
        _binding = null
        super.onDestroyView()
    }
}
