package com.demon.streamvault.ui.screen.home

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.demon.streamvault.ui.components.DownloadPaywallDialog
import com.demon.streamvault.ui.components.TopCornerActions
import com.demon.streamvault.ui.screen.settings.SettingsScreen
import com.demon.streamvault.ui.viewmodel.IptvViewModel
import com.demon.streamvault.ui.util.isTvMode
import com.demon.streamvault.ui.navigation.navigateToSection
import com.demon.streamvault.ui.util.tvFocusableCard
import kotlinx.coroutines.launch

/**
 * PlayBox-style home:
 * - Fullscreen (no top app bar)
 * - Glass cards
 * - No counts under Live/Movies/Series
 * - Top-right: EPG + Settings menu
 */
@Composable
fun HomeScreen(
    navController: NavController,
    viewModel: IptvViewModel = hiltViewModel()
) {
    val isLoggedIn by viewModel.isLoggedIn.collectAsState(initial = false)
    val isDownloadUnlocked by viewModel.downloadUnlocked.collectAsState(initial = false)
    var showPaywall by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    val isTv = isTvMode()
    androidx.compose.runtime.LaunchedEffect(isDownloadUnlocked) {
        if (isDownloadUnlocked && showPaywall) {
            showPaywall = false
            Toast.makeText(ctx, "Downloads unlocked", Toast.LENGTH_SHORT).show()
        }
    }

    val pagerState = rememberPagerState(initialPage = 0) { 2 }
    val scope = rememberCoroutineScope()
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            when (page) {
                0 -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(if (isTv) 36.dp else 20.dp)
                    ) {
                        // Top center title (like playbox)
                        Text(
                            text = "StreamVault",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.align(Alignment.TopCenter)
                        )

                        // Top-right actions (EPG + Settings)
                        TopCornerActions(
                            navController = navController,
                            modifier = Modifier.align(Alignment.TopEnd),
                            iconTint = MaterialTheme.colorScheme.onBackground,
                            onDownloadClick = {
                                if (isDownloadUnlocked) {
                                    navController.navigate("downloads")
                                } else {
                                    showPaywall = true
                                }
                            },
                            onSettingsClick = { scope.launch { pagerState.animateScrollToPage(1) } }
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.Center)
                                .padding(top = if (isTv) 28.dp else 18.dp),
                            horizontalArrangement = Arrangement.spacedBy(if (isTv) 28.dp else 18.dp)
                        ) {
                            HomeGlassCard(
                                title = "Live TV",
                                icon = Icons.Rounded.Tv,
                                modifier = Modifier.weight(1f),
                                onClick = { navigateToSection(navController, "live") }
                            )

                            HomeGlassCard(
                                title = "Movies",
                                icon = Icons.Rounded.Movie,
                                modifier = Modifier.weight(1f),
                                onClick = { navigateToSection(navController, "movies") }
                            )

                            HomeGlassCard(
                                title = "Series",
                                icon = Icons.Rounded.PlayArrow,
                                modifier = Modifier.weight(1f),
                                onClick = { navigateToSection(navController, "series") }
                            )
                        }
                    }
                }
                1 -> {
                    SettingsScreen(
                        navController = navController,
                        onBack = { scope.launch { pagerState.animateScrollToPage(0) } }
                    )
                }
            }
        }
    }

    if (showPaywall) {
        DownloadPaywallDialog(
            onDismiss = { showPaywall = false },
            onUnlock = {
                viewModel.unlockDownloads()
                Toast.makeText(ctx, "Downloads unlocked", Toast.LENGTH_SHORT).show()
                showPaywall = false
                navController.navigate("downloads?pickDir=true")
            }
        )
    }
}

@Composable
private fun HomeGlassCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val isTv = isTvMode()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isTv) 1f else if (pressed) 0.98f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "tileScale"
    )

    val shape = MaterialTheme.shapes.large
    ElevatedCard(
        modifier = modifier
            .height(if (isTv) 280.dp else 210.dp)
            .scale(scale)
            .then(
                if (isTv) Modifier.tvFocusableCard(onClick = onClick)
                else Modifier.clickable(interactionSource = interactionSource, indication = null) { onClick() }
            ),
        shape = shape,
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = title,
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )

                Divider(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(56.dp),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Surface(
                    modifier = Modifier
                        .size(if (isTv) 78.dp else 64.dp)
                        .padding(if (isTv) 14.dp else 12.dp),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

    }
}


