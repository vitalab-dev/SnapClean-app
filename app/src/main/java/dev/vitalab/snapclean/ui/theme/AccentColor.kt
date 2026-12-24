package dev.vitalab.snapclean.ui.theme

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import dev.vitalab.snapclean.R

enum class AccentColor(
    @StringRes val labelRes: Int,
    val lightPrimary: Color,
    val lightOnPrimary: Color,
    val lightPrimaryContainer: Color,
    val lightOnPrimaryContainer: Color,
    val darkPrimary: Color,
    val darkOnPrimary: Color,
    val darkPrimaryContainer: Color,
    val darkOnPrimaryContainer: Color
) {
    TEAL(
        labelRes = R.string.accent_teal,
        lightPrimary = Color(0xFF0F766E),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFCCFBF1),
        lightOnPrimaryContainer = Color(0xFF042F2E),
        darkPrimary = Color(0xFF5EEAD4),
        darkOnPrimary = Color(0xFF042F2E),
        darkPrimaryContainer = Color(0xFF115E59),
        darkOnPrimaryContainer = Color(0xFFCCFBF1)
    ),
    BLUE(
        labelRes = R.string.accent_blue,
        lightPrimary = Color(0xFF2563EB),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFDBEAFE),
        lightOnPrimaryContainer = Color(0xFF1E3A8A),
        darkPrimary = Color(0xFF93C5FD),
        darkOnPrimary = Color(0xFF0F2459),
        darkPrimaryContainer = Color(0xFF1E3A8A),
        darkOnPrimaryContainer = Color(0xFFDBEAFE)
    ),
    INDIGO(
        labelRes = R.string.accent_indigo,
        lightPrimary = Color(0xFF4F46E5),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFE0E7FF),
        lightOnPrimaryContainer = Color(0xFF312E81),
        darkPrimary = Color(0xFFA5B4FC),
        darkOnPrimary = Color(0xFF1E1B5E),
        darkPrimaryContainer = Color(0xFF312E81),
        darkOnPrimaryContainer = Color(0xFFE0E7FF)
    ),
    PURPLE(
        labelRes = R.string.accent_purple,
        lightPrimary = Color(0xFF7C3AED),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFEDE9FE),
        lightOnPrimaryContainer = Color(0xFF4C1D95),
        darkPrimary = Color(0xFFC4B5FD),
        darkOnPrimary = Color(0xFF2E1065),
        darkPrimaryContainer = Color(0xFF4C1D95),
        darkOnPrimaryContainer = Color(0xFFEDE9FE)
    ),
    EMERALD(
        labelRes = R.string.accent_emerald,
        lightPrimary = Color(0xFF059669),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFD1FAE5),
        lightOnPrimaryContainer = Color(0xFF064E3B),
        darkPrimary = Color(0xFF6EE7B7),
        darkOnPrimary = Color(0xFF022C22),
        darkPrimaryContainer = Color(0xFF064E3B),
        darkOnPrimaryContainer = Color(0xFFD1FAE5)
    ),
    CORAL(
        labelRes = R.string.accent_coral,
        lightPrimary = Color(0xFFE11D48),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFFFE4E6),
        lightOnPrimaryContainer = Color(0xFF881337),
        darkPrimary = Color(0xFFFDA4AF),
        darkOnPrimary = Color(0xFF4C0519),
        darkPrimaryContainer = Color(0xFF881337),
        darkOnPrimaryContainer = Color(0xFFFFE4E6)
    )
}
