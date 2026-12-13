package com.example.accountingprogram.ui.main

import android.content.res.Configuration
import android.view.HapticFeedbackConstants
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.accountingprogram.R
import com.example.accountingprogram.ui.theme.AccountingTheme

private val DecelerateInterpolatorInstance = DecelerateInterpolator(1.6f)
private val OvershootInterpolatorInstance = OvershootInterpolator(1.8f)

private val DecelerateMotionEasing = Easing { fraction ->
    DecelerateInterpolatorInstance.getInterpolation(fraction)
}

private val OvershootMotionEasing = Easing { fraction ->
    OvershootInterpolatorInstance.getInterpolation(fraction)
}

object MainScreenTestTags {
    const val ROOT = "main_screen_root"
    const val FRAGMENT_CONTAINER = "main_fragment_container"
    const val NAV_DIVIDER = "main_nav_divider"
    const val BOTTOM_DOCK = "main_bottom_dock"
    const val FAB_QUICK_ADD = "main_fab_quick_add"

    fun tabTag(tab: MainTab): String = "main_nav_tab_${tab.name.lowercase()}"

    fun tabDotTag(tab: MainTab): String = "main_nav_dot_${tab.name.lowercase()}"
}

@Composable
fun MainScreen(
    uiState: MainUiState,
    onSelectTab: (MainTab) -> Unit,
    onQuickAddClick: () -> Unit,
    modifier: Modifier = Modifier,
    fragmentContent: @Composable () -> Unit = {}
) {
    val view = LocalView.current
    val fabInteractionSource = remember { MutableInteractionSource() }
    var fabRotationTarget by remember { mutableFloatStateOf(0f) }
    val fabRotation by animateFloatAsState(
        targetValue = fabRotationTarget,
        animationSpec = tween(durationMillis = 180),
        label = "fab_quick_add_rotation"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag(MainScreenTestTags.ROOT)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .windowInsetsPadding(
                        WindowInsets.systemBars.only(
                            WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                        )
                    )
                    .testTag(MainScreenTestTags.FRAGMENT_CONTAINER)
            ) {
                fragmentContent()
            }

            Box(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(MainScreenTestTags.NAV_DIVIDER),
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(MainScreenTestTags.BOTTOM_DOCK),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .windowInsetsPadding(
                                    WindowInsets.systemBars.only(
                                        WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom
                                    )
                                )
                                .padding(top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MainNavTabItem(
                                tab = MainTab.TRANSACTIONS,
                                isActive = uiState.activeTab == MainTab.TRANSACTIONS,
                                tabPopEventId = uiState.tabPopEventId,
                                onClick = { onSelectTab(MainTab.TRANSACTIONS) },
                                modifier = Modifier.weight(1f)
                            )

                            MainNavTabItem(
                                tab = MainTab.ACCOUNTS,
                                isActive = uiState.activeTab == MainTab.ACCOUNTS,
                                tabPopEventId = uiState.tabPopEventId,
                                onClick = { onSelectTab(MainTab.ACCOUNTS) },
                                modifier = Modifier.weight(1f)
                            )

                            Spacer(modifier = Modifier.width(74.dp))

                            MainNavTabItem(
                                tab = MainTab.CHARTS,
                                isActive = uiState.activeTab == MainTab.CHARTS,
                                tabPopEventId = uiState.tabPopEventId,
                                onClick = { onSelectTab(MainTab.CHARTS) },
                                modifier = Modifier.weight(1f)
                            )

                            MainNavTabItem(
                                tab = MainTab.SETTINGS,
                                isActive = uiState.activeTab == MainTab.SETTINGS,
                                tabPopEventId = uiState.tabPopEventId,
                                onClick = { onSelectTab(MainTab.SETTINGS) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                FloatingActionButton(
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        fabRotationTarget += 90f
                        onQuickAddClick()
                    },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = (-29).dp)
                        .size(58.dp)
                        .bouncePress(scaleDown = 0.90f, interactionSource = fabInteractionSource)
                        .graphicsLayer { rotationZ = fabRotation }
                        .testTag(MainScreenTestTags.FAB_QUICK_ADD),
                    shape = CircleShape,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    elevation = FloatingActionButtonDefaults.elevation(
                        defaultElevation = 6.dp,
                        pressedElevation = 6.dp,
                        focusedElevation = 6.dp,
                        hoveredElevation = 8.dp
                    ),
                    interactionSource = fabInteractionSource
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_add),
                        contentDescription = stringResource(id = R.string.quick_add),
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MainNavTabItem(
    tab: MainTab,
    isActive: Boolean,
    tabPopEventId: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val iconPopScale = remember(tab) { Animatable(1f) }

    LaunchedEffect(isActive, tabPopEventId) {
        if (isActive && tabPopEventId > 0) {
            iconPopScale.snapTo(0.93f)
            iconPopScale.animateTo(
                targetValue = 1.12f,
                animationSpec = tween(durationMillis = 90, easing = DecelerateMotionEasing)
            )
            iconPopScale.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 150, easing = OvershootMotionEasing)
            )
        } else {
            iconPopScale.snapTo(1f)
        }
    }

    val tabColor = if (isActive) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Column(
        modifier = modifier
            .height(52.dp)
            .bouncePress(scaleDown = 0.92f, interactionSource = interactionSource)
            .semantics { selected = isActive }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = false),
                role = Role.Tab,
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    onClick()
                }
            )
            .testTag(MainScreenTestTags.tabTag(tab)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            painter = painterResource(id = tab.iconRes),
            contentDescription = null,
            tint = tabColor,
            modifier = Modifier
                .size(23.dp)
                .graphicsLayer {
                    scaleX = iconPopScale.value
                    scaleY = iconPopScale.value
                }
        )

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = stringResource(id = tab.labelRes),
            style = TextStyle(
                color = tabColor,
                fontSize = 11.sp,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                letterSpacing = 0.sp,
                lineHeight = TextUnit.Unspecified
            ),
            maxLines = 1
        )

        Spacer(modifier = Modifier.height(2.dp))

        Box(
            modifier = Modifier
                .size(4.dp)
                .alpha(if (isActive) 1f else 0f)
                .background(
                    color = MaterialTheme.colorScheme.primary,
                    shape = CircleShape
                )
                .testTag(MainScreenTestTags.tabDotTag(tab))
        )
    }
}

private fun Modifier.bouncePress(
    scaleDown: Float,
    interactionSource: MutableInteractionSource
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale = remember { Animatable(1f) }
    var hasEverBeenPressed by remember { mutableStateOf(false) }

    LaunchedEffect(isPressed) {
        if (isPressed) {
            hasEverBeenPressed = true
            scale.animateTo(
                targetValue = scaleDown,
                animationSpec = tween(durationMillis = 75, easing = DecelerateMotionEasing)
            )
        } else if (hasEverBeenPressed) {
            scale.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 170, easing = OvershootMotionEasing)
            )
        }
    }

    graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}

@Preview(
    name = "MainScreen Light",
    showBackground = true,
    widthDp = 360,
    heightDp = 800,
    uiMode = Configuration.UI_MODE_NIGHT_NO
)
@Composable
fun MainScreenLightPreview() {
    AccountingTheme(darkTheme = false) {
        MainScreen(
            uiState = MainUiState(activeTab = MainTab.TRANSACTIONS),
            onSelectTab = {},
            onQuickAddClick = {}
        )
    }
}

@Preview(
    name = "MainScreen Dark",
    showBackground = true,
    widthDp = 360,
    heightDp = 800,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
fun MainScreenDarkPreview() {
    AccountingTheme(darkTheme = true) {
        MainScreen(
            uiState = MainUiState(activeTab = MainTab.ACCOUNTS),
            onSelectTab = {},
            onQuickAddClick = {}
        )
    }
}
