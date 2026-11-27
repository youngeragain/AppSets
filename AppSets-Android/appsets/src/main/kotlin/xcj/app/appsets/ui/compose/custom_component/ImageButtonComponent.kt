package xcj.app.appsets.ui.compose.custom_component

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.dp

@Composable
fun ImageButtonComponent(
    modifier: Modifier = Modifier,
    useImage: Boolean = true,
    uri: Any?,
    resRotate: Float = 0f,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    glass: Boolean = false,
    selected: Boolean = false,
) {
    val clickModifier = when {
        onLongClick != null -> Modifier.combinedClickable(
            onClick = { onClick?.invoke() },
            onLongClick = onLongClick
        )

        onClick != null -> Modifier.clickable(onClick = onClick)
        else -> Modifier
    }
    val backgroundModifier = if (glass) {
        Modifier
            .background(
                MaterialTheme.colorScheme.surfaceVariant.copy(
                    alpha = if (selected) 0.64f else 0.46f
                ),
                CircleShape
            )
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(
                    alpha = if (selected) 0.34f else 0.20f
                ),
                shape = CircleShape
            )
    } else {
        Modifier.background(MaterialTheme.colorScheme.outline, CircleShape)
    }
    if (uri == null) {
        Box(
            modifier = modifier
                .size(42.dp)
                .clip(CircleShape)
                .then(clickModifier)
        )
    } else {
        Box(
            modifier = modifier
                .size(42.dp)
                .then(backgroundModifier)
                .clip(CircleShape)
                .then(clickModifier),
            contentAlignment = Alignment.Center
        ) {
            if (useImage) {
                if (uri is Int) {
                    Image(
                        imageVector = ImageVector.vectorResource(id = uri),
                        modifier = Modifier
                            .size(20.dp)
                            .rotate(resRotate),
                        contentDescription = null
                    )
                } else {
                    AnyImage(
                        model = uri,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .rotate(resRotate)
                    )
                }
            } else {
                if (uri is Int) {
                    Icon(
                        imageVector = ImageVector.vectorResource(id = uri),
                        modifier = Modifier
                            .size(20.dp)
                            .rotate(resRotate),
                        contentDescription = null
                    )
                } else {
                    AnyImage(
                        model = uri,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .rotate(resRotate)
                    )
                }
            }
        }
    }
}

