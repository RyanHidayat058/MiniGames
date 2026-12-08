package com.ryan.minigames.ui.profile

import android.app.Dialog
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.R
import com.ryan.minigames.data.preferences.UserSession
import com.ryan.minigames.data.repository.OperationResult
import com.ryan.minigames.databinding.FragmentSettingsBinding
import com.ryan.minigames.ui.common.PermissionHelper
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    private val app: MiniGamesApplication
        get() = requireActivity().application as MiniGamesApplication

    private val requestNotificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
            // Update permissions view if dialog open
            activePermissionsDialog?.let { updatePermissionsDialogViews(it) }
        }

    private val requestStoragePermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { _ ->
            // Update permissions view if dialog open
            activePermissionsDialog?.let { updatePermissionsDialogViews(it) }
        }

    private var activePermissionsDialog: Dialog? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val hasBackStack = parentFragmentManager.backStackEntryCount > 0
        binding.btnSettingsBack.visibility = if (hasBackStack) View.VISIBLE else View.GONE
        binding.btnSettingsBack.setOnClickListener {
            parentFragmentManager.popBackStack()
        }

        setupAudioControls()

        binding.cardSettingPermissions.setOnClickListener {
            showPermissionsDialog()
        }

        binding.cardSettingSecurity.setOnClickListener {
            viewLifecycleOwner.lifecycleScope.launch {
                val session = app.preferences.userSession.firstOrNull()
                if (session != null) {
                    showChangePasswordDialog(session)
                } else {
                    showGuestSecurityNotice()
                }
            }
        }

        binding.cardSettingAbout.setOnClickListener {
            showAboutDialog()
        }
    }

    private fun setupAudioControls() {
        viewLifecycleOwner.lifecycleScope.launch {
            val bgmVol = app.preferences.bgmVolume.firstOrNull() ?: 0.55f
            val sfxVol = app.preferences.sfxVolume.firstOrNull() ?: 0.85f
            val bgmMuted = app.preferences.bgmMuted.firstOrNull() ?: false
            val sfxMuted = app.preferences.sfxMuted.firstOrNull() ?: false

            val bgmPct = (bgmVol * 100f).toInt().coerceIn(0, 100)
            val sfxPct = (sfxVol * 100f).toInt().coerceIn(0, 100)

            binding.seekbarBgmVolume.progress = bgmPct
            binding.tvBgmPercent.text = if (bgmMuted) "Mute" else "$bgmPct%"
            binding.switchMuteBgm.isChecked = bgmMuted
            binding.seekbarBgmVolume.isEnabled = !bgmMuted
            binding.seekbarBgmVolume.alpha = if (bgmMuted) 0.45f else 1f

            binding.seekbarSfxVolume.progress = sfxPct
            binding.tvSfxPercent.text = if (sfxMuted) "Mute" else "$sfxPct%"
            binding.switchMuteSfx.isChecked = sfxMuted
            binding.seekbarSfxVolume.isEnabled = !sfxMuted
            binding.seekbarSfxVolume.alpha = if (sfxMuted) 0.45f else 1f

            binding.switchMuteBgm.setOnCheckedChangeListener { _, isChecked ->
                binding.seekbarBgmVolume.isEnabled = !isChecked
                binding.seekbarBgmVolume.alpha = if (isChecked) 0.45f else 1f
                binding.tvBgmPercent.text = if (isChecked) "Mute" else "${binding.seekbarBgmVolume.progress}%"
                app.soundManager.updateSettings(isBgmMuted = isChecked)
                viewLifecycleOwner.lifecycleScope.launch {
                    app.preferences.setBgmMuted(isChecked)
                }
            }

            binding.seekbarBgmVolume.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (!fromUser) return
                    val v = progress / 100f
                    binding.tvBgmPercent.text = "$progress%"
                    app.soundManager.updateSettings(bgmVol = v)
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) {}

                override fun onStopTrackingTouch(seekBar: SeekBar?) {
                    val v = (seekBar?.progress ?: 55) / 100f
                    viewLifecycleOwner.lifecycleScope.launch {
                        app.preferences.setBgmVolume(v)
                    }
                }
            })

            binding.switchMuteSfx.setOnCheckedChangeListener { _, isChecked ->
                binding.seekbarSfxVolume.isEnabled = !isChecked
                binding.seekbarSfxVolume.alpha = if (isChecked) 0.45f else 1f
                binding.tvSfxPercent.text = if (isChecked) "Mute" else "${binding.seekbarSfxVolume.progress}%"
                app.soundManager.updateSettings(isSfxMuted = isChecked)
                if (!isChecked) {
                    app.soundManager.playBeadSelect()
                }
                viewLifecycleOwner.lifecycleScope.launch {
                    app.preferences.setSfxMuted(isChecked)
                }
            }

            binding.seekbarSfxVolume.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (!fromUser) return
                    val v = progress / 100f
                    binding.tvSfxPercent.text = "$progress%"
                    app.soundManager.updateSettings(sfxVol = v)
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) {}

                override fun onStopTrackingTouch(seekBar: SeekBar?) {
                    val v = (seekBar?.progress ?: 85) / 100f
                    app.soundManager.playBeadSelect()
                    viewLifecycleOwner.lifecycleScope.launch {
                        app.preferences.setSfxVolume(v)
                    }
                }
            })
        }
    }

    private fun showPermissionsDialog() {
        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_permissions_manager)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(true)
        activePermissionsDialog = dialog

        dialog.findViewById<View>(R.id.btn_perm_dialog_close)?.setOnClickListener {
            dialog.dismiss()
        }

        val btnToggleStorage = dialog.findViewById<MaterialButton>(R.id.btn_perm_gallery_action)
        val btnToggleNotif = dialog.findViewById<MaterialButton>(R.id.btn_perm_notif_action)

        btnToggleStorage?.setOnClickListener {
            if (!PermissionHelper.hasGalleryPermission(requireContext())) {
                requestStoragePermissionLauncher.launch(arrayOf(PermissionHelper.getGalleryPermissionString()))
            } else {
                openAppSettings()
            }
        }

        btnToggleNotif?.setOnClickListener {
            if (!PermissionHelper.hasNotificationPermission(requireContext())) {
                PermissionHelper.getNotificationPermissionString()?.let {
                    requestNotificationPermissionLauncher.launch(it)
                }
            } else {
                openAppSettings()
            }
        }

        dialog.findViewById<MaterialButton>(R.id.btn_perm_test_notif)?.setOnClickListener {
            if (PermissionHelper.hasNotificationPermission(requireContext())) {
                com.ryan.minigames.notification.NotificationHelper.sendTestNotification(requireContext())
                Toast.makeText(requireContext(), "Notifikasi uji coba dikirim! Periksa bar atas hp kamu.", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(requireContext(), "Izin notifikasi belum aktif. Tekan 'Minta Izin' terlebih dahulu.", Toast.LENGTH_SHORT).show()
                PermissionHelper.getNotificationPermissionString()?.let {
                    requestNotificationPermissionLauncher.launch(it)
                }
            }
        }

        updatePermissionsDialogViews(dialog)

        dialog.setOnDismissListener {
            activePermissionsDialog = null
        }

        dialog.show()
        val dialogWidth = (resources.displayMetrics.widthPixels * 0.88).toInt().coerceIn(
            (310 * resources.displayMetrics.density).toInt(),
            (420 * resources.displayMetrics.density).toInt()
        )
        dialog.window?.setLayout(dialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun updatePermissionsDialogViews(dialog: Dialog) {
        val tvStorageStatus = dialog.findViewById<TextView>(R.id.tv_perm_gallery_status)
        val tvNotifStatus = dialog.findViewById<TextView>(R.id.tv_perm_notif_status)
        val btnToggleStorage = dialog.findViewById<MaterialButton>(R.id.btn_perm_gallery_action)
        val btnToggleNotif = dialog.findViewById<MaterialButton>(R.id.btn_perm_notif_action)

        val hasStorage = PermissionHelper.hasGalleryPermission(requireContext())
        val hasNotif = PermissionHelper.hasNotificationPermission(requireContext())

        if (hasStorage) {
            tvStorageStatus?.text = "DIIZINKAN"
            tvStorageStatus?.setTextColor(Color.parseColor("#000000"))
            btnToggleStorage?.text = "Atur di Sistem"
        } else {
            tvStorageStatus?.text = "BELUM DIIZINKAN"
            tvStorageStatus?.setTextColor(Color.parseColor("#000000"))
            btnToggleStorage?.text = "Minta Izin"
        }

        if (hasNotif) {
            tvNotifStatus?.text = "DIIZINKAN"
            tvNotifStatus?.setTextColor(Color.parseColor("#000000"))
            btnToggleNotif?.text = "Atur di Sistem"
        } else {
            tvNotifStatus?.text = "BELUM DIIZINKAN"
            tvNotifStatus?.setTextColor(Color.parseColor("#000000"))
            btnToggleNotif?.text = "Minta Izin"
        }
    }

    private fun openAppSettings() {
        try {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", requireContext().packageName, null)
            }
            startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(requireContext(), "Buka pengaturan aplikasi secara manual di perangkatmu.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showGuestSecurityNotice() {
        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(true)

        val tvTitle = dialog.findViewById<TextView>(R.id.dialog_title)
        val tvMessage = dialog.findViewById<TextView>(R.id.dialog_message)
        val btnPrimary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
        val btnSecondary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary)

        tvTitle.text = "Akun Tamu"
        tvTitle.setTextColor(Color.parseColor("#000000"))
        tvMessage.text = "Fitur ganti kata sandi hanya tersedia untuk pengguna yang telah terdaftar dan login ke akun mereka. Silakan masuk terlebih dahulu melalui halaman profil."

        btnPrimary.text = "Mengerti"
        btnSecondary.visibility = View.GONE

        btnPrimary.setOnClickListener { dialog.dismiss() }
        dialog.show()

        val dialogWidth = (resources.displayMetrics.widthPixels * 0.88).toInt().coerceIn(
            (310 * resources.displayMetrics.density).toInt(),
            (420 * resources.displayMetrics.density).toInt()
        )
        dialog.window?.setLayout(dialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun showChangePasswordDialog(session: UserSession) {
        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_auth)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(true)

        val tvTitle = dialog.findViewById<TextView>(R.id.tv_auth_title)
        val tvSubtitle = dialog.findViewById<TextView>(R.id.tv_auth_subtitle)
        val etUsername = dialog.findViewById<EditText>(R.id.et_username)
        val etPassword = dialog.findViewById<EditText>(R.id.et_password)
        val etPin = dialog.findViewById<EditText>(R.id.et_recovery_pin)
        val tvError = dialog.findViewById<TextView>(R.id.tv_auth_error)
        val btnSubmit = dialog.findViewById<MaterialButton>(R.id.btn_auth_submit)
        val tvToggle = dialog.findViewById<TextView>(R.id.tv_auth_toggle)
        val tvForgot = dialog.findViewById<TextView>(R.id.tv_forgot_password)
        val btnCancel = dialog.findViewById<MaterialButton>(R.id.btn_auth_cancel)

        tvTitle.text = "Ubah Password"
        tvSubtitle.text = "Masukkan PIN 4-Angkamu dan password baru:"
        etUsername.visibility = View.GONE
        etPin.visibility = View.VISIBLE
        etPin.hint = "Masukkan PIN Kamu"
        etPassword.hint = "Masukkan Password Baru"
        btnSubmit.text = "SIMPAN PASSWORD BARU"
        tvToggle.visibility = View.GONE
        tvForgot.visibility = View.GONE

        btnCancel.setOnClickListener { dialog.dismiss() }

        btnSubmit.setOnClickListener {
            val pin = etPin.text.toString().trim()
            val newPassword = etPassword.text.toString().trim()

            tvError.visibility = View.GONE
            if (pin.length != 4 || !pin.all { it.isDigit() }) {
                tvError.text = "PIN harus berupa 4 angka."
                tvError.visibility = View.VISIBLE
                return@setOnClickListener
            }
            if (newPassword.length < 4) {
                tvError.text = "Password baru minimal 4 karakter."
                tvError.visibility = View.VISIBLE
                return@setOnClickListener
            }

            btnSubmit.isEnabled = false
            btnSubmit.text = "Memproses..."

            viewLifecycleOwner.lifecycleScope.launch {
                val result = app.authAndSocialRepository.resetPassword(session.username, pin, newPassword)
                btnSubmit.isEnabled = true
                btnSubmit.text = "SIMPAN PASSWORD BARU"

                when (result) {
                    is OperationResult.Success -> {
                        Toast.makeText(requireContext(), "Password berhasil diperbarui.", Toast.LENGTH_SHORT).show()
                        dialog.dismiss()
                    }
                    is OperationResult.Error -> {
                        tvError.text = result.message
                        tvError.visibility = View.VISIBLE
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

    private fun showAboutDialog() {
        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(true)

        val tvTitle = dialog.findViewById<TextView>(R.id.dialog_title)
        val tvMessage = dialog.findViewById<TextView>(R.id.dialog_message)
        val btnPrimary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
        val btnSecondary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary)

        tvTitle.text = "Mini Games"
        tvTitle.setTextColor(Color.parseColor("#000000"))
        tvMessage.text = "Versi: 1.0.0\nDesain: Neobrutalism System\n\nKompilasi game asah otak terbaik: Wordle, Sudoku, Block Puzzle, Block Blast, Sand Sorting, Tic-Tac-Toe, dan Minesweeper!"

        btnPrimary.text = "Tutup"
        btnSecondary.visibility = View.GONE

        btnPrimary.setOnClickListener { dialog.dismiss() }
        dialog.show()

        val dialogWidth = (resources.displayMetrics.widthPixels * 0.88).toInt().coerceIn(
            (310 * resources.displayMetrics.density).toInt(),
            (420 * resources.displayMetrics.density).toInt()
        )
        dialog.window?.setLayout(dialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        activePermissionsDialog?.dismiss()
        activePermissionsDialog = null
        _binding = null
    }

    companion object {
        fun newInstance(): SettingsFragment = SettingsFragment()
    }
}

