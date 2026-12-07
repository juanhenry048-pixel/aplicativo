package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.model.CatalogDefaults
import com.example.data.model.ReturnLineItem
import com.example.data.model.Sale
import com.example.domain.BusinessLogic
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmbarAlerta
import com.example.ui.theme.AmbarFondo
import com.example.ui.theme.BordeFuerte
import com.example.ui.theme.CarmesiError
import com.example.ui.theme.CarmesiFondo
import com.example.ui.theme.EsmeraldaExito
import com.example.ui.theme.EsmeraldaFondo
import com.example.ui.theme.LavandaTarjeta
import com.example.ui.theme.MjGradients
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.MoradoYape
import com.example.ui.theme.TabularMoneyStyle
import com.example.ui.theme.TurquesaYape
import com.example.ui.theme.VioletaPrimario
import com.example.ui.viewmodel.MariaJoseUiState
import com.example.ui.viewmodel.MariaJoseViewModel
import com.example.util.OfficialReportType

// =====================================================================
// MODULE 6: CONTROL DE CAJA (Efectivo vs Yape, Movimientos, Arqueo)
// =====================================================================
@Composable
fun AdminCashRegisterScreen(state: MariaJoseUiState, viewModel: MariaJoseViewModel) {
    val openShift = state.openCashShift
    var showOpenDialog by remember { mutableStateOf(false) }
    var showMovDialog by remember { mutableStateOf(false) }
    var showCloseDialog by remember { mutableStateOf(false) }

    if (showOpenDialog) {
        var initialText by remember { mutableStateOf("100.00") }
        var obs by remember { mutableStateOf("Apertura turno") }
        AlertDialog(
            onDismissRequest = { showOpenDialog = false },
            title = { Text("Abrir Turno de Caja") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = initialText, onValueChange = { initialText = it }, label = { Text("Saldo Inicial Efectivo S/") })
                    OutlinedTextField(value = obs, onValueChange = { obs = it }, label = { Text("Observación") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.openCashShift(initialText.toDoubleOrNull() ?: 0.0, obs)
                        showOpenDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VioletaPrimario),
                ) { Text("Abrir Caja") }
            },
            dismissButton = { TextButton(onClick = { showOpenDialog = false }) { Text("Cancelar") } },
        )
    }

    if (showMovDialog && openShift != null) {
        var tipo by remember { mutableStateOf("INGRESO_ADICIONAL") }
        var monto by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showMovDialog = false },
            title = { Text("Movimiento Manual de Caja") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = tipo == "INGRESO_ADICIONAL", onClick = { tipo = "INGRESO_ADICIONAL" }, label = { Text("Ingreso") })
                        FilterChip(selected = tipo == "RETIRO", onClick = { tipo = "RETIRO" }, label = { Text("Retiro") })
                    }
                    OutlinedTextField(value = monto, onValueChange = { monto = it }, label = { Text("Monto S/") })
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Descripción / Motivo") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.addCashMovement(openShift, tipo, monto.toDoubleOrNull() ?: 0.0, desc)
                        showMovDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VioletaPrimario),
                ) { Text("Registrar") }
            },
            dismissButton = { TextButton(onClick = { showMovDialog = false }) { Text("Cancelar") } },
        )
    }

    if (showCloseDialog && openShift != null) {
        var countedText by remember { mutableStateOf(openShift.saldoEsperado.toString()) }
        var obs by remember { mutableStateOf("") }
        val counted = countedText.toDoubleOrNull() ?: 0.0
        val diff = BusinessLogic.round2(counted - openShift.saldoEsperado)
        AlertDialog(
            onDismissRequest = { showCloseDialog = false },
            title = { Text("Cerrar Caja (Arqueo)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Efectivo esperado: ${BusinessLogic.formatMoney(openShift.saldoEsperado)}", style = MonoCodeStyle)
                    Text("Yape acumulado turno (informativo): ${BusinessLogic.formatMoney(openShift.totalVentasYape)}", style = MonoCodeStyle, color = MoradoYape)
                    OutlinedTextField(value = countedText, onValueChange = { countedText = it }, label = { Text("Dinero Físico Contado S/") })
                    Text(
                        "Diferencia arqueo: ${BusinessLogic.formatMoney(diff)}",
                        style = MaterialTheme.typography.titleSmall.merge(TabularMoneyStyle),
                        color = if (diff == 0.0) EsmeraldaExito else AmbarAlerta,
                    )
                    OutlinedTextField(value = obs, onValueChange = { obs = it }, label = { Text("Observación de cierre") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.closeCashShift(openShift, counted, obs)
                        showCloseDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CarmesiError),
                ) { Text("Cerrar Turno") }
            },
            dismissButton = { TextButton(onClick = { showCloseDialog = false }) { Text("Cancelar") } },
        )
    }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            SectionHeaderRow(
                title = "Control de Caja",
                subtitle = "Yape NO suma al efectivo físico esperado",
                actionLabel = if (openShift == null) "Abrir Caja" else null,
                onAction = { showOpenDialog = true },
            )
        }
        if (openShift != null) {
            val computedExpected = BusinessLogic.computeCashExpectedBalance(openShift, state.cashMovements)
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiMetricCard(
                        title = "Efectivo Esperado",
                        value = BusinessLogic.formatMoney(computedExpected),
                        subtitle = "Inicial: ${BusinessLogic.formatMoney(openShift.saldoInicial)}",
                        icon = Icons.Default.AccountBalanceWallet,
                        accentColor = EsmeraldaExito,
                        modifier = Modifier.weight(1f),
                    )
                    KpiMetricCard(
                        title = "Yape Turno (Aparte)",
                        value = BusinessLogic.formatMoney(openShift.totalVentasYape),
                        subtitle = "No suma a efectivo",
                        icon = Icons.Default.Payment,
                        accentColor = MoradoYape,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { showMovDialog = true }, modifier = Modifier.weight(1f)) {
                        Text("Ingreso / Retiro")
                    }
                    Button(
                        onClick = { showCloseDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = CarmesiError),
                        modifier = Modifier.weight(1f),
                    ) { Text("Cerrar Caja (Arqueo)") }
                }
            }
        } else {
            item {
                Surface(shape = RoundedCornerShape(18.dp), color = LavandaTarjeta, border = BorderStroke(1.dp, BordeFuerte)) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.LockOpen, contentDescription = null, tint = VioletaPrimario, modifier = Modifier.size(36.dp))
                        Spacer(Modifier.height(6.dp))
                        Text("No hay un turno de caja abierto", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = { showOpenDialog = true }, colors = ButtonDefaults.buttonColors(containerColor = VioletaPrimario)) {
                            Text("Abrir Turno de Caja")
                        }
                    }
                }
            }
        }

        item { Text("Movimientos Recientes (${state.cashMovements.size})", style = MaterialTheme.typography.titleMedium) }
        items(state.cashMovements.take(12), key = { it.id }) { mov ->
            val isOut = mov.tipo in listOf("RETIRO", "GASTO_CAJA", "DEVOLUCION_EFECTIVO")
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text(mov.tipo, style = MonoCodeStyle, color = if (mov.tipo == "VENTA_YAPE") MoradoYape else VioletaPrimario)
                        Text(mov.descripcion, style = MaterialTheme.typography.bodySmall)
                    }
                    Text(
                        "${if (isOut) "-" else "+"}${BusinessLogic.formatMoney(mov.monto)}",
                        style = MaterialTheme.typography.titleSmall.merge(TabularMoneyStyle),
                        color = if (isOut) CarmesiError else EsmeraldaExito,
                    )
                }
            }
        }

        item { Text("Historial de Turnos (${state.cashShifts.size})", style = MaterialTheme.typography.titleMedium) }
        items(state.cashShifts.take(6), key = { it.id }) { sh ->
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("Estado: ${sh.estado} · ${sh.usuarioApertura}", style = MaterialTheme.typography.titleSmall)
                        Text("Esperado: ${BusinessLogic.formatMoney(sh.saldoEsperado)} · Contado: ${BusinessLogic.formatMoney(sh.dineroContado)}", style = MonoCodeStyle)
                    }
                    StatusPill(
                        label = if (sh.estado == "Abierta") "Abierta" else "Diff ${BusinessLogic.formatMoney(sh.diferencia)}",
                        containerColor = if (sh.estado == "Abierta") EsmeraldaFondo else LavandaTarjeta,
                        textColor = if (sh.estado == "Abierta") EsmeraldaExito else VioletaPrimario,
                    )
                }
            }
        }
    }
}

// =====================================================================
// MODULE 7: DEVOLUCIONES Y CAMBIOS
// =====================================================================
@Composable
fun AdminReturnsScreen(state: MariaJoseUiState, viewModel: MariaJoseViewModel) {
    var searchTicket by remember { mutableStateOf("") }
    var selectedSale by remember { mutableStateOf<Sale?>(state.sales.firstOrNull { it.estado == "Completada" }) }
    var tipoOperacion by remember { mutableStateOf("Devolucion") }
    var condicion by remember { mutableStateOf("Bueno") }
    var motivo by remember { mutableStateOf("Producto defectuoso o cambio de presentación/color") }
    var reembolsoCaja by remember { mutableStateOf(false) }

    val matchingSales = remember(state.sales, searchTicket) {
        val q = searchTicket.trim().lowercase()
        state.sales.filter { it.estado == "Completada" && (q.isEmpty() || it.numeroVenta.lowercase().contains(q) || it.clienteNombre.lowercase().contains(q)) }
    }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            SectionHeaderRow("Devoluciones y Cambios", "Condición Bueno reingresa stock · Dañado no reingresa")
        }
        item {
            OutlinedTextField(value = searchTicket, onValueChange = { searchTicket = it }, label = { Text("Buscar ticket V-XXXXXX o cliente") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                matchingSales.take(8).forEach { s ->
                    FilterChip(selected = selectedSale?.id == s.id, onClick = { selectedSale = s }, label = { Text("${s.numeroVenta} (${BusinessLogic.formatMoney(s.total)})") })
                }
            }
        }

        if (selectedSale != null) {
            item {
                Surface(shape = RoundedCornerShape(18.dp), color = LavandaTarjeta, border = BorderStroke(1.dp, BordeFuerte)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Ticket ${selectedSale!!.numeroVenta} — ${selectedSale!!.clienteNombre}", style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = tipoOperacion == "Devolucion", onClick = { tipoOperacion = "Devolucion" }, label = { Text("Devolución") })
                            FilterChip(selected = tipoOperacion == "Cambio", onClick = { tipoOperacion = "Cambio" }, label = { Text("Cambio") })
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = condicion == "Bueno", onClick = { condicion = "Bueno" }, label = { Text("Bueno (Reingresa)") })
                            FilterChip(selected = condicion == "Danado", onClick = { condicion = "Danado" }, label = { Text("Dañado (Merma)") })
                        }
                        OutlinedTextField(value = motivo, onValueChange = { motivo = it }, label = { Text("Motivo") }, modifier = Modifier.fillMaxWidth())
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Switch(checked = reembolsoCaja, onCheckedChange = { reembolsoCaja = it })
                            Spacer(Modifier.width(8.dp))
                            Text("Reembolso efectivo desde caja (exige caja abierta)", style = MaterialTheme.typography.bodySmall)
                        }
                        val firstLine = selectedSale!!.items.firstOrNull()
                        Button(
                            onClick = {
                                if (firstLine != null) {
                                    viewModel.recordReturnOrChange(
                                        sale = selectedSale!!,
                                        tipo = tipoOperacion,
                                        motivo = motivo,
                                        obs = "Procesado desde panel",
                                        items = listOf(
                                            ReturnLineItem(
                                                productoId = firstLine.productoId,
                                                nombreProducto = firstLine.nombre,
                                                cantidad = 1,
                                                precioUnitario = firstLine.precioVenta,
                                                subtotal = firstLine.precioVenta,
                                                condicionProducto = condicion,
                                            )
                                        ),
                                        reembolsoCaja = reembolsoCaja,
                                    )
                                }
                            },
                            enabled = firstLine != null && !state.isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = VioletaPrimario),
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Registrar $tipoOperacion DEV-XXX") }
                    }
                }
            }
        }

        item { Text("Historial Devoluciones (${state.returns.size})", style = MaterialTheme.typography.titleMedium) }
        items(state.returns, key = { it.id }) { ret ->
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("${ret.numeroDevolucion} · ${ret.numeroVenta} (${ret.tipoOperacion})", style = MonoCodeStyle, color = VioletaPrimario)
                        Text(ret.motivo, style = MaterialTheme.typography.bodySmall)
                    }
                    Text(BusinessLogic.formatMoney(ret.totalDevuelto), style = MaterialTheme.typography.titleSmall.merge(TabularMoneyStyle), color = CarmesiError)
                }
            }
        }
    }
}

// =====================================================================
// MODULE 8: GASTOS
// =====================================================================
@Composable
fun AdminExpensesScreen(state: MariaJoseUiState, viewModel: MariaJoseViewModel) {
    var cat by remember { mutableStateOf(CatalogDefaults.expenseCategories.first()) }
    var desc by remember { mutableStateOf("") }
    var importe by remember { mutableStateOf("") }
    var comp by remember { mutableStateOf("") }
    var desdeCaja by remember { mutableStateOf(true) }

    val totalExpenses = state.expenses.sumOf { it.importe }
    val byCategory = state.expenses.groupBy { it.categoriaGasto }.mapValues { (_, list) -> list.sumOf { it.importe } }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            SectionHeaderRow("Control de Gastos", "Total registrado: ${BusinessLogic.formatMoney(totalExpenses)}")
        }
        item {
            Surface(shape = RoundedCornerShape(18.dp), color = LavandaTarjeta, border = BorderStroke(1.dp, BordeFuerte)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Nuevo Gasto Operativo", style = MaterialTheme.typography.titleSmall)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CatalogDefaults.expenseCategories.forEach { c ->
                            FilterChip(selected = cat == c, onClick = { cat = c }, label = { Text(c) })
                        }
                    }
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Descripción del gasto") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = importe, onValueChange = { importe = it }, label = { Text("Importe S/") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = comp, onValueChange = { comp = it }, label = { Text("N° Recibo / Boleta") }, modifier = Modifier.weight(1f))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(checked = desdeCaja, onCheckedChange = { desdeCaja = it })
                        Spacer(Modifier.width(8.dp))
                        Text("Pagado desde caja (genera GASTO_CAJA)", style = MaterialTheme.typography.bodySmall)
                    }
                    Button(
                        onClick = {
                            val amt = importe.toDoubleOrNull() ?: 0.0
                            if (amt > 0.0 && desc.isNotBlank()) {
                                viewModel.recordExpense(cat, desc, amt, "Efectivo", desdeCaja, comp)
                                desc = ""; importe = ""; comp = ""
                            }
                        },
                        enabled = (importe.toDoubleOrNull() ?: 0.0) > 0.0 && desc.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = VioletaPrimario),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Registrar Gasto") }
                }
            }
        }
        if (byCategory.isNotEmpty()) {
            item {
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Distribución por Categoría", style = MaterialTheme.typography.titleSmall)
                        val maxVal = byCategory.values.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
                        byCategory.forEach { (c, amt) ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(c, style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(110.dp))
                                Box(Modifier.weight(1f).height(10.dp).background(LavandaTarjeta, RoundedCornerShape(999.dp))) {
                                    Box(Modifier.fillMaxWidth((amt / maxVal).toFloat()).height(10.dp).background(MjGradients.ReportChartBar, RoundedCornerShape(999.dp)))
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(BusinessLogic.formatMoney(amt), style = MonoCodeStyle)
                            }
                        }
                    }
                }
            }
        }
        items(state.expenses, key = { it.id }) { g ->
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text("${g.categoriaGasto} · ${g.descripcion}", style = MaterialTheme.typography.titleSmall)
                        Text(if (g.pagadoDesdeCaja) "Pagado desde caja" else "Pago externo", style = MaterialTheme.typography.bodySmall)
                    }
                    Text(BusinessLogic.formatMoney(g.importe), style = MaterialTheme.typography.titleSmall.merge(TabularMoneyStyle), color = CarmesiError)
                }
            }
        }
    }
}

// =====================================================================
// MODULE 9: REPORTES Y 15 EXCEL (.xls) + RENTABILIDAD ESTRICTA
// =====================================================================
@Composable
fun AdminReportsScreen(state: MariaJoseUiState, viewModel: MariaJoseViewModel) {
    val context = LocalContext.current
    var activeTab by remember { mutableIntStateOf(0) }
    val completedSales = state.sales.filter { it.estado == "Completada" }
    val profitability = remember(completedSales, state.productsById) {
        BusinessLogic.computeStrictProfitability(completedSales, state.productsById)
    }
    val cashSum = completedSales.filter { it.metodoPago == "Efectivo" }.sumOf { it.total }
    val yapeSum = completedSales.filter { it.metodoPago == "Yape" }.sumOf { it.total }

    Column(Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = activeTab) {
            Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("Finanzas") })
            Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("Operación") })
            Tab(selected = activeTab == 2, onClick = { activeTab = 2 }, text = { Text("15 Excel") })
        }

        when (activeTab) {
            0 -> LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KpiMetricCard(
                            title = "Ventas Netas",
                            value = BusinessLogic.formatMoney(profitability.totalSales),
                            subtitle = "${completedSales.size} ventas válidas",
                            icon = Icons.Default.TrendingUp,
                            accentColor = VioletaPrimario,
                            modifier = Modifier.weight(1f),
                        )
                        KpiMetricCard(
                            title = "Rentabilidad Bruta",
                            value = profitability.displayLabel,
                            subtitle = if (profitability.isSufficient) "Margen: ${profitability.marginPercent}%" else "Faltan costos en catálogo",
                            icon = Icons.Default.Assessment,
                            accentColor = if (profitability.isSufficient) EsmeraldaExito else AmbarAlerta,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                item {
                    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Comparativa Efectivo vs Yape (Barras Gradiente)", style = MaterialTheme.typography.titleSmall)
                            val maxVal = maxOf(cashSum, yapeSum, 1.0).toFloat()
                            Canvas(Modifier.fillMaxWidth().height(120.dp)) {
                                val barW = size.width * 0.25f
                                val hCash = (cashSum.toFloat() / maxVal) * (size.height - 20f)
                                val hYape = (yapeSum.toFloat() / maxVal) * (size.height - 20f)
                                drawRoundRect(
                                    brush = MjGradients.ReportChartBar,
                                    topLeft = Offset(size.width * 0.2f, size.height - hCash),
                                    size = Size(barW, hCash),
                                    cornerRadius = CornerRadius(12f, 12f),
                                )
                                drawRoundRect(
                                    brush = MjGradients.YapeBrand,
                                    topLeft = Offset(size.width * 0.58f, size.height - hYape),
                                    size = Size(barW, hYape),
                                    cornerRadius = CornerRadius(12f, 12f),
                                )
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                                Text("Efectivo: ${BusinessLogic.formatMoney(cashSum)}", style = MonoCodeStyle, color = VioletaPrimario)
                                Text("Yape: ${BusinessLogic.formatMoney(yapeSum)}", style = MonoCodeStyle, color = MoradoYape)
                            }
                        }
                    }
                }
            }
            1 -> LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    SectionHeaderRow("Resumen Operativo", "Valorización, Devoluciones y Pedidos")
                }
                item {
                    Surface(shape = RoundedCornerShape(16.dp), color = LavandaTarjeta, border = BorderStroke(1.dp, BordeFuerte)) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("• Valorización Inventario (Costo): ${BusinessLogic.formatMoney(state.products.sumOf { it.stockActual * it.precioCompraReferencia })}", style = MonoCodeStyle)
                            Text("• Pedidos Pendientes/Proceso: ${state.orders.count { it.estado in listOf("Pendiente", "En Proceso", "Listo") }}", style = MonoCodeStyle)
                            Text("• Devoluciones acumuladas: ${BusinessLogic.formatMoney(state.returns.sumOf { it.totalDevuelto })}", style = MonoCodeStyle)
                            Text("• Gastos acumulados: ${BusinessLogic.formatMoney(state.expenses.sumOf { it.importe })}", style = MonoCodeStyle)
                        }
                    }
                }
            }
            2 -> LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    SectionHeaderRow("Catálogo Oficial de 15 Reportes Excel", "Formato S/ #,##0.00 en hoja XML compatible con Excel")
                }
                items(OfficialReportType.entries) { reportType ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    ) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(reportType.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            OutlinedButton(onClick = { viewModel.exportOfficialReport(context, reportType) }) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Exportar")
                            }
                        }
                    }
                }
            }
        }
    }
}
