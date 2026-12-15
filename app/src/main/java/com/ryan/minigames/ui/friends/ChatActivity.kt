package com.ryan.minigames.ui.friends

import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Build
import android.text.TextUtils
import android.util.Base64
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.R
import com.ryan.minigames.data.repository.ChatMessage
import com.ryan.minigames.data.repository.OperationResult
import com.ryan.minigames.databinding.ActivityChatBinding
import com.ryan.minigames.databinding.DialogCreateStickerBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

class ChatActivity : AppCompatActivity() {

    private lateinit var binding: ActivityChatBinding
    private val app by lazy { MiniGamesApplication.instance }

    private var friendUid: String = ""
    private var friendUsername: String = ""
    private var friendStreak: Int = 0

    private var currentUserId: String = ""
    private lateinit var chatAdapter: ChatAdapter
    private lateinit var emojiAdapter: EmojiAdapter
    private var messageListener: ListenerRegistration? = null
    private var friendProfileListener: ListenerRegistration? = null

    private var selectedEmojiCategoryIndex = 0
    private val pickerBack = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() = hidePickerPanel()
    }

    // Photo Sticker Picker
    private val pickStickerImageLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            preparePhotoSticker(uri)
        }
    }

    companion object {
        @Volatile
        var activeChatPartnerUid: String? = null

        const val EXTRA_FRIEND_UID = "extra_friend_uid"
        const val EXTRA_FRIEND_USERNAME = "extra_friend_username"
        const val EXTRA_FRIEND_STREAK = "extra_friend_streak"

        fun start(context: Context, friendUid: String, friendUsername: String, friendStreak: Int) {
            val intent = Intent(context, ChatActivity::class.java).apply {
                putExtra(EXTRA_FRIEND_UID, friendUid)
                putExtra(EXTRA_FRIEND_USERNAME, friendUsername)
                putExtra(EXTRA_FRIEND_STREAK, friendStreak)
            }
            context.startActivity(intent)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        binding = ActivityChatBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val insetsController = WindowCompat.getInsetsController(window, window.decorView)
        insetsController.isAppearanceLightStatusBars = true
        insetsController.isAppearanceLightNavigationBars = true

        friendUid = intent.getStringExtra(EXTRA_FRIEND_UID) ?: ""
        friendUsername = intent.getStringExtra(EXTRA_FRIEND_USERNAME) ?: "Teman"
        friendStreak = intent.getIntExtra(EXTRA_FRIEND_STREAK, 0)

        if (friendUid.isEmpty()) {
            Toast.makeText(this, "Teman tidak valid", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        setupWindowInsets()
        setupHeader()
        setupPickerPanel()
        setupSendButton()

        lifecycleScope.launch {
            val session = app.preferences.userSession.firstOrNull()
            if (session == null) {
                Toast.makeText(this@ChatActivity, "Silakan login terlebih dahulu", Toast.LENGTH_SHORT).show()
                finish()
                return@launch
            }
            currentUserId = session.userId
            setupRecyclerView()
            startListeningMessages()
            loadStickerTabsContent()
        }
    }

    private fun setupWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.chatRoot) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            val bottomPadding = maxOf(systemBars.bottom, ime.bottom)

            binding.chatHeader.setPadding(0, systemBars.top, 0, 0)
            binding.layoutChatInputBar.setPadding(
                (8 * resources.displayMetrics.density).toInt(),
                (8 * resources.displayMetrics.density).toInt(),
                (8 * resources.displayMetrics.density).toInt(),
                bottomPadding + (8 * resources.displayMetrics.density).toInt()
            )
            insets
        }
    }

    private fun setupHeader() {
        binding.btnChatBack.setOnClickListener {
            finish()
        }
        binding.tvChatAvatarInitial.text = friendUsername.take(1).uppercase()
        binding.tvChatFriendName.text = "@$friendUsername"
        binding.tvChatFriendSubtitle.text = if (friendStreak > 0) "Streak $friendStreak hari" else "Teman bermain"
        binding.tvEmptyChatDesc.text = "Kirim pesan untuk menyapa @$friendUsername."

        val openFriendProfile = View.OnClickListener {
            FriendProfileActivity.start(
                context = this,
                uid = friendUid,
                username = friendUsername,
                displayName = friendUsername,
                streakCount = friendStreak,
                fromChat = true
            )
        }
        binding.chatAvatarContainer.setOnClickListener(openFriendProfile)
        binding.tvChatFriendName.setOnClickListener(openFriendProfile)
        binding.tvChatFriendSubtitle.setOnClickListener(openFriendProfile)

        friendProfileListener?.remove()
        friendProfileListener = FirebaseFirestore.getInstance()
            .collection("users")
            .document(friendUid)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null || !snapshot.exists()) return@addSnapshotListener
                val avatarBase64 = snapshot.getString("avatarBase64")
                if (!avatarBase64.isNullOrEmpty()) {
                    try {
                        val bytes = Base64.decode(avatarBase64, Base64.DEFAULT)
                        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        if (bmp != null) {
                            binding.ivChatAvatar.setImageBitmap(bmp)
                            binding.ivChatAvatar.visibility = View.VISIBLE
                            binding.tvChatAvatarInitial.visibility = View.GONE
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                } else {
                    binding.ivChatAvatar.visibility = View.GONE
                    binding.tvChatAvatarInitial.visibility = View.VISIBLE
                }
            }
    }

    private fun setupRecyclerView() {
        chatAdapter = ChatAdapter(
            currentUserId = currentUserId,
            onInviteClick = { lobbyId ->
                com.ryan.minigames.ui.tictactoe.TicTacToeActivity.startOnline(
                    this@ChatActivity,
                    lobbyId = lobbyId,
                    isHost = false
                )
            },
            onStickerClick = { msg, sticker ->
                showStickerActionDialog(msg, sticker)
            }
        )
        val layoutMgr = LinearLayoutManager(this).apply {
            stackFromEnd = true
        }
        binding.rvChatMessages.apply {
            layoutManager = layoutMgr
            adapter = chatAdapter
        }
    }

    private fun setupPickerPanel() {
        onBackPressedDispatcher.addCallback(this, pickerBack)
        switchStickerSubTab(1)
        // 1. Emoji Grid RecyclerView
        emojiAdapter = EmojiAdapter(EmojiHelper.CATEGORIES[0].emojis) { emoji ->
            insertEmojiToInput(emoji)
        }
        binding.rvEmojiGrid.apply {
            layoutManager = GridLayoutManager(this@ChatActivity, 8)
            adapter = emojiAdapter
        }

        // 2. Categories Bar (😀, 👋, 🐶, 🍕, ⚽, 🚗, 💡, ❤️)
        setupEmojiCategoriesBar()

        // 3. Backspace button (⌫)
        binding.btnEmojiBackspace.setOnClickListener {
            binding.etChatInput.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL))
        }

        // 4. Panel Mode Switcher: EMOJI vs STIKER
        binding.tabPanelEmoji.setOnClickListener {
            switchPickerMode(isEmojiMode = true)
        }
        binding.tabPanelSticker.setOnClickListener {
            switchPickerMode(isEmojiMode = false)
        }

        // 5. Toggle Buttons in Input Bar
        binding.btnToggleEmote.setOnClickListener {
            togglePickerPanel(openEmojiMode = true)
        }
        binding.btnToggleSticker.setOnClickListener {
            togglePickerPanel(openEmojiMode = false)
        }

        // Switch back to the keyboard when editing the message.
        binding.etChatInput.setOnClickListener {
            hidePickerPanel()
        }
        binding.etChatInput.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                hidePickerPanel()
            }
        }

        // 6. Sticker Sub-tabs
        binding.tabStickerFav.setOnClickListener { switchStickerSubTab(0) }
        binding.tabStickerMy.setOnClickListener { switchStickerSubTab(1) }
        binding.tabStickerPreset.setOnClickListener { switchStickerSubTab(2) }

        // 7. Sticker Creation Buttons
        binding.btnCreatePhotoSticker.setOnClickListener {
            pickStickerImageLauncher.launch("image/*")
        }

    }

    private fun setupEmojiCategoriesBar() {
        binding.containerEmojiCategories.removeAllViews()
        for (i in EmojiHelper.CATEGORIES.indices) {
            val cat = EmojiHelper.CATEGORIES[i]
            val tv = TextView(this).apply {
                text = cat.icon
                textSize = 20f
                gravity = Gravity.CENTER
                val padH = (10 * resources.displayMetrics.density).toInt()
                val padV = (4 * resources.displayMetrics.density).toInt()
                setPadding(padH, padV, padH, padV)
                isClickable = true
                isFocusable = true
                if (i == selectedEmojiCategoryIndex) {
                    setBackgroundResource(R.drawable.bg_auth_tab_active)
                } else {
                    setBackgroundColor(Color.TRANSPARENT)
                }
                setOnClickListener {
                    selectedEmojiCategoryIndex = i
                    emojiAdapter.setEmojis(cat.emojis)
                    setupEmojiCategoriesBar()
                }
            }
            binding.containerEmojiCategories.addView(tv)
        }
    }

    private fun insertEmojiToInput(emoji: String) {
        val start = binding.etChatInput.selectionStart.coerceAtLeast(0)
        val end = binding.etChatInput.selectionEnd.coerceAtLeast(0)
        binding.etChatInput.text.replace(start, end, emoji)
        binding.etChatInput.setSelection(start + emoji.length)
    }

    private fun togglePickerPanel(openEmojiMode: Boolean) {
        val isPanelVisible = binding.layoutWhatsappPanel.visibility == View.VISIBLE
        val isCurrentModeEmoji = binding.viewEmojiSection.visibility == View.VISIBLE

        if (isPanelVisible && ((openEmojiMode && isCurrentModeEmoji) || (!openEmojiMode && !isCurrentModeEmoji))) {
            hidePickerPanel()
            showSoftKeyboard()
        } else {
            hideSoftKeyboard()
            switchPickerMode(openEmojiMode)
            binding.layoutWhatsappPanel.visibility = View.VISIBLE
            pickerBack.isEnabled = true
            updatePickerTints()
        }
    }

    private val pickerAccent = ColorStateList.valueOf(Color.rgb(185, 228, 232))
    private val whiteTint = ColorStateList.valueOf(0xFFF9F4EA.toInt())

    private fun hidePickerPanel() {
        binding.layoutWhatsappPanel.visibility = View.GONE
        pickerBack.isEnabled = false
        updatePickerTints()
    }

    private fun updatePickerTints() {
        val isEmoji = binding.viewEmojiSection.visibility == View.VISIBLE
        binding.btnToggleEmote.backgroundTintList = if (pickerBack.isEnabled && isEmoji) pickerAccent else whiteTint
        binding.btnToggleSticker.backgroundTintList = if (pickerBack.isEnabled && !isEmoji) pickerAccent else whiteTint
    }

    private fun switchPickerMode(isEmojiMode: Boolean) {
        binding.tabPanelEmoji.backgroundTintList = if (isEmojiMode) pickerAccent else whiteTint
        binding.tabPanelSticker.backgroundTintList = if (isEmojiMode) whiteTint else pickerAccent
        binding.viewEmojiSection.visibility = if (isEmojiMode) View.VISIBLE else View.GONE
        binding.viewStickerSection.visibility = if (isEmojiMode) View.GONE else View.VISIBLE
        updatePickerTints()
        if (!isEmojiMode) loadStickerTabsContent()
    }

    private fun switchStickerSubTab(index: Int) {
        val tabs = listOf(binding.tabStickerFav, binding.tabStickerMy, binding.tabStickerPreset)
        val lists = listOf(binding.scrollStickerFav, binding.scrollStickerMy, binding.scrollStickerPreset)
        for (i in tabs.indices) {
            tabs[i].backgroundTintList = if (i == index) pickerAccent else whiteTint
            lists[i].visibility = if (i == index) View.VISIBLE else View.GONE
        }
    }

    private fun loadStickerTabsContent() {
        lifecycleScope.launch {
            // 1. Preset Stickers
            populateStickerList(binding.gridStickersPreset, StickerHelper.PRESET_STICKERS)

            // 2. Favorite Stickers
            val favCodes = app.preferences.favoriteStickers.firstOrNull() ?: emptySet()
            val favStickers = favCodes.mapNotNull { StickerHelper.parseSticker(it) }
            if (favStickers.isEmpty()) {
                binding.tvEmptyFavStickers.visibility = View.VISIBLE
                binding.gridStickersFav.removeAllViews()
            } else {
                binding.tvEmptyFavStickers.visibility = View.GONE
                populateStickerList(binding.gridStickersFav, favStickers)
            }

            // 3. My Custom Stickers
            val customCodes = app.preferences.customStickers.firstOrNull() ?: emptySet()
            val customStickers = customCodes.mapNotNull { StickerHelper.parseSticker(it) }
            populateStickerList(binding.gridStickersMy, customStickers)
        }
    }

    private fun populateStickerList(container: LinearLayout, stickers: List<GameSticker>) {
        container.removeAllViews()
        val chunks = stickers.chunked(3)
        for (chunk in chunks) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                val padV = (4 * resources.displayMetrics.density).toInt()
                setPadding(0, padV, 0, padV)
            }
            for (sticker in chunk) row.addView(createStickerThumbnailView(sticker))
            repeat(3 - chunk.size) {
                row.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
            }
            container.addView(row)
        }
    }

    private fun createStickerThumbnailView(sticker: GameSticker): View {
        val sizeH = (96 * resources.displayMetrics.density).toInt()
        val margin = (4 * resources.displayMetrics.density).toInt()

        if (sticker.isImage) {
            return MaterialCardView(this).apply {
                layoutParams = LinearLayout.LayoutParams(0, sizeH, 1f).apply {
                    setMargins(margin, margin, margin, margin)
                }
                radius = 12 * resources.displayMetrics.density
                strokeColor = Color.parseColor("#231E1A")
                strokeWidth = (2 * resources.displayMetrics.density).toInt()
                cardElevation = 0f
                setCardBackgroundColor(0xFFF9F4EA.toInt())
                isClickable = true
                isFocusable = true

                val iv = ImageView(this@ChatActivity).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.MATCH_PARENT
                    )
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    try {
                        val bytes = Base64.decode(sticker.imageBase64, Base64.DEFAULT)
                        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        setImageBitmap(bmp)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
                addView(iv)

                setOnClickListener {
                    sendStickerMessage(sticker.rawPayload)
                }
                setOnLongClickListener {
                    showStickerActionDialog(null, sticker)
                    true
                }
            }
        } else {
            return LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setBackgroundResource(R.drawable.bg_card)
                val bgColor = try {
                    Color.parseColor(sticker.bgColorHex)
                } catch (e: Exception) {
                    Color.parseColor("#D9A64C")
                }
                backgroundTintList = ColorStateList.valueOf(bgColor)
                val pad = (6 * resources.displayMetrics.density).toInt()
                setPadding(pad, pad, pad, pad)
                layoutParams = LinearLayout.LayoutParams(0, sizeH, 1f).apply {
                    setMargins(margin, margin, margin, margin)
                }
                isClickable = true
                isFocusable = true

                val iconTv = TextView(this@ChatActivity).apply {
                    text = sticker.emoji.ifEmpty { "🎮" }
                    textSize = 26f
                    gravity = Gravity.CENTER
                }
                val titleTv = TextView(this@ChatActivity).apply {
                    text = sticker.title
                    textSize = 10f
                    typeface = android.graphics.Typeface.DEFAULT_BOLD
                    setTextColor(0xFF231E1A.toInt())
                    gravity = Gravity.CENTER
                    setSingleLine(true)
                    ellipsize = TextUtils.TruncateAt.END
                }
                val subTv = TextView(this@ChatActivity).apply {
                    text = sticker.subtitle
                    textSize = 8f
                    setTextColor(Color.parseColor("#231E1A"))
                    gravity = Gravity.CENTER
                    setSingleLine(true)
                    ellipsize = TextUtils.TruncateAt.END
                }

                addView(iconTv)
                addView(titleTv)
                addView(subTv)

                setOnClickListener {
                    sendStickerMessage(sticker.rawPayload)
                }
                setOnLongClickListener {
                    showStickerActionDialog(null, sticker)
                    true
                }
            }
        }
    }

    private fun showStickerActionDialog(msg: ChatMessage?, sticker: GameSticker) {
        val dialog = Dialog(this)
        dialog.setContentView(R.layout.dialog_sticker_action)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(true)

        val cardPreview = dialog.findViewById<LinearLayout>(R.id.preview_sticker_card_action)
        val tvEmoji = dialog.findViewById<TextView>(R.id.tv_preview_action_emoji)
        val tvTitle = dialog.findViewById<TextView>(R.id.tv_preview_action_title)
        val tvSub = dialog.findViewById<TextView>(R.id.tv_preview_action_subtitle)

        val cardImage = dialog.findViewById<MaterialCardView>(R.id.card_preview_action_image)
        val ivImage = dialog.findViewById<ImageView>(R.id.iv_preview_action_image)

        val btnFav = dialog.findViewById<MaterialButton>(R.id.btn_action_toggle_favorite)
        val btnSend = dialog.findViewById<MaterialButton>(R.id.btn_action_send_sticker)
        val btnCancel = dialog.findViewById<MaterialButton>(R.id.btn_action_cancel)

        val payload = sticker.rawPayload.ifEmpty { msg?.text ?: "" }

        if (sticker.isImage) {
            cardPreview.visibility = View.GONE
            cardImage.visibility = View.VISIBLE
            try {
                val bytes = Base64.decode(sticker.imageBase64, Base64.DEFAULT)
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                ivImage.setImageBitmap(bmp)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        } else {
            cardImage.visibility = View.GONE
            cardPreview.visibility = View.VISIBLE
            val bgColor = try {
                Color.parseColor(sticker.bgColorHex)
            } catch (e: Exception) {
                Color.parseColor("#D9A64C")
            }
            cardPreview.backgroundTintList = ColorStateList.valueOf(bgColor)
            tvEmoji.text = sticker.emoji.ifEmpty { "🎮" }
            tvTitle.text = sticker.title
            tvSub.text = sticker.subtitle
        }

        lifecycleScope.launch {
            val isFav = app.preferences.isStickerFavorited(payload)
            btnFav.text = if (isFav) "❌ HAPUS DARI FAVORIT" else "⭐ TAMBAH KE FAVORIT"
            btnFav.backgroundTintList = ColorStateList.valueOf(Color.parseColor(if (isFav) "#D9A64C" else "#F9F4EA"))
        }

        btnFav.setOnClickListener {
            lifecycleScope.launch {
                val nowFav = app.preferences.toggleFavoriteSticker(payload)
                Toast.makeText(
                    this@ChatActivity,
                    if (nowFav) "⭐ Stiker ditambahkan ke Favorit!" else "Stiker dihapus dari Favorit",
                    Toast.LENGTH_SHORT
                ).show()
                dialog.dismiss()
                loadStickerTabsContent()
            }
        }

        btnSend.setOnClickListener {
            dialog.dismiss()
            sendStickerMessage(payload)
        }

        btnCancel.setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()
        val dialogWidth = (resources.displayMetrics.widthPixels * 0.88).toInt().coerceIn(
            (310 * resources.displayMetrics.density).toInt(),
            (420 * resources.displayMetrics.density).toInt()
        )
        dialog.window?.setLayout(dialogWidth, android.view.ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun preparePhotoSticker(uri: Uri) {
        lifecycleScope.launch {
            try {
                val bitmap = withContext(Dispatchers.IO) { decodeStickerPhoto(uri) }
                if (bitmap == null) {
                    Toast.makeText(this@ChatActivity, "Foto tidak bisa dibuka.", Toast.LENGTH_SHORT).show()
                    return@launch
                }
                showStickerEditor(bitmap)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Toast.makeText(this@ChatActivity, "Foto tidak bisa dibuka.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun decodeStickerPhoto(uri: Uri): Bitmap? {
        val maxSize = 320
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver, uri)) { decoder, info, _ ->
                val width = info.size.width
                val height = info.size.height
                val scale = minOf(1f, maxSize.toFloat() / maxOf(width, height))
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.setTargetSize((width * scale).toInt().coerceAtLeast(1), (height * scale).toInt().coerceAtLeast(1))
            }
        }

        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        if (options.outWidth <= 0 || options.outHeight <= 0) return null
        options.inSampleSize = Integer.highestOneBit((maxOf(options.outWidth, options.outHeight) / maxSize).coerceAtLeast(1))
        options.inJustDecodeBounds = false
        val original = contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        } ?: return null
        val scale = minOf(1f, maxSize.toFloat() / maxOf(original.width, original.height))
        return Bitmap.createScaledBitmap(
            original, (original.width * scale).toInt().coerceAtLeast(1),
            (original.height * scale).toInt().coerceAtLeast(1), true
        )
    }

    private fun showStickerEditor(photo: Bitmap) {
        val editor = DialogCreateStickerBinding.inflate(layoutInflater)
        val dialog = Dialog(this)
        dialog.setContentView(editor.root)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        var isSquare = false
        var preview = photo

        fun updatePreview() {
            preview = renderSticker(photo, isSquare, editor.etStickerCaption.text.toString().trim())
            editor.ivStickerPreview.setImageBitmap(preview)
            editor.btnFitSticker.backgroundTintList = if (isSquare) whiteTint else pickerAccent
            editor.btnSquareSticker.backgroundTintList = if (isSquare) pickerAccent else whiteTint
        }

        fun saveSticker(send: Boolean) {
            val bitmap = preview
            editor.btnSaveSticker.isEnabled = false
            editor.btnSendSticker.isEnabled = false
            lifecycleScope.launch {
                try {
                    val payload = withContext(Dispatchers.IO) {
                        val output = ByteArrayOutputStream()
                        check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
                        StickerHelper.formatImage(Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP))
                    }
                    app.preferences.addCustomSticker(payload)
                    loadStickerTabsContent()
                    if (send) {
                        val result = app.authAndSocialRepository.sendMessage(friendUid, payload)
                        if (result is OperationResult.Error) {
                            Toast.makeText(this@ChatActivity, result.message, Toast.LENGTH_SHORT).show()
                            return@launch
                        }
                        hidePickerPanel()
                    } else {
                        Toast.makeText(this@ChatActivity, "Stiker disimpan.", Toast.LENGTH_SHORT).show()
                    }
                    dialog.dismiss()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    Toast.makeText(this@ChatActivity, "Stiker gagal disimpan.", Toast.LENGTH_SHORT).show()
                } finally {
                    editor.btnSaveSticker.isEnabled = true
                    editor.btnSendSticker.isEnabled = true
                }
            }
        }

        editor.btnFitSticker.setOnClickListener {
            isSquare = false
            updatePreview()
        }
        editor.btnSquareSticker.setOnClickListener {
            isSquare = true
            updatePreview()
        }
        editor.etStickerCaption.doAfterTextChanged { updatePreview() }
        editor.btnCancelSticker.setOnClickListener { dialog.dismiss() }
        editor.btnSaveSticker.setOnClickListener { saveSticker(send = false) }
        editor.btnSendSticker.setOnClickListener { saveSticker(send = true) }
        updatePreview()
        dialog.show()
        val width = minOf((resources.displayMetrics.widthPixels * 0.94f).toInt(), (420 * resources.displayMetrics.density).toInt())
        dialog.window?.setLayout(width, android.view.ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun renderSticker(photo: Bitmap, square: Boolean, caption: String): Bitmap {
        val size = minOf(photo.width, photo.height)
        val cropped = if (square) {
            Bitmap.createBitmap(photo, (photo.width - size) / 2, (photo.height - size) / 2, size, size)
        } else {
            photo
        }
        if (caption.isEmpty()) return cropped

        val sticker = cropped.copy(Bitmap.Config.ARGB_8888, true)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
            textSize = minOf(sticker.width, sticker.height) * 0.15f
            val maxWidth = sticker.width * 0.88f
            if (measureText(caption) > maxWidth) textSize *= maxWidth / measureText(caption)
        }
        val x = sticker.width / 2f
        val y = sticker.height * 0.9f - paint.descent()
        val canvas = Canvas(sticker)
        paint.style = Paint.Style.STROKE
        paint.strokeJoin = Paint.Join.ROUND
        paint.strokeWidth = paint.textSize * 0.14f
        paint.color = 0xFF231E1A.toInt()
        canvas.drawText(caption, x, y, paint)
        paint.style = Paint.Style.FILL
        paint.color = 0xFFF9F4EA.toInt()
        canvas.drawText(caption, x, y, paint)
        return sticker
    }

    private fun sendStickerMessage(stickerCode: String) {
        lifecycleScope.launch {
            val result = app.authAndSocialRepository.sendMessage(friendUid, stickerCode)
            if (result is OperationResult.Error) {
                Toast.makeText(this@ChatActivity, result.message, Toast.LENGTH_SHORT).show()
            } else {
                hidePickerPanel()
            }
        }
    }

    private fun setupSendButton() {
        val input = binding.etChatInput
        val sendButton = binding.btnChatSend
        var sending = false

        fun updateButton() {
            sendButton.isEnabled = !sending && !input.text.isNullOrBlank()
            sendButton.alpha = if (sendButton.isEnabled) 1f else 0.45f
        }

        input.doAfterTextChanged { updateButton() }
        updateButton()
        sendButton.setOnClickListener {
            val draft = input.text.toString()
            if (draft.isBlank() || sending) return@setOnClickListener
            sending = true
            updateButton()
            lifecycleScope.launch {
                try {
                    val result = app.authAndSocialRepository.sendMessage(friendUid, draft)
                    if (result is OperationResult.Error) {
                        Toast.makeText(this@ChatActivity, result.message, Toast.LENGTH_SHORT).show()
                    } else if (input.text.toString() == draft) {
                        input.text.clear()
                    }
                } finally {
                    sending = false
                    updateButton()
                }
            }
        }
    }

    private fun hideSoftKeyboard() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(binding.etChatInput.windowToken, 0)
    }

    private fun showSoftKeyboard() {
        binding.etChatInput.requestFocus()
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.showSoftInput(binding.etChatInput, InputMethodManager.SHOW_IMPLICIT)
    }

    private fun startListeningMessages() {
        messageListener?.remove()
        messageListener = app.authAndSocialRepository.observeMessages(currentUserId, friendUid) { list ->
            val previousLast = chatAdapter.currentList.lastOrNull()
            val newest = list.lastOrNull()
            val followLatest = !binding.rvChatMessages.canScrollVertically(1) ||
                (newest != null && newest.senderUid == currentUserId && newest.id != previousLast?.id)
            chatAdapter.submitList(list) {
                binding.layoutEmptyChat.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
                if (list.isNotEmpty() && followLatest) {
                    binding.rvChatMessages.scrollToPosition(list.lastIndex)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        activeChatPartnerUid = friendUid
    }

    override fun onPause() {
        super.onPause()
        if (activeChatPartnerUid == friendUid) {
            activeChatPartnerUid = null
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (activeChatPartnerUid == friendUid) {
            activeChatPartnerUid = null
        }
        messageListener?.remove()
        messageListener = null
        friendProfileListener?.remove()
        friendProfileListener = null
    }
}
