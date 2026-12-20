package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val MTechNavyDeep = Color(0xFF071322)
val MTechNavy = Color(0xFF0B192C)
val MTechNavyLight = Color(0xFF132A47)
val MTechCyan = Color(0xFF00C8F8)
val MTechCyanSoft = Color(0xFFD8F6FF)
val MTechGold = Color(0xFFF5B942)
val MTechGoldDark = Color(0xFF3A2800)
val MTechSurfaceLight = Color(0xFFF4F8FC)
val MTechSurfaceVariant = Color(0xFFE6EEF6)
val MTechOnSurface = Color(0xFF0B192C)
val MTechOutline = Color(0xFFC8D6E5)

private val MTechLightColorScheme = lightColorScheme(
    primary = MTechNavy,
    onPrimary = Color.White,
    primaryContainer = MTechNavyLight,
    onPrimaryContainer = MTechCyanSoft,
    secondary = MTechGold,
    onSecondary = MTechGoldDark,
    secondaryContainer = Color(0xFFFFF3D4),
    onSecondaryContainer = MTechGoldDark,
    tertiary = MTechCyan,
    onTertiary = MTechNavyDeep,
    background = MTechSurfaceLight,
    onBackground = MTechOnSurface,
    surface = Color.White,
    onSurface = MTechOnSurface,
    surfaceVariant = MTechSurfaceVariant,
    onSurfaceVariant = Color(0xFF3B4F66),
    outline = MTechOutline
)

private val MTechDarkColorScheme = darkColorScheme(
    primary = MTechCyan,
    onPrimary = MTechNavyDeep,
    primaryContainer = MTechNavyLight,
    onPrimaryContainer = MTechCyanSoft,
    secondary = MTechGold,
    onSecondary = MTechGoldDark,
    background = MTechNavyDeep,
    onBackground = Color(0xFFF0F6FC),
    surface = MTechNavy,
    onSurface = Color(0xFFF0F6FC),
    surfaceVariant = MTechNavyLight,
    onSurfaceVariant = Color(0xFFB7C9DC),
    outline = Color(0xFF284364)
)

private val MTechTypography = Typography(
    titleMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        lineHeight = 16.sp
    ),
    bodySmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

private val MTechShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp)
)

@Composable
fun MTechTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) MTechDarkColorScheme else MTechLightColorScheme,
        typography = MTechTypography,
        shapes = MTechShapes,
        content = content
    )
}
