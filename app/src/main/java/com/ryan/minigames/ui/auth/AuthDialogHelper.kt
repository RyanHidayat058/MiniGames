package com.ryan.minigames.ui.auth

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import com.google.android.material.button.MaterialButton
import com.ryan.minigames.R
import com.ryan.minigames.data.preferences.UserSession
import com.ryan.minigames.data.repository.AuthAndSocialRepository
import com.ryan.minigames.data.repository.AuthResult
import com.ryan.minigames.data.repository.OperationResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object AuthDialogHelper {

    enum class AuthMode {
        LOGIN,
        REGISTER,
        FORGOT_PASSWORD
    }

    fun show(
        context: Context,
        scope: CoroutineScope,
        repository: AuthAndSocialRepository,
        onAuthSuccess: ((UserSession) -> Unit)? = null
    ) {
        val dialog = Dialog(context)
        dialog.setContentView(R.layout.dialog_auth)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(true)

        val tvTitle = dialog.findViewById<TextView>(R.id.tv_auth_title)
        val tvSubtitle = dialog.findViewById<TextView>(R.id.tv_auth_subtitle)
        val etUsername = dialog.findViewById<EditText>(R.id.et_username)
        val etPassword = dialog.findViewById<EditText>(R.id.et_password)
        val etRecoveryPin = dialog.findViewById<EditText>(R.id.et_recovery_pin)
        val tvError = dialog.findViewById<TextView>(R.id.tv_auth_error)
        val btnSubmit = dialog.findViewById<MaterialButton>(R.id.btn_auth_submit)
        val tvToggle = dialog.findViewById<TextView>(R.id.tv_auth_toggle)
        val tvForgot = dialog.findViewById<TextView>(R.id.tv_forgot_password)
        val btnCancel = dialog.findViewById<MaterialButton>(R.id.btn_auth_cancel)

        var currentMode = AuthMode.LOGIN

        fun updateUI() {
            tvError.visibility = View.GONE
            when (currentMode) {
                AuthMode.LOGIN -> {
                    tvTitle.text = "Masuk Akun"
                    tvSubtitle.text = "Gunakan username dan password untuk bermain bareng teman."
                    etRecoveryPin.visibility = View.GONE
                    etPassword.hint = "Masukkan Passwordmu"
                    btnSubmit.text = "MASUK"
                    tvToggle.text = "Belum punya akun? Daftar di sini"
                    tvForgot.visibility = View.VISIBLE
                }
                AuthMode.REGISTER -> {
                    tvTitle.text = "Daftar Akun Baru"
                    tvSubtitle.text = "Buat akun username dan PIN 4-angka untuk pemulihan jika lupa password."
                    etRecoveryPin.visibility = View.VISIBLE
                    etRecoveryPin.hint = "Masukkan PIN Kamu"
                    etPassword.hint = "Masukkan Passwordmu"
                    btnSubmit.text = "DAFTAR AKUN"
                    tvToggle.text = "Sudah punya akun? Masuk di sini"
                    tvForgot.visibility = View.GONE
                }
                AuthMode.FORGOT_PASSWORD -> {
                    tvTitle.text = "Pemulihan Password"
                    tvSubtitle.text = "Masukkan username, PIN 4-angka pemulihan, dan password baru."
                    etRecoveryPin.visibility = View.VISIBLE
                    etRecoveryPin.hint = "Masukkan PIN Kamu"
                    etPassword.hint = "Masukkan Passwordmu"
                    btnSubmit.text = "RESET PASSWORD"
                    tvToggle.text = "Kembali ke Masuk Akun"
                    tvForgot.visibility = View.GONE
                }
            }
        }

        tvToggle.setOnClickListener {
            currentMode = when (currentMode) {
                AuthMode.LOGIN -> AuthMode.REGISTER
                AuthMode.REGISTER -> AuthMode.LOGIN
                AuthMode.FORGOT_PASSWORD -> AuthMode.LOGIN
            }
            updateUI()
        }

        tvForgot.setOnClickListener {
            currentMode = AuthMode.FORGOT_PASSWORD
            updateUI()
        }

        btnCancel.setOnClickListener {
            dialog.dismiss()
        }

        btnSubmit.setOnClickListener {
            val username = etUsername.text.toString().trim()
            val password = etPassword.text.toString().trim()
            val pin = etRecoveryPin.text.toString().trim()

            tvError.visibility = View.GONE

            if (username.isEmpty()) {
                tvError.text = "Username tidak boleh kosong."
                tvError.visibility = View.VISIBLE
                return@setOnClickListener
            }

            btnSubmit.isEnabled = false
            btnSubmit.text = "Memproses..."

            scope.launch {
                when (currentMode) {
                    AuthMode.LOGIN -> {
                        val result = repository.login(username, password)
                        withContext(Dispatchers.Main) {
                            btnSubmit.isEnabled = true
                            btnSubmit.text = "MASUK"
                            when (result) {
                                is AuthResult.Success -> {
                                    Toast.makeText(context, "Selamat datang kembali, @${result.session.username}!", Toast.LENGTH_SHORT).show()
                                    dialog.dismiss()
                                    onAuthSuccess?.invoke(result.session)
                                }
                                is AuthResult.Error -> {
                                    tvError.text = result.message
                                    tvError.visibility = View.VISIBLE
                                }
                            }
                        }
                    }
                    AuthMode.REGISTER -> {
                        val result = repository.register(username, password, pin)
                        withContext(Dispatchers.Main) {
                            btnSubmit.isEnabled = true
                            btnSubmit.text = "DAFTAR AKUN"
                            when (result) {
                                is AuthResult.Success -> {
                                    Toast.makeText(context, "Akun @${result.session.username} berhasil dibuat! Catat PIN 4-angkamu untuk pemulihan.", Toast.LENGTH_LONG).show()
                                    dialog.dismiss()
                                    onAuthSuccess?.invoke(result.session)
                                }
                                is AuthResult.Error -> {
                                    tvError.text = result.message
                                    tvError.visibility = View.VISIBLE
                                }
                            }
                        }
                    }
                    AuthMode.FORGOT_PASSWORD -> {
                        val result = repository.resetPassword(username, pin, password)
                        withContext(Dispatchers.Main) {
                            btnSubmit.isEnabled = true
                            btnSubmit.text = "RESET PASSWORD"
                            when (result) {
                                is OperationResult.Success -> {
                                    Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                                    currentMode = AuthMode.LOGIN
                                    updateUI()
                                    etPassword.setText("")
                                }
                                is OperationResult.Error -> {
                                    tvError.text = result.message
                                    tvError.visibility = View.VISIBLE
                                }
                            }
                        }
                    }
                }
            }
        }

        updateUI()
        dialog.show()

        val dialogWidth = (context.resources.displayMetrics.widthPixels * 0.88).toInt().coerceIn(
            (310 * context.resources.displayMetrics.density).toInt(),
            (420 * context.resources.displayMetrics.density).toInt()
        )
        dialog.window?.setLayout(dialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT)
    }
}

