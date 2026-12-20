package space.zenithw.app

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Palette access stays source-compatible with existing screens while following
// the active Material color scheme, including a wallpaper-derived scheme.
val Ink: Color @Composable get()=MaterialTheme.colorScheme.background
val Panel: Color @Composable get()=MaterialTheme.colorScheme.surface
val PanelRaised: Color @Composable get()=MaterialTheme.colorScheme.surfaceVariant
val Hairline: Color @Composable get()=MaterialTheme.colorScheme.outline
val Silver: Color @Composable get()=MaterialTheme.colorScheme.onSurface
val Muted: Color @Composable get()=MaterialTheme.colorScheme.onSurfaceVariant
val Success: Color @Composable get()=MaterialTheme.colorScheme.tertiary

private val darkPalette=darkColorScheme(
    primary=Color(0xFFBDA6FF),onPrimary=Color(0xFF230F53),secondary=Color(0xFFE9E7EE),onSecondary=Color(0xFF0D0D16),
    background=Color(0xFF0D0D16),onBackground=Color(0xFFE9E7EE),surface=Color(0xFF1C1C31),onSurface=Color(0xFFE9E7EE),
    surfaceVariant=Color(0xFF28283E),onSurfaceVariant=Color(0xFFC5BFC7),outline=Color(0xFF494952),
    primaryContainer=Color(0xFF5942C9),onPrimaryContainer=Color.White,secondaryContainer=Color(0xFF39335B),onSecondaryContainer=Color(0xFFE6DDFF),
    tertiary=Color(0xFF85DBC1),error=Color(0xFFE7ACA9))
private val lightPalette=lightColorScheme(
    primary=Color(0xFF644199),onPrimary=Color.White,secondary=Color(0xFF58446C),onSecondary=Color.White,
    background=Color(0xFFFAF7FF),onBackground=Color(0xFF241D2D),surface=Color.White,onSurface=Color(0xFF241D2D),
    surfaceVariant=Color(0xFFEFE9F8),onSurfaceVariant=Color(0xFF594E66),outline=Color(0xFFCBC1D8),
    tertiary=Color(0xFF326C48),error=Color(0xFFAE3030))

private val archivo=FontFamily(
    Font(R.font.archivo_400,FontWeight.Normal),
    Font(R.font.archivo_500,FontWeight.Medium),
    Font(R.font.archivo_600,FontWeight.SemiBold),
    Font(R.font.archivo_700,FontWeight.Bold)
)
private val typography=Typography(
    displaySmall=TextStyle(fontFamily=archivo,fontWeight=FontWeight.Medium,fontSize=38.sp,lineHeight=43.sp,letterSpacing=(-1.5).sp),
    headlineLarge=TextStyle(fontFamily=archivo,fontWeight=FontWeight.SemiBold,fontSize=32.sp,lineHeight=40.sp),
    headlineMedium=TextStyle(fontFamily=archivo,fontWeight=FontWeight.Medium,fontSize=29.sp,lineHeight=34.sp,letterSpacing=(-.8).sp),
    titleLarge=TextStyle(fontFamily=archivo,fontWeight=FontWeight.SemiBold,fontSize=20.sp,lineHeight=26.sp),
    titleMedium=TextStyle(fontFamily=archivo,fontWeight=FontWeight.Medium,fontSize=16.sp,lineHeight=23.sp),
    bodyLarge=TextStyle(fontFamily=archivo,fontSize=16.sp,lineHeight=24.sp),
    bodyMedium=TextStyle(fontFamily=archivo,fontSize=14.sp,lineHeight=21.sp),
    labelLarge=TextStyle(fontFamily=archivo,fontWeight=FontWeight.Medium,fontSize=14.sp),
    headlineSmall=TextStyle(fontFamily=archivo,fontWeight=FontWeight.SemiBold,fontSize=24.sp,lineHeight=32.sp),
    titleSmall=TextStyle(fontFamily=archivo,fontWeight=FontWeight.SemiBold,fontSize=14.sp,lineHeight=20.sp),
    bodySmall=TextStyle(fontFamily=archivo,fontSize=12.sp,lineHeight=17.sp),
    labelMedium=TextStyle(fontFamily=archivo,fontWeight=FontWeight.Medium,fontSize=12.sp,lineHeight=16.sp),
    labelSmall=TextStyle(fontFamily=archivo,fontWeight=FontWeight.Medium,fontSize=11.sp,letterSpacing=.8.sp)
)
@Composable fun ZenithTheme(mode: String="dark",dynamicColors: Boolean=false,content: @Composable ()->Unit) {
    val dark=when(mode) { "system" -> isSystemInDarkTheme();"light" -> false;else -> true }
    val context=LocalContext.current
    val colors=when {
        dynamicColors && Build.VERSION.SDK_INT>=31 -> if(dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkPalette
        else -> lightPalette
    }
    val view=LocalView.current
    if(!view.isInEditMode) SideEffect {
        (view.context as? android.app.Activity)?.window?.let { window ->
            WindowCompat.getInsetsController(window,view).apply {
                isAppearanceLightStatusBars=!dark
                isAppearanceLightNavigationBars=!dark
            }
        }
    }
    MaterialTheme(colorScheme=colors,typography=typography,content=content)
}
