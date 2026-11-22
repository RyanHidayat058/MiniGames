package com.ryan.minigames.ui.splash

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.TextPaint
import android.text.style.CharacterStyle
import android.view.View
import android.view.animation.LinearInterpolator
import android.view.animation.PathInterpolator
import android.window.SplashScreenView
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.annotation.RequiresApi
import androidx.appcompat.app.AppCompatActivity
import androidx.core.animation.doOnEnd
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnPreDraw
import androidx.lifecycle.lifecycleScope
import com.ryan.minigames.MainActivity
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.R
import com.ryan.minigames.databinding.ActivitySplashBinding
import com.ryan.minigames.ui.auth.AuthActivity
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.math.roundToInt

@SuppressLint("CustomSplashScreen")
class SplashActivity : AppCompatActivity() {
    private companion object {
        const val SYSTEM_ICON_SIZE_DP = 288f
        const val SYSTEM_ICON_VIEWPORT_DP = 192f
    }

    private lateinit var binding: ActivitySplashBinding
    private val ease = PathInterpolator(0.25f, 0.10f, 0.25f, 1f)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        binding = ActivitySplashBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, windowInsets ->
            val insets = windowInsets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            view.setPadding(insets.left, insets.top, insets.right, insets.bottom)
            windowInsets
        }

        val animate = ValueAnimator.areAnimatorsEnabled()
        val letters = if (animate) prepareTitle() else emptyList()
        val animateSystemLogo = if (animate && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            prepareSystemLogoTransition()
        } else null

        val session = lifecycleScope.async {
            MiniGamesApplication.instance.preferences.userSession.firstOrNull()
        }
        binding.root.doOnPreDraw {
            if (animateSystemLogo != null) alignLogoWithLaunchScreen()
            lifecycleScope.launch {
                if (animate) {
                    animateSystemLogo?.invoke()
                    animateTitle(letters)
                    delay(220L)
                }

                val destination = if (session.await() == null) AuthActivity::class.java else MainActivity::class.java
                startActivity(Intent(this@SplashActivity, destination))
                if (animate) overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
                finish()
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun prepareSystemLogoTransition(): suspend () -> Unit {
        val systemSplash = CompletableDeferred<SplashScreenView>()
        splashScreen.setOnExitAnimationListener { view ->
            if (!systemSplash.complete(view)) view.remove()
        }
        return {
            // Warm starts can have no system splash to hand off.
            val layer = withTimeoutOrNull(280L) { systemSplash.await() }
            if (layer == null) {
                systemSplash.cancel()
                settleAppLogo()
            } else {
                moveSystemLogo(layer)
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private suspend fun moveSystemLogo(layer: SplashScreenView) {
        val source = layer.iconView
        val target = binding.ivSplashLogo
        if (source == null || source.width <= 0 || target.width <= 0) {
            layer.remove()
            settleAppLogo()
            return
        }
        target.scaleX = 1f
        target.scaleY = 1f
        target.translationY = 0f
        try {
            val sourceCenter = source.centerOnScreen()
            val targetCenter = target.centerOnScreen()
            val offsetX = targetCenter.first - sourceCenter.first
            val offsetY = targetCenter.second - sourceCenter.second
            // The source view measures the foreground viewport of the larger artwork canvas.
            val artworkWidth = source.width * (SYSTEM_ICON_SIZE_DP / SYSTEM_ICON_VIEWPORT_DP)
            val scale = target.width / artworkWidth

            animateFor(440L) { fraction ->
                val motion = ease.getInterpolation(fraction)
                source.translationX = offsetX * motion
                source.translationY = offsetY * motion
                source.scaleX = 1f + (scale - 1f) * motion
                source.scaleY = source.scaleX
            }
            animateFor(110L) { fraction -> layer.alpha = 1f - fraction }
        } finally {
            layer.remove()
        }
    }

    private suspend fun settleAppLogo() {
        val logo = binding.ivSplashLogo
        val initialScale = logo.scaleX
        val initialOffset = logo.translationY
        animateFor(340L) { fraction ->
            val motion = ease.getInterpolation(fraction)
            logo.scaleX = initialScale + (1f - initialScale) * motion
            logo.scaleY = logo.scaleX
            logo.translationY = initialOffset * (1f - motion)
        }
    }

    private fun alignLogoWithLaunchScreen() {
        val logo = binding.ivSplashLogo
        if (logo.width <= 0) return
        val scale = SYSTEM_ICON_SIZE_DP * resources.displayMetrics.density / logo.width
        logo.translationY = binding.root.centerOnScreen().second - logo.centerOnScreen().second
        logo.scaleX = scale
        logo.scaleY = scale
    }

    private fun View.centerOnScreen(): Pair<Float, Float> {
        val location = IntArray(2)
        getLocationOnScreen(location)
        return (location[0] + width * 0.5f) to (location[1] + height * 0.5f)
    }

    private fun prepareTitle(): List<LetterReveal> {
        val title = getString(R.string.splash_title)
        val label = SpannableString(title)
        val rise = 4f * resources.displayMetrics.density
        val letters = title.indices.filterNot { title[it].isWhitespace() }.map { index ->
            LetterReveal(rise).also {
                label.setSpan(it, index, index + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        binding.tvSplashTitle.text = label
        return letters
    }

    private suspend fun animateTitle(letters: List<LetterReveal>) {
        val interval = 67L
        val letterDuration = 190L
        val duration = interval * letters.lastIndex + letterDuration
        animateFor(duration) { fraction ->
            val elapsed = duration * fraction
            letters.forEachIndexed { index, letter ->
                val progress = ((elapsed - index * interval) / letterDuration).coerceIn(0f, 1f)
                letter.progress = ease.getInterpolation(progress)
            }
            binding.tvSplashTitle.invalidate()
        }
        binding.tvSplashTitle.setText(R.string.splash_title)
    }

    private suspend fun animateFor(duration: Long, onFrame: (Float) -> Unit) =
        suspendCancellableCoroutine<Unit> { continuation ->
            val animator = ValueAnimator.ofFloat(0f, 1f).apply {
                this.duration = duration
                interpolator = LinearInterpolator()
                addUpdateListener { onFrame(it.animatedFraction) }
                doOnEnd { if (continuation.isActive) continuation.resume(Unit) }
            }
            continuation.invokeOnCancellation {
                animator.removeAllListeners()
                animator.cancel()
            }
            animator.start()
        }

    private class LetterReveal(private val rise: Float) : CharacterStyle() {
        var progress = 0f

        override fun updateDrawState(paint: TextPaint) {
            paint.alpha = (paint.alpha * progress).roundToInt()
            paint.baselineShift += (rise * (1f - progress)).roundToInt()
        }
    }
}
