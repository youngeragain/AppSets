@file:OptIn(ExperimentalMaterial3Api::class)

package xcj.app.appsets.ui.compose.apps

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import xcj.app.appsets.server.model.AppPlatform
import xcj.app.appsets.server.model.Application
import xcj.app.appsets.server.model.DownloadInfo
import xcj.app.appsets.server.model.ScreenshotInfo
import xcj.app.appsets.server.model.VersionInfo
import xcj.app.appsets.ui.compose.custom_component.AnyImage
import xcj.app.appsets.ui.compose.custom_component.DesignBackButton
import xcj.app.appsets.ui.compose.custom_component.HideNavBar
import xcj.app.appsets.ui.compose.custom_component.HorizontalOverscrollBox2
import xcj.app.appsets.ui.compose.custom_component.VerticalOverscrollBox
import xcj.app.compose_share.components.BackActionTopBar

@Composable
fun AppDetailsPage(
    application: Application?,
    onBackClick: () -> Unit,
    onGetApplicationClick: (Application, AppPlatform) -> Unit,
    onShowApplicationCreatorClick: (Application) -> Unit,
    onAddPlatformInfoClick: (AppPlatform?) -> Unit,
    onAddVersionInfoClick: (AppPlatform) -> Unit,
    onAddScreenshotInfoClick: (AppPlatform, VersionInfo) -> Unit,
    onAddDownloadInfoClick: (AppPlatform, VersionInfo) -> Unit,
    onDownloadInfoGetClick: (Application, DownloadInfo) -> Unit,
    onAppScreenshotClick: (ScreenshotInfo, List<ScreenshotInfo>) -> Unit,
    onJoinToChatClick: (Application) -> Unit,
) {
    HideNavBar()
    if (application == null) {
        Box(modifier = Modifier.fillMaxSize()) {
            Text(
                text = stringResource(xcj.app.appsets.R.string.no_corresponding_application_found),
                modifier = Modifier.align(Alignment.Center)
            )
            DesignBackButton(
                modifier = Modifier.align(Alignment.BottomCenter),
                onClick = onBackClick
            )
        }
        return
    }

    val platforms = application.platforms.orEmpty()
    var selectedPlatformPosition by remember(application.appId) {
        mutableIntStateOf(0)
    }
    val selectedPlatform = platforms.getOrNull(selectedPlatformPosition)
    val selectedPlatformHasDownloads = selectedPlatform?.versionInfos.orEmpty().any { version ->
        !version.downloadInfos.isNullOrEmpty()
    }

    VerticalOverscrollBox {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                AppHeader(
                    application = application,
                    downloadPlatform = selectedPlatform?.takeIf { selectedPlatformHasDownloads },
                    onGetApplicationClick = onGetApplicationClick,
                    onShowApplicationCreatorClick = onShowApplicationCreatorClick,
                    onJoinToChatClick = onJoinToChatClick
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                ) {
                    Spacer(modifier = Modifier.height(28.dp))
                    AppInformationCard(application = application)
                    Spacer(modifier = Modifier.height(28.dp))
                    PlatformAndVersionSection(
                        application = application,
                        platformPosition = selectedPlatformPosition,
                        onPlatformPositionChange = { selectedPlatformPosition = it },
                        onAddPlatformInfoClick = onAddPlatformInfoClick,
                        onAddVersionInfoClick = onAddVersionInfoClick,
                        onAddScreenshotInfoClick = onAddScreenshotInfoClick,
                        onAddDownloadInfoClick = onAddDownloadInfoClick,
                        onDownloadInfoGetClick = onDownloadInfoGetClick,
                        onAppScreenshotClick = onAppScreenshotClick
                    )
                }
                Spacer(modifier = Modifier.height(32.dp))
                Spacer(
                    modifier = Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars)
                )
            }

            BackActionTopBar(onBackClick = onBackClick)
        }
    }
}

@Composable
private fun AppHeader(
    application: Application,
    downloadPlatform: AppPlatform?,
    onGetApplicationClick: (Application, AppPlatform) -> Unit,
    onShowApplicationCreatorClick: (Application) -> Unit,
    onJoinToChatClick: (Application) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val displayName = application.bioName ?: application.name.orEmpty()
    // bioUrl is the resolved/pre-signed URL. iconUrl is often only a storage
    // key, so prefer bioUrl to avoid a permanently empty app icon.
    val iconModel = application.bioUrl ?: application.iconUrl
    val backgroundModel = application.bannerUrl?.takeIf { it.isNotBlank() }
        ?: application.bioUrl
        ?: application.iconUrl
    val updated = formatUpdateTime(application.updateTime)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 320.dp)
            .clip(
                RoundedCornerShape(
                    topStart = 0.dp,
                    topEnd = 0.dp,
                    bottomEnd = 32.dp,
                    bottomStart = 32.dp
                )
            )
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            colorScheme.surfaceVariant,
                            colorScheme.surface
                        )
                    )
                )
        )
        if (backgroundModel != null) {
            AnyImage(
                modifier = Modifier
                    .matchParentSize()
                    .blur(42.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded),
                model = backgroundModel
            )
        }
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            colorScheme.surface.copy(alpha = 0.24f),
                            colorScheme.surface.copy(alpha = 0.88f),
                            colorScheme.surface
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppIcon(
                    model = iconModel,
                    name = displayName,
                    modifier = Modifier
                        .size(88.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .border(
                            width = 1.dp,
                            color = colorScheme.onSurface.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(22.dp)
                        )
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!application.category.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = application.category.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                    if (!updated.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(xcj.app.appsets.R.string.updated, updated),
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimatedVisibility(
                    visible = downloadPlatform != null,
                    enter = fadeIn(tween(durationMillis = 180)) + expandHorizontally(
                        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
                        expandFrom = Alignment.Start
                    ),
                    exit = fadeOut(tween(durationMillis = 140)) + shrinkHorizontally(
                        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                        shrinkTowards = Alignment.Start
                    )
                ) {
                    downloadPlatform?.let { platform ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Button(
                                onClick = {
                                    onGetApplicationClick(application, platform)
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colorScheme.onSurface,
                                    contentColor = colorScheme.surface
                                )
                            ) {
                                Text(
                                    text = if (application.price.isNullOrEmpty()) {
                                        stringResource(xcj.app.appsets.R.string.get)
                                    } else {
                                        stringResource(
                                            xcj.app.appsets.R.string.get_x,
                                            application.price.orEmpty(),
                                            application.priceUnit.orEmpty()
                                        )
                                    }
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                    }
                }
                TextButton(
                    onClick = { onShowApplicationCreatorClick(application) },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = colorScheme.onSurfaceVariant
                    )
                ) {
                    Text(text = stringResource(xcj.app.appsets.R.string.creator_information))
                }
                Spacer(modifier = Modifier.width(8.dp))
                TextButton(
                    onClick = { onJoinToChatClick(application) },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = colorScheme.onSurfaceVariant
                    )
                ) {
                    Text(text = stringResource(xcj.app.appsets.R.string.chat))
                }
            }
        }
    }
}

@Composable
private fun AppIcon(
    model: Any?,
    name: String?,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val fallbackLetter = name?.firstOrNull()?.uppercaseChar()?.toString() ?: "A"
    Box(
        modifier = modifier.background(colorScheme.surfaceVariant.copy(alpha = 0.55f)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = fallbackLetter,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
            color = colorScheme.onSurfaceVariant
        )
        if (model != null) {
            AnyImage(
                modifier = Modifier.matchParentSize(),
                model = model,
                contentScale = ContentScale.Crop
            )
        }
    }
}

@Composable
private fun AppInformationCard(application: Application) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionHeader(title = stringResource(xcj.app.appsets.R.string.app_information))
        Spacer(modifier = Modifier.height(14.dp))
        InfoRow(
            label = stringResource(xcj.app.appsets.R.string.category),
            value = application.category
                ?: stringResource(xcj.app.appsets.R.string.uncategorized)
        )
        HorizontalDivider(
            modifier = Modifier.padding(vertical = 12.dp),
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)
        )
        InfoRow(
            label = stringResource(xcj.app.appsets.R.string.website),
            value = application.website
                ?: stringResource(xcj.app.appsets.R.string.not_offered)
        )
        HorizontalDivider(
            modifier = Modifier.padding(vertical = 12.dp),
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)
        )
        InfoRow(
            label = stringResource(xcj.app.appsets.R.string.developer_information),
            value = application.developerInfo
                ?: stringResource(xcj.app.appsets.R.string.not_offered)
        )
    }
}

/**
 * Horizontal slide + fade used when switching between platforms/versions. The
 * direction follows the chip order, so moving right feels like advancing and
 * moving left feels like going back.
 */
private fun contentSwitchTransform(
    forward: Boolean,
    travelDivisor: Int = 6,
): ContentTransform {
    val enter = slideInHorizontally(
        animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing),
        initialOffsetX = { width -> if (forward) width / travelDivisor else -width / travelDivisor }
    ) + fadeIn(
        animationSpec = tween(durationMillis = 240, delayMillis = 40)
    )
    val exit = slideOutHorizontally(
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        targetOffsetX = { width ->
            if (forward) -width / (travelDivisor + 2) else width / (travelDivisor + 2)
        }
    ) + fadeOut(animationSpec = tween(durationMillis = 160))
    return ContentTransform(
        targetContentEnter = enter,
        initialContentExit = exit,
        sizeTransform = SizeTransform(
            clip = false,
            sizeAnimationSpec = { _, _ ->
                tween(durationMillis = 320, easing = FastOutSlowInEasing)
            }
        )
    )
}

@Composable
private fun PlatformAndVersionSection(
    application: Application,
    platformPosition: Int,
    onPlatformPositionChange: (Int) -> Unit,
    onAddPlatformInfoClick: (AppPlatform?) -> Unit,
    onAddVersionInfoClick: (AppPlatform) -> Unit,
    onAddScreenshotInfoClick: (AppPlatform, VersionInfo) -> Unit,
    onAddDownloadInfoClick: (AppPlatform, VersionInfo) -> Unit,
    onDownloadInfoGetClick: (Application, DownloadInfo) -> Unit,
    onAppScreenshotClick: (ScreenshotInfo, List<ScreenshotInfo>) -> Unit,
) {
    val platforms = application.platforms.orEmpty()
    val platform = platforms.getOrNull(platformPosition)
    val colorScheme = MaterialTheme.colorScheme

    Column(modifier = Modifier.fillMaxWidth()) {
        SectionHeader(
            title = stringResource(xcj.app.appsets.R.string.platform),
            subtitle = if (platforms.isEmpty()) null else platforms.size.toString(),
            onAddClick = {
                onAddPlatformInfoClick(platform)
            }
        )
        if (platforms.isEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = stringResource(xcj.app.appsets.R.string.no_platform_information),
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant
            )
        } else {
            Spacer(modifier = Modifier.height(12.dp))
            HorizontalOverscrollBox2(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    platforms.forEachIndexed { index, item ->
                        FilterChip(
                            selected = index == platformPosition,
                            onClick = { onPlatformPositionChange(index) },
                            label = {
                                Text(
                                    text = item.name
                                        ?: stringResource(xcj.app.appsets.R.string.not_filled),
                                    fontSize = 12.sp
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = Color.Transparent,
                                labelColor = colorScheme.onSurfaceVariant,
                                selectedContainerColor = colorScheme.onSurface.copy(alpha = 0.08f),
                                selectedLabelColor = colorScheme.onSurface
                            )
                        )
                    }
                }
            }
            AnimatedContent(
                targetState = platform,
                transitionSpec = {
                    val initialIndex = platforms.indexOf(initialState)
                    val targetIndex = platforms.indexOf(targetState)
                    contentSwitchTransform(forward = targetIndex >= initialIndex)
                },
                label = "platformContent",
                modifier = Modifier.fillMaxWidth()
            ) { animatedPlatform ->
                if (animatedPlatform != null) {
                    PlatformContent(
                        application = application,
                        platform = animatedPlatform,
                        onAddVersionInfoClick = onAddVersionInfoClick,
                        onAddScreenshotInfoClick = onAddScreenshotInfoClick,
                        onAddDownloadInfoClick = onAddDownloadInfoClick,
                        onDownloadInfoGetClick = onDownloadInfoGetClick,
                        onAppScreenshotClick = onAppScreenshotClick
                    )
                }
            }
        }
    }
}

@Composable
private fun PlatformContent(
    application: Application,
    platform: AppPlatform,
    onAddVersionInfoClick: (AppPlatform) -> Unit,
    onAddScreenshotInfoClick: (AppPlatform, VersionInfo) -> Unit,
    onAddDownloadInfoClick: (AppPlatform, VersionInfo) -> Unit,
    onDownloadInfoGetClick: (Application, DownloadInfo) -> Unit,
    onAppScreenshotClick: (ScreenshotInfo, List<ScreenshotInfo>) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val versions = platform.versionInfos.orEmpty()
    var versionPosition by remember(platform.id) {
        mutableIntStateOf(0)
    }
    val version = versions.getOrNull(versionPosition)

    Column(modifier = Modifier.fillMaxWidth()) {
        Spacer(modifier = Modifier.height(16.dp))
        InfoRow(
            label = stringResource(xcj.app.appsets.R.string.application_package_name),
            value = platform.packageName
                ?: stringResource(xcj.app.appsets.R.string.not_filled)
        )
        if (!platform.introduction.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(xcj.app.appsets.R.string.application_introduction),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = platform.introduction.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        SectionHeader(
            title = stringResource(xcj.app.appsets.R.string.version_information),
            subtitle = if (versions.isEmpty()) null else versions.size.toString(),
            onAddClick = {
                onAddVersionInfoClick(platform)
            }
        )
        if (versions.isEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = stringResource(xcj.app.appsets.R.string.no_version_information),
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant
            )
        } else {
            Spacer(modifier = Modifier.height(12.dp))
            HorizontalOverscrollBox2(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    versions.forEachIndexed { index, item ->
                        FilterChip(
                            selected = index == versionPosition,
                            onClick = { versionPosition = index },
                            label = {
                                Text(
                                    text = item.version
                                        ?: stringResource(xcj.app.appsets.R.string.not_filled),
                                    fontSize = 12.sp
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = Color.Transparent,
                                labelColor = colorScheme.onSurfaceVariant,
                                selectedContainerColor = colorScheme.onSurface.copy(alpha = 0.08f),
                                selectedLabelColor = colorScheme.onSurface
                            )
                        )
                    }
                }
            }
            AnimatedContent(
                targetState = version,
                transitionSpec = {
                    val initialIndex = versions.indexOf(initialState)
                    val targetIndex = versions.indexOf(targetState)
                    contentSwitchTransform(
                        forward = targetIndex >= initialIndex,
                        travelDivisor = 8
                    )
                },
                label = "versionContent",
                modifier = Modifier.fillMaxWidth()
            ) { versionItem ->
                if (versionItem != null) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        VersionContent(
                            application = application,
                            platform = platform,
                            version = versionItem,
                            onAddScreenshotInfoClick = onAddScreenshotInfoClick,
                            onAddDownloadInfoClick = onAddDownloadInfoClick,
                            onDownloadInfoGetClick = onDownloadInfoGetClick,
                            onAppScreenshotClick = onAppScreenshotClick
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VersionContent(
    application: Application,
    platform: AppPlatform,
    version: VersionInfo,
    onAddScreenshotInfoClick: (AppPlatform, VersionInfo) -> Unit,
    onAddDownloadInfoClick: (AppPlatform, VersionInfo) -> Unit,
    onDownloadInfoGetClick: (Application, DownloadInfo) -> Unit,
    onAppScreenshotClick: (ScreenshotInfo, List<ScreenshotInfo>) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val screenshots = version.screenshotInfos.orEmpty()
    val downloads = version.downloadInfos.orEmpty()

    Spacer(modifier = Modifier.height(20.dp))
    Text(
        text = version.version ?: stringResource(xcj.app.appsets.R.string.not_filled),
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold
    )
    Spacer(modifier = Modifier.height(4.dp))
    Text(
        text = stringResource(
            xcj.app.appsets.R.string.version_code_x,
            version.versionCode ?: stringResource(xcj.app.appsets.R.string.not_filled)
        ),
        style = MaterialTheme.typography.bodySmall,
        color = colorScheme.onSurfaceVariant
    )
    if (!version.packageSize.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(
                xcj.app.appsets.R.string.version_package_size_x,
                version.packageSize.orEmpty()
            ),
            style = MaterialTheme.typography.bodySmall,
            color = colorScheme.onSurfaceVariant
        )
    }
    if (!version.changes.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = stringResource(
                xcj.app.appsets.R.string.version_changes_x,
                version.changes.orEmpty()
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = colorScheme.onSurfaceVariant
        )
    }
    if (!version.privacyUrl.isNullOrBlank()) {
        val context = LocalContext.current
        TextButton(
            onClick = {
                runCatching {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse(version.privacyUrl))
                    )
                }
            },
            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp),
            colors = ButtonDefaults.textButtonColors(contentColor = colorScheme.onSurfaceVariant)
        ) {
            Text(text = stringResource(xcj.app.appsets.R.string.privacy_policy))
        }
    }

    Spacer(modifier = Modifier.height(20.dp))
    SectionHeader(
        title = stringResource(xcj.app.appsets.R.string.screenshots),
        subtitle = screenshots.size.toString(),
        onAddClick = {
            onAddScreenshotInfoClick(platform, version)
        }
    )
    if (screenshots.isEmpty()) {
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(xcj.app.appsets.R.string.no_screenshot),
            style = MaterialTheme.typography.bodyMedium,
            color = colorScheme.onSurfaceVariant
        )
    } else {
        Spacer(modifier = Modifier.height(10.dp))
        HorizontalOverscrollBox2(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                screenshots.forEach { screenshot ->
                    AnyImage(
                        modifier = Modifier
                            .width(240.dp)
                            .height(140.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                onAppScreenshotClick(screenshot, screenshots)
                            },
                        model = screenshot.url
                    )
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(20.dp))
    SectionHeader(
        title = stringResource(
            xcj.app.appsets.R.string.download_information_x,
            downloads.size
        ),
        onAddClick = {
            onAddDownloadInfoClick(platform, version)
        }
    )
    if (downloads.isEmpty()) {
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(xcj.app.appsets.R.string.no_download_link_provided),
            style = MaterialTheme.typography.bodyMedium,
            color = colorScheme.onSurfaceVariant
        )
    } else {
        Spacer(modifier = Modifier.height(10.dp))
        downloads.forEachIndexed { index, downloadInfo ->
            DownloadRow(
                application = application,
                downloadInfo = downloadInfo,
                onDownloadClick = {
                    onDownloadInfoGetClick(application, downloadInfo)
                }
            )
            if (index != downloads.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 10.dp),
                    color = colorScheme.outline.copy(alpha = 0.12f)
                )
            }
        }
    }
}

@Composable
private fun DownloadRow(
    application: Application,
    downloadInfo: DownloadInfo,
    onDownloadClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = downloadInfo.description
                    ?: stringResource(xcj.app.appsets.R.string.not_filled),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            val sizeLabel = stringResource(xcj.app.appsets.R.string.size_label)
            val architectureLabel = stringResource(xcj.app.appsets.R.string.architecture_label)
            val notFilled = stringResource(xcj.app.appsets.R.string.not_filled)
            val sizeValue = downloadInfo.size ?: notFilled
            val architectureValue = downloadInfo.architectures?.joinToString(" / ") ?: notFilled
            Text(
                text = "$sizeLabel: $sizeValue  ·  $architectureLabel: $architectureValue",
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        TextButton(
            onClick = onDownloadClick,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            colors = ButtonDefaults.textButtonColors(contentColor = colorScheme.onSurface)
        ) {
            Text(
                text = if (application.price.isNullOrEmpty()) {
                    stringResource(xcj.app.appsets.R.string.download)
                } else {
                    stringResource(xcj.app.appsets.R.string.buy)
                },
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onAddClick: (() -> Unit)? = null,
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant
                )
            }
        }
        if (onAddClick != null) {
            TextButton(
                onClick = onAddClick,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = colorScheme.onSurfaceVariant)
            ) {
                Icon(
                    modifier = Modifier.size(16.dp),
                    painter = painterResource(xcj.app.compose_share.R.drawable.ic_round_add_24),
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(xcj.app.appsets.R.string.add_to),
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
private fun InfoRow(
    label: String,
    value: String,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
fun DownloadBottomSheetContent(
    application: Application,
    appPlatform: AppPlatform,
    onDownloadInfoGetClick: (Application, DownloadInfo) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val versions = appPlatform.versionInfos.orEmpty()
    Column(
        modifier = Modifier
            .heightIn(min = 440.dp)
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIcon(
                model = application.bioUrl ?: application.iconUrl,
                name = application.bioName ?: application.name,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = application.bioName ?: application.name.orEmpty(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(18.dp))
        if (!application.price.isNullOrEmpty()) {
            Text(text = stringResource(xcj.app.appsets.R.string.application_paid_download_tips))
            Spacer(modifier = Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .height(120.dp)
                    .fillMaxWidth()
                    .border(
                        width = 1.dp,
                        color = colorScheme.outline,
                        shape = RoundedCornerShape(24.dp)
                    )
            ) {
                Text(
                    text = "${application.price} ${application.priceUnit.orEmpty()}",
                    fontSize = 42.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                modifier = Modifier.align(Alignment.CenterHorizontally),
                onClick = { }
            ) {
                Text(text = stringResource(xcj.app.appsets.R.string.buy))
            }
        } else {
            val versionsWithDownloads = versions.filter {
                !it.downloadInfos.isNullOrEmpty()
            }
            if (versionsWithDownloads.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(
                            xcj.app.appsets.R.string.no_download_link_provided
                        ),
                        color = colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    versionsWithDownloads.forEachIndexed { index, version ->
                        item(key = "version-$index-${version.id ?: version.version}") {
                            Column {
                                Text(
                                    text = stringResource(
                                        xcj.app.appsets.R.string.version_x,
                                        version.version
                                            ?: stringResource(xcj.app.appsets.R.string.not_filled)
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                version.downloadInfos.orEmpty().forEach { downloadInfo ->
                                    DownloadRow(
                                        application = application,
                                        downloadInfo = downloadInfo,
                                        onDownloadClick = {
                                            onDownloadInfoGetClick(application, downloadInfo)
                                        }
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
    }
}

private val UPDATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

private fun formatUpdateTime(raw: String?): String? {
    if (raw.isNullOrBlank()) {
        return null
    }
    val zone = ZoneId.systemDefault()
    val epochMillis = raw.toLongOrNull()?.let { value ->
        if (value < 100_000_000_000L) value * 1000 else value
    }
    val zoned = if (epochMillis != null) {
        Instant.ofEpochMilli(epochMillis).atZone(zone)
    } else {
        runCatching {
            OffsetDateTime.parse(raw).atZoneSameInstant(zone)
        }.getOrNull() ?: runCatching {
            LocalDateTime.parse(raw).atZone(zone)
        }.getOrNull() ?: runCatching {
            LocalDateTime.parse(
                raw,
                DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
            ).atZone(zone)
        }.getOrNull() ?: runCatching {
            LocalDateTime.parse(
                raw,
                DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
            ).atZone(zone)
        }.getOrNull()
    }
    return zoned?.format(UPDATE_TIME_FORMATTER) ?: raw
}
