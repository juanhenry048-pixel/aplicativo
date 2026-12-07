package com.example.ui.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// =====================================================================
// Paleta Corporativa Oficial - Librería y Bazar María José (MARÍA JOSÉ APP)
// Exact HEX tokens from Manual Maestro Cap. 1.2 & 1.3
// =====================================================================

// Purples
val VioletaPrimario = Color(0xFF6D28D9)      // CTA, active icons, primary
val VioletaProfundo = Color(0xFF5B21B6)      // Hover primary, headings, gradient end
val VioletaVibrante = Color(0xFF7C3AED)      // Focus ring, active borders, accents
val VioletaSplash = Color(0xFF7E3AF2)        // Splash/Sidebar/Logo gradient start

// Magentas / Pinks
val MagentaMarca = Color(0xFFEC008C)         // Promo badges, bazar accents
val RosaFucsia = Color(0xFFDB2777)           // Loyalty/offers gradient end
val RosaSecundario = Color(0xFFEC4899)       // Favorites icons, promo tags
val RosaPastel = Color(0xFFFCE7F3)           // Discount badges & pastel banner bg

// Neutrals & Lavender Surfaces
val CanvasBase = Color(0xFFFAFAFC)           // Global light canvas background
val PureWhite = Color(0xFFFFFFFF)            // Card & modal surface
val SuperficieSuave = Color(0xFFF8F7FC)      // ProductThumb & soft input bg
val LavandaTarjeta = Color(0xFFF6F3FC)       // Table headers, summary panels
val LavandaActiva = Color(0xFFEFE8FD)        // Active sidebar item, category pills
val BordeTarjeta = Color(0xFFEFEAF8)         // Standard 1dp card/modal border
val BordeFuerte = Color(0xFFE7DAFB)          // Focus border, callouts, chips

// Yape Payment Brand
val MoradoYape = Color(0xFF742284)           // Yape icon & cards
val TurquesaYape = Color(0xFF00D1B2)         // Yape secondary accent & QR badge

// Semantic Status
val EsmeraldaExito = Color(0xFF16A34A)       // Available (>5u), sale OK, SUNAT Habido
val EsmeraldaFondo = Color(0xFFDCFCE7)
val AmbarAlerta = Color(0xFFF59E0B)          // Low stock (1-5u), por conseguir, parcial
val AmbarFondo = Color(0xFFFEF3C7)
val CarmesiError = Color(0xFFE11D48)         // Out of stock (0u), void sale, errors
val CarmesiFondo = Color(0xFFFFE4E6)

// Text & Dark Mode (#0F172A Slate Dark BG)
val SlateDarkBg = Color(0xFF0F172A)          // Primary light text & Dark Mode BG
val SlateDarkSurface = Color(0xFF1E293B)     // Dark Mode card surface
val SlateDarkVariant = Color(0xFF334155)     // Dark Mode elevated / border
val SlateMutedText = Color(0xFF64748B)       // Secondary light-mode text
val SlateBorderDark = Color(0xFF334155)
val DarkTextPrimary = Color(0xFFF8FAFC)
val DarkTextSecondary = Color(0xFFCBD5E1)

// Pastel gradient stops
val PastelBannerStart = Color(0xFFE9D8FD)
val PastelBannerMid = Color(0xFFF3E8FF)
val PastelBannerEnd = Color(0xFFFCE7F3)

val HeroPastelStart = Color(0xFFF3ECFF)
val HeroPastelMid = Color(0xFFFDF6FF)
val HeroPastelEnd = Color(0xFFFCEEF8)

val ChartBarTop = Color(0xFFA855F7)

// =====================================================================
// Official Gradients (Cap. 1.3)
// =====================================================================
object MjGradients {
    val SplashAndHeader = Brush.linearGradient(
        colors = listOf(VioletaSplash, VioletaProfundo),
        start = Offset.Zero,
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
    )

    val PromoBadgeAndSchool = Brush.linearGradient(
        colors = listOf(VioletaPrimario, MagentaMarca),
        start = Offset.Zero,
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
    )

    val LoyaltyVip = Brush.horizontalGradient(
        colors = listOf(VioletaPrimario, RosaFucsia),
    )

    val BannerPastel = Brush.horizontalGradient(
        colors = listOf(PastelBannerStart, PastelBannerMid, PastelBannerEnd),
    )

    val HeroPastel = Brush.horizontalGradient(
        colors = listOf(HeroPastelStart, HeroPastelMid, HeroPastelEnd),
    )

    val ReportChartBar = Brush.verticalGradient(
        colors = listOf(ChartBarTop, VioletaPrimario),
    )

    val YapeBrand = Brush.horizontalGradient(
        colors = listOf(MoradoYape, Color(0xFF9333EA)),
    )
}
