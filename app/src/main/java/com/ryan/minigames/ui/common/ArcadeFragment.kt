package com.ryan.minigames.ui.common

import android.app.Dialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.R
import com.ryan.minigames.data.preferences.RoundMetric
import com.ryan.minigames.data.preferences.RoundOutcome
import com.ryan.minigames.data.preferences.TrackedGame
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import org.json.JSONException
import org.json.JSONObject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

internal abstract class ArcadeFragment : Fragment() {
    protected abstract val trackedGame: TrackedGame
    protected abstract val icon: Int
    protected abstract val instructions: String
    protected abstract val modes: List<String>
    protected open val modeMenuTitle = "Pilih mode"
    protected open val hasStages = false
    protected open val showResumeButton = false
    protected open val startsPaused = false
    protected open val isEndless = false
    protected open val skipModeMenu = false
    protected abstract fun createRound(context: Context, mode: Int, stage: Int, saved: JSONObject?): ArcadeRound

    protected data class Control(
        val label: String,
        val description: String = label,
        val whilePressed: ((Boolean) -> Unit)? = null,
        val isActive: (() -> Boolean)? = null,
        val customSound: Boolean = false,
        val action: () -> Unit
    )
    protected data class ArcadeRound(
        val board: ArcadeBoard,
        val caption: String,
        val progress: () -> String,
        val resultMessage: (ArcadeResult) -> String,
        val metrics: () -> Map<RoundMetric, Long>,
        val controls: List<Control>,
        val snapshot: () -> JSONObject,
        val menuTitle: String? = null,
        val directionControls: List<Control> = emptyList()
    )

    private var round: ArcadeRound? = null
    private var finished = false
    private var paused = false
    private var starting = false
    private var selectedMode = 0
    private var stage = 0
    private var started = false
    private var menuObserver: Job? = null
    private var directionPad: View? = null
    private var playOverlay: MaterialButton? = null
    private var guideDialog: Dialog? = null
    private val activeControls = mutableListOf<Pair<MaterialButton, () -> Boolean>>()
    private lateinit var area: FrameLayout
    private lateinit var footer: LinearLayout
    private lateinit var caption: TextView
    private lateinit var score: TextView
    private lateinit var pause: MaterialButton

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View {
        val root = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(resources.getColor(R.color.bg_main, context.theme))
            setPadding(dp(16), dp(16), dp(16), dp(12))
        }
        val header = row()
        header.addView(button("", 0xFFF9F4EA.toInt()) { close() }.apply {
            contentDescription = "Kembali ke dashboard"
            setIconResource(R.drawable.ic_back)
            iconTint = ColorStateList.valueOf(0xFF231E1A.toInt())
            iconGravity = MaterialButton.ICON_GRAVITY_TEXT_START
            iconPadding = 0
            iconSize = dp(22)
            setPadding(0, 0, 0, 0)
            strokeWidth = (2.5f * resources.displayMetrics.density).toInt()
        }, LinearLayout.LayoutParams(dp(48), dp(48)))
        val labels = LinearLayout(requireContext()).apply { orientation = LinearLayout.VERTICAL }
        labels.addView(text(trackedGame.title, 21f, bold = true))
        caption = text("", 12f)
        labels.addView(caption)
        header.addView(labels, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(12) })
        header.addView(button("", 0xFFF9F4EA.toInt(), ::openGuide).apply {
            contentDescription = "Buku panduan ${trackedGame.title}"
            setIconResource(R.drawable.ic_guide_book)
            iconTint = ColorStateList.valueOf(0xFF231E1A.toInt())
            iconGravity = MaterialButton.ICON_GRAVITY_TEXT_START
            iconPadding = 0
            iconSize = dp(22)
        }, LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginStart = dp(6) })
        pause = button("JEDA", 0xFFF9F4EA.toInt()) { togglePause() }
        header.addView(pause, LinearLayout.LayoutParams(dp(68), dp(46)).apply { marginStart = dp(6) })
        root.addView(header)

        score = text("", 15f, bold = true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = surface(0xFFF9F4EA.toInt(), 12)
        }
        root.addView(score, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(13) })
        area = FrameLayout(requireContext())
        root.addView(area, LinearLayout.LayoutParams(-1, 0, 1f))
        footer = row()
        root.addView(footer, LinearLayout.LayoutParams(-1, dp(52)))
        return root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        if (skipModeMenu) beginMode(0) else showMenu()
    }

    override fun onResume() {
        super.onResume()
        round?.board?.runFrames(!paused && guideDialog == null)
    }

    override fun onPause() {
        val current = round
        current?.board?.runFrames(false)
        if (current != null && current.board.canSave) {
            paused = true
            refreshPlayback(current)
            saveRound(current)
        }
        super.onPause()
    }

    override fun onDestroyView() {
        val guide = guideDialog
        guideDialog = null
        guide?.dismiss()
        activeControls.clear()
        round?.board?.onProgress = null
        round?.board?.onRoundEnd = null
        round?.board?.onResultReady = null
        round?.board?.onCheckpoint = null
        menuObserver?.cancel()
        directionPad = null
        playOverlay = null
        round = null
        starting = false
        super.onDestroyView()
    }

    private fun openGuide() {
        if (guideDialog != null) return
        round?.board?.runFrames(false)
        val dialog = GameGuideHelper.showArcadeGuide(requireContext(), trackedGame.title, arcadeGuide(trackedGame))
        guideDialog = dialog
        dialog.setOnDismissListener {
            if (guideDialog === dialog) {
                guideDialog = null
                if (isResumed && !paused) round?.board?.runFrames(true)
            }
        }
    }

    private fun showMenu() {
        round?.board?.runFrames(false)
        round = null
        caption.text = modeMenuTitle
        pause.visibility = View.GONE
        score.visibility = View.GONE
        area.removeAllViews()
        setControls(listOf(Control("KEMBALI KE DASHBOARD", action = ::close)), 0xFFF9F4EA.toInt())

        val scroll = ScrollView(requireContext()).apply { isFillViewport = true }
        val wrapper = FrameLayout(requireContext()).apply { setPadding(dp(2), dp(14), dp(2), dp(16)) }
        val panel = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = surface(0xFFF9F4EA.toInt(), 20)
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        val logo = ImageView(requireContext()).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(dp(14), dp(14), dp(14), dp(14))
            setImageResource(icon)
            background = surface(trackedGame.color, 17)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        panel.addView(logo, LinearLayout.LayoutParams(dp(86), dp(86)))
        panel.addView(text(instructions, 14f).apply {
            gravity = Gravity.CENTER
            setLineSpacing(dp(3).toFloat(), 1f)
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14); bottomMargin = dp(8) })
        val modeTint = resources.getColor(R.color.primary_accent, requireContext().theme)
        val modeButtons = modes.mapIndexed { index, label ->
            button(label, modeTint) { beginMode(index) }.also {
                panel.addView(it, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
            }
        }
        menuObserver?.cancel()
        menuObserver = viewLifecycleOwner.lifecycleScope.launch {
            prefs.arcadeSaves(trackedGame, modes.indices).collect { saves ->
                modeButtons.forEachIndexed { index, button ->
                    button.text = modes[index] + if (index in saves) "  •  Tersimpan" else ""
                }
            }
        }
        wrapper.addView(panel, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER))
        scroll.addView(wrapper)
        area.addView(scroll, FrameLayout.LayoutParams(-1, -1))
    }

    private fun beginMode(index: Int) {
        if (starting || round != null) return
        starting = true
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val saved = prefs.arcadeSaves(trackedGame, modes.indices).first()[index]
                val stage = if (hasStages) {
                    prefs.gameResults.totals.first()[trackedGame]?.get(modes[index])?.count(RoundOutcome.WON) ?: 0
                } else 0
                startRound(index, stage, saved)
            } finally {
                starting = false
            }
        }
    }

    private fun startRound(mode: Int, number: Int, saved: String? = null) {
        menuObserver?.cancel()
        round?.board?.runFrames(false)
        selectedMode = mode
        stage = number
        finished = false
        var wasStarted = !startsPaused

        val resumed = saved?.let {
            try {
                val envelope = JSONObject(it)
                require(envelope.getInt("version") == 1)
                val savedStage = envelope.getInt("stage").also { stage -> require(stage >= 0) }
                val seconds = envelope.getDouble("elapsed").toFloat().also { time -> require(time.isFinite() && time >= 0f) }
                val restored = createRound(requireContext(), mode, savedStage, envelope.getJSONObject("round"))
                restored.board.restoreClock(seconds)
                stage = savedStage
                wasStarted = !startsPaused || envelope.optBoolean("started", true)
                restored
            } catch (_: JSONException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }
        }
        val next = resumed ?: createRound(requireContext(), mode, number, null)
        round = next
        started = wasStarted
        paused = if (resumed != null) showResumeButton || !started else startsPaused

        caption.text = next.caption
        score.visibility = View.VISIBLE
        pause.visibility = View.VISIBLE
        setControls(next.controls, 0xFFF9F4EA.toInt())
        mountBoard(next)
        next.board.onProgress = {
            if (round === next) {
                score.text = next.progress()
                refreshActiveControls()
            }
        }
        next.board.onRoundEnd = { result, seconds ->
            if (round === next) finishRound(next, result, seconds)
        }
        next.board.onResultReady = { result ->
            if (round === next) showRoundResult(next, result)
        }
        next.board.onCheckpoint = { saveRound(next) }
        refreshPlayback(next)
        saveRound(next)
    }

    private fun mountBoard(current: ArcadeRound) {
        area.removeAllViews()
        val arenaSlot = FrameLayout(requireContext())
        if (current.directionControls.isNotEmpty()) {
            val console = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
            }
            console.addView(arenaSlot, LinearLayout.LayoutParams(-1, 0, .82f))
            directionPad = makeDirectionPad(current.directionControls).also { pad ->
                console.addView(pad, LinearLayout.LayoutParams(dp(156), dp(156)))
            }
            console.addView(View(requireContext()), LinearLayout.LayoutParams(1, 0, .18f))
            area.addView(console, FrameLayout.LayoutParams(-1, -1))
        } else {
            directionPad = null
            area.addView(arenaSlot, FrameLayout.LayoutParams(-1, -1))
        }
        arenaSlot.addView(current.board, FrameLayout.LayoutParams(-1, -1).apply {
            topMargin = dp(8)
            bottomMargin = dp(8)
        })
        playOverlay = button("PLAY", trackedGame.color) { togglePause() }.apply {
            textSize = 16f
        }.also {
            area.addView(it, FrameLayout.LayoutParams(dp(132), dp(56), Gravity.CENTER))
        }
    }

    private fun makeDirectionPad(controls: List<Control>): View {
        val arrows = mutableListOf<MaterialButton>()
        val pad = object : FrameLayout(requireContext()) {
            private var pointer = MotionEvent.INVALID_POINTER_ID
            private var pressedArrow: MaterialButton? = null

            override fun onInterceptTouchEvent(event: MotionEvent): Boolean = true

            override fun setEnabled(enabled: Boolean) {
                super.setEnabled(enabled)
                if (!enabled) {
                    selectArrow(null)
                    pointer = MotionEvent.INVALID_POINTER_ID
                }
            }

            override fun onTouchEvent(event: MotionEvent): Boolean {
                if (!isEnabled) return false
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> pointer = event.getPointerId(0)
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        selectArrow(null)
                        pointer = MotionEvent.INVALID_POINTER_ID
                    }
                    MotionEvent.ACTION_POINTER_UP -> {
                        if (event.getPointerId(event.actionIndex) == pointer) {
                            selectArrow(null)
                            pointer = MotionEvent.INVALID_POINTER_ID
                        }
                    }
                }
                val index = event.findPointerIndex(pointer)
                if (index >= 0) {
                    val x = event.getX(index)
                    val y = event.getY(index)
                    selectArrow(arrows.firstOrNull { x >= it.left && x < it.right && y >= it.top && y < it.bottom })
                }
                return true
            }

            private fun selectArrow(arrow: MaterialButton?) {
                if (arrow === pressedArrow) return
                pressedArrow?.let {
                    it.isPressed = false
                    controls[arrows.indexOf(it)].whilePressed?.invoke(false)
                }
                pressedArrow = arrow
                arrow?.let {
                    it.isPressed = true
                    val hold = controls[arrows.indexOf(it)].whilePressed
                    if (hold == null) it.performClick() else hold(true)
                }
            }
        }
        val positions = listOf(Gravity.LEFT or Gravity.CENTER_VERTICAL,
            Gravity.TOP or Gravity.CENTER_HORIZONTAL, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL,
            Gravity.RIGHT or Gravity.CENTER_VERTICAL)
        pad.addView(View(requireContext()).apply {
            background = surface(0xFF2B3940.toInt(), 13)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, FrameLayout.LayoutParams(dp(54), dp(54), Gravity.CENTER))
        controls.forEachIndexed { index, control ->
            val arrow = button(control.label, 0xFFF4F8F7.toInt(), control.action).apply {
                textSize = 23f
                contentDescription = control.description
            }
            arrows.add(arrow)
            pad.addView(arrow, FrameLayout.LayoutParams(dp(54), dp(54), positions[index]))
        }
        return pad
    }

    private fun togglePause() {
        val current = round ?: return
        if (finished) return
        paused = !paused
        if (!paused) started = true
        refreshPlayback(current)
        if (paused) saveRound(current)
    }

    private fun refreshPlayback(current: ArcadeRound) {
        current.board.runFrames(!paused && isResumed && guideDialog == null)
        val showCenterControl = paused && (showResumeButton || !started)
        pause.text = if (paused) "PLAY" else "JEDA"
        pause.visibility = if (showCenterControl) View.INVISIBLE else View.VISIBLE
        footer.alpha = if (paused) .52f else 1f
        score.text = current.progress()
        playOverlay?.apply {
            text = if (showResumeButton && started) "LANJUT" else "PLAY"
            visibility = if (showCenterControl) View.VISIBLE else View.GONE
        }
        directionPad?.apply {
            alpha = if (paused) .45f else 1f
            isEnabled = !paused
        }
    }

    private val prefs get() = MiniGamesApplication.instance.preferences

    private fun saveRound(current: ArcadeRound) {
        if (current !== round || !current.board.canSave) return
        val mode = selectedMode
        val payload = JSONObject()
            .put("version", 1)
            .put("stage", stage)
            .put("started", started)
            .put("elapsed", current.board.elapsedSeconds.toDouble())
            .put("round", current.snapshot())
            .toString()
        MiniGamesApplication.instance.applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            prefs.saveArcadeRound(trackedGame, mode, payload)
        }
    }

    private fun finishRound(current: ArcadeRound, result: ArcadeResult, seconds: Long) {
        finished = true
        pause.visibility = View.GONE
        playOverlay?.visibility = View.GONE
        directionPad?.visibility = View.INVISIBLE
        setControls(emptyList(), 0xFFF9F4EA.toInt())

        val app = MiniGamesApplication.instance
        val outcome = when {
            result == ArcadeResult.WON -> RoundOutcome.WON
            isEndless -> RoundOutcome.FINISHED
            else -> RoundOutcome.LOST
        }
        val metrics = current.metrics() + (RoundMetric.SECONDS to seconds)
        val mode = selectedMode
        app.applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            app.preferences.finishArcadeRound(trackedGame, mode, modes[mode], outcome, metrics)
            if (outcome == RoundOutcome.WON || outcome == RoundOutcome.FINISHED) {
                app.preferences.recordDailyCompletion()
                app.authAndSocialRepository.syncCurrentStreakToCloud()
            }
        }
    }

    private fun showRoundResult(current: ArcadeRound, result: ArcadeResult) {
        val message = current.resultMessage(result)
        val nextStage = hasStages && result == ArcadeResult.WON
        val actions = buildList {
            add(Control("MAIN LAGI") { startRound(selectedMode, if (nextStage) stage + 1 else stage) })
            if (skipModeMenu) {
                add(Control("KEMBALI KE MENU", action = ::close))
            } else {
                add(Control(current.menuTitle ?: "PILIH MODE", action = ::showMenu))
                if (current.menuTitle != null) add(Control("DASHBOARD", action = ::close))
            }
        }
        if (skipModeMenu || current.menuTitle != null) {
            score.visibility = View.INVISIBLE
            showCenteredResult(message, actions)
        } else {
            score.text = message
            setControls(actions, trackedGame.color)
        }
    }

    private fun showCenteredResult(message: String, actions: List<Control>) {
        val overlay = FrameLayout(requireContext()).apply {
            setBackgroundColor(0x59101820)
            isClickable = true
        }
        val panel = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            background = surface(0xFFF9F4EA.toInt(), 20)
            setPadding(dp(18), dp(18), dp(18), dp(18))
        }
        panel.addView(text(message, 20f, bold = true).apply {
            gravity = Gravity.CENTER
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
        actions.forEachIndexed { index, action ->
            val tint = if (index == 0) trackedGame.color else 0xFFF9F4EA.toInt()
            panel.addView(button(action.label, tint, action.action), LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(8)
            })
        }
        overlay.addView(panel, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER).apply {
            marginStart = dp(22)
            marginEnd = dp(22)
        })
        area.addView(overlay, FrameLayout.LayoutParams(-1, -1))
    }

    private fun setControls(controls: List<Control>, actionColor: Int) {
        footer.removeAllViews()
        activeControls.clear()
        footer.alpha = 1f
        controls.forEachIndexed { index, control ->
            val color = if (index == 0) actionColor else 0xFFF9F4EA.toInt()
            footer.addView(button(control.label, color) {
                control.action()
                refreshActiveControls()
            }.apply {
                contentDescription = control.description
                if (control.customSound) tag = "no_ui_click"
                if (controls.size == 4) textSize = 22f
                control.isActive?.let { isActive ->
                    isCheckable = true
                    activeControls.add(this to isActive)
                }
                control.whilePressed?.let { hold ->
                    setOnTouchListener { view, event ->
                        when (event.actionMasked) {
                            MotionEvent.ACTION_DOWN -> {
                                view.isPressed = true
                                hold(true)
                            }
                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                view.isPressed = false
                                hold(false)
                            }
                        }
                        true
                    }
                }
            }, LinearLayout.LayoutParams(0, -1, 1f).apply {
                if (index > 0) marginStart = dp(8)
            })
        }
        refreshActiveControls()
    }

    private fun refreshActiveControls() {
        for ((button, isActive) in activeControls) {
            val selected = isActive()
            button.isChecked = selected
            val fill = if (selected) 0xFF231E1A.toInt() else 0xFFF9F4EA.toInt()
            if (button.backgroundTintList?.defaultColor != fill) {
                button.backgroundTintList = ColorStateList.valueOf(fill)
                button.setTextColor(if (selected) 0xFFF9F4EA.toInt() else 0xFF231E1A.toInt())
            }
        }
    }

    private fun close() {
        round?.let { current ->
            current.board.runFrames(false)
            saveRound(current)
        }
        parentFragmentManager.popBackStack()
    }

    private fun row() = LinearLayout(requireContext()).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    private val editorialInk = Color.parseColor("#231E1A")
    private val editorialIvory = Color.parseColor("#F9F4EA")

    private fun button(label: String, tint: Int, action: () -> Unit) = MaterialButton(requireContext()).apply {
        text = label
        isAllCaps = false
        val isDark = ColorUtils.calculateLuminance(tint) < 0.42
        setTextColor(if (isDark) editorialIvory else editorialInk)
        typeface = Typeface.DEFAULT_BOLD
        textSize = 13f
        minHeight = dp(48)
        minimumHeight = dp(48)
        minWidth = 0
        insetTop = 0
        insetBottom = 0
        elevation = 0f
        setPadding(dp(6), dp(6), dp(6), dp(6))
        backgroundTintList = ColorStateList.valueOf(tint)
        strokeColor = ColorStateList.valueOf(editorialInk)
        strokeWidth = dp(2)
        cornerRadius = dp(12)
        setOnClickListener { action() }
    }

    private fun text(label: String, size: Float, bold: Boolean = false) = TextView(requireContext()).apply {
        text = label
        textSize = size
        setTextColor(0xFF231E1A.toInt())
        if (bold) typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
    }

    private fun surface(tint: Int, radius: Int) = GradientDrawable().apply {
        setColor(tint)
        setStroke(dp(2), 0xFF231E1A.toInt())
        cornerRadius = dp(radius).toFloat()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density + .5f).toInt()
}
