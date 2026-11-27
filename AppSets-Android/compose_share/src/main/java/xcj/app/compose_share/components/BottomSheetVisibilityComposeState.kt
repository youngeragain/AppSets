package xcj.app.compose_share.components

data class DesignModalBottomSheetProperties(
    var shouldDismissOnBackPress: Boolean = true,
    var shouldDismissOnClickOutside: Boolean = true,
    var autoReset: Boolean = true,
    /** Kept for source compatibility with existing callers; the centered dialog handles insets itself. */
    var edgeToEdge: Boolean = false,
)

class BottomSheetVisibilityComposeState(
    val bottomSheetProperties: DesignModalBottomSheetProperties = DesignModalBottomSheetProperties()
) : ProgressiveVisibilityComposeState() {

    fun makeCannotDismiss() {
        bottomSheetProperties.shouldDismissOnBackPress = false
        bottomSheetProperties.shouldDismissOnClickOutside = false
    }

    fun makeCanDismiss() {
        bottomSheetProperties.shouldDismissOnBackPress = true
        bottomSheetProperties.shouldDismissOnClickOutside = true
    }

    fun resetIfNeeded() {
        if (bottomSheetProperties.autoReset) {
            makeCanDismiss()
            bottomSheetProperties.edgeToEdge = false
        }
    }
}
