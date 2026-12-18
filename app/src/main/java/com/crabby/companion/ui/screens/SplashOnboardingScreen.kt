package com.crabby.companion.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crabby.companion.data.AnimationLevel
import com.crabby.companion.ui.components.CrabbyCard
import com.crabby.companion.ui.components.CrabbyMascot
import com.crabby.companion.ui.components.CrabbyPillBadge
import com.crabby.companion.ui.theme.LocalCrabbyPalette
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
    animationLevel: AnimationLevel,
    onFinished: () -> Unit
) {
    val palette = LocalCrabbyPalette.current
    LaunchedEffect(Unit) {
        delay(if (animationLevel == AnimationLevel.OFF) 450L else 1250L)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            CrabbyMascot(size = 96.dp, animate = animationLevel != AnimationLevel.OFF)
            Text(
                text = "CRABBY",
                color = palette.textPrimary,
                fontSize = 30.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 3.sp
            )
            Text(
                text = "Mobile Luau Scripting Companion",
                color = palette.textSecondary,
                fontSize = 13.sp
            )
            Spacer(Modifier.height(12.dp))
            LinearProgressIndicator(
                modifier = Modifier
                    .width(140.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = palette.primary,
                trackColor = palette.surfaceElevated
            )
        }
    }
}

private data class OnboardingPage(
    val icon: ImageVector,
    val badge: String,
    val title: String,
    val body: String
)

@Composable
fun OnboardingScreen(
    animationLevel: AnimationLevel,
    onComplete: () -> Unit
) {
    val palette = LocalCrabbyPalette.current
    val pages = remember {
        listOf(
            OnboardingPage(
                icon = Icons.Rounded.Code,
                badge = "LUAU WORKSPACE",
                title = "Multi-Tab Luau Editor",
                body = "Write, format, and organize Roblox Luau scripts with real-time syntax highlighting, line numbers, auto-indent, and instant find & replace."
            ),
            OnboardingPage(
                icon = Icons.Rounded.Hub,
                badge = "SCRIPT HUB",
                title = "Curated Library & File I/O",
                body = "Browse categorized development modules, favorite your go-to templates, preview highlighted code, and import or export .lua and .luau files."
            ),
            OnboardingPage(
                icon = Icons.Rounded.Terminal,
                badge = "LOCAL SANDBOX",
                title = "Test, Lint & Debug Safely",
                body = "Run scripts in Crabby's authorized local Luau sandbox with live console output, syntax diagnostics, breakpoints, and variable inspection."
            )
        )
    }

    var pageIndex by remember { mutableIntStateOf(0) }
    val animMs = (240 * animationLevel.durationScale).toInt()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CrabbyMascot(size = 32.dp, animate = false)
                Text("CRABBY", color = palette.textPrimary, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
            }
            TextButton(onClick = onComplete) {
                Text("Skip", color = palette.textSecondary)
            }
        }

        AnimatedContent(
            targetState = pageIndex,
            transitionSpec = { fadeIn(tween(animMs)) togetherWith fadeOut(tween(animMs)) },
            label = "onboarding_page"
        ) { idx ->
            val page = pages[idx]
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                CrabbyCard(
                    modifier = Modifier.size(116.dp),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = page.icon,
                            contentDescription = page.title,
                            tint = palette.primary,
                            modifier = Modifier.size(52.dp)
                        )
                    }
                }
                CrabbyPillBadge(text = page.badge)
                Text(
                    text = page.title,
                    color = palette.textPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = page.body,
                    color = palette.textSecondary,
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                pages.indices.forEach { i ->
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .height(7.dp)
                            .width(if (i == pageIndex) 24.dp else 7.dp)
                            .clip(CircleShape)
                            .background(if (i == pageIndex) palette.primary else palette.border)
                    )
                }
            }

            Button(
                onClick = { if (pageIndex < pages.lastIndex) pageIndex++ else onComplete() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
            ) {
                Text(
                    text = if (pageIndex < pages.lastIndex) "Continue" else "Launch Workspace",
                    color = palette.background,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }
        }
    }
}
