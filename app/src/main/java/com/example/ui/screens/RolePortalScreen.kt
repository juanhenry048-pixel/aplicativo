package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.auth.AuthGateResult
import com.example.auth.StaffCredentialStore
import com.example.data.model.AppRole
import com.example.data.model.CatalogDefaults
import com.example.data.model.WorkerPermissions
import com.example.ui.theme.BordeFuerte
import com.example.ui.theme.EsmeraldaExito
import com.example.ui.theme.EsmeraldaFondo
import com.example.ui.theme.LavandaActiva
import com.example.ui.theme.LocalMjAccessibility
import com.example.ui.theme.MagentaMarca
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RosaPastel
import com.example.ui.theme.VioletaPrimario
import kotlinx.coroutines.delay

@Composable
fun RolePortalSelectorScreen(
    onSelectRole: (AppRole) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 540.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                contentAlignment = Alignment.BottomCenter,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Card(
                    shape = RoundedCornerShape(26.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                    border = BorderStroke(1.dp, BordeFuerte),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(156.dp),
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_libreria_banner),
                            contentDescription = "Librería y Bazar María José",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(VioletaPrimario.copy(alpha = 0.14f)),
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = PureWhite,
                    shadowElevation = 10.dp,
                    border = BorderStroke(3.dp, VioletaPrimario),
                    modifier = Modifier
                        .offset(y = 42.dp)
                        .size(92.dp),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_mj_logo_icon),
                        contentDescription = "Logotipo Librería y Bazar María José",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(6.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(48.dp))

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = RosaPastel,
                border = BorderStroke(1.dp, BordeFuerte),
            ) {
                Text(
                    text = "LIBRERÍA Y BAZAR MARÍA JOSÉ",
                    style = MaterialTheme.typography.labelSmall,
                    color = MagentaMarca,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "MARÍA JOSÉ APP",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Elige tu perfil de acceso antes de ingresar al aplicativo",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(18.dp))

            RolePortalOptionCard(
                title = "ADMINISTRADOR",
                subtitle = "Control total: Inventario, Kardex, Caja, Finanzas, Usuarios y Reportes",
                badgeText = "Usuario y contraseña",
                badgeIcon = Icons.Rounded.Lock,
                roleIcon = Icons.Rounded.AdminPanelSettings,
                accentColor = VioletaPrimario,
                badgeBackground = LavandaActiva,
                badgeContentColor = VioletaPrimario,
                onClick = { onSelectRole(AppRole.ADMINISTRADOR) },
                testTag = "portal_role_admin",
            )

            Spacer(modifier = Modifier.height(12.dp))

            RolePortalOptionCard(
                title = "TRABAJADOR",
                subtitle = "Operación diaria: Punto de Venta POS, Ingreso de Mercadería y Pedidos",
                badgeText = "Usuario y contraseña",
                badgeIcon = Icons.Rounded.Lock,
                roleIcon = Icons.Rounded.Badge,
                accentColor = MagentaMarca,
                badgeBackground = RosaPastel,
                badgeContentColor = MagentaMarca,
                onClick = { onSelectRole(AppRole.TRABAJADOR) },
                testTag = "portal_role_worker",
            )

            Spacer(modifier = Modifier.height(12.dp))

            RolePortalOptionCard(
                title = "CLIENTE",
                subtitle = "Tienda Virtual: Catálogo escolar, Ofertas, Listas Escolares y Pedidos",
                badgeText = "Acceso directo",
                badgeIcon = Icons.Rounded.Storefront,
                roleIcon = Icons.Rounded.Storefront,
                accentColor = EsmeraldaExito,
                badgeBackground = EsmeraldaFondo,
                badgeContentColor = EsmeraldaExito,
                onClick = { onSelectRole(AppRole.CLIENTE) },
                testTag = "portal_role_client",
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = CatalogDefaults.OFFICIAL_ADDRESS,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun RolePortalOptionCard(
    title: String,
    subtitle: String,
    badgeText: String,
    badgeIcon: ImageVector,
    roleIcon: ImageVector,
    accentColor: Color,
    badgeBackground: Color,
    badgeContentColor: Color,
    onClick: () -> Unit,
    testTag: String,
) {
    val isDark = LocalMjAccessibility.current.isDark
    val effectiveAccent = if (isDark && accentColor == VioletaPrimario) MaterialTheme.colorScheme.primary else accentColor

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = effectiveAccent.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, effectiveAccent.copy(alpha = 0.4f)),
                modifier = Modifier.size(56.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = roleIcon,
                        contentDescription = title,
                        tint = effectiveAccent,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = badgeBackground,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = badgeIcon,
                            contentDescription = null,
                            tint = badgeContentColor,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = badgeContentColor,
                        )
                    }
                }
            }

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = "Ingresar como $title",
                tint = effectiveAccent,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
fun StaffCredentialGateScreen(
    role: AppRole,
    onAuthenticated: (username: String, displayName: String, permissions: WorkerPermissions) -> Unit,
    onSwitchRoleRequested: (AppRole) -> Unit,
    onBackToSelector: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBackToSelector)

    val context = LocalContext.current
    val credentialStore = remember(context) { StaffCredentialStore(context) }

    var hasAdmin by remember(role) { mutableStateOf(credentialStore.hasAdminCredential()) }
    var hasActiveWorker by remember(role) { mutableStateOf(credentialStore.hasActiveWorkerCredential()) }

    var username by remember(role) { mutableStateOf("") }
    var password by remember(role) { mutableStateOf("") }
    var confirmPassword by remember(role) { mutableStateOf("") }
    var showPassword by remember(role) { mutableStateOf(false) }
    var errorMessage by remember(role) { mutableStateOf<String?>(null) }
    var lockedSeconds by remember(role) { mutableLongStateOf(credentialStore.getLockoutRemainingSeconds(role)) }

    // Inline admin authorization for first worker creation
    var showAdminAuthorizeWorker by remember(role) { mutableStateOf(false) }
    var authAdminUser by remember(role) { mutableStateOf("") }
    var authAdminPass by remember(role) { mutableStateOf("") }
    var newWorkerUser by remember(role) { mutableStateOf("") }
    var newWorkerName by remember(role) { mutableStateOf("") }
    var newWorkerPass by remember(role) { mutableStateOf("") }
    var showNewWorkerPass by remember(role) { mutableStateOf(false) }

    LaunchedEffect(lockedSeconds) {
        if (lockedSeconds > 0L) {
            delay(1000L)
            lockedSeconds = credentialStore.getLockoutRemainingSeconds(role)
        }
    }

    val isAdminRole = role == AppRole.ADMINISTRADOR
    val accentColor = if (isAdminRole) VioletaPrimario else MagentaMarca

    val submitLogin: () -> Unit = {
        errorMessage = null
        val res = if (isAdminRole) {
            credentialStore.verifyAdmin(username, password)
        } else {
            credentialStore.verifyWorker(username, password)
        }
        when (res) {
            is AuthGateResult.Success -> onAuthenticated(res.username, res.displayName, res.permissions)
            is AuthGateResult.Failure -> {
                errorMessage = res.message
                if (res.lockedSecondsRemaining > 0L) {
                    lockedSeconds = res.lockedSecondsRemaining
                }
            }
        }
    }

    val submitFirstAdminSetup: () -> Unit = {
        errorMessage = null
        if (password != confirmPassword) {
            errorMessage = "Las contraseñas no coinciden."
        } else {
            when (val res = credentialStore.setupFirstAdmin(username, password)) {
                is AuthGateResult.Success -> {
                    hasAdmin = true
                    onAuthenticated(res.username, res.displayName, res.permissions)
                }
                is AuthGateResult.Failure -> errorMessage = res.message
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 500.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onBackToSelector,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("staff_gate_back_btn"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Volver a elegir perfil",
                        tint = VioletaPrimario,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Cambiar perfil", color = VioletaPrimario, fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(Modifier.height(8.dp))

            Surface(
                shape = CircleShape,
                color = accentColor.copy(alpha = 0.14f),
                border = BorderStroke(2.dp, accentColor.copy(alpha = 0.4f)),
                modifier = Modifier.size(76.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isAdminRole) Icons.Rounded.AdminPanelSettings else Icons.Rounded.Security,
                        contentDescription = role.label,
                        tint = accentColor,
                        modifier = Modifier.size(38.dp),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (isAdminRole) LavandaActiva else RosaPastel,
                border = BorderStroke(1.dp, BordeFuerte),
            ) {
                Text(
                    text = "SECCIÓN PROTEGIDA · ${role.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = accentColor,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                )
            }

            Spacer(Modifier.height(10.dp))

            val headerTitle = when {
                isAdminRole && !hasAdmin -> "Configurar Administrador"
                isAdminRole -> "Acceso Administrador"
                hasActiveWorker -> "Acceso Trabajador"
                else -> "Trabajador sin cuentas"
            }
            val headerSubtitle = when {
                isAdminRole && !hasAdmin ->
                    "Primera configuración: crea tu usuario y contraseña privados para proteger el panel de Administrador."
                isAdminRole ->
                    "Ingresa tu usuario y contraseña de Administrador para continuar."
                hasActiveWorker ->
                    "Ingresa tu usuario y contraseña de Trabajador para acceder a ventas, inventario y pedidos."
                else ->
                    "Aún no existen credenciales de Trabajador. El Administrador debe registrar al menos una cuenta primero."
            }

            Text(
                text = headerTitle,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(6.dp))

            Text(
                text = headerSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(20.dp))

            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (errorMessage != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("staff_gate_error_banner"),
                        ) {
                            Text(
                                text = errorMessage!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }

                    if (lockedSeconds > 0L) {
                        Surface(
                            color = RosaPastel,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MagentaMarca.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Bloqueo temporal activo: espera ${lockedSeconds}s antes de volver a intentar.",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MagentaMarca,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }

                    when {
                        // First-run Admin setup form
                        isAdminRole && !hasAdmin -> {
                            OutlinedTextField(
                                value = username,
                                onValueChange = { username = it },
                                label = { Text("Nuevo usuario Administrador") },
                                leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_setup_user_input"),
                            )
                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it },
                                label = { Text("Contraseña (mín. 6 caracteres)") },
                                leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                                trailingIcon = {
                                    IconButton(onClick = { showPassword = !showPassword }) {
                                        Icon(
                                            imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            contentDescription = if (showPassword) "Ocultar contraseña" else "Mostrar contraseña",
                                        )
                                    }
                                },
                                singleLine = true,
                                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Next,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_setup_pass_input"),
                            )
                            OutlinedTextField(
                                value = confirmPassword,
                                onValueChange = { confirmPassword = it },
                                label = { Text("Confirmar contraseña") },
                                leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                                singleLine = true,
                                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done,
                                ),
                                keyboardActions = KeyboardActions(onDone = { submitFirstAdminSetup() }),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_setup_confirm_input"),
                            )
                            Button(
                                onClick = submitFirstAdminSetup,
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = PureWhite),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .minimumInteractiveComponentSize()
                                    .testTag("admin_setup_submit_btn"),
                            ) {
                                Text("Guardar y Entrar como Administrador", fontWeight = FontWeight.Bold)
                            }
                        }

                        // Standard login form for existing Admin or Worker
                        isAdminRole || hasActiveWorker -> {
                            OutlinedTextField(
                                value = username,
                                onValueChange = { username = it },
                                label = { Text("Usuario") },
                                leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                                singleLine = true,
                                enabled = lockedSeconds == 0L,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("staff_login_user_input"),
                            )
                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it },
                                label = { Text("Contraseña") },
                                leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                                trailingIcon = {
                                    IconButton(onClick = { showPassword = !showPassword }) {
                                        Icon(
                                            imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            contentDescription = if (showPassword) "Ocultar contraseña" else "Mostrar contraseña",
                                        )
                                    }
                                },
                                singleLine = true,
                                enabled = lockedSeconds == 0L,
                                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done,
                                ),
                                keyboardActions = KeyboardActions(onDone = {
                                    if (lockedSeconds == 0L) submitLogin()
                                }),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("staff_login_pass_input"),
                            )
                            Button(
                                onClick = submitLogin,
                                enabled = lockedSeconds == 0L,
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = PureWhite),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .minimumInteractiveComponentSize()
                                    .testTag("staff_login_submit_btn"),
                            ) {
                                Text(
                                    text = if (isAdminRole) "Ingresar como Administrador" else "Ingresar como Trabajador",
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }

                        // Worker selected, but no active worker exists yet
                        else -> {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "Para proteger tu negocio, un Trabajador no puede registrarse libremente. Entra como Administrador y crea los accesos en Usuarios y Roles, o autoriza uno aquí mismo.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }

                            Button(
                                onClick = { onSwitchRoleRequested(AppRole.ADMINISTRADOR) },
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = VioletaPrimario, contentColor = PureWhite),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .minimumInteractiveComponentSize()
                                    .testTag("worker_goto_admin_btn"),
                            ) {
                                Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Ir al acceso de Administrador", fontWeight = FontWeight.Bold)
                            }

                            if (hasAdmin) {
                                OutlinedButton(
                                    onClick = { showAdminAuthorizeWorker = !showAdminAuthorizeWorker },
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, BordeFuerte),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .minimumInteractiveComponentSize()
                                        .testTag("worker_inline_admin_auth_toggle"),
                                ) {
                                    Text(
                                        text = if (showAdminAuthorizeWorker) "Ocultar autorización" else "Autorizar Trabajador con clave de Admin",
                                        color = VioletaPrimario,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }

                                if (showAdminAuthorizeWorker) {
                                    HorizontalDivider()
                                    Text(
                                        text = "Credenciales del Administrador",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = VioletaPrimario,
                                    )
                                    OutlinedTextField(
                                        value = authAdminUser,
                                        onValueChange = { authAdminUser = it },
                                        label = { Text("Usuario Administrador") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth().testTag("inline_auth_admin_user"),
                                    )
                                    OutlinedTextField(
                                        value = authAdminPass,
                                        onValueChange = { authAdminPass = it },
                                        label = { Text("Contraseña Administrador") },
                                        singleLine = true,
                                        visualTransformation = PasswordVisualTransformation(),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                        modifier = Modifier.fillMaxWidth().testTag("inline_auth_admin_pass"),
                                    )
                                    HorizontalDivider()
                                    Text(
                                        text = "Nueva cuenta de Trabajador",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MagentaMarca,
                                    )
                                    OutlinedTextField(
                                        value = newWorkerName,
                                        onValueChange = { newWorkerName = it },
                                        label = { Text("Nombre completo") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth().testTag("inline_new_worker_name"),
                                    )
                                    OutlinedTextField(
                                        value = newWorkerUser,
                                        onValueChange = { newWorkerUser = it },
                                        label = { Text("Usuario Trabajador") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth().testTag("inline_new_worker_user"),
                                    )
                                    OutlinedTextField(
                                        value = newWorkerPass,
                                        onValueChange = { newWorkerPass = it },
                                        label = { Text("Contraseña Trabajador (mín. 6)") },
                                        singleLine = true,
                                        trailingIcon = {
                                            IconButton(onClick = { showNewWorkerPass = !showNewWorkerPass }) {
                                                Icon(
                                                    imageVector = if (showNewWorkerPass) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                    contentDescription = if (showNewWorkerPass) "Ocultar" else "Mostrar",
                                                )
                                            }
                                        },
                                        visualTransformation = if (showNewWorkerPass) VisualTransformation.None else PasswordVisualTransformation(),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                        modifier = Modifier.fillMaxWidth().testTag("inline_new_worker_pass"),
                                    )
                                    Button(
                                        onClick = {
                                            errorMessage = null
                                            val res = credentialStore.authorizeAndCreateWorker(
                                                adminUsername = authAdminUser,
                                                adminPassword = authAdminPass,
                                                workerUsername = newWorkerUser,
                                                workerDisplayName = newWorkerName,
                                                workerPassword = newWorkerPass,
                                            )
                                            when (res) {
                                                is AuthGateResult.Success -> {
                                                    hasActiveWorker = true
                                                    onAuthenticated(res.username, res.displayName, res.permissions)
                                                }
                                                is AuthGateResult.Failure -> errorMessage = res.message
                                            }
                                        },
                                        shape = RoundedCornerShape(16.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = MagentaMarca, contentColor = PureWhite),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(50.dp)
                                            .minimumInteractiveComponentSize()
                                            .testTag("inline_create_worker_submit_btn"),
                                    ) {
                                        Text("Autorizar y Entrar como Trabajador", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
