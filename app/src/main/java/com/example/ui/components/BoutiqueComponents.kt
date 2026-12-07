package com.example.ui.components

import androidx.annotation.DrawableRes
import coil.compose.SubcomposeAsyncImage
import java.io.File
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.ImageNotSupported
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.model.AppRole
import com.example.data.model.Product
import com.example.domain.BusinessLogic
import com.example.domain.GreetingPeriod
import com.example.domain.LineDiscountResult
import com.example.ui.theme.AmbarAlerta
import com.example.ui.theme.AmbarFondo
import com.example.ui.theme.BordeFuerte
import com.example.ui.theme.BordeTarjeta
import com.example.ui.theme.CarmesiError
import com.example.ui.theme.CarmesiFondo
import com.example.ui.theme.DarkTextPrimary
import com.example.ui.theme.DarkTextSecondary
import com.example.ui.theme.EsmeraldaExito
import com.example.ui.theme.EsmeraldaFondo
import com.example.ui.theme.LavandaActiva
import com.example.ui.theme.LavandaTarjeta
import com.example.ui.theme.LocalMjAccessibility
import com.example.ui.theme.MagentaMarca
import com.example.ui.theme.MjGradients
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.MoradoYape
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RosaPastel
import com.example.ui.theme.SlateBorderDark
import com.example.ui.theme.SlateDarkSurface
import com.example.ui.theme.SlateDarkVariant
import com.example.ui.theme.SuperficieSuave
import com.example.ui.theme.TabularMoneyStyle
import com.example.ui.theme.TurquesaYape
import com.example.ui.theme.VioletaPrimario
import com.example.ui.theme.VioletaProfundo
import com.example.ui.theme.VioletaSplash
import com.example.ui.viewmodel.MariaJoseUiState
import kotlinx.coroutines.delay

@Composable
fun MjLogoBadge(size: Dp = 44.dp, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = PureWhite,
        border = BorderStroke(1.5.dp, VioletaPrimario),
        modifier = modifier.size(size),
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_mj_logo_icon),
            contentDescription = "Logotipo Librería y Bazar María José",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .padding(3.dp),
        )
    }
}

fun resolveCoilModel(rawUrl: String): Any? {
    val clean = rawUrl.trim()
    if (clean.isBlank()) return null
    return when {
        clean.startsWith("http://", true) ||
            clean.startsWith("https://", true) ||
            clean.startsWith("content://", true) ||
            clean.startsWith("file://", true) -> clean
        clean.startsWith("/") -> File(clean)
        else -> clean
    }
}

/**
 * Maps any product name and category to its matching bundled referential studio illustration.
 */
@DrawableRes
fun resolveReferentialProductDrawable(productName: String, category: String): Int {
    val normName = BusinessLogic.normalizeProductName(productName)
    val normCat = BusinessLogic.normalizeProductName(category)

    return when {
        normName.contains("banner") -> R.drawable.img_libreria_banner
        normName.contains("cartucher") || normName.contains("estuche") ||
            normName.contains("neceser") || normName.contains("regal") -> R.drawable.img_prod_cartuchera
        normName.contains("mochil") || normName.contains("loncher") ||
            normName.contains("malet") -> R.drawable.img_prod_mochila
        normName.contains("lapicer") || normName.contains("boligrafo") ||
            normName.contains("frixion") || normName.contains("pluma") -> R.drawable.img_prod_lapicero
        normName.contains("cuadern") || normName.contains("libreta") ||
            normName.contains("agenda") || normName.contains("block") ||
            normName.contains("bitacor") -> R.drawable.img_prod_cuaderno
        normName.contains("resaltador") || normName.contains("subrayador") -> R.drawable.img_prod_resaltadores
        normName.contains("tempera") || normName.contains("pintura") ||
            normName.contains("acuarela") || normName.contains("oleo") ||
            normName.contains("pincel") || normName.contains("paleta") -> R.drawable.img_prod_tempera
        normName.contains("tinta") || normName.contains("pizarra") ||
            normName.contains("engrap") || normName.contains("perfor") ||
            normName.contains("archiv") || normName.contains("folder") ||
            normName.contains("clip") || normName.contains("post") -> R.drawable.img_prod_oficina
        normName.contains("plumon") || normName.contains("marcador") ||
            normName.contains("brush") || normName.contains("lettering") -> R.drawable.img_prod_plumones
        normName.contains("color") || normName.contains("crayol") ||
            normName.contains("lapiz") || normName.contains("grafito") -> R.drawable.img_prod_colores
        normName.contains("usb") || normName.contains("mouse") ||
            normName.contains("teclad") || normName.contains("audifon") ||
            normName.contains("memoria") || normName.contains("comput") -> R.drawable.img_prod_computo
        normName.contains("tijera") || normName.contains("regla") ||
            normName.contains("goma") || normName.contains("silicona") ||
            normName.contains("borrador") || normName.contains("tajador") ||
            normName.contains("cinta") || normName.contains("pegamento") -> R.drawable.img_prod_utiles
        else -> when (normCat) {
            "lapiceros" -> R.drawable.img_prod_lapicero
            "cuadernos" -> R.drawable.img_prod_cuaderno
            "colores" -> R.drawable.img_prod_colores
            "arte" -> R.drawable.img_prod_plumones
            "utiles" -> R.drawable.img_prod_utiles
            "oficina" -> R.drawable.img_prod_oficina
            "mochilas" -> R.drawable.img_prod_mochila
            "bazar" -> R.drawable.img_prod_cartuchera
            "computo" -> R.drawable.img_prod_computo
            else -> R.drawable.img_prod_utiles
        }
    }
}

/**
 * ProductThumb:
 * Renders real product photo via Coil when [imageUrl] is present, or matching referential product image.
 */
@Composable
fun ProductThumb(
    productName: String,
    category: String,
    size: Dp = 64.dp,
    modifier: Modifier = Modifier,
    imageUrl: String = "",
    pendienteImagen: Boolean = false,
) {
    val model = resolveCoilModel(imageUrl)

    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(14.dp),
        color = SuperficieSuave,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        if (model != null) {
            SubcomposeAsyncImage(
                model = model,
                contentDescription = productName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = {
                    ReferentialProductImage(productName, category)
                },
                error = {
                    ReferentialProductImage(productName, category)
                },
            )
        } else {
            ReferentialProductImage(productName, category)
        }
    }
}

@Composable
private fun ReferentialProductImage(
    productName: String,
    category: String,
) {
    val resId = resolveReferentialProductDrawable(productName, category)
    Image(
        painter = painterResource(id = resId),
        contentDescription = productName,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
    )
}

/**
 * PaymentMethodIcon (Cap. 1.5):
 * Bills in #EDE9FE/#6D28D9 for Efectivo; #742284 + #00D1B2 brand badge for Yape.
 */
@Composable
fun PaymentMethodIcon(
    method: String,
    size: Dp = 28.dp,
    modifier: Modifier = Modifier,
) {
    if (method.equals("Yape", ignoreCase = true)) {
        Box(
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(8.dp))
                .background(MoradoYape),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                drawCircle(
                    color = TurquesaYape,
                    radius = this.size.minDimension * 0.22f,
                    center = Offset(this.size.width * 0.78f, this.size.height * 0.22f),
                )
            }
            Text(
                text = "Y",
                color = PureWhite,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.sp,
            )
        }
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(8.dp))
                .background(LavandaActiva),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(5.dp)) {
                drawRoundRect(
                    color = VioletaPrimario,
                    topLeft = Offset(0f, this.size.height * 0.2f),
                    size = Size(this.size.width, this.size.height * 0.6f),
                    cornerRadius = CornerRadius(4f, 4f),
                )
                drawCircle(
                    color = LavandaActiva,
                    radius = this.size.minDimension * 0.16f,
                    center = Offset(this.size.width / 2f, this.size.height / 2f),
                )
            }
        }
    }
}

@Composable
fun AvailabilityBadge(stockDisponible: Int, modifier: Modifier = Modifier) {
    val (label, bg, fg) = when {
        stockDisponible <= 0 -> Triple("Agotado", CarmesiFondo, CarmesiError)
        stockDisponible <= 5 -> Triple("Últimas ${stockDisponible}u", AmbarFondo, Color(0xFFB45309))
        else -> Triple("Disponible", EsmeraldaFondo, EsmeraldaExito)
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = bg,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            maxLines = 1,
        )
    }
}

@Composable
fun StatusPill(label: String, containerColor: Color, textColor: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = containerColor,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            maxLines = 1,
        )
    }
}

@Composable
fun KpiMetricCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color = VioletaPrimario,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    Surface(
        modifier = modifier
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shadowElevation = 1.dp,
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.merge(TabularMoneyStyle),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun ProductStoreCard(
    product: Product,
    isFavorite: Boolean,
    promoDiscount: LineDiscountResult?,
    compact: Boolean = false,
    onOpenDetail: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToCartOrEncargo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val baseDisplayPrice = if (product.precioVenta > 0.0) {
        product.precioVenta
    } else {
        product.variantPriceForColor(product.effectiveColors.firstOrNull())
    }
    val hasPromo = promoDiscount != null && promoDiscount.discountAmount > 0.0
    val hasPreviousPriceDiscount = product.hasDiscountBadge
    val showOfferBadge = hasPromo || hasPreviousPriceDiscount
    val displayPrice = if (hasPromo) promoDiscount!!.netSubtotal else baseDisplayPrice
    val strikethroughPrice = when {
        hasPromo -> baseDisplayPrice
        hasPreviousPriceDiscount -> product.precioAnterior
        else -> null
    }

    Surface(
        modifier = modifier
            .testTag("product_card_${product.codigoProducto}")
            .clickable(onClick = onOpenDetail),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shadowElevation = 1.dp,
    ) {
        Column(modifier = Modifier.padding(if (compact) 10.dp else 12.dp)) {
            Box(modifier = Modifier.fillMaxWidth()) {
                ProductThumb(
                    productName = product.nombreProducto,
                    category = product.categoria,
                    size = if (compact) 78.dp else 94.dp,
                    imageUrl = product.resolvedPrimaryImage,
                    pendienteImagen = product.pendienteImagen && product.resolvedPrimaryImage.isBlank(),
                    modifier = Modifier.align(Alignment.Center),
                )
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .minimumInteractiveComponentSize()
                        .testTag("fav_btn_${product.codigoProducto}"),
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = if (isFavorite) "Quitar de favoritos" else "Agregar a favoritos",
                        tint = if (isFavorite) MagentaMarca else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (showOfferBadge) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = RosaPastel,
                        modifier = Modifier.align(Alignment.TopStart),
                    ) {
                        Text(
                            text = "OFERTA",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = MagentaMarca,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                AvailabilityBadge(stockDisponible = product.stockDisponible)
                if (product.effectiveColors.size > 1) {
                    StatusPill(
                        label = "${product.effectiveColors.size} col.",
                        containerColor = LavandaActiva,
                        textColor = VioletaProfundo,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = product.nombreProducto,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.height(if (compact) 36.dp else 40.dp),
            )
            Text(
                text = "${product.codigoProducto} · ${product.marca.ifBlank { product.categoria }}",
                style = MonoCodeStyle.copy(fontSize = 11.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    if (strikethroughPrice != null) {
                        Text(
                            text = BusinessLogic.formatMoney(strikethroughPrice),
                            style = MaterialTheme.typography.bodySmall.merge(TabularMoneyStyle).copy(
                                textDecoration = TextDecoration.LineThrough
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = if (baseDisplayPrice <= 0.0 || product.requiereCompletarPrecio) {
                            "Consultar"
                        } else {
                            BusinessLogic.formatMoney(displayPrice)
                        },
                        style = MaterialTheme.typography.titleMedium.merge(TabularMoneyStyle),
                        color = if (showOfferBadge) MagentaMarca else VioletaPrimario,
                    )
                }

                Button(
                    onClick = onAddToCartOrEncargo,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (product.stockDisponible > 0) VioletaPrimario else AmbarAlerta,
                        contentColor = PureWhite,
                    ),
                    modifier = Modifier
                        .height(36.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("add_cart_${product.codigoProducto}"),
                ) {
                    if (product.stockDisponible > 0) {
                        Icon(Icons.Default.Add, contentDescription = "Agregar al carrito", modifier = Modifier.size(16.dp))
                    } else {
                        Text("Encargo", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
fun GradientBannerButton(
    text: String,
    icon: ImageVector? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "",
) {
    Box(
        modifier = modifier
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
            .clip(RoundedCornerShape(14.dp))
            .background(MjGradients.SplashAndHeader)
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = PureWhite, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(text, style = MaterialTheme.typography.labelLarge, color = PureWhite)
        }
    }
}

@Composable
fun SectionHeaderRow(
    title: String,
    subtitle: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (actionLabel != null && onAction != null) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = LavandaTarjeta,
                border = BorderStroke(1.dp, BordeFuerte),
                modifier = Modifier
                    .clickable(onClick = onAction)
                    .minimumInteractiveComponentSize(),
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = VioletaPrimario,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                )
            }
        }
    }
}

fun resolveActiveGreetingName(state: MariaJoseUiState): String {
    if (state.isGuest) return ""

    if (state.effectiveRole == AppRole.TRABAJADOR && state.staffSessionUsername.isNotBlank()) {
        val workerName = state.staffSessionDisplayName
        val hasDistinctWorkerName =
            BusinessLogic.extractGreetingFirstName(workerName).isNotBlank() &&
                !workerName.equals(state.staffSessionUsername, ignoreCase = true)
        if (hasDistinctWorkerName) return workerName

        if (BusinessLogic.extractGreetingFirstName(state.authenticatedDisplayName).isNotBlank()) {
            return state.authenticatedDisplayName
        }
        if (BusinessLogic.extractGreetingFirstName(workerName).isNotBlank()) {
            return workerName
        }
        return ""
    }

    val profileName = state.profile.nombreCliente
    if (BusinessLogic.extractGreetingFirstName(profileName).isNotBlank()) {
        return profileName
    }
    val authName = state.authenticatedDisplayName
    if (BusinessLogic.extractGreetingFirstName(authName).isNotBlank()) {
        return authName
    }
    return ""
}

@Composable
fun DynamicWelcomeBanner(
    state: MariaJoseUiState,
    modifier: Modifier = Modifier,
    useGradientHero: Boolean = false,
    roleBadgeLabel: String? = null,
    subtitleDetail: String? = null,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                nowMillis = System.currentTimeMillis()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    val activeRawName = remember(
        state.isGuest,
        state.effectiveRole,
        state.baseAssignedRole,
        state.staffSessionUsername,
        state.staffSessionDisplayName,
        state.profile.nombreCliente,
        state.authenticatedDisplayName,
    ) {
        resolveActiveGreetingName(state)
    }

    val greeting = remember(activeRawName, nowMillis, state.isGuest) {
        BusinessLogic.buildPeruGreeting(
            rawName = activeRawName,
            nowMillis = nowMillis,
            isGuest = state.isGuest,
        )
    }

    val isDark = LocalMjAccessibility.current.isDark
    val periodIcon: ImageVector
    val periodContentDescription: String
    val periodIconTint: Color
    val iconBadgeBg: Color

    when (greeting.period) {
        GreetingPeriod.MORNING -> {
            periodIcon = Icons.Rounded.WbSunny
            periodContentDescription = "Sol de buenos días"
            periodIconTint = if (useGradientHero) Color(0xFFFDE047) else Color(0xFFD97706)
            iconBadgeBg = if (useGradientHero) PureWhite.copy(alpha = 0.16f) else Color(0xFFFEF3C7)
        }
        GreetingPeriod.AFTERNOON -> {
            periodIcon = Icons.Rounded.WbTwilight
            periodContentDescription = "Atardecer de buenas tardes"
            periodIconTint = if (useGradientHero) Color(0xFFFDA4AF) else MagentaMarca
            iconBadgeBg = if (useGradientHero) PureWhite.copy(alpha = 0.16f) else RosaPastel
        }
        GreetingPeriod.NIGHT -> {
            periodIcon = Icons.Rounded.NightsStay
            periodContentDescription = "Luna de buenas noches"
            periodIconTint = if (useGradientHero) Color(0xFFE9D5FF) else if (isDark) Color(0xFFD8B4FE) else VioletaPrimario
            iconBadgeBg = if (useGradientHero) PureWhite.copy(alpha = 0.16f) else if (isDark) SlateDarkVariant else LavandaActiva
        }
    }

    val containerBrush = when {
        useGradientHero -> MjGradients.SplashAndHeader
        isDark -> Brush.horizontalGradient(
            colors = listOf(Color(0xFF2E1065), SlateDarkSurface, Color(0xFF500724)),
        )
        else -> MjGradients.HeroPastel
    }
    val borderColor = when {
        useGradientHero -> Color.Transparent
        isDark -> SlateBorderDark
        else -> BordeFuerte
    }
    val headlineColor = when {
        useGradientHero -> PureWhite
        isDark -> DarkTextPrimary
        else -> VioletaProfundo
    }
    val highlightedNameColor = when {
        useGradientHero -> Color(0xFFFBCFE8)
        isDark -> Color(0xFFF9A8D4)
        else -> MagentaMarca
    }
    val subtitleColor = when {
        useGradientHero -> PureWhite.copy(alpha = 0.92f)
        isDark -> DarkTextSecondary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val eyebrowColor = when {
        useGradientHero -> PureWhite.copy(alpha = 0.82f)
        isDark -> Color(0xFFD8B4FE)
        else -> VioletaPrimario
    }

    val greetingAnnotated = remember(greeting.headlinePrefix, greeting.highlightedName, headlineColor, highlightedNameColor) {
        buildAnnotatedString {
            append(greeting.headlinePrefix)
            if (greeting.highlightedName.isNotBlank()) {
                withStyle(
                    SpanStyle(
                        color = highlightedNameColor,
                        fontWeight = FontWeight.ExtraBold,
                    ),
                ) {
                    append(greeting.highlightedName)
                }
            }
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("dynamic_welcome_banner"),
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent,
        border = if (borderColor == Color.Transparent) null else BorderStroke(1.dp, borderColor),
        shadowElevation = if (useGradientHero) 4.dp else 1.dp,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .background(containerBrush)
                .padding(horizontal = 18.dp, vertical = 16.dp),
        ) {
            val isCompact = maxWidth < 460.dp

            val greetingHeaderBlock: @Composable (Modifier) -> Unit = { blockModifier ->
                Row(
                    modifier = blockModifier,
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(15.dp))
                            .background(iconBadgeBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = periodIcon,
                            contentDescription = periodContentDescription,
                            tint = periodIconTint,
                            modifier = Modifier.size(26.dp),
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = roleBadgeLabel ?: "LIBRERÍA Y BAZAR MARÍA JOSÉ",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.4.sp,
                                ),
                                color = eyebrowColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (useGradientHero) PureWhite.copy(alpha = 0.16f) else if (isDark) SlateDarkVariant else LavandaActiva,
                            ) {
                                Text(
                                    text = "Lima · ${greeting.limaTimeLabel}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = if (useGradientHero) PureWhite else if (isDark) DarkTextPrimary else VioletaProfundo,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    maxLines = 1,
                                )
                            }
                        }

                        Text(
                            text = greetingAnnotated,
                            style = if (isCompact) {
                                MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                            } else {
                                MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                            },
                            color = headlineColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("dynamic_greeting_text"),
                        )

                        Text(
                            text = greeting.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = subtitleColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )

                        if (!subtitleDetail.isNullOrBlank()) {
                            Text(
                                text = subtitleDetail,
                                style = MaterialTheme.typography.bodySmall,
                                color = eyebrowColor,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            if (trailingContent != null) {
                if (isCompact) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        greetingHeaderBlock(Modifier.fillMaxWidth())
                        trailingContent()
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        greetingHeaderBlock(Modifier.weight(1f).padding(end = 14.dp))
                        trailingContent()
                    }
                }
            } else {
                greetingHeaderBlock(Modifier.fillMaxWidth())
            }
        }
    }
}
