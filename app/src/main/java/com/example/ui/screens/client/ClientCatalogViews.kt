package com.example.ui.screens.client

import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.example.R
import com.example.data.model.AppRole
import com.example.data.model.BannerItem
import com.example.data.model.CatalogDefaults
import com.example.data.model.ClientTab
import com.example.data.model.OrderLineItem
import com.example.data.model.OrderRecord
import com.example.data.model.Product
import com.example.domain.BusinessLogic
import com.example.ui.components.AvailabilityBadge
import com.example.ui.components.DynamicWelcomeBanner
import com.example.ui.components.ProductStoreCard
import com.example.ui.components.ProductThumb
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusPill
import com.example.ui.components.resolveCoilModel
import com.example.ui.theme.AmbarAlerta
import com.example.ui.theme.AmbarFondo
import com.example.ui.theme.BordeFuerte
import com.example.ui.theme.EsmeraldaExito
import com.example.ui.theme.LavandaActiva
import com.example.ui.theme.LavandaTarjeta
import com.example.ui.theme.MagentaMarca
import com.example.ui.theme.MjGradients
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RosaPastel
import com.example.ui.theme.SlateDarkBg
import com.example.ui.theme.TabularMoneyStyle
import com.example.ui.theme.VioletaPrimario
import com.example.ui.theme.VioletaProfundo
import com.example.ui.viewmodel.MariaJoseUiState
import com.example.ui.viewmodel.StorefrontActions
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

// 1. INICIO
@Composable
fun ClientHomeView(
    state: MariaJoseUiState,
    actions: StorefrontActions,
    isWide: Boolean,
    onOpenScanner: () -> Unit = {},
) {
    val context = LocalContext.current
    val today = BusinessLogic.todayLimaIso()
    val storeCfg = state.storeConfig
    val bannersToShow = remember(state.activeBanners, storeCfg, today) {
        if (state.activeBanners.isNotEmpty()) {
            state.activeBanners
        } else if (storeCfg.bannerActivo && BusinessLogic.isDateInRangeLima(today, storeCfg.bannerFechaInicio, storeCfg.bannerFechaFin)) {
            listOf(
                BannerItem(
                    id = "store-fallback-banner",
                    titulo = storeCfg.bannerTitulo,
                    subtitulo = storeCfg.bannerSubtitulo,
                    textoBoton = storeCfg.bannerTextoBoton,
                    accionTipo = "Listas",
                    accionDestino = "LISTAS",
                )
            )
        } else {
            emptyList()
        }
    }

    val animatorScale = remember(context) {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        }.getOrDefault(1f)
    }

    val allPublic = state.publicCatalogProducts
    val isFrequent = state.currentCustomerLoyalty?.esClienteFrecuente ?: false

    val featured = remember(allPublic) {
        allPublic.filter { it.destacado }.ifEmpty { allPublic.take(8) }
    }
    val bestSellers = remember(allPublic, state.sales) {
        val qtyMap = mutableMapOf<String, Int>()
        state.sales.filter { it.estado == "Completada" }.forEach { sale ->
            sale.items.forEach { item ->
                qtyMap[item.productoId] = (qtyMap[item.productoId] ?: 0) + item.cantidad
            }
        }
        val ranked = allPublic.sortedByDescending { qtyMap[it.id] ?: 0 }
        if (qtyMap.isEmpty()) featured else ranked.take(8)
    }
    val newArrivals = remember(allPublic) {
        allPublic.sortedByDescending { it.createdAt?.seconds ?: 0L }.take(8)
    }
    val offerProducts = remember(allPublic, state.promotions, isFrequent) {
        allPublic.filter { prod ->
            prod.hasDiscountBadge || BusinessLogic.computeLineDiscount(
                prod.precioVenta,
                1,
                prod.categoria,
                prod.id,
                state.promotions,
                isFrequent,
            ).discountAmount > 0.0
        }.take(10)
    }
    val recommended = remember(allPublic, state.favorites) {
        val favCats = allPublic.filter { state.favorites.contains(it.id) }.map { it.categoria }.toSet()
        if (favCats.isNotEmpty()) {
            allPublic.filter { it.categoria in favCats || it.destacado }.take(10)
        } else {
            allPublic.filter { it.stockDisponible > 0 }.take(10)
        }
    }

    val utilesList = remember(allPublic) { allPublic.filter { it.categoria.equals("Útiles", true) }.take(10) }
    val lapicerosList = remember(allPublic) { allPublic.filter { it.categoria.equals("Lapiceros", true) }.take(10) }
    val cuadernosList = remember(allPublic) { allPublic.filter { it.categoria.equals("Cuadernos", true) }.take(10) }
    val libretasList = remember(allPublic) {
        allPublic.filter {
            it.subcategoria.contains("libreta", true) || it.nombreProducto.contains("libreta", true)
        }.take(10)
    }
    val mochilasCartucherasList = remember(allPublic) {
        allPublic.filter {
            it.categoria.equals("Mochilas", true) ||
                it.subcategoria.contains("cartuchera", true) ||
                it.nombreProducto.contains("cartuchera", true)
        }.take(10)
    }
    val arteList = remember(allPublic) {
        allPublic.filter {
            it.categoria.equals("Arte", true) || it.categoria.equals("Colores", true)
        }.take(10)
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            DynamicWelcomeBanner(
                state = state,
                useGradientHero = false,
                roleBadgeLabel = if (state.isGuest) {
                    "TIENDA VIRTUAL · MARÍA JOSÉ"
                } else {
                    "TU ESPACIO EN MARÍA JOSÉ"
                },
            )
        }

        if (bannersToShow.isNotEmpty()) {
            item {
                HeroBannerCarousel(
                    banners = bannersToShow,
                    isWide = isWide,
                    allowAutoScroll = animatorScale != 0f,
                    onBannerClick = { b ->
                        when (b.accionTipo.lowercase()) {
                            "categoria" -> actions.openClientTab(ClientTab.CATALOGO, categoryFilter = b.accionDestino)
                            "ofertas" -> actions.openClientTab(ClientTab.OFERTAS)
                            "listas" -> actions.openClientTab(ClientTab.LISTAS)
                            "producto" -> if (b.accionDestino.isNotBlank()) actions.openProductDetail(b.accionDestino) else actions.openClientTab(ClientTab.CATALOGO)
                            else -> {
                                val targetTab = ClientTab.entries.firstOrNull {
                                    it.name.equals(b.accionDestino, true) || it.route.equals(b.accionDestino, true)
                                } ?: ClientTab.CATALOGO
                                actions.openClientTab(targetTab)
                            }
                        }
                    },
                )
            }
        }

        // Quick shortcuts
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QuickClientTile("Categorías", Icons.Default.Category, VioletaPrimario) { actions.openClientTab(ClientTab.CATEGORIAS) }
                QuickClientTile(
                    label = "Escanear",
                    icon = Icons.Default.QrCodeScanner,
                    tint = VioletaProfundo,
                    modifier = Modifier.testTag("home_scan_tile"),
                    onClick = onOpenScanner,
                )
                QuickClientTile("Ofertas Hoy", Icons.Default.LocalOffer, MagentaMarca) { actions.openClientTab(ClientTab.OFERTAS) }
                QuickClientTile("Listas Escolares", Icons.Default.Checklist, EsmeraldaExito) { actions.openClientTab(ClientTab.LISTAS) }
                QuickClientTile("Mis Puntos", Icons.Default.Stars, AmbarAlerta) { actions.openClientTab(ClientTab.PUNTOS) }
                QuickClientTile("Mis Pedidos", Icons.Default.ShoppingBag, VioletaProfundo) { actions.openClientTab(ClientTab.PEDIDOS) }
            }
        }

        // Visual Category Strip
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(CatalogDefaults.canonicalCategories) { cat ->
                    val count = allPublic.count { it.categoria == cat && it.stockDisponible > 0 }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = LavandaTarjeta,
                        border = BorderStroke(1.dp, BordeFuerte),
                        modifier = Modifier.clickable {
                            actions.openClientTab(ClientTab.CATALOGO, categoryFilter = cat)
                        },
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(cat, style = MaterialTheme.typography.labelLarge, color = VioletaPrimario)
                            Text("$count disp.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        if (featured.isNotEmpty()) {
            item {
                StoreCarouselSection(
                    title = "Destacados de Librería y Bazar",
                    subtitle = "${allPublic.size} productos disponibles",
                    products = featured,
                    state = state,
                    actions = actions,
                    isFrequent = isFrequent,
                    actionLabel = "Ver todo",
                    onAction = { actions.openClientTab(ClientTab.CATALOGO, "Todas") },
                )
            }
        }

        if (bestSellers.isNotEmpty()) {
            item {
                StoreCarouselSection(
                    title = "Más vendidos",
                    subtitle = "Preferidos por nuestros clientes en Trujillo",
                    products = bestSellers,
                    state = state,
                    actions = actions,
                    isFrequent = isFrequent,
                    actionLabel = "Catálogo",
                    onAction = { actions.openClientTab(ClientTab.CATALOGO, "Todas") },
                )
            }
        }

        if (newArrivals.isNotEmpty()) {
            item {
                StoreCarouselSection(
                    title = "Nuevos ingresos",
                    subtitle = "Recién llegados a tienda",
                    products = newArrivals,
                    state = state,
                    actions = actions,
                    isFrequent = isFrequent,
                )
            }
        }

        if (offerProducts.isNotEmpty()) {
            item {
                StoreCarouselSection(
                    title = "Ofertas especiales",
                    subtitle = "Descuentos vigentes y promos por volumen",
                    products = offerProducts,
                    state = state,
                    actions = actions,
                    isFrequent = isFrequent,
                    actionLabel = "Ver ofertas",
                    onAction = { actions.openClientTab(ClientTab.OFERTAS) },
                )
            }
        }

        if (recommended.isNotEmpty()) {
            item {
                StoreCarouselSection(
                    title = "Recomendados para ti",
                    subtitle = "Selección escolar y de oficina",
                    products = recommended,
                    state = state,
                    actions = actions,
                    isFrequent = isFrequent,
                )
            }
        }

        if (utilesList.isNotEmpty()) {
            item {
                StoreCarouselSection(
                    title = "Útiles escolares",
                    subtitle = "Esenciales para colegio y universidad",
                    products = utilesList,
                    state = state,
                    actions = actions,
                    isFrequent = isFrequent,
                    actionLabel = "Ver Útiles",
                    onAction = { actions.openClientTab(ClientTab.CATALOGO, "Útiles") },
                )
            }
        }

        if (lapicerosList.isNotEmpty()) {
            item {
                StoreCarouselSection(
                    title = "Lapiceros",
                    subtitle = "Borrables, gel y tinta fluida",
                    products = lapicerosList,
                    state = state,
                    actions = actions,
                    isFrequent = isFrequent,
                    actionLabel = "Ver Lapiceros",
                    onAction = { actions.openClientTab(ClientTab.CATALOGO, "Lapiceros") },
                )
            }
        }

        if (cuadernosList.isNotEmpty()) {
            item {
                StoreCarouselSection(
                    title = "Cuadernos",
                    subtitle = "Cuadriculados, rayados y empastados",
                    products = cuadernosList,
                    state = state,
                    actions = actions,
                    isFrequent = isFrequent,
                    actionLabel = "Ver Cuadernos",
                    onAction = { actions.openClientTab(ClientTab.CATALOGO, "Cuadernos") },
                )
            }
        }

        if (libretasList.isNotEmpty()) {
            item {
                StoreCarouselSection(
                    title = "Libretas y apuntes",
                    subtitle = "Organizadores y notas",
                    products = libretasList,
                    state = state,
                    actions = actions,
                    isFrequent = isFrequent,
                )
            }
        }

        if (mochilasCartucherasList.isNotEmpty()) {
            item {
                StoreCarouselSection(
                    title = "Mochilas y cartucheras",
                    subtitle = "Diseños escolares y juveniles",
                    products = mochilasCartucherasList,
                    state = state,
                    actions = actions,
                    isFrequent = isFrequent,
                    actionLabel = "Ver Mochilas",
                    onAction = { actions.openClientTab(ClientTab.CATALOGO, "Mochilas") },
                )
            }
        }

        if (arteList.isNotEmpty()) {
            item {
                StoreCarouselSection(
                    title = "Artículos de arte y colores",
                    subtitle = "Plumones, lettering, lápices y pintura",
                    products = arteList,
                    state = state,
                    actions = actions,
                    isFrequent = isFrequent,
                    actionLabel = "Ver Arte",
                    onAction = { actions.openClientTab(ClientTab.CATALOGO, "Arte") },
                )
            }
        }

        // Footer with official Trujillo address
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = LavandaTarjeta,
                border = BorderStroke(1.dp, BordeFuerte),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Default.LocationOn, contentDescription = null, tint = VioletaPrimario)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(storeCfg.nombreComercial, style = MaterialTheme.typography.titleSmall, color = VioletaPrimario)
                        Text(storeCfg.direccionTienda, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroBannerCarousel(
    banners: List<BannerItem>,
    isWide: Boolean,
    allowAutoScroll: Boolean,
    onBannerClick: (BannerItem) -> Unit,
) {
    val pagerState = rememberPagerState(pageCount = { banners.size })
    val scope = rememberCoroutineScope()

    LaunchedEffect(banners.size, pagerState.isScrollInProgress, allowAutoScroll) {
        if (allowAutoScroll && banners.size > 1 && !pagerState.isScrollInProgress) {
            while (true) {
                delay(4500L)
                if (!pagerState.isScrollInProgress) {
                    val next = (pagerState.currentPage + 1) % banners.size
                    pagerState.animateScrollToPage(next)
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(modifier = Modifier.fillMaxWidth()) {
            HorizontalPager(
                state = pagerState,
                pageSpacing = 12.dp,
                modifier = Modifier.fillMaxWidth(),
            ) { pageIdx ->
                val banner = banners[pageIdx]
                val imgModel = resolveCoilModel(banner.imagenUrl)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(MjGradients.BannerPastel)
                        .clickable { onBannerClick(banner) }
                        .padding(18.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Surface(shape = RoundedCornerShape(999.dp), color = MagentaMarca) {
                                Text(
                                    "CAMPAÑA ACTIVA",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PureWhite,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                banner.titulo,
                                style = MaterialTheme.typography.headlineMedium,
                                color = VioletaProfundo,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                banner.subtitulo,
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateDarkBg,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(12.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MjGradients.PromoBadgeAndSchool)
                                    .clickable { onBannerClick(banner) }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(banner.textoBoton.ifBlank { "Explorar" }, style = MaterialTheme.typography.labelLarge, color = PureWhite)
                                    Spacer(Modifier.width(6.dp))
                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = PureWhite, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                        if (isWide || imgModel != null) {
                            Spacer(Modifier.width(12.dp))
                            val mediaModifier = Modifier
                                .size(width = if (isWide) 210.dp else 108.dp, height = if (isWide) 130.dp else 108.dp)
                                .clip(RoundedCornerShape(18.dp))
                            if (imgModel != null) {
                                SubcomposeAsyncImage(
                                    model = imgModel,
                                    contentDescription = banner.titulo,
                                    contentScale = ContentScale.Crop,
                                    modifier = mediaModifier,
                                    error = {
                                        Image(
                                            painter = painterResource(R.drawable.img_libreria_banner),
                                            contentDescription = banner.titulo,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    },
                                )
                            } else {
                                Image(
                                    painter = painterResource(R.drawable.img_libreria_banner),
                                    contentDescription = "Banner Librería y Bazar María José",
                                    contentScale = ContentScale.Crop,
                                    modifier = mediaModifier,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (banners.size > 1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isWide) {
                    IconButton(
                        onClick = {
                            scope.launch {
                                val prev = (pagerState.currentPage - 1 + banners.size) % banners.size
                                pagerState.animateScrollToPage(prev)
                            }
                        },
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Banner anterior", tint = VioletaPrimario)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(banners.size) { idx ->
                        val active = idx == pagerState.currentPage
                        Box(
                            modifier = Modifier
                                .height(8.dp)
                                .width(if (active) 22.dp else 8.dp)
                                .clip(CircleShape)
                                .background(if (active) VioletaPrimario else BordeFuerte)
                                .clickable { scope.launch { pagerState.animateScrollToPage(idx) } },
                        )
                    }
                }
                if (isWide) {
                    IconButton(
                        onClick = {
                            scope.launch {
                                val next = (pagerState.currentPage + 1) % banners.size
                                pagerState.animateScrollToPage(next)
                            }
                        },
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Siguiente banner", tint = VioletaPrimario)
                    }
                }
            }
        }
    }
}

@Composable
private fun StoreCarouselSection(
    title: String,
    subtitle: String,
    products: List<Product>,
    state: MariaJoseUiState,
    actions: StorefrontActions,
    isFrequent: Boolean,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeaderRow(
            title = title,
            subtitle = subtitle,
            actionLabel = actionLabel,
            onAction = onAction,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(products, key = { "${title}_${it.id.ifBlank { it.codigoProducto }}" }) { prod ->
                val promo = BusinessLogic.computeLineDiscount(
                    prod.precioVenta,
                    1,
                    prod.categoria,
                    prod.id,
                    state.promotions,
                    isFrequent,
                )
                ProductStoreCard(
                    product = prod,
                    isFavorite = state.favorites.contains(prod.id),
                    promoDiscount = promo,
                    compact = state.preferences.vistaCompacta,
                    onOpenDetail = { actions.openProductDetail(prod.id) },
                    onToggleFavorite = { actions.toggleFavorite(prod.id) },
                    onAddToCartOrEncargo = {
                        if (prod.stockDisponible > 0) actions.addToCart(prod)
                        else actions.openProductDetail(prod.id)
                    },
                    modifier = Modifier.width(if (state.preferences.vistaCompacta) 158.dp else 174.dp),
                )
            }
        }
    }
}

@Composable
private fun QuickClientTile(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

// 2. CATALOGO
@Composable
fun ClientCatalogView(state: MariaJoseUiState, actions: StorefrontActions, isWide: Boolean, onOpenScanner: () -> Unit) {
    var search by remember { mutableStateOf("") }
    val isFrequent = state.currentCustomerLoyalty?.esClienteFrecuente ?: false

    val filtered = remember(state.publicCatalogProducts, state.selectedCategoryFilter, search) {
        val q = search.trim().lowercase()
        state.publicCatalogProducts.filter { prod ->
            val catOk = state.selectedCategoryFilter == "Todas" || prod.categoria == state.selectedCategoryFilter
            val searchOk = q.isEmpty() || prod.nombreProducto.lowercase().contains(q) ||
                prod.codigoProducto.lowercase().contains(q) ||
                prod.codigoBarras.lowercase().contains(q) ||
                prod.marca.lowercase().contains(q)
            catOk && searchOk
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                placeholder = { Text("Buscar útiles, marca, SKU o barra...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).testTag("catalog_search_input"),
            )
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = LavandaActiva,
                border = BorderStroke(1.dp, BordeFuerte),
                modifier = Modifier.size(54.dp).clickable(onClick = onOpenScanner),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.QrCodeScanner, contentDescription = "Escanear código", tint = VioletaPrimario)
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val allCats = listOf("Todas") + CatalogDefaults.canonicalCategories
            allCats.forEach { cat ->
                FilterChip(
                    selected = state.selectedCategoryFilter == cat,
                    onClick = { actions.setCategoryFilter(cat) },
                    label = { Text(cat) },
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(if (isWide) 4 else 2),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 16.dp),
            modifier = Modifier.weight(1f),
        ) {
            items(filtered, key = { it.id }) { prod ->
                val promo = BusinessLogic.computeLineDiscount(prod.precioVenta, 1, prod.categoria, prod.id, state.promotions, isFrequent)
                ProductStoreCard(
                    product = prod,
                    isFavorite = state.favorites.contains(prod.id),
                    promoDiscount = promo,
                    compact = state.preferences.vistaCompacta,
                    onOpenDetail = { actions.openProductDetail(prod.id) },
                    onToggleFavorite = { actions.toggleFavorite(prod.id) },
                    onAddToCartOrEncargo = {
                        if (prod.stockDisponible > 0) actions.addToCart(prod)
                        else actions.openProductDetail(prod.id)
                    },
                )
            }
        }
    }
}

// 3. CATEGORIAS (10 Canónicas)
@Composable
fun ClientCategoriesView(state: MariaJoseUiState, actions: StorefrontActions, isWide: Boolean) {
    val icons = mapOf(
        "Útiles" to Icons.Default.Checklist,
        "Cuadernos" to Icons.Default.Book,
        "Lapiceros" to Icons.Default.Create,
        "Colores" to Icons.Default.Palette,
        "Arte" to Icons.Default.Palette,
        "Oficina" to Icons.Default.Category,
        "Mochilas" to Icons.Default.ShoppingBag,
        "Bazar" to Icons.Default.LocalOffer,
        "Cómputo" to Icons.Default.Computer,
        "Otros" to Icons.Default.Category,
    )
    LazyVerticalGrid(
        columns = GridCells.Fixed(if (isWide) 4 else 2),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(CatalogDefaults.canonicalCategories) { cat ->
            val count = state.publicCatalogProducts.count { it.categoria == cat && it.stockDisponible > 0 }
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.clickable {
                    actions.openClientTab(ClientTab.CATALOGO, categoryFilter = cat)
                },
            ) {
                Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(LavandaActiva),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(icons[cat] ?: Icons.Default.Category, contentDescription = null, tint = VioletaPrimario)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(cat, style = MaterialTheme.typography.titleMedium)
                    Text("$count disponibles", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

// 4. OFERTAS
@Composable
fun ClientOffersView(state: MariaJoseUiState, actions: StorefrontActions, isWide: Boolean) {
    val isFrequent = state.currentCustomerLoyalty?.esClienteFrecuente ?: false
    val promoProducts = remember(state.publicCatalogProducts, state.promotions, isFrequent) {
        state.publicCatalogProducts.mapNotNull { p ->
            val d = BusinessLogic.computeLineDiscount(p.precioVenta, 1, p.categoria, p.id, state.promotions, isFrequent)
            if (d.discountAmount > 0.0 || p.hasDiscountBadge) p to d else null
        }
    }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(MjGradients.PromoBadgeAndSchool)
                    .padding(18.dp),
            ) {
                Column {
                    Text("OFERTAS ACTIVAS HOY", style = MaterialTheme.typography.labelSmall, color = RosaPastel)
                    Text("Descuentos Vigentes en Tienda", style = MaterialTheme.typography.headlineMedium, color = PureWhite)
                    Text("Evaluación automática sin acumulación · Horario America/Lima", style = MaterialTheme.typography.bodySmall, color = PureWhite.copy(alpha = 0.88f))
                }
            }
        }
        if (promoProducts.isEmpty()) {
            item {
                Text(
                    "Las promociones vigentes (como 10% OFF desde 2 cuadernos) se calculan automáticamente en tu carrito o al elegir la cantidad mínima.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            val rows = promoProducts.chunked(if (isWide) 4 else 2)
            items(rows.size) { idx ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    rows[idx].forEach { (prod, disc) ->
                        ProductStoreCard(
                            product = prod,
                            isFavorite = state.favorites.contains(prod.id),
                            promoDiscount = disc,
                            onOpenDetail = { actions.openProductDetail(prod.id) },
                            onToggleFavorite = { actions.toggleFavorite(prod.id) },
                            onAddToCartOrEncargo = { actions.addToCart(prod) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat((if (isWide) 4 else 2) - rows[idx].size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

// 5. LISTAS ESCOLARES
@Composable
fun ClientSchoolListsView(state: MariaJoseUiState, actions: StorefrontActions) {
    val activeLists = state.schoolLists.filter { it.estado == "Activa" }
    var selectedSchool by remember(activeLists) { mutableStateOf(activeLists.firstOrNull()?.colegioNombre ?: "") }
    val gradesForSchool = activeLists.filter { it.colegioNombre == selectedSchool }
    var selectedListId by remember(selectedSchool, activeLists) { mutableStateOf(gradesForSchool.firstOrNull()?.id ?: "") }
    val currentList = activeLists.firstOrNull { it.id == selectedListId } ?: gradesForSchool.firstOrNull()

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            SectionHeaderRow(
                title = "Listas Escolares 2026",
                subtitle = "Selecciona tu colegio y grado para agregar en 1 clic",
            )
        }
        if (activeLists.isEmpty()) {
            item { Text("No hay listas escolares publicadas aún.", style = MaterialTheme.typography.bodyMedium) }
        } else {
            item {
                val schools = activeLists.map { it.colegioNombre }.distinct()
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    schools.forEach { school ->
                        FilterChip(
                            selected = school == selectedSchool,
                            onClick = {
                                selectedSchool = school
                                selectedListId = activeLists.firstOrNull { it.colegioNombre == school }?.id ?: ""
                            },
                            label = { Text(school) },
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    gradesForSchool.forEach { gl ->
                        FilterChip(
                            selected = gl.id == currentList?.id,
                            onClick = { selectedListId = gl.id },
                            label = { Text("${gl.gradoNombre} (${gl.nivel})") },
                        )
                    }
                }
            }

            if (currentList != null) {
                val totalItems = currentList.items.size.coerceAtLeast(1)
                val availableItems = currentList.items.filter { item ->
                    (state.productsById[item.productoId]?.stockDisponible ?: 0) >= item.cantidadRequerida
                }
                val missingItems = currentList.items.filter { item ->
                    (state.productsById[item.productoId]?.stockDisponible ?: 0) < item.cantidadRequerida
                }
                val coverage = availableItems.size.toFloat() / totalItems.toFloat()

                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = LavandaTarjeta,
                        border = BorderStroke(1.dp, BordeFuerte),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Cobertura de Stock", style = MaterialTheme.typography.titleSmall)
                                Text("${availableItems.size}/${currentList.items.size} listos", style = MonoCodeStyle, color = VioletaPrimario)
                            }
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { coverage },
                                color = VioletaPrimario,
                                trackColor = PureWhite,
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(999.dp)),
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        availableItems.forEach { item ->
                                            state.productsById[item.productoId]?.let { prod ->
                                                actions.addToCart(prod, item.cantidadRequerida)
                                            }
                                        }
                                        actions.openClientTab(ClientTab.CARRITO)
                                    },
                                    enabled = availableItems.isNotEmpty(),
                                    colors = ButtonDefaults.buttonColors(containerColor = VioletaPrimario),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("Agregar disponibles")
                                }
                                if (missingItems.isNotEmpty()) {
                                    OutlinedButton(
                                        onClick = {
                                            val orderLines = missingItems.mapNotNull { item ->
                                                val prod = state.productsById[item.productoId] ?: return@mapNotNull null
                                                OrderLineItem(
                                                    productoId = prod.id,
                                                    codigoProducto = prod.codigoProducto,
                                                    nombre = prod.nombreProducto,
                                                    cantidad = item.cantidadRequerida,
                                                    precioReferencia = prod.precioVenta,
                                                    subtotal = BusinessLogic.round2(prod.precioVenta * item.cantidadRequerida),
                                                )
                                            }
                                            if (orderLines.isNotEmpty()) {
                                                val totalEst = orderLines.sumOf { it.subtotal }
                                                actions.submitClientOrder(
                                                    OrderRecord(
                                                        clienteNombre = state.profile.nombreCliente,
                                                        telefonoContacto = state.profile.telefono,
                                                        subtotal = totalEst,
                                                        totalEstimado = totalEst,
                                                        tipoPedido = "Encargo",
                                                        modalidadEntrega = "Recojo",
                                                        operacionUuid = UUID.randomUUID().toString(),
                                                        items = orderLines,
                                                    ),
                                                    clearCartAfter = false,
                                                )
                                            }
                                        },
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text("Encargar faltantes")
                                    }
                                }
                            }
                        }
                    }
                }

                items(currentList.items.size) { idx ->
                    val item = currentList.items[idx]
                    val prod = state.productsById[item.productoId]
                    val avail = prod?.stockDisponible ?: 0
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    ) {
                        Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            ProductThumb(
                                productName = item.nombreProducto,
                                category = prod?.categoria ?: "Útiles",
                                size = 50.dp,
                                imageUrl = prod?.resolvedPrimaryImage.orEmpty(),
                                pendienteImagen = prod?.pendienteImagen == true && prod.resolvedPrimaryImage.isBlank(),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.nombreProducto, style = MaterialTheme.typography.titleSmall)
                                Text("Requerido: ${item.cantidadRequerida}u · ${item.observacion}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            AvailabilityBadge(stockDisponible = avail)
                        }
                    }
                }
            }
        }
    }
}

// 6. DETALLE DE PRODUCTO (PDP + Galería + Variantes de Color + Encargo Especial)
@Composable
fun ClientProductDetailView(state: MariaJoseUiState, actions: StorefrontActions) {
    val product: Product? = if (state.effectiveRole == AppRole.CLIENTE) {
        state.publicCatalogProducts.firstOrNull { it.id == state.selectedProductId }
            ?: state.publicCatalogProducts.firstOrNull()
    } else {
        state.productsById[state.selectedProductId] ?: state.publicCatalogProducts.firstOrNull()
    }
    if (product == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Selecciona un producto del catálogo.")
        }
        return
    }
    val colorOptions = remember(product) { product.effectiveColors }
    var selectedColor by remember(product.id) { mutableStateOf(colorOptions.firstOrNull() ?: "") }
    var manualImageOverride by remember(product.id) { mutableStateOf<String?>(null) }
    var qty by remember(product.id) { mutableIntStateOf(1) }
    var showEncargoDialog by remember { mutableStateOf(false) }

    val isFav = state.favorites.contains(product.id)
    val maxStock = product.variantStockForColor(selectedColor)
    val activePrice = product.variantPriceForColor(selectedColor)
    if (maxStock > 0 && qty > maxStock) {
        qty = maxStock
    }

    val colorImage = product.imageForColor(selectedColor)
    val activeImageUrl = manualImageOverride ?: colorImage
    val allImages = product.allImages

    if (showEncargoDialog) {
        var encargoQty by remember { mutableStateOf("1") }
        var encargoObs by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showEncargoDialog = false },
            title = { Text("Solicitar Encargo Especial") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(product.nombreProducto, style = MaterialTheme.typography.titleSmall)
                    OutlinedTextField(
                        value = encargoQty,
                        onValueChange = { encargoQty = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Cantidad requerida") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = encargoObs,
                        onValueChange = { encargoObs = it },
                        label = { Text("Notas / Color / Marca preferida") },
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val q = (encargoQty.toIntOrNull() ?: 1).coerceAtLeast(1)
                        val subtotal = BusinessLogic.round2(activePrice * q)
                        actions.submitClientOrder(
                            OrderRecord(
                                clienteNombre = state.profile.nombreCliente,
                                telefonoContacto = state.profile.telefono,
                                subtotal = subtotal,
                                totalEstimado = subtotal,
                                tipoPedido = "Encargo",
                                modalidadEntrega = "Recojo",
                                operacionUuid = UUID.randomUUID().toString(),
                                items = listOf(
                                    OrderLineItem(
                                        productoId = product.id,
                                        codigoProducto = product.codigoProducto,
                                        nombre = product.nombreProducto,
                                        colorSeleccionado = selectedColor,
                                        cantidad = q,
                                        precioReferencia = activePrice,
                                        subtotal = subtotal,
                                        observaciones = encargoObs,
                                    )
                                ),
                            ),
                            clearCartAfter = false,
                        )
                        showEncargoDialog = false
                        if (!state.isGuest) {
                            actions.openClientTab(ClientTab.PEDIDOS)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VioletaPrimario),
                ) {
                    Text("Enviar Encargo")
                }
            },
            dismissButton = { TextButton(onClick = { showEncargoDialog = false }) { Text("Cancelar") } },
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(modifier = Modifier.padding(20.dp), contentAlignment = Alignment.Center) {
                ProductThumb(
                    productName = product.nombreProducto,
                    category = product.categoria,
                    size = 186.dp,
                    imageUrl = activeImageUrl,
                    pendienteImagen = product.pendienteImagen && activeImageUrl.isBlank(),
                )
                IconButton(
                    onClick = { actions.toggleFavorite(product.id) },
                    modifier = Modifier.align(Alignment.TopEnd),
                ) {
                    Icon(
                        if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = "Favorito",
                        tint = if (isFav) MagentaMarca else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (product.hasDiscountBadge) {
                    StatusPill(
                        label = "OFERTA",
                        containerColor = RosaPastel,
                        textColor = MagentaMarca,
                        modifier = Modifier.align(Alignment.TopStart),
                    )
                }
            }
        }

        if (allImages.size > 1) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(allImages) { url ->
                    val selectedThumb = activeImageUrl == url
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            width = if (selectedThumb) 2.dp else 1.dp,
                            color = if (selectedThumb) VioletaPrimario else MaterialTheme.colorScheme.outline,
                        ),
                        modifier = Modifier.clickable { manualImageOverride = url },
                    ) {
                        ProductThumb(
                            productName = product.nombreProducto,
                            category = product.categoria,
                            size = 56.dp,
                            imageUrl = url,
                        )
                    }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AvailabilityBadge(maxStock)
            Text("${product.codigoProducto} · ${product.marca.ifBlank { product.categoria }}", style = MonoCodeStyle)
        }
        Text(product.nombreProducto, style = MaterialTheme.typography.headlineMedium)

        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = if (activePrice <= 0.0) {
                    "Precio por confirmar"
                } else {
                    BusinessLogic.formatMoney(activePrice)
                },
                style = MaterialTheme.typography.displaySmall.merge(TabularMoneyStyle),
                color = VioletaPrimario,
            )
            if (product.hasDiscountBadge && activePrice == product.precioVenta) {
                Text(
                    text = BusinessLogic.formatMoney(product.precioAnterior),
                    style = MaterialTheme.typography.titleMedium.merge(TabularMoneyStyle).copy(
                        textDecoration = TextDecoration.LineThrough,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (colorOptions.isNotEmpty()) {
            Text("Color / Variante:", style = MaterialTheme.typography.labelLarge)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                colorOptions.forEach { c ->
                    val varStock = product.variantStockForColor(c)
                    val varPrice = product.variantPriceForColor(c)
                    val labelText = buildString {
                        append(c)
                        if (product.variantes.isNotEmpty()) {
                            append(" (${varStock}u")
                            if (varPrice > 0.0 && varPrice != product.precioVenta) {
                                append(" · ${BusinessLogic.formatMoney(varPrice)}")
                            }
                            append(")")
                        }
                    }
                    FilterChip(
                        selected = selectedColor == c,
                        onClick = {
                            selectedColor = c
                            manualImageOverride = null
                            if (varStock in 1 until qty) qty = varStock
                        },
                        label = { Text(labelText) },
                    )
                }
            }
        }

        val specLine = listOfNotNull(
            product.presentacion.takeIf { it.isNotBlank() }?.let { "Presentación: $it" },
            product.unidadMedida.takeIf { it.isNotBlank() && it != product.presentacion }?.let { "Unidad: $it" },
            product.tallaModelo.takeIf { it.isNotBlank() }?.let { "Modelo: $it" },
        ).joinToString(" · ")

        if (product.descripcion.isNotBlank() || product.caracteristicas.isNotBlank() || specLine.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = LavandaTarjeta,
                border = BorderStroke(1.dp, BordeFuerte),
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (specLine.isNotBlank()) {
                        Text(specLine, style = MaterialTheme.typography.labelMedium, color = VioletaProfundo)
                    }
                    if (product.descripcion.isNotBlank()) {
                        Text("Descripción", style = MaterialTheme.typography.labelLarge, color = VioletaPrimario)
                        Text(product.descripcion, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (product.caracteristicas.isNotBlank()) {
                        Text("Características", style = MaterialTheme.typography.labelLarge, color = VioletaPrimario)
                        Text(product.caracteristicas, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        if (maxStock > 0) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Cantidad:", style = MaterialTheme.typography.labelLarge)
                Surface(shape = RoundedCornerShape(12.dp), color = LavandaTarjeta, border = BorderStroke(1.dp, BordeFuerte)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { if (qty > 1) qty-- }) {
                            Icon(Icons.Default.Remove, contentDescription = "Disminuir")
                        }
                        Text("$qty", style = MaterialTheme.typography.titleMedium.merge(TabularMoneyStyle), modifier = Modifier.padding(horizontal = 8.dp))
                        IconButton(onClick = { if (qty < maxStock) qty++ }) {
                            Icon(Icons.Default.Add, contentDescription = "Aumentar")
                        }
                    }
                }
                Text("Disp: ${maxStock}u", style = MaterialTheme.typography.bodySmall)
            }
            Button(
                onClick = { actions.addToCart(product, qty, selectedColor) },
                enabled = activePrice > 0.0,
                colors = ButtonDefaults.buttonColors(containerColor = VioletaPrimario),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp),
            ) {
                Text(
                    if (activePrice > 0.0) {
                        "Agregar al Carrito · ${BusinessLogic.formatMoney(activePrice * qty)}"
                    } else {
                        "Precio pendiente de confirmación"
                    }
                )
            }
        } else {
            Button(
                onClick = { showEncargoDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = AmbarAlerta),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp),
            ) {
                Text("Agotado — Solicitar Encargo Especial")
            }
        }
    }
}
