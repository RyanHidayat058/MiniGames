package com.ryan.minigames.audio

import android.view.ActionMode
import android.view.KeyEvent
import android.view.Menu
import android.view.MenuItem
import android.view.MotionEvent
import android.view.SearchEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.EditText
import android.widget.SeekBar
import kotlin.math.abs

/**
 * Marker interface for custom game views that already play their own touch SFX
 * so the global UI button click sound does not double-trigger on them.
 */
interface HasCustomTouchSound

object UiClickSoundHelper {

    fun attachToWindow(window: Window?, onUiClick: () -> Unit) {
        val win = window ?: return
        val original = win.callback ?: return
        if (original is ClickSoundWindowCallback) return
        win.callback = ClickSoundWindowCallback(win, original, onUiClick)
    }

    private class ClickSoundWindowCallback(
        private val window: Window,
        private val delegate: Window.Callback,
        private val onUiClick: () -> Unit
    ) : Window.Callback {

        private var downX = 0f
        private var downY = 0f
        private var downTime = 0L
        private val touchSlop = ViewConfiguration.get(window.context).scaledTouchSlop.toFloat()

        override fun dispatchTouchEvent(event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    downTime = event.eventTime
                }
                MotionEvent.ACTION_UP -> {
                    val dx = abs(event.rawX - downX)
                    val dy = abs(event.rawY - downY)
                    val dt = event.eventTime - downTime
                    if (dx <= touchSlop && dy <= touchSlop && dt in 0..450) {
                        val decor = window.decorView
                        if (shouldPlayClickAt(decor, event.rawX, event.rawY)) {
                            onUiClick()
                        }
                    }
                }
            }
            return delegate.dispatchTouchEvent(event)
        }

        private fun shouldPlayClickAt(root: View, rawX: Float, rawY: Float): Boolean {
            val target = findDeepestVisibleView(root, rawX, rawY) ?: return false
            var cur: View? = target
            var foundClickable = false
            while (cur != null) {
                if (cur is HasCustomTouchSound || cur is SeekBar || cur is EditText || cur.tag == "no_ui_click") {
                    return false
                }
                if (cur.isClickable && cur.isEnabled) {
                    foundClickable = true
                }
                cur = cur.parent as? View
            }
            return foundClickable
        }

        private fun findDeepestVisibleView(view: View, rawX: Float, rawY: Float): View? {
            if (view.visibility != View.VISIBLE || view.alpha <= 0.01f) return null
            val loc = IntArray(2)
            view.getLocationOnScreen(loc)
            val left = loc[0].toFloat()
            val top = loc[1].toFloat()
            val right = left + view.width
            val bottom = top + view.height
            if (rawX < left || rawX > right || rawY < top || rawY > bottom) return null

            if (view is ViewGroup) {
                for (i in view.childCount - 1 downTo 0) {
                    val hit = findDeepestVisibleView(view.getChildAt(i), rawX, rawY)
                    if (hit != null) return hit
                }
            }
            return view
        }

        override fun dispatchKeyEvent(event: KeyEvent?) = delegate.dispatchKeyEvent(event)
        override fun dispatchKeyShortcutEvent(event: KeyEvent?) = delegate.dispatchKeyShortcutEvent(event)
        override fun dispatchTrackballEvent(event: MotionEvent?) = delegate.dispatchTrackballEvent(event)
        override fun dispatchGenericMotionEvent(event: MotionEvent?) = delegate.dispatchGenericMotionEvent(event)
        override fun dispatchPopulateAccessibilityEvent(event: AccessibilityEvent?) = delegate.dispatchPopulateAccessibilityEvent(event)
        override fun onCreatePanelView(featureId: Int): View? = delegate.onCreatePanelView(featureId)
        override fun onCreatePanelMenu(featureId: Int, menu: Menu) = delegate.onCreatePanelMenu(featureId, menu)
        override fun onPreparePanel(featureId: Int, view: View?, menu: Menu) = delegate.onPreparePanel(featureId, view, menu)
        override fun onMenuOpened(featureId: Int, menu: Menu) = delegate.onMenuOpened(featureId, menu)
        override fun onMenuItemSelected(featureId: Int, item: MenuItem) = delegate.onMenuItemSelected(featureId, item)
        override fun onWindowAttributesChanged(attrs: WindowManager.LayoutParams?) = delegate.onWindowAttributesChanged(attrs)
        override fun onContentChanged() = delegate.onContentChanged()
        override fun onWindowFocusChanged(hasFocus: Boolean) = delegate.onWindowFocusChanged(hasFocus)
        override fun onAttachedToWindow() = delegate.onAttachedToWindow()
        override fun onDetachedFromWindow() = delegate.onDetachedFromWindow()
        override fun onPanelClosed(featureId: Int, menu: Menu) = delegate.onPanelClosed(featureId, menu)
        override fun onSearchRequested() = delegate.onSearchRequested()
        override fun onSearchRequested(searchEvent: SearchEvent?) = delegate.onSearchRequested(searchEvent)
        override fun onWindowStartingActionMode(callback: ActionMode.Callback?): ActionMode? = delegate.onWindowStartingActionMode(callback)
        override fun onWindowStartingActionMode(callback: ActionMode.Callback?, type: Int): ActionMode? = delegate.onWindowStartingActionMode(callback, type)
        override fun onActionModeStarted(mode: ActionMode?) = delegate.onActionModeStarted(mode)
        override fun onActionModeFinished(mode: ActionMode?) = delegate.onActionModeFinished(mode)
    }
}
