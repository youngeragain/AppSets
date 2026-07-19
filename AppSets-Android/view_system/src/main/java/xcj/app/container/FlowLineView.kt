package xcj.app.container

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View

/**
 * 稳定的带流动效果的线条View。
 * 优化点：
 * 1. 统一使用静态共享的 Paint 对象。
 * 2. 缓存 DashPathEffect。由于所有 View 在同一帧通常共享相同的相位和参数，
 *    静态缓存确保每帧只创建一个 DashPathEffect 对象，避免内存抖动。
 */
class FlowLineView : View {

    companion object {
        // 共享 Paint 对象
        private val sharedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }

        // 静态缓存 DashPathEffect 及其对应的参数
        private var cachedEffect: DashPathEffect? = null
        private var lastDashWidth = -1f
        private var lastDashGap = -1f
        private var lastPhase = -1f

        /**
         * 获取当前参数下的 DashPathEffect 实例。
         */
        private fun getSharedEffect(
            dashWidth: Float,
            dashGap: Float,
            phase: Float
        ): DashPathEffect {
            if (cachedEffect == null ||
                lastDashWidth != dashWidth ||
                lastDashGap != dashGap ||
                lastPhase != phase
            ) {
                cachedEffect = DashPathEffect(floatArrayOf(dashWidth, dashGap), phase)
                lastDashWidth = dashWidth
                lastDashGap = dashGap
                lastPhase = phase
            }
            return cachedEffect!!
        }
    }

    private val path = Path()

    /** 流动相位偏移量 */
    var flowPhase: Float = 0f
        set(value) {
            if (field != value) {
                field = value
                postInvalidateOnAnimation()
            }
        }

    // --- 可配置属性 ---
    var lineColor: Int = 0xFF4285F4.toInt()
    var lineWidth: Float = 10f
    var dashWidth: Float = 40f
    var dashGap: Float = 20f

    constructor(context: Context?) : super(context)
    constructor(context: Context?, attrs: AttributeSet?) : super(context, attrs)
    constructor(context: Context?, attrs: AttributeSet?, defStyleAttr: Int) : super(
        context,
        attrs,
        defStyleAttr
    )

    constructor(
        context: Context?,
        attrs: AttributeSet?,
        defStyleAttr: Int,
        defStyleRes: Int
    ) : super(context, attrs, defStyleAttr, defStyleRes)

    @SuppressLint("DrawAllocation")
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        // 1. 获取共享的虚线效果对象
        val effect = getSharedEffect(dashWidth, dashGap, flowPhase)

        // 2. 配置共享的 Paint 对象
        sharedPaint.color = lineColor
        sharedPaint.strokeWidth = lineWidth
        sharedPaint.pathEffect = effect

        // 3. 执行绘制
        if (path.isEmpty) {
            val centerY = height / 2f
            canvas.drawLine(
                paddingLeft.toFloat(),
                centerY,
                (width - paddingRight).toFloat(),
                centerY,
                sharedPaint
            )
        } else {
            canvas.drawPath(path, sharedPaint)
        }
    }

    /**
     * 设置自定义路径
     */
    fun setCustomPath(customPath: Path) {
        path.set(customPath)
        postInvalidateOnAnimation()
    }

    /**
     * 清除自定义路径
     */
    fun clearCustomPath() {
        path.reset()
        postInvalidateOnAnimation()
    }
}