package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.auth.authStateFlow
import com.example.data.model.AppRole
import com.example.data.model.WorkerPermissions
import com.example.ui.navigation.BoutiqueAppScaffold
import com.example.ui.navigation.PublicGuestStorefrontHost
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.RolePortalSelectorScreen
import com.example.ui.screens.StaffCredentialGateScreen
import com.example.ui.theme.MariaJoseAppTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

private enum class PortalStep {
    SELECT_ROLE,
    STAFF_CREDENTIALS,
    GOOGLE_CONNECT,
    IN_APP,
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MariaJoseAppTheme {
                MariaJoseRootNavigation()
            }
        }
    }
}

@Composable
fun MariaJoseRootNavigation(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    var portalStep by remember { mutableStateOf(PortalStep.SELECT_ROLE) }
    var selectedRole by remember { mutableStateOf(AppRole.CLIENTE) }
    var verifiedStaffGate by remember { mutableStateOf(false) }
    var verifiedStaffUsername by remember { mutableStateOf<String?>(null) }
    var verifiedStaffDisplayName by remember { mutableStateOf<String?>(null) }
    var verifiedWorkerPermissions by remember { mutableStateOf(WorkerPermissions.defaultWorker()) }

    val resetToRoleSelector: () -> Unit = {
        verifiedStaffGate = false
        verifiedStaffUsername = null
        verifiedStaffDisplayName = null
        verifiedWorkerPermissions = WorkerPermissions.defaultWorker()
        selectedRole = AppRole.CLIENTE
        portalStep = PortalStep.SELECT_ROLE
    }

    when (portalStep) {
        PortalStep.SELECT_ROLE -> {
            RolePortalSelectorScreen(
                onSelectRole = { role ->
                    selectedRole = role
                    verifiedStaffGate = false
                    verifiedStaffUsername = null
                    verifiedStaffDisplayName = null
                    verifiedWorkerPermissions = if (role == AppRole.ADMINISTRADOR) {
                        WorkerPermissions.fullAdmin()
                    } else {
                        WorkerPermissions.defaultWorker()
                    }
                    portalStep = when (role) {
                        AppRole.CLIENTE -> PortalStep.IN_APP
                        AppRole.ADMINISTRADOR, AppRole.TRABAJADOR -> PortalStep.STAFF_CREDENTIALS
                    }
                },
            )
        }

        PortalStep.STAFF_CREDENTIALS -> {
            StaffCredentialGateScreen(
                role = selectedRole,
                onAuthenticated = { username, displayName, permissions ->
                    verifiedStaffGate = true
                    verifiedStaffUsername = username
                    verifiedStaffDisplayName = displayName
                    verifiedWorkerPermissions = permissions
                    portalStep = if (auth.currentUser != null) {
                        PortalStep.IN_APP
                    } else {
                        PortalStep.GOOGLE_CONNECT
                    }
                },
                onSwitchRoleRequested = { targetRole ->
                    selectedRole = targetRole
                    verifiedStaffGate = false
                    verifiedStaffUsername = null
                    verifiedStaffDisplayName = null
                    verifiedWorkerPermissions = if (targetRole == AppRole.ADMINISTRADOR) {
                        WorkerPermissions.fullAdmin()
                    } else {
                        WorkerPermissions.defaultWorker()
                    }
                },
                onBackToSelector = resetToRoleSelector,
            )
        }

        PortalStep.GOOGLE_CONNECT -> {
            val activeUser = currentUser
            if (activeUser != null) {
                BoutiqueAppScaffold(
                    currentUserId = activeUser.uid,
                    userDisplayName = activeUser.displayName.orEmpty(),
                    userEmail = activeUser.email ?: "",
                    requestedEntryRole = selectedRole,
                    verifiedStaffGate = verifiedStaffGate,
                    verifiedStaffUsername = verifiedStaffUsername,
                    verifiedStaffDisplayName = verifiedStaffDisplayName,
                    verifiedWorkerPermissions = verifiedWorkerPermissions,
                    onSwitchPortal = resetToRoleSelector,
                )
            } else {
                AuthScreen(
                    onAuthSuccess = { portalStep = PortalStep.IN_APP },
                    onBackToStorefront = {
                        if (selectedRole == AppRole.CLIENTE) {
                            portalStep = PortalStep.IN_APP
                        } else {
                            resetToRoleSelector()
                        }
                    },
                    portalRole = selectedRole,
                    verifiedUsername = verifiedStaffUsername,
                    backButtonLabel = if (selectedRole == AppRole.CLIENTE) {
                        "Seguir explorando la tienda"
                    } else {
                        "Volver a elegir perfil"
                    },
                )
            }
        }

        PortalStep.IN_APP -> {
            val user = currentUser
            val requiresStaffAuth = selectedRole != AppRole.CLIENTE && !verifiedStaffGate
            if (requiresStaffAuth) {
                StaffCredentialGateScreen(
                    role = selectedRole,
                    onAuthenticated = { username, displayName, permissions ->
                        verifiedStaffGate = true
                        verifiedStaffUsername = username
                        verifiedStaffDisplayName = displayName
                        verifiedWorkerPermissions = permissions
                        portalStep = if (user != null) PortalStep.IN_APP else PortalStep.GOOGLE_CONNECT
                    },
                    onSwitchRoleRequested = { targetRole -> selectedRole = targetRole },
                    onBackToSelector = resetToRoleSelector,
                )
            } else if (user == null) {
                if (selectedRole == AppRole.CLIENTE) {
                    PublicGuestStorefrontHost(
                        onRequestSignIn = { portalStep = PortalStep.GOOGLE_CONNECT },
                        onSwitchPortal = resetToRoleSelector,
                    )
                } else {
                    portalStep = PortalStep.GOOGLE_CONNECT
                }
            } else {
                val uid = user.uid
                key(uid, selectedRole, verifiedStaffGate, verifiedStaffUsername) {
                    BoutiqueAppScaffold(
                        currentUserId = uid,
                        userDisplayName = user.displayName.orEmpty(),
                        userEmail = user.email ?: "",
                        requestedEntryRole = selectedRole,
                        verifiedStaffGate = verifiedStaffGate,
                        verifiedStaffUsername = verifiedStaffUsername,
                        verifiedStaffDisplayName = verifiedStaffDisplayName,
                        verifiedWorkerPermissions = verifiedWorkerPermissions,
                        onSwitchPortal = resetToRoleSelector,
                    )
                }
            }
        }
    }
}
