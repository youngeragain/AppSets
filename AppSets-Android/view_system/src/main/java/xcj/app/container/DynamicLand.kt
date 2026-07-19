package xcj.app.container

import android.graphics.BlurMaskFilter
import android.graphics.Paint as NativePaint
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

/**
 * 灵动岛 (Dynamic Island) 极致Q弹版实现
 * 优化点：
 * 1. 3D 翻转 (Y 轴) + 丝滑液体质感动画。
 * 2. 边缘发光效果，随展开状态增强。
 * 3. 动态对齐物理刘海/挖孔区域。
 * 4. 拖拽变形效果，带有边界限制。
 * 5. 颜色动态切换：收起为黑色，展开为白色。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DynamicLand() {
    var isExpanded by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    // --- 动画配置 ---
    val fluidBouncySpec = spring<Dp>(
        dampingRatio = 0.55f,
        stiffness = 180f
    )

    // 1. 基础宽高动画
    val islandWidth by animateDpAsState(
        targetValue = if (isExpanded) 340.dp else 126.dp,
        animationSpec = fluidBouncySpec,
        label = "Width"
    )

    val islandHeight by animateDpAsState(
        targetValue = if (isExpanded) 180.dp else 38.dp,
        animationSpec = fluidBouncySpec,
        label = "Height"
    )

    val cornerRadius by animateDpAsState(
        targetValue = if (isExpanded) 42.dp else 20.dp,
        animationSpec = fluidBouncySpec,
        label = "Corner"
    )

    // 2. 颜色动画：收起黑色，展开白色
    val islandColor by animateColorAsState(
        targetValue = if (isExpanded) Color.White else Color.Black,
        animationSpec = tween(durationMillis = 400),
        label = "Color"
    )

    // 3. Y 轴 3D 翻转动画
    val rotationY by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = spring(
            dampingRatio = 0.7f,
            stiffness = 180f
        ),
        label = "RotationY"
    )

    // 4. 按住时的动态放大逻辑
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && !isExpanded) 1.4f else 1.0f,
        animationSpec = if (isPressed && !isExpanded) {
            tween(durationMillis = 2000, easing = FastOutSlowInEasing)
        } else {
            spring(
                dampingRatio = 0.5f,
                stiffness = Spring.StiffnessLow
            )
        },
        label = "PressScale"
    )

    // 5. 展开状态的微调缩放
    val expandedScale by animateFloatAsState(
        targetValue = if (isExpanded) 1.01f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessVeryLow
        ),
        label = "ExpandedScale"
    )

    val finalScale = if (isExpanded) expandedScale else pressScale

    // 6. 拖拽变形效果
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    val maxDragDist = 120f

    val animatedDragOffset by animateOffsetAsState(
        targetValue = dragOffset,
        animationSpec = spring(
            dampingRatio = 0.6f,
            stiffness = Spring.StiffnessLow
        ),
        label = "DragOffset"
    )

    // 获取刘海屏（Display Cutout）的 Insets 信息
    val cutoutInsets = WindowInsets.displayCutout.asPaddingValues()
    val cutoutTop = cutoutInsets.calculateTopPadding()
    val topPadding = remember(cutoutTop) {
        when {
            cutoutTop > 38.dp -> (cutoutTop - 38.dp) / 2 + 2.dp
            cutoutTop > 0.dp -> 2.dp
            else -> 12.dp
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier
                .padding(top = topPadding)
                .graphicsLayer {
                    val dx = animatedDragOffset.x
                    val dy = animatedDragOffset.y
                    translationX = dx * 0.35f
                    translationY = (finalScale - 1f) * 10f + dy * 0.35f
                    val stretchX = ((abs(dx) * 0.0025f) - (abs(dy) * 0.001f)).coerceIn(-0.15f, 0.3f)
                    val stretchY = ((abs(dy) * 0.0025f) - (abs(dx) * 0.001f)).coerceIn(-0.15f, 0.3f)
                    scaleX = finalScale + stretchX
                    scaleY = finalScale + stretchY
                    this.rotationY = rotationY
                    cameraDistance = 15f * density
                }
                .drawBehind {
                    // 发光颜色随主体颜色调整，白色背景时发光透明度降低
                    val glowColor =
                        if (isExpanded) Color.Black.copy(alpha = 0.1f) else Color.White.copy(alpha = 0.15f)
                    val blurRadius = if (isExpanded) 12.dp.toPx() else 6.dp.toPx()

                    drawIntoCanvas { canvas ->
                        val paint = NativePaint().apply {
                            color = glowColor.toArgb()
                            isAntiAlias = true
                            maskFilter = BlurMaskFilter(blurRadius, BlurMaskFilter.Blur.OUTER)
                        }
                        canvas.nativeCanvas.drawRoundRect(
                            0f, 0f, size.width, size.height,
                            cornerRadius.toPx(), cornerRadius.toPx(),
                            paint
                        )
                    }
                }
                .width(islandWidth)
                .height(islandHeight)
                .clip(RoundedCornerShape(cornerRadius))
                .background(islandColor) // 应用动画颜色
                .pointerInput(isExpanded) {
                    detectDragGestures(
                        onDragEnd = { dragOffset = Offset.Zero },
                        onDragCancel = { dragOffset = Offset.Zero },
                        onDrag = { change, amount ->
                            change.consume()
                            val newX = (dragOffset.x + amount.x).coerceIn(-maxDragDist, maxDragDist)
                            val newY = (dragOffset.y + amount.y).coerceIn(-maxDragDist, maxDragDist)
                            dragOffset = Offset(newX, newY)
                            if (isExpanded && dragOffset.y < -80) {
                                isExpanded = false
                                dragOffset = Offset.Zero
                            }
                        }
                    )
                }
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onLongClick = {
                        isExpanded = !isExpanded
                    },
                    onClick = { }
                )
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = 0.6f,
                        stiffness = Spring.StiffnessLow
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier.graphicsLayer {
                    this.rotationY = if (rotationY > 90f) 180f else 0f
                }
            ) {
                if (isExpanded) {
                    ExpandedIslandContent()
                } else {
                    CollapsedIslandContent()
                }
            }
        }
    }
}

@Composable
fun CollapsedIslandContent() {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
        )
        Text(
            text = "",
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
        )
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
        )
    }
}

@Composable
fun ExpandedIslandContent() {
    // 因为展开后背景变白，所以文字颜色改为黑色
    val contentColor = Color.Black
    val secondaryColor = Color.Gray

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFFEEEEEE)) // 稍微深一点的灰白
            )
            Column {
                Text(
                    text = "Light Mode Island",
                    color = contentColor,
                    fontSize = 18.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                )
                Text(text = "Dynamic Color Transition", color = secondaryColor, fontSize = 14.sp)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape)
                .background(Color(0xFFDDDDDD))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.7f)
                    .fillMaxHeight()
                    .background(contentColor)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.SkipPrevious,
                contentDescription = "Previous",
                tint = contentColor,
                modifier = Modifier.size(32.dp)
            )
            Icon(
                imageVector = Icons.Default.Pause,
                contentDescription = "Pause",
                tint = contentColor,
                modifier = Modifier.size(32.dp)
            )
            Icon(
                imageVector = Icons.Default.SkipNext,
                contentDescription = "Next",
                tint = contentColor,
                modifier = Modifier.size(32.dp)
            )
        }
    }
}
