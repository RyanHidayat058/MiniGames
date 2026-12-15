package com.ryan.minigames.ui.auth

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import android.app.Dialog
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import com.google.android.material.button.MaterialButton
import com.ryan.minigames.MainActivity
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.R
import com.ryan.minigames.data.repository.AuthResult
import com.ryan.minigames.data.repository.OperationResult
import com.ryan.minigames.databinding.ActivityAuthBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AuthActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAuthBinding
    private val app by lazy { MiniGamesApplication.instance }

    private val requestNotificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        navigateToMain()
    }

    enum class Mode {
        LOGIN,
        REGISTER,
        FORGOT_PASSWORD
    }

    private var currentMode = Mode.LOGIN

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        binding = ActivityAuthBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val insetsController = WindowCompat.getInsetsController(window, window.decorView)
        insetsController.isAppearanceLightStatusBars = true
        insetsController.isAppearanceLightNavigationBars = true

        ViewCompat.setOnApplyWindowInsetsListener(binding.authScroll) { view, windowInsets ->
            val systemBars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = windowInsets.getInsets(WindowInsetsCompat.Type.ime())
            val bottomPadding = maxOf(systemBars.bottom, ime.bottom)
            view.setPadding(systemBars.left, systemBars.top, systemBars.right, bottomPadding)
            windowInsets
        }

        val focusListener = View.OnFocusChangeListener { v, hasFocus ->
            if (hasFocus) {
                binding.authScroll.postDelayed({
                    val scrollTarget = (binding.cardForm.top + v.top - 60).coerceAtLeast(0)
                    binding.authScroll.smoothScrollTo(0, scrollTarget)
                }, 200)
            }
        }
        binding.etUsername.onFocusChangeListener = focusListener
        binding.etPassword.onFocusChangeListener = focusListener
        binding.etRecoveryPin.onFocusChangeListener = focusListener

        setupTabButtons()
        setupActionButtons()
        updateModeUI(clearInputs = false)
    }

    private fun setupTabButtons() {
        binding.btnTabLogin.setOnClickListener {
            if (currentMode != Mode.LOGIN) {
                currentMode = Mode.LOGIN
                updateModeUI(clearInputs = true)
            }
        }

        binding.btnTabRegister.setOnClickListener {
            if (currentMode != Mode.REGISTER) {
                currentMode = Mode.REGISTER
                updateModeUI(clearInputs = true)
            }
        }

        binding.tvForgotPassword.setOnClickListener {
            currentMode = Mode.FORGOT_PASSWORD
            updateModeUI(clearInputs = true)
        }

        binding.tvBackToLogin.setOnClickListener {
            currentMode = Mode.LOGIN
            updateModeUI(clearInputs = true)
        }
    }

    private fun updateModeUI(clearInputs: Boolean) {
        if (clearInputs) {
            binding.etUsername.text?.clear()
            binding.etPassword.text?.clear()
            binding.etRecoveryPin.text?.clear()
            binding.tvAuthError.visibility = View.GONE
        }

        val activeBgDrawable = ContextCompat.getDrawable(this, R.drawable.bg_auth_tab_active)
        val activeText = 0xFF231E1A.toInt()
        val inactiveText = Color.parseColor("#231E1A")

        when (currentMode) {
            Mode.LOGIN -> {
                binding.layoutTabSwitcher.visibility = View.VISIBLE

                // Active: Login Tab
                binding.btnTabLogin.apply {
                    background = activeBgDrawable
                    setTextColor(activeText)
                }
                // Inactive: Register Tab
                binding.btnTabRegister.apply {
                    background = null
                    setTextColor(inactiveText)
                }

                binding.tvFormTitle.text = "Masuk ke Akunmu"
                binding.tvPasswordLabel.text = "Password"
                binding.etUsername.hint = "Masukkan Username Kamu"
                binding.etPassword.hint = "Masukkan Passwordmu"
                binding.tvPinLabel.visibility = View.GONE
                binding.etRecoveryPin.visibility = View.GONE
                binding.btnAuthSubmit.text = "MASUK KE GAME"
                binding.tvForgotPassword.visibility = View.VISIBLE
                binding.tvBackToLogin.visibility = View.GONE
            }
            Mode.REGISTER -> {
                binding.layoutTabSwitcher.visibility = View.VISIBLE

                // Active: Register Tab
                binding.btnTabRegister.apply {
                    background = activeBgDrawable
                    setTextColor(activeText)
                }
                // Inactive: Login Tab
                binding.btnTabLogin.apply {
                    background = null
                    setTextColor(inactiveText)
                }

                binding.tvFormTitle.text = "Daftar Akun Baru"
                binding.tvPasswordLabel.text = "Password"
                binding.etUsername.hint = "Masukkan Username Kamu"
                binding.etPassword.hint = "Masukkan Passwordmu"
                binding.tvPinLabel.visibility = View.VISIBLE
                binding.tvPinLabel.text = "PIN Pemulihan 4-Angka"
                binding.etRecoveryPin.visibility = View.VISIBLE
                binding.etRecoveryPin.hint = "Masukkan PIN Kamu"
                binding.btnAuthSubmit.text = "DAFTAR SEKARANG"
                binding.tvForgotPassword.visibility = View.GONE
                binding.tvBackToLogin.visibility = View.GONE
            }
            Mode.FORGOT_PASSWORD -> {
                binding.layoutTabSwitcher.visibility = View.GONE
                binding.tvFormTitle.text = "Pemulihan Password"
                binding.tvPasswordLabel.text = "Password Baru"
                binding.etUsername.hint = "Masukkan Username Kamu"
                binding.etPassword.hint = "Masukkan Passwordmu"
                binding.tvPinLabel.visibility = View.VISIBLE
                binding.tvPinLabel.text = "PIN Pemulihan 4-Angka"
                binding.etRecoveryPin.visibility = View.VISIBLE
                binding.etRecoveryPin.hint = "Masukkan PIN Kamu"
                binding.btnAuthSubmit.text = "RESET PASSWORD"
                binding.tvForgotPassword.visibility = View.GONE
                binding.tvBackToLogin.visibility = View.VISIBLE
            }
        }
    }

    private fun setupActionButtons() {
        binding.btnAuthSubmit.setOnClickListener {
            handleSubmit()
        }
    }

    private fun handleSubmit() {
        val username = binding.etUsername.text.toString().trim()
        val password = binding.etPassword.text.toString().trim()
        val pin = binding.etRecoveryPin.text.toString().trim()

        binding.tvAuthError.visibility = View.GONE

        if (username.isEmpty()) {
            binding.tvAuthError.text = "Username tidak boleh kosong."
            binding.tvAuthError.visibility = View.VISIBLE
            return
        }

        binding.btnAuthSubmit.isEnabled = false
        binding.btnAuthSubmit.text = "Memproses..."

        lifecycleScope.launch {
            when (currentMode) {
                Mode.LOGIN -> {
                    val result = app.authAndSocialRepository.login(username, password)
                    withContext(Dispatchers.Main) {
                        binding.btnAuthSubmit.isEnabled = true
                        binding.btnAuthSubmit.text = "MASUK KE GAME"
                        when (result) {
                            is AuthResult.Success -> {
                                Toast.makeText(this@AuthActivity, "Selamat datang, ${result.session.username}!", Toast.LENGTH_SHORT).show()
                                handlePostAuthNotificationPermission()
                            }
                            is AuthResult.Error -> {
                                binding.tvAuthError.text = result.message
                                binding.tvAuthError.visibility = View.VISIBLE
                            }
                        }
                    }
                }
                Mode.REGISTER -> {
                    val result = app.authAndSocialRepository.register(username, password, pin)
                    withContext(Dispatchers.Main) {
                        binding.btnAuthSubmit.isEnabled = true
                        binding.btnAuthSubmit.text = "DAFTAR SEKARANG"
                        when (result) {
                            is AuthResult.Success -> {
                                Toast.makeText(this@AuthActivity, "Akun ${result.session.username} berhasil dibuat!", Toast.LENGTH_LONG).show()
                                handlePostAuthNotificationPermission()
                            }
                            is AuthResult.Error -> {
                                binding.tvAuthError.text = result.message
                                binding.tvAuthError.visibility = View.VISIBLE
                            }
                        }
                    }
                }
                Mode.FORGOT_PASSWORD -> {
                    val result = app.authAndSocialRepository.resetPassword(username, pin, password)
                    withContext(Dispatchers.Main) {
                        binding.btnAuthSubmit.isEnabled = true
                        binding.btnAuthSubmit.text = "RESET PASSWORD"
                        when (result) {
                            is OperationResult.Success -> {
                                Toast.makeText(this@AuthActivity, result.message, Toast.LENGTH_LONG).show()
                                currentMode = Mode.LOGIN
                                updateModeUI(clearInputs = true)
                            }
                            is OperationResult.Error -> {
                                binding.tvAuthError.text = result.message
                                binding.tvAuthError.visibility = View.VISIBLE
                            }
                        }
                    }
                }
            }
        }
    }

    private fun handlePostAuthNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val permissionGranted = ContextCompat.checkSelfPermission(
                this,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED

            if (!permissionGranted) {
                showNotificationPermissionDialog()
                return
            }
        }
        navigateToMain()
    }

    private fun showNotificationPermissionDialog() {
        val dialog = Dialog(this)
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(false)

        val tvTitle = dialog.findViewById<TextView>(R.id.dialog_title)
        val tvMessage = dialog.findViewById<TextView>(R.id.dialog_message)
        val btnPrimary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
        val btnSecondary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary)

        tvTitle.text = "Aktifkan Notifikasi"
        tvTitle.setTextColor(0xFF231E1A.toInt())
        tvMessage.text = "Nyalakan izin notifikasi agar kamu mendapatkan:\n\n• Pesan obrolan & ajakan main dari teman secara langsung\n• Peringatan 2 jam sebelum streak harian padam agar apimu tetap aman!"

        btnPrimary.text = "AKTIFKAN NOTIFIKASI"
        btnSecondary.text = "NANTI SAJA"
        btnSecondary.visibility = View.VISIBLE

        btnPrimary.setOnClickListener {
            dialog.dismiss()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                requestNotificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            } else {
                navigateToMain()
            }
        }

        btnSecondary.setOnClickListener {
            dialog.dismiss()
            navigateToMain()
        }

        dialog.show()
        val dialogWidth = (resources.displayMetrics.widthPixels * 0.88).toInt().coerceIn(
            (310 * resources.displayMetrics.density).toInt(),
            (420 * resources.displayMetrics.density).toInt()
        )
        dialog.window?.setLayout(dialogWidth, android.view.ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun navigateToMain() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}
