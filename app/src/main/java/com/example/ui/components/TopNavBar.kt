package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.CosmicNeonCyan
import com.example.ui.theme.CosmicNeonPurple
import com.example.ui.theme.CosmicTextPrimary
import com.example.ui.theme.CosmicTextSecondary
import com.example.ui.theme.IndigoPrimary
import com.example.viewmodel.ScreenState

@Composable
fun TopNavBar(
    currentScreen: ScreenState,
    isDarkMode: Boolean,
    onNavigate: (ScreenState) -> Unit,
    onToggleTheme: () -> Unit
) {
    val barBg = if (isDarkMode) Color(0xEE09041A) else MaterialTheme.colorScheme.surface
    val titleColor = if (isDarkMode) CosmicTextPrimary else MaterialTheme.colorScheme.onSurface
    val actionBg = if (isDarkMode) Color(0x18FFFFFF) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
    val actionBorder = if (isDarkMode) Color(0x22FFFFFF) else MaterialTheme.colorScheme.outlineVariant
    val badgeBg = if (isDarkMode) Color(0x28A855F7) else IndigoPrimary.copy(alpha = 0.12f)
    val badgeBorder = if (isDarkMode) Color(0x55C084FC) else IndigoPrimary.copy(alpha = 0.35f)
    val badgeTextColor = if (isDarkMode) CosmicNeonCyan else IndigoPrimary

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding(),
        color = barBg,
        tonalElevation = if (isDarkMode) 0.dp else 2.dp,
        shadowElevation = if (isDarkMode) 0.dp else 2.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 0.8.dp,
                    brush = if (isDarkMode) {
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0x10C084FC),
                                Color(0x35C084FC),
                                Color(0x35EC4899),
                                Color(0x1038BDF8)
                            )
                        )
                    } else {
                        Brush.horizontalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.outlineVariant,
                                MaterialTheme.colorScheme.outlineVariant
                            )
                        )
                    },
                    shape = RectangleShape
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Brand Logo & Name
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .testTag("brand_logo_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black)
                            .border(
                                width = 1.dp,
                                brush = Brush.linearGradient(
                                    colors = listOf(CosmicNeonPurple, CosmicNeonCyan)
                                ),
                                shape = RoundedCornerShape(12.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_wolf_logo),
                            contentDescription = "DocMaster Wolf Logo",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "DocMaster",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Black,
                                fontSize = 21.sp,
                                letterSpacing = (-0.5).sp
                            ),
                            color = titleColor
                        )

                        Spacer(modifier = Modifier.width(6.dp))

                        Surface(
                            shape = CircleShape,
                            color = badgeBg,
                            modifier = Modifier.border(
                                width = 0.8.dp,
                                color = badgeBorder,
                                shape = CircleShape
                            )
                        ) {
                            Text(
                                text = "OFFICE",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 9.sp,
                                    letterSpacing = 0.5.sp
                                ),
                                color = badgeTextColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                // About DocMaster
                IconButton(
                    onClick = { onNavigate(ScreenState.ABOUT) },
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(if (currentScreen == ScreenState.ABOUT) CosmicNeonPurple.copy(alpha = 0.22f) else actionBg)
                        .border(
                            width = 0.8.dp,
                            color = if (currentScreen == ScreenState.ABOUT) CosmicNeonPurple else actionBorder,
                            shape = CircleShape
                        )
                        .testTag("about_nav_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = "About DocMaster",
                        tint = if (currentScreen == ScreenState.ABOUT) CosmicNeonPurple else if (isDarkMode) CosmicTextSecondary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Dark / Light Theme Toggle
                IconButton(
                    onClick = onToggleTheme,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(actionBg)
                        .border(
                            width = 0.8.dp,
                            color = actionBorder,
                            shape = CircleShape
                        )
                        .testTag("theme_toggle_button")
                ) {
                    Icon(
                        imageVector = if (isDarkMode) Icons.Default.LightMode else Icons.Default.DarkMode,
                        contentDescription = "Toggle Theme",
                        tint = if (isDarkMode) Color(0xFFFBBF24) else IndigoPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
