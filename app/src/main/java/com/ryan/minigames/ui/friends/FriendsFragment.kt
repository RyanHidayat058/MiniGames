package com.ryan.minigames.ui.friends

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.button.MaterialButton
import com.google.firebase.firestore.ListenerRegistration
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.R
import com.ryan.minigames.data.preferences.UserSession
import com.ryan.minigames.data.repository.FriendRequest
import com.ryan.minigames.data.repository.OperationResult
import com.ryan.minigames.databinding.FragmentFriendsBinding
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class FriendsFragment : Fragment() {

    private var _binding: FragmentFriendsBinding? = null
    private val binding get() = _binding!!

    private val app by lazy { MiniGamesApplication.instance }
    private lateinit var friendsAdapter: FriendsAdapter
    private lateinit var requestsAdapter: FriendRequestsAdapter

    private var currentSession: UserSession? = null
    private var requestCountListener: ListenerRegistration? = null

    private enum class SubTab {
        FRIENDS,
        REQUESTS
    }

    private var currentSubTab = SubTab.FRIENDS

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentFriendsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupRecyclerViews()
        setupSubTabs()
        observeSessionAndLoad()

        binding.btnAddFriend.setOnClickListener {
            showAddFriendDialog()
        }

        binding.btnEmptyAddFriend.setOnClickListener {
            showAddFriendDialog()
        }

        binding.btnGotoLogin.setOnClickListener {
            startActivity(android.content.Intent(requireContext(), com.ryan.minigames.ui.auth.AuthActivity::class.java))
        }
    }

    private fun setupRecyclerViews() {
        friendsAdapter = FriendsAdapter(
            onProfileClicked = { friend ->
                FriendProfileActivity.start(
                    context = requireContext(),
                    uid = friend.uid,
                    username = friend.username,
                    displayName = friend.displayName,
                    streakCount = friend.streakCount,
                    fromChat = false
                )
            },
            onChatClicked = { friend ->
                ChatActivity.start(
                    requireContext(),
                    friend.uid,
                    friend.username,
                    friend.streakCount
                )
            }
        )
        binding.rvFriends.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = friendsAdapter
        }

        requestsAdapter = FriendRequestsAdapter(
            onAccept = { req ->
                acceptRequest(req)
            },
            onReject = { req ->
                rejectRequest(req)
            }
        )
        binding.rvFriendRequests.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = requestsAdapter
        }
    }

    private fun setupSubTabs() {
        binding.tabMyFriends.setOnClickListener {
            switchSubTab(SubTab.FRIENDS)
        }

        binding.tabFriendRequests.setOnClickListener {
            switchSubTab(SubTab.REQUESTS)
        }
    }

    private fun switchSubTab(tab: SubTab) {
        currentSubTab = tab
        val inactiveColor = ContextCompat.getColor(requireContext(), R.color.text_muted)
        if (tab == SubTab.FRIENDS) {
            binding.tabMyFriends.setBackgroundResource(R.drawable.bg_auth_tab_active)
            binding.tabMyFriends.setTextColor(0xFF231E1A.toInt())
            binding.tabFriendRequests.background = null
            binding.tvTabRequestsTitle.setTextColor(inactiveColor)

            binding.rvFriendRequests.visibility = View.GONE
            binding.cardEmptyRequests.visibility = View.GONE
            refreshFriendsList()
        } else {
            binding.tabFriendRequests.setBackgroundResource(R.drawable.bg_auth_tab_active)
            binding.tvTabRequestsTitle.setTextColor(0xFF231E1A.toInt())
            binding.tabMyFriends.background = null
            binding.tabMyFriends.setTextColor(inactiveColor)

            binding.rvFriends.visibility = View.GONE
            binding.cardEmptyFriends.visibility = View.GONE
            refreshRequestsList()
        }
    }

    private fun observeSessionAndLoad() {
        viewLifecycleOwner.lifecycleScope.launch {
            app.preferences.userSession.collectLatest { session ->
                currentSession = session
                if (session == null) {
                    binding.cardLoginRequired.visibility = View.VISIBLE
                    binding.layoutFriendsTabs.visibility = View.GONE
                    binding.cardEmptyFriends.visibility = View.GONE
                    binding.rvFriends.visibility = View.GONE
                    binding.rvFriendRequests.visibility = View.GONE
                    binding.cardEmptyRequests.visibility = View.GONE
                    binding.progressFriends.visibility = View.GONE
                    binding.btnAddFriend.isEnabled = false
                    requestCountListener?.remove()
                    requestCountListener = null
                } else {
                    binding.cardLoginRequired.visibility = View.GONE
                    binding.layoutFriendsTabs.visibility = View.VISIBLE
                    binding.btnAddFriend.isEnabled = true
                    startRequestsCountListener(session.userId)
                    if (currentSubTab == SubTab.FRIENDS) {
                        refreshFriendsList()
                    } else {
                        refreshRequestsList()
                    }
                }
            }
        }
    }

    private fun startRequestsCountListener(userId: String) {
        requestCountListener?.remove()
        requestCountListener = app.authAndSocialRepository.observeIncomingRequestsCount(userId) { count ->
            if (_binding == null) return@observeIncomingRequestsCount
            if (count > 0) {
                binding.badgeRequestCount.text = "$count"
                binding.badgeRequestCount.visibility = View.VISIBLE
            } else {
                binding.badgeRequestCount.visibility = View.GONE
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (currentSession != null) {
            if (currentSubTab == SubTab.FRIENDS) {
                refreshFriendsList()
            } else {
                refreshRequestsList()
            }
        }
    }

    private fun refreshFriendsList() {
        if (currentSession == null) return
        binding.progressFriends.visibility = View.VISIBLE
        binding.cardEmptyFriends.visibility = View.GONE
        binding.rvFriends.visibility = View.GONE

        viewLifecycleOwner.lifecycleScope.launch {
            val list = app.authAndSocialRepository.getFriendsList(forceRefresh = true)
            if (_binding == null) return@launch
            binding.progressFriends.visibility = View.GONE
            if (currentSubTab == SubTab.FRIENDS) {
                if (list.isEmpty()) {
                    binding.cardEmptyFriends.visibility = View.VISIBLE
                    binding.rvFriends.visibility = View.GONE
                } else {
                    binding.cardEmptyFriends.visibility = View.GONE
                    binding.rvFriends.visibility = View.VISIBLE
                    friendsAdapter.submitList(list)
                }
            }
        }
    }

    private fun refreshRequestsList() {
        if (currentSession == null) return
        binding.progressFriends.visibility = View.VISIBLE
        binding.cardEmptyRequests.visibility = View.GONE
        binding.rvFriendRequests.visibility = View.GONE

        viewLifecycleOwner.lifecycleScope.launch {
            val requests = app.authAndSocialRepository.getIncomingFriendRequests()
            if (_binding == null) return@launch
            binding.progressFriends.visibility = View.GONE
            if (currentSubTab == SubTab.REQUESTS) {
                if (requests.isEmpty()) {
                    binding.cardEmptyRequests.visibility = View.VISIBLE
                    binding.rvFriendRequests.visibility = View.GONE
                } else {
                    binding.cardEmptyRequests.visibility = View.GONE
                    binding.rvFriendRequests.visibility = View.VISIBLE
                    requestsAdapter.submitList(requests)
                }
            }
        }
    }

    private fun acceptRequest(req: FriendRequest) {
        viewLifecycleOwner.lifecycleScope.launch {
            binding.progressFriends.visibility = View.VISIBLE
            val result = app.authAndSocialRepository.acceptFriendRequest(req.id, req.fromUid, req.fromUsername)
            binding.progressFriends.visibility = View.GONE
            when (result) {
                is OperationResult.Success -> {
                    Toast.makeText(requireContext(), result.message, Toast.LENGTH_SHORT).show()
                    refreshRequestsList()
                }
                is OperationResult.Error -> {
                    Toast.makeText(requireContext(), result.message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun rejectRequest(req: FriendRequest) {
        viewLifecycleOwner.lifecycleScope.launch {
            binding.progressFriends.visibility = View.VISIBLE
            val result = app.authAndSocialRepository.rejectFriendRequest(req.id)
            binding.progressFriends.visibility = View.GONE
            when (result) {
                is OperationResult.Success -> {
                    Toast.makeText(requireContext(), result.message, Toast.LENGTH_SHORT).show()
                    refreshRequestsList()
                }
                is OperationResult.Error -> {
                    Toast.makeText(requireContext(), result.message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun showAddFriendDialog() {
        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_add_friend)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(true)

        val etFriendUsername = dialog.findViewById<EditText>(R.id.et_friend_username)
        etFriendUsername.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_primary))
        etFriendUsername.setHintTextColor(ContextCompat.getColor(requireContext(), R.color.text_muted))
        val tvAddError = dialog.findViewById<TextView>(R.id.tv_add_error)
        val btnConfirm = dialog.findViewById<MaterialButton>(R.id.btn_confirm_add)
        val btnCancel = dialog.findViewById<MaterialButton>(R.id.btn_cancel_add)

        btnCancel.setOnClickListener { dialog.dismiss() }

        btnConfirm.setOnClickListener {
            val username = etFriendUsername.text.toString().trim()
            if (username.isEmpty()) {
                tvAddError.text = "Masukkan username teman."
                tvAddError.visibility = View.VISIBLE
                return@setOnClickListener
            }

            btnConfirm.isEnabled = false
            btnConfirm.text = "Mengirim..."
            tvAddError.visibility = View.GONE

            viewLifecycleOwner.lifecycleScope.launch {
                val result = app.authAndSocialRepository.addFriend(username)
                btnConfirm.isEnabled = true
                btnConfirm.text = "Cari & Tambah"

                when (result) {
                    is OperationResult.Success -> {
                        Toast.makeText(requireContext(), result.message, Toast.LENGTH_LONG).show()
                        dialog.dismiss()
                    }
                    is OperationResult.Error -> {
                        tvAddError.text = result.message
                        tvAddError.visibility = View.VISIBLE
                    }
                }
            }
        }

        dialog.show()

        val dialogWidth = (resources.displayMetrics.widthPixels * 0.88).toInt().coerceIn(
            (310 * resources.displayMetrics.density).toInt(),
            (420 * resources.displayMetrics.density).toInt()
        )
        dialog.window?.setLayout(dialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        requestCountListener?.remove()
        requestCountListener = null
        _binding = null
    }
}
