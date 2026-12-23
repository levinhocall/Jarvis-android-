package com.jarvis.assistant.ui.chat

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import androidx.core.os.bundleOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import androidx.appcompat.app.AlertDialog
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.jarvis.assistant.JarvisApp
import com.jarvis.assistant.databinding.SheetChatHistoryBinding

class ChatHistoryBottomSheet : BottomSheetDialogFragment() {

    private var _binding: SheetChatHistoryBinding? = null
    private val binding get() = _binding!!
    private val adapter = ChatAdapter(
        onUserMessageSelected = { turn ->
            ChatHistorySelection.editableDraft(turn.userTranscript)?.let { draft ->
                parentFragmentManager.setFragmentResult(
                    REQUEST_EDIT_DRAFT,
                    bundleOf(RESULT_DRAFT to draft)
                )
                dismiss()
            }
        },
        onTurnDelete = ::confirmDelete
    )

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = SheetChatHistoryBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.rvChatHistory.layoutManager = LinearLayoutManager(requireContext()).apply {
            stackFromEnd = true
        }
        binding.rvChatHistory.adapter = adapter

        val chatRepo = JarvisApp.instance.chatRepository
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                chatRepo.turns.collect(::updateList)
            }
        }

        binding.btnClearHistory.setOnClickListener {
            AlertDialog.Builder(requireContext())
                .setTitle("Clear History")
                .setMessage("Are you sure you want to clear the conversation history?")
                .setPositiveButton("Clear") { _, _ ->
                    chatRepo.clearHistory()
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
    }

    private fun confirmDelete(turn: com.jarvis.assistant.data.model.ChatTurn) {
        if (!isAdded || _binding == null) return
        val preview = ChatHistorySelection.editableDraft(turn.userTranscript)
            ?.replace("\n", " ")
            ?.take(90)
            ?: "Audio conversation"
        AlertDialog.Builder(requireContext())
            .setTitle("Delete this turn?")
            .setMessage("This removes only the selected saved turn from this phone.\n\n$preview")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Delete") { _, _ ->
                JarvisApp.instance.chatRepository.deleteTurn(turn.id)
            }
            .show()
    }

    private fun updateList(turns: List<com.jarvis.assistant.data.model.ChatTurn>) {
        val target = _binding ?: return
        val followNewest = adapter.itemCount == 0 || !target.rvChatHistory.canScrollVertically(1)
        target.btnClearHistory.isEnabled = turns.isNotEmpty()
        if (turns.isEmpty()) {
            target.tvEmptyHistory.visibility = View.VISIBLE
            target.rvChatHistory.visibility = View.GONE
            adapter.submitList(emptyList())
        } else {
            target.tvEmptyHistory.visibility = View.GONE
            target.rvChatHistory.visibility = View.VISIBLE
            adapter.submitList(turns) {
                if (_binding === target && followNewest && turns.isNotEmpty()) {
                    target.rvChatHistory.scrollToPosition(turns.size - 1)
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val TAG = "ChatHistoryBottomSheet"
        const val REQUEST_EDIT_DRAFT = "chat_history_edit_draft"
        const val RESULT_DRAFT = "draft"
        fun newInstance() = ChatHistoryBottomSheet()
    }
}
