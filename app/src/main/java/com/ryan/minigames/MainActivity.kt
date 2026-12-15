package com.ryan.minigames

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.firebase.firestore.ListenerRegistration
import com.ryan.minigames.data.repository.MonopolyLobby
import com.ryan.minigames.data.repository.TicTacToeLobby
import com.ryan.minigames.databinding.ActivityMainBinding
import com.ryan.minigames.ui.dashboard.DashboardFragment
import com.ryan.minigames.ui.friends.FriendsFragment
import com.ryan.minigames.ui.monopoly.MonopolyActivity
import com.ryan.minigames.ui.profile.ProfileFragment
import com.ryan.minigames.ui.profile.SettingsFragment
import com.ryan.minigames.ui.tictactoe.TicTacToeActivity
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var incomingInviteListener: ListenerRegistration? = null
    private var monopolyInviteJob: Job? = null
    private var listeningInviteUserId: String? = null
    private var activeInviteDialog: Dialog? = null
    private val handledInviteIds = HashSet<String>()

    private val requestNotificationPermissionLauncher =
        registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { isGranted ->
            if (isGranted) {
                com.ryan.minigames.notification.NotificationHelper.createNotificationChannels(this)
                com.ryan.minigames.notification.NotificationHelper.scheduleDailyStreakReminder(this)
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        enableEdgeToEdge()

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            if (androidx.core.content.ContextCompat.checkSelfPermission(
                    this,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                requestNotificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val insetsController = WindowCompat.getInsetsController(window, window.decorView)
        insetsController.isAppearanceLightStatusBars = true
        insetsController.isAppearanceLightNavigationBars = true

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, windowInsets ->
            val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
            val hasBottomNav = binding.bottomNavigation.visibility == View.VISIBLE
            val stableNav = windowInsets.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.navigationBars())
            view.setPadding(insets.left, insets.top, insets.right, 0)
            val screen = supportFragmentManager.findFragmentById(R.id.nav_host_fragment)?.view
            val screenColor = (screen?.background as? ColorDrawable)?.color
                ?: ContextCompat.getColor(this, R.color.bg_main)
            binding.navHostFragment.setBackgroundColor(screenColor)
            binding.navHostFragment.setPadding(0, 0, 0, if (hasBottomNav) 0 else stableNav.bottom)
            binding.bottomNavigation.setPadding(0, 0, 0, if (hasBottomNav) insets.bottom else 0)
            windowInsets
        }

        // Setup Bottom Navigation Bar
        binding.bottomNavigation.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_games -> {
                    switchToFragment(DashboardFragment())
                    true
                }
                R.id.nav_friends -> {
                    switchToFragment(FriendsFragment())
                    true
                }
                R.id.nav_profile -> {
                    switchToFragment(ProfileFragment())
                    true
                }
                R.id.nav_settings -> {
                    switchToFragment(SettingsFragment.newInstance())
                    true
                }
                else -> false
            }
        }

        // Auto hide Bottom Navigation when user enters a game
        fun updateBottomNavigation() {
            val isTopLevel = supportFragmentManager.backStackEntryCount == 0
            binding.bottomNavigation.visibility = if (isTopLevel) View.VISIBLE else View.GONE
            ViewCompat.requestApplyInsets(binding.root)
        }
        supportFragmentManager.addOnBackStackChangedListener { updateBottomNavigation() }
        updateBottomNavigation()

        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.nav_host_fragment, DashboardFragment())
                .commit()
        }

        // Sync streak with Firebase if user is logged in
        MiniGamesApplication.instance.applicationScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            MiniGamesApplication.instance.authAndSocialRepository.syncCurrentStreakToCloud()
        }
    }

    override fun onResume() {
        super.onResume()
        ensureIncomingInviteListener()
    }

    override fun onDestroy() {
        super.onDestroy()
        activeInviteDialog?.dismiss()
        activeInviteDialog = null
        incomingInviteListener?.remove()
        incomingInviteListener = null
        monopolyInviteJob?.cancel()
        monopolyInviteJob = null
        listeningInviteUserId = null
    }

    private fun ensureIncomingInviteListener() {
        val app = MiniGamesApplication.instance
        lifecycleScope.launch {
            val session = app.preferences.userSession.firstOrNull()
            if (session == null) {
                incomingInviteListener?.remove()
                incomingInviteListener = null
                listeningInviteUserId = null
                return@launch
            }
            // Keep existing single listener alive while same user is signed in (0 extra reads on resume!)
            if (incomingInviteListener != null && listeningInviteUserId == session.userId) {
                return@launch
            }
            incomingInviteListener?.remove()
            incomingInviteListener = null
            app.authAndSocialRepository.ensureFirebaseReady()
            if (isFinishing || isDestroyed) return@launch
            listeningInviteUserId = session.userId
            incomingInviteListener = app.authAndSocialRepository.observeIncomingTicTacToeInvites(session.userId) { lobby ->
                if (lobby.lobbyId in handledInviteIds) return@observeIncomingTicTacToeInvites
                if (activeInviteDialog?.isShowing == true) return@observeIncomingTicTacToeInvites
                runOnUiThread {
                    showIncomingInviteDialog(lobby)
                }
            }
            monopolyInviteJob?.cancel()
            monopolyInviteJob = lifecycleScope.launch {
                app.monopolyLobbyRepository.observeIncomingInvites(session.userId).collectLatest { invites ->
                    val invite = invites.firstOrNull { "mono_${it.lobbyId}" !in handledInviteIds } ?: return@collectLatest
                    if (activeInviteDialog?.isShowing == true) return@collectLatest
                    showIncomingMonopolyInviteDialog(invite)
                }
            }
        }
    }

    private fun showIncomingInviteDialog(lobby: TicTacToeLobby) {
        if (isFinishing || isDestroyed) return
        if (lobby.lobbyId in handledInviteIds) return
        handledInviteIds.add(lobby.lobbyId)

        activeInviteDialog?.dismiss()
        val dialog = Dialog(this)
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(true)

        val tvTitle = dialog.findViewById<TextView>(R.id.dialog_title)
        val tvMessage = dialog.findViewById<TextView>(R.id.dialog_message)
        val btnPrimary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
        val btnSecondary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary)

        tvTitle.text = "UNDANGAN TIC-TAC-TOE!"
        tvTitle.setTextColor(0xFF231E1A.toInt())
        tvMessage.text = "@${lobby.hostUsername} mengajakmu duel Tic-Tac-Toe online!\n\nKode Room: #${lobby.lobbyId}"
        btnPrimary.text = "TERIMA & MAIN"
        btnSecondary.text = "TOLAK"
        btnSecondary.visibility = View.VISIBLE

        btnPrimary.setOnClickListener {
            dialog.dismiss()
            activeInviteDialog = null
            TicTacToeActivity.startOnline(this, lobby.lobbyId, isHost = false)
        }
        btnSecondary.setOnClickListener {
            dialog.dismiss()
            activeInviteDialog = null
            lifecycleScope.launch {
                MiniGamesApplication.instance.authAndSocialRepository.declineLobby(lobby.lobbyId)
            }
        }

        activeInviteDialog = dialog
        dialog.show()
        val width = (resources.displayMetrics.widthPixels * 0.88).toInt().coerceIn(
            (300 * resources.displayMetrics.density).toInt(),
            (420 * resources.displayMetrics.density).toInt()
        )
        dialog.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun showIncomingMonopolyInviteDialog(lobby: MonopolyLobby) {
        if (isFinishing || isDestroyed) return
        val key = "mono_${lobby.lobbyId}"
        if (key in handledInviteIds) return
        handledInviteIds.add(key)

        activeInviteDialog?.dismiss()
        val dialog = Dialog(this)
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(true)

        val tvTitle = dialog.findViewById<TextView>(R.id.dialog_title)
        val tvMessage = dialog.findViewById<TextView>(R.id.dialog_message)
        val btnPrimary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
        val btnSecondary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary)

        tvTitle.text = "UNDANGAN MONOPOLI!"
        tvTitle.setTextColor(0xFF231E1A.toInt())
        tvMessage.text = "@${lobby.hostUsername} mengundangmu bermain Monopoli Nusantara!\nKode Room: ${lobby.roomCode} (${lobby.slots.size}/4 pemain)"
        btnPrimary.text = "GABUNG SEKARANG"
        btnSecondary.text = "NANTI"
        btnSecondary.visibility = View.VISIBLE

        btnPrimary.setOnClickListener {
            dialog.dismiss()
            activeInviteDialog = null
            lifecycleScope.launch {
                val (res, joined) = MiniGamesApplication.instance.monopolyLobbyRepository.joinLobbyByCode(lobby.roomCode)
                if (res is com.ryan.minigames.data.repository.OperationResult.Success && joined != null) {
                    MonopolyActivity.startOnline(this@MainActivity, joined.lobbyId, isHost = false)
                } else {
                    android.widget.Toast.makeText(
                        this@MainActivity,
                        (res as? com.ryan.minigames.data.repository.OperationResult.Error)?.message ?: "Gagal gabung room",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
        btnSecondary.setOnClickListener {
            dialog.dismiss()
            activeInviteDialog = null
        }

        activeInviteDialog = dialog
        dialog.show()
        val width = (resources.displayMetrics.widthPixels * 0.88).toInt().coerceIn(
            (300 * resources.displayMetrics.density).toInt(),
            (420 * resources.displayMetrics.density).toInt()
        )
        dialog.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun switchToFragment(fragment: Fragment) {
        supportFragmentManager.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE)
        supportFragmentManager.beginTransaction()
            .replace(R.id.nav_host_fragment, fragment)
            .commit()
    }
}
