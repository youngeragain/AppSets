package xcj.app.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Generates the full baseline profile for the app's main user journeys.
 *
 * Unlike [StartupProfileGenerator], this profile covers interactions after the
 * first frame (scrolling, app details, tools, the login-gated create flow and
 * search), so it is used for ART compilation while
 * [StartupProfileGenerator] is used for dex layout optimization.
 */
@RunWith(AndroidJUnit4::class)
@LargeTest
class BaselineProfileGenerator {

    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() {
        val packageName = InstrumentationRegistry.getArguments().getString("targetAppId")
            ?: throw Exception("targetAppId not passed as instrumentation runner arg")
        val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

        rule.collect(
            packageName = packageName,
            // Generate a baseline profile (not a startup-only profile).
            includeInStartupProfile = false
        ) {
            pressHome()
            startActivityAndWait()
            waitForMainContent(device, packageName)

            runCatching { scrollAppGrid(device) }
            runCatching { openAppDetailsAndReturn(device) }
            runCatching { openToolsAndReturn(device) }
            runCatching { openCreateAppAndReturn(device) }
            runCatching { searchAndReturn(device) }
            runCatching { openExploreAndReturn(device) }
        }
    }
}

private fun waitForMainContent(device: UiDevice, packageName: String) {
    device.wait(Until.hasObject(By.pkg(packageName).depth(0)), 15_000)
    device.wait(Until.hasObject(By.scrollable(true)), 10_000)
    device.waitForIdle(2_000)
}

private fun scrollAppGrid(device: UiDevice) {
    val width = device.displayWidth
    val height = device.displayHeight
    repeat(2) {
        device.swipe(
            width / 2,
            (height * 0.72f).toInt(),
            width / 2,
            (height * 0.28f).toInt(),
            20
        )
        device.waitForIdle(400)
    }
    repeat(2) {
        device.swipe(
            width / 2,
            (height * 0.28f).toInt(),
            width / 2,
            (height * 0.72f).toInt(),
            20
        )
        device.waitForIdle(400)
    }
}

private fun openAppDetailsAndReturn(device: UiDevice) {
    val height = device.displayHeight
    val firstGridItem = device.findObjects(By.clickable(true)).firstOrNull {
        val bounds = it.visibleBounds
        bounds.top > height * 0.10f &&
                bounds.bottom < height * 0.80f &&
                bounds.height() < height * 0.15f
    }
    firstGridItem?.click()
    device.waitForIdle(1_500)
    device.pressBack()
    device.waitForIdle(1_000)
}

private fun openToolsAndReturn(device: UiDevice) {
    val toolsAction = bottomBarActions(device).getOrNull(1)
    toolsAction?.click()
    device.waitForIdle(1_500)
    scrollContentOnce(device)
    device.pressBack()
    device.waitForIdle(1_000)
}

private fun openCreateAppAndReturn(device: UiDevice) {
    val createAction = bottomBarActions(device).getOrNull(2)
    createAction?.click()
    device.waitForIdle(1_500)
    device.pressBack()
    device.waitForIdle(1_000)
}

private fun searchAndReturn(device: UiDevice) {
    val searchBar = bottomBarActions(device).maxByOrNull { it.visibleBounds.width() }
    searchBar?.click()
    device.waitForIdle(1_200)

    runCatching {
        device.wait(Until.hasObject(By.clazz("android.widget.EditText")), 3_000)
        device.findObject(By.clazz("android.widget.EditText"))?.text = "QQ"
        device.waitForIdle(2_000)
    }

    device.pressBack()
    device.waitForIdle(600)
    // The first back may only dismiss the keyboard; leave the search page too.
    if (device.hasObject(By.clazz("android.widget.EditText"))) {
        device.pressBack()
        device.waitForIdle(600)
    }
}

private fun openExploreAndReturn(device: UiDevice) {
    val width = device.displayWidth
    val height = device.displayHeight
    // The explore tab is the fourth main tab on the home screen.
    device.click((width * 0.434f).toInt(), (height * 0.945f).toInt())
    device.waitForIdle(1_500)
    scrollContentOnce(device)
    device.waitForIdle(500)
    // The app-center tab is always the first item in the bottom bar.
    bottomBarActions(device).firstOrNull()?.click()
    device.waitForIdle(1_000)
}

private fun scrollContentOnce(device: UiDevice) {
    val width = device.displayWidth
    val height = device.displayHeight
    device.swipe(
        width / 2,
        (height * 0.75f).toInt(),
        width / 2,
        (height * 0.30f).toInt(),
        20
    )
    device.waitForIdle(500)
}

private fun bottomBarActions(device: UiDevice): List<UiObject2> {
    val height = device.displayHeight
    return device.findObjects(By.clickable(true))
        .filter { it.visibleBounds.top > height * 0.9f }
        .sortedBy { it.visibleBounds.left }
}
