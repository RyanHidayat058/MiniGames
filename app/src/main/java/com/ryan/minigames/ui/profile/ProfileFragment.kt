package com.ryan.minigames.ui.profile

import android.app.AlertDialog
import android.app.Dialog
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.R
import com.ryan.minigames.data.preferences.UserSession
import com.ryan.minigames.data.repository.OperationResult
import com.ryan.minigames.databinding.FragmentProfileBinding
import com.ryan.minigames.ui.auth.AuthActivity
import com.ryan.minigames.ui.common.CropImageView
import com.ryan.minigames.ui.common.ImageUtils
import com.ryan.minigames.ui.common.PermissionHelper
import androidx.core.content.ContextCompat
import androidx.appcompat.app.AppCompatDelegate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class ProfileFragment : Fragment() {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!

    private val app by lazy { MiniGamesApplication.instance }

    private val pickImageLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            handleImagePicked(uri)
        }
    }

    private val requestGalleryPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            openImagePicker()
        } else {
            showPermissionDeniedDialog()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnProfileSettings.setOnClickListener {
            parentFragmentManager.beginTransaction()
                .replace(R.id.nav_host_fragment, SettingsFragment.newInstance())
                .addToBackStack(null)
                .commit()
        }
        binding.btnProfileLogout.setOnClickListener {
            confirmLogout()
        }
        binding.btnViewFullStats.setOnClickListener {
            parentFragmentManager.beginTransaction()
                .replace(R.id.nav_host_fragment, FullStatsFragment.newInstance())
                .addToBackStack(null)
                .commit()
        }

        observeUserSession()
        observeAvatar()
        observeStreak()
        observeGameStats()
    }

    private fun handleAvatarClick() {
        if (PermissionHelper.hasGalleryPermission(requireContext())) {
            openImagePicker()
        } else {
            requestGalleryPermissionLauncher.launch(PermissionHelper.getGalleryPermissionString())
        }
    }

    private fun showPermissionDeniedDialog() {
        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(true)

        val tvTitle = dialog.findViewById<TextView>(R.id.dialog_title)
        val tvMessage = dialog.findViewById<TextView>(R.id.dialog_message)
        val btnPrimary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
        val btnSecondary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary)

        tvTitle.text = "Izin Galeri Diperlukan"
        tvMessage.text = "Untuk memilih dan meng-crop foto profil, mohon berikan izin akses galeri/foto pada Pengaturan HP kamu."
        btnPrimary.text = "Buka Pengaturan"
        btnPrimary.setOnClickListener {
            dialog.dismiss()
            PermissionHelper.openAppSettings(requireContext())
        }
        btnSecondary.text = "Batal"
        btnSecondary.setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    private fun openImagePicker() {
        pickImageLauncher.launch("image/*")
    }

    private fun handleImagePicked(uri: Uri) {
        viewLifecycleOwner.lifecycleScope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                ImageUtils.decodeSampledBitmapFromUri(requireContext(), uri, maxDimension = 1200)
            }
            if (bitmap == null) {
                Toast.makeText(requireContext(), "Gagal membaca gambar dari galeri.", Toast.LENGTH_SHORT).show()
                return@launch
            }
            showCropDialog(bitmap)
        }
    }

    private fun showCropDialog(sourceBitmap: Bitmap) {
        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_image_crop)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(true)

        val cropImageView = dialog.findViewById<CropImageView>(R.id.crop_image_view)
        val btnRotate = dialog.findViewById<MaterialButton>(R.id.btn_crop_rotate)
        val btnReset = dialog.findViewById<MaterialButton>(R.id.btn_crop_reset)
        val btnCancel = dialog.findViewById<MaterialButton>(R.id.btn_crop_cancel)
        val btnSave = dialog.findViewById<MaterialButton>(R.id.btn_crop_save)

        cropImageView.setSourceBitmap(sourceBitmap)

        btnRotate.setOnClickListener {
            cropImageView.rotate90()
        }

        btnReset.setOnClickListener {
            cropImageView.reset()
        }

        btnCancel.setOnClickListener {
            dialog.dismiss()
        }

        btnSave.setOnClickListener {
            val cropped = cropImageView.getCroppedBitmap(targetSize = 256)
            if (cropped == null) {
                Toast.makeText(requireContext(), "Gagal memotong gambar.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            btnSave.isEnabled = false
            btnSave.text = "Menyimpan..."

            viewLifecycleOwner.lifecycleScope.launch {
                val result = app.authAndSocialRepository.updateAvatar(cropped)
                when (result) {
                    is OperationResult.Success -> {
                        // Immediately update UI with new cropped bitmap
                        binding.ivProfileAvatarImage.setImageBitmap(cropped)
                        binding.ivProfileAvatarImage.visibility = View.VISIBLE
                        binding.tvProfileAvatarInitial.visibility = View.GONE
                        binding.ivProfileAvatarIcon.visibility = View.GONE

                        Toast.makeText(requireContext(), result.message, Toast.LENGTH_SHORT).show()
                        dialog.dismiss()
                    }
                    is OperationResult.Error -> {
                        Toast.makeText(requireContext(), result.message, Toast.LENGTH_SHORT).show()
                        btnSave.isEnabled = true
                        btnSave.text = "Simpan & Terapkan"
                    }
                }
            }
        }

        dialog.show()
        val width = (resources.displayMetrics.widthPixels * 0.90).toInt().coerceAtMost((420 * resources.displayMetrics.density).toInt())
        dialog.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun observeAvatar() {
        viewLifecycleOwner.lifecycleScope.launch {
            app.preferences.userAvatarPath.collectLatest { path ->
                if (!path.isNullOrEmpty()) {
                    val file = File(path)
                    if (file.exists()) {
                        val bmp = BitmapFactory.decodeFile(file.absolutePath)
                        if (bmp != null) {
                            binding.ivProfileAvatarImage.setImageBitmap(bmp)
                            binding.ivProfileAvatarImage.visibility = View.VISIBLE
                            binding.tvProfileAvatarInitial.visibility = View.GONE
                            binding.ivProfileAvatarIcon.visibility = View.GONE
                            return@collectLatest
                        }
                    }
                }

                // If no avatar file
                binding.ivProfileAvatarImage.setImageDrawable(null)
                binding.ivProfileAvatarImage.visibility = View.GONE
                val session = app.preferences.userSession.firstOrNull()
                if (session != null) {
                    binding.tvProfileAvatarInitial.text = session.username.take(1).uppercase()
                    binding.tvProfileAvatarInitial.visibility = View.VISIBLE
                    binding.ivProfileAvatarIcon.visibility = View.GONE
                } else {
                    binding.tvProfileAvatarInitial.visibility = View.GONE
                    binding.ivProfileAvatarIcon.visibility = View.VISIBLE
                }
            }
        }
    }

    private fun observeUserSession() {
        viewLifecycleOwner.lifecycleScope.launch {
            app.preferences.userSession.collectLatest { session ->
                if (session == null) {
                    binding.tvProfileDisplayName.text = "Pemain Mini Games"
                    binding.tvProfileUsername.text = "Akun Lokal (Tamu)"
                    binding.tvProfileAvatarInitial.visibility = View.GONE
                    binding.ivProfileAvatarIcon.visibility = View.VISIBLE
                    binding.ivProfileAvatarImage.visibility = View.GONE
                    binding.badgeEditAvatar.visibility = View.GONE
                    binding.btnEditProfileName.visibility = View.GONE
                    binding.avatarContainer.setOnClickListener(null)

                    binding.btnProfileLogout.visibility = View.GONE
                    binding.cardGuestPrompt.visibility = View.VISIBLE

                    binding.btnGuestLoginRegister.setOnClickListener {
                        startActivity(Intent(requireContext(), AuthActivity::class.java))
                    }
                } else {
                    binding.tvProfileDisplayName.text = session.displayName
                    binding.tvProfileUsername.text = "@${session.username}"

                    // Show edit badge & pencil button
                    binding.badgeEditAvatar.visibility = View.VISIBLE
                    binding.btnEditProfileName.visibility = View.VISIBLE
                    binding.avatarContainer.setOnClickListener {
                        handleAvatarClick()
                    }
                    binding.badgeEditAvatar.setOnClickListener {
                        handleAvatarClick()
                    }
                    binding.btnEditProfileName.setOnClickListener {
                        showEditNameDialog(session)
                    }

                    binding.btnProfileLogout.visibility = View.VISIBLE
                    binding.cardGuestPrompt.visibility = View.GONE

                    binding.btnProfileLogout.setOnClickListener {
                        confirmLogout()
                    }
                }
            }
        }
    }

    private fun showEditNameDialog(session: UserSession) {
        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_add_friend)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(true)

        val tvTitle = dialog.findViewById<TextView>(R.id.tv_dialog_add_title)
        val tvSubtitle = dialog.findViewById<TextView>(R.id.tv_dialog_add_subtitle)
        val etInput = dialog.findViewById<EditText>(R.id.et_friend_username)
        val tvError = dialog.findViewById<TextView>(R.id.tv_add_error)
        val btnConfirm = dialog.findViewById<MaterialButton>(R.id.btn_confirm_add)
        val btnCancel = dialog.findViewById<MaterialButton>(R.id.btn_cancel_add)

        tvTitle.text = "Edit Nama Tampilan"
        tvSubtitle.text = "Nama panggilan yang dilihat oleh teman-temanmu:"
        etInput.hint = "Nama Tampilan Baru"
        etInput.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_primary))
        etInput.setHintTextColor(ContextCompat.getColor(requireContext(), R.color.text_muted))
        etInput.setText(session.displayName)
        etInput.setSelection(etInput.text?.length ?: 0)
        btnConfirm.text = "Simpan Perubahan"

        btnCancel.setOnClickListener { dialog.dismiss() }

        btnConfirm.setOnClickListener {
            val newName = etInput.text.toString().trim()
            if (newName.isEmpty()) {
                tvError.text = "Nama tidak boleh kosong."
                tvError.visibility = View.VISIBLE
                return@setOnClickListener
            }

            btnConfirm.isEnabled = false
            btnConfirm.text = "Menyimpan..."
            tvError.visibility = View.GONE

            viewLifecycleOwner.lifecycleScope.launch {
                val result = app.authAndSocialRepository.updateDisplayName(newName)
                btnConfirm.isEnabled = true
                btnConfirm.text = "Simpan Perubahan"

                when (result) {
                    is OperationResult.Success -> {
                        Toast.makeText(requireContext(), result.message, Toast.LENGTH_SHORT).show()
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

    private fun observeStreak() {
        viewLifecycleOwner.lifecycleScope.launch {
            app.preferences.streakInfo.collectLatest { streak ->
                if (streak.isActiveToday) {
                    binding.tvProfileStreakText.text = "Streak: ${streak.count} Hari (Aktif)"
                    binding.pillProfileStreak.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#B9E4E8"))
                } else {
                    binding.tvProfileStreakText.text = "Streak: ${streak.count} Hari (Belum main)"
                    binding.pillProfileStreak.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#FFFFFF"))
                }
            }
        }
    }

    private fun observeGameStats() {
        viewLifecycleOwner.lifecycleScope.launch {
            val slices = com.ryan.minigames.ui.common.loadGameStatsReport(app).activitySlices()
            binding.chartProfileActivity.setData(slices)
            buildProfileLegend(slices)
        }
    }

    private fun buildProfileLegend(slices: List<com.ryan.minigames.ui.common.ChartSlice>) {
        binding.layoutProfileLegend.removeAllViews()
        val total = slices.sumOf { it.value.toDouble() }.toFloat()
        val density = resources.displayMetrics.density

        if (slices.isEmpty()) {
            val emptyTv = TextView(requireContext()).apply {
                text = "Belum ada data aktivitas game."
                setTextColor(Color.parseColor("#000000"))
                textSize = 12f
                gravity = android.view.Gravity.CENTER
            }
            binding.layoutProfileLegend.addView(emptyTv)
            return
        }

        for (slice in slices) {
            val percent = if (total > 0f) ((slice.value / total) * 100).toInt() else 0

            val item = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                setPadding(0, (3 * density).toInt(), 0, (3 * density).toInt())
            }

            val colorPill = View(requireContext()).apply {
                val p = LinearLayout.LayoutParams((12 * density).toInt(), (12 * density).toInt()).apply {
                    marginEnd = (8 * density).toInt()
                }
                layoutParams = p
                background = android.graphics.drawable.GradientDrawable().apply {
                    shape = android.graphics.drawable.GradientDrawable.RECTANGLE
                    setColor(slice.color)
                    setStroke((1.5f * density).toInt(), Color.BLACK)
                    cornerRadius = 3f * density
                }
            }

            val tvLabel = TextView(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                text = slice.label
                setTextColor(ContextCompat.getColor(context, R.color.text_primary))
                textSize = 12f
                typeface = android.graphics.Typeface.DEFAULT_BOLD
            }

            val tvPercent = TextView(requireContext()).apply {
                text = "$percent%"
                setTextColor(ContextCompat.getColor(context, R.color.text_secondary))
                textSize = 12f
                typeface = android.graphics.Typeface.DEFAULT_BOLD
            }

            item.addView(colorPill)
            item.addView(tvLabel)
            item.addView(tvPercent)
            binding.layoutProfileLegend.addView(item)
        }
    }

    private fun confirmLogout() {
        AlertDialog.Builder(requireContext())
            .setTitle("Keluar Akun")
            .setMessage("Apakah kamu yakin ingin keluar dari akun ini?")
            .setPositiveButton("Keluar") { _, _ ->
                viewLifecycleOwner.lifecycleScope.launch {
                    app.preferences.clearUserSession()
                    app.preferences.resetStreak()
                    withContext(Dispatchers.IO) {
                        app.database.clearAllTables()
                    }
                    Toast.makeText(requireContext(), "Berhasil keluar akun.", Toast.LENGTH_SHORT).show()
                    val intent = Intent(requireContext(), AuthActivity::class.java)
                    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    startActivity(intent)
                    requireActivity().finish()
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
