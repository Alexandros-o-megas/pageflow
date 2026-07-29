package com.example.ui.theme

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import com.example.R

enum class ReaderThemeId(
    val id: String,
    val displayName: String,
    val backgroundColor: Color,
    val textColor: Color,
    val accentColor: Color,
    val secondaryTextColor: Color,
    val controlBarColor: Color,
    val fontFamily: FontFamily = FontFamily.Default,
    @DrawableRes val bgResId: Int? = null
) {
    LIGHT(
        id = "LIGHT",
        displayName = "Diurno",
        backgroundColor = Color(0xFFF9FAFB),
        textColor = Color(0xFF1F2937),
        accentColor = Color(0xFF2563EB),
        secondaryTextColor = Color(0xFF6B7280),
        controlBarColor = Color(0xFFFFFFFF),
        fontFamily = FontFamily.SansSerif,
        bgResId = null
    ),
    DARK(
        id = "DARK",
        displayName = "Noturno",
        backgroundColor = Color(0xFF12131C),
        textColor = Color(0xFFE5E7EB),
        accentColor = Color(0xFF818CF8),
        secondaryTextColor = Color(0xFF9CA3AF),
        controlBarColor = Color(0xFF1E1F2E),
        fontFamily = FontFamily.SansSerif,
        bgResId = null
    ),
    SEPIA(
        id = "SEPIA",
        displayName = "Livros",
        backgroundColor = Color(0xFFFBF0D9),
        textColor = Color(0xFF3D2E1E),
        accentColor = Color(0xFFB45309),
        secondaryTextColor = Color(0xFF786452),
        controlBarColor = Color(0xFFF3E4C6),
        fontFamily = FontFamily.Serif,
        bgResId = R.drawable.img_theme_livros
    ),
    FLORES(
        id = "FLORES",
        displayName = "Flores",
        backgroundColor = Color(0xFFFDF2F4),
        textColor = Color(0xFF4A1525),
        accentColor = Color(0xFFE11D48),
        secondaryTextColor = Color(0xFF9F5268),
        controlBarColor = Color(0xFFFCE7EB),
        fontFamily = FontFamily.Serif,
        bgResId = R.drawable.img_theme_flores
    ),
    FRUTOS(
        id = "FRUTOS",
        displayName = "Frutos",
        backgroundColor = Color(0xFFFFFBEB),
        textColor = Color(0xFF78350F),
        accentColor = Color(0xFFD97706),
        secondaryTextColor = Color(0xFFB45309),
        controlBarColor = Color(0xFFFEF3C7),
        fontFamily = FontFamily.SansSerif,
        bgResId = R.drawable.img_theme_frutos
    ),
    HACKER(
        id = "HACKER",
        displayName = "Hacker",
        backgroundColor = Color(0xFF0D1117),
        textColor = Color(0xFF00FF66),
        accentColor = Color(0xFF00E5FF),
        secondaryTextColor = Color(0xFF008837),
        controlBarColor = Color(0xFF161B22),
        fontFamily = FontFamily.Monospace,
        bgResId = R.drawable.img_theme_hacker
    );

    companion object {
        fun fromId(id: String): ReaderThemeId {
            return entries.find { it.id == id } ?: LIGHT
        }
    }
}
