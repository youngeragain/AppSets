package xcj.app.appsets.ui.compose.media.video

import android.content.Context
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import kotlin.math.abs

/**
 * [PlayerView] with pinch-to-zoom and pan support.
 *
 * The video surface is rendered with a [android.view.TextureView] (configured in
 * `view_zoomable_player.xml`) so that scale and translation transformations are
 * applied to the video itself. The player controls stay outside the transformed
 * surface and therefore keep their normal size.
 */
@UnstableApi
class ZoomablePlayerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : PlayerView(context, attrs, defStyleAttr) {

    companion object {
        const val MIN_SCALE = 1f
        const val MAX_SCALE = 8f
        private const val DEFAULT_DOUBLE_TAP_SCALE = 2f
        private const val ZOOM_ANIMATION_MS = 260L
    }

    var onZoomChanged: ((Float) -> Unit)? = null

    private var scale = MIN_SCALE
    private var offsetX = 0f
    private var offsetY = 0f

    private var panning = false
    private var doubleTapDetected = false
    private var parentInterceptDisallowed = false
    private var lastTouchX = 0f
    private var lastTouchY = 0f
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop

    private val scaleDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
                // Keep the gesture for the zoom: the feed pager must not scroll while
                // the user is pinching. Released in dispatchTouchEvent on ACTION_UP.
                updateParentInterceptDisallowed(true)
                return videoSurfaceView != null
            }

            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val targetScale = (scale * detector.scaleFactor)
                    .coerceIn(MIN_SCALE, MAX_SCALE)
                if (targetScale != scale) {
                    scale = targetScale
                    clampOffsets()
                    applyTransform()
                    notifyZoomChanged()
                }
                return true
            }

            override fun onScaleEnd(detector: ScaleGestureDetector) {
                // Do not release here: one finger is still down after a pinch, and
                // re-enabling pager interception at that point is what made the feed
                // scroll vertically right after (or during) a zoom.
            }
        }
    )

    private val gestureDetector = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                doubleTapDetected = true
                toggleZoom()
                performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                return true
            }
        }
    )

    init {
        // Keep the player itself clipped to its own bounds (the full screen), but let
        // the video surface draw outside its content frame. The content frame is
        // measured to the letterboxed video size (RESIZE_MODE_FIT); with clipping
        // enabled there, a zoomed video was cut at the initial video rect instead of
        // filling the whole player area.
        clipChildren = true
        clipToPadding = true
        allowSurfaceOverflow()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        // The surface view may only be attached to its content frame after the
        // player view itself is attached, so make sure the chain is open here too.
        allowSurfaceOverflow()
    }

    private fun allowSurfaceOverflow() {
        var parent = videoSurfaceView?.parent
        while (parent is ViewGroup && parent !== this) {
            parent.clipChildren = false
            parent.clipToPadding = false
            parent = parent.parent
        }
    }

    /**
     * View whose transforms implement the zoom.
     *
     * Scaling the surface view alone only works if every ancestor lets it overflow,
     * and the content frame is measured to the letterboxed video rect (so its parent
     * can clip there too). Scaling the content frame itself keeps the video inside its
     * own parent and only relies on the [PlayerView] bounds, so the zoomed picture can
     * fill the whole player area instead of stopping at the initial video rect.
     */
    private val transformTarget: View?
        get() = (videoSurfaceView?.parent as? View) ?: videoSurfaceView

    /**
     * Blocks the ancestors (the vertical feed pager) from intercepting the touch
     * stream. Called when a pinch starts or while a zoomed video is being panned.
     */
    private fun updateParentInterceptDisallowed(disallow: Boolean) {
        if (parentInterceptDisallowed == disallow) {
            return
        }
        parentInterceptDisallowed = disallow
        parent?.requestDisallowInterceptTouchEvent(disallow)
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        val handled = handleTouchEvent(ev)
        if (ev.actionMasked == MotionEvent.ACTION_UP ||
            ev.actionMasked == MotionEvent.ACTION_CANCEL
        ) {
            // The whole gesture is over, let the feed pager scroll again.
            updateParentInterceptDisallowed(false)
        }
        return handled
    }

    private fun handleTouchEvent(ev: MotionEvent): Boolean {
        gestureDetector.onTouchEvent(ev)
        if (doubleTapDetected) {
            if (ev.actionMasked == MotionEvent.ACTION_UP ||
                ev.actionMasked == MotionEvent.ACTION_CANCEL
            ) {
                doubleTapDetected = false
            }
            return true
        }

        val panMode = scale > MIN_SCALE + 0.01f && !isControllerFullyVisible
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                // A zoomed video is panned by a single finger, so the pager must not
                // take over that gesture.
                updateParentInterceptDisallowed(panMode)
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                // A second finger means a pinch is starting. Block the pager here,
                // before ScaleGestureDetector has seen enough movement to begin,
                // otherwise a small vertical drift scrolls the feed while zooming.
                updateParentInterceptDisallowed(true)
                cancelSuperTouch(ev)
            }
        }
        scaleDetector.onTouchEvent(ev)
        if (scaleDetector.isInProgress || ev.pointerCount > 1) {
            return true
        }

        if (panMode) {
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    lastTouchX = ev.x
                    lastTouchY = ev.y
                    panning = false
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = ev.x - lastTouchX
                    val dy = ev.y - lastTouchY
                    if (!panning && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                        panning = true
                        cancelSuperTouch(ev)
                    }
                    if (panning) {
                        offsetX += dx
                        offsetY += dy
                        lastTouchX = ev.x
                        lastTouchY = ev.y
                        clampOffsets()
                        applyTransform()
                        return true
                    }
                }

                MotionEvent.ACTION_UP,
                MotionEvent.ACTION_CANCEL,
                    -> {
                    if (panning) {
                        panning = false
                        return true
                    }
                }
            }
        }
        return super.dispatchTouchEvent(ev)
    }

    private fun cancelSuperTouch(ev: MotionEvent) {
        val cancelEvent = MotionEvent.obtain(ev)
        cancelEvent.action = MotionEvent.ACTION_CANCEL
        super.dispatchTouchEvent(cancelEvent)
        cancelEvent.recycle()
    }

    private fun applyTransform() {
        val target = transformTarget ?: return
        target.animate().cancel()
        allowSurfaceOverflow()
        target.scaleX = scale
        target.scaleY = scale
        target.translationX = offsetX
        target.translationY = offsetY
    }

    private fun clampOffsets() {
        val target = transformTarget ?: return
        if (scale <= MIN_SCALE) {
            offsetX = 0f
            offsetY = 0f
            return
        }
        // The content frame is centred in the player, so the content may pan until its
        // scaled edge reaches the player edge. Clamping to the player viewport (instead
        // of the content rect) also makes deep zooms (up to MAX_SCALE) usable: the
        // whole screen area stays covered instead of exposing the letterbox.
        val maxX = ((target.width * scale - width) / 2f).coerceAtLeast(0f)
        val maxY = ((target.height * scale - height) / 2f).coerceAtLeast(0f)
        offsetX = offsetX.coerceIn(-maxX, maxX)
        offsetY = offsetY.coerceIn(-maxY, maxY)
    }

    private fun notifyZoomChanged() {
        onZoomChanged?.invoke(scale)
    }

    fun resetZoom(animated: Boolean = true) {
        zoomTo(MIN_SCALE, animated)
    }

    fun zoomTo(targetScale: Float, animated: Boolean = true) {
        val target = targetScale.coerceIn(MIN_SCALE, MAX_SCALE)
        scale = target
        offsetX = 0f
        offsetY = 0f
        val view = transformTarget
        if (view != null) {
            view.animate().cancel()
            if (animated) {
                view.animate()
                    .scaleX(target)
                    .scaleY(target)
                    .translationX(0f)
                    .translationY(0f)
                    .setDuration(ZOOM_ANIMATION_MS)
                    .setInterpolator(DecelerateInterpolator())
                    .start()
            } else {
                view.scaleX = target
                view.scaleY = target
                view.translationX = 0f
                view.translationY = 0f
            }
        }
        notifyZoomChanged()
    }

    private fun toggleZoom() {
        zoomTo(
            if (scale > MIN_SCALE + 0.05f) MIN_SCALE else DEFAULT_DOUBLE_TAP_SCALE,
            animated = true
        )
    }
}
