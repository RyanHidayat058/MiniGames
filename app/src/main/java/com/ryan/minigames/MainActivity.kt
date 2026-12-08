package com.ryan.minigames

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.View
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import com.ryan.minigames.databinding.ActivityMainBinding
import com.ryan.minigames.ui.dashboard.DashboardFragment
import com.ryan.minigames.ui.friends.FriendsFragment
import com.ryan.minigames.ui.profile.ProfileFragment
import com.ryan.minigames.ui.profile.SettingsFragment
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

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

    private fun switchToFragment(fragment: Fragment) {
        supportFragmentManager.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE)
        supportFragmentManager.beginTransaction()
            .replace(R.id.nav_host_fragment, fragment)
            .commit()
    }
}
