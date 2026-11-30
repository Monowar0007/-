package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.RequestQuote
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.AuthHelper
import com.example.data.CooperativeRepository
import com.example.data.SocietySettings
import com.example.data.UiState
import com.example.data.UserRole
import com.example.ui.components.ConfirmationDialog
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ReceiptDialog
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.InstallmentsScreen
import com.example.ui.screens.LoansScreen
import com.example.ui.screens.MemberPortalHomeScreen
import com.example.ui.screens.MemberSavingsHistoryScreen
import com.example.ui.screens.MembersScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SavingsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TransactionsScreen
import com.example.ui.screens.UnlinkedAccountScreen
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.JannatSamityTheme
import com.example.ui.theme.MintContainer
import com.example.ui.viewmodel.MainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private enum class AppRoute(val route: String, val bnTitle: String, val icon: ImageVector) {
    DASHBOARD("dashboard", "ড্যাশবোর্ড", Icons.Outlined.Dashboard),
    MEMBERS("members", "সদস্য ব্যবস্থাপনা", Icons.Outlined.Group),
    SAVINGS("savings", "সঞ্চয় ব্যবস্থাপনা", Icons.Outlined.Savings),
    WITHDRAWALS("withdrawals", "টাকা উত্তোলন", Icons.Outlined.AccountBalanceWallet),
    LOANS("loans", "ঋণ ব্যবস্থাপনা", Icons.Outlined.RequestQuote),
    INSTALLMENTS("installments", "কিস্তি ব্যবস্থাপনা", Icons.Outlined.Payments),
    TRANSACTIONS("transactions", "লেনদেন", Icons.Outlined.ReceiptLong),
    REPORTS("reports", "রিপোর্ট", Icons.Outlined.Assessment),
    SETTINGS("settings", "সেটিংস", Icons.Outlined.Settings)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            JannatSamityTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = user.uid
        val email = user.email?.trim()?.lowercase() ?: ""
        key(uid) {
            AuthenticatedShell(
                currentUserId = uid,
                currentUserEmail = email
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedShell(
    currentUserId: String,
    currentUserEmail: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: MainViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MainViewModel(
                    repository = CooperativeRepository(db),
                    currentUserId = currentUserId,
                    currentUserEmail = currentUserEmail
                )
            }
        }
    )

    val roleState by viewModel.roleState.collectAsStateWithLifecycle()
    val settingsState by viewModel.settingsState.collectAsStateWithLifecycle()
    val membersState by viewModel.membersState.collectAsStateWithLifecycle()
    val transactionsState by viewModel.transactionsState.collectAsStateWithLifecycle()
    val loansState by viewModel.loansState.collectAsStateWithLifecycle()
    val installmentsState by viewModel.installmentsState.collectAsStateWithLifecycle()
    val auditLogsState by viewModel.auditLogsState.collectAsStateWithLifecycle()
    val dashboardSummary by viewModel.dashboardSummary.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val feedback by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val latestReceipt by viewModel.latestReceipt.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var currentRoute by remember { mutableStateOf(AppRoute.DASHBOARD) }
    var showLogoutConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(feedback) {
        feedback?.let { (msg, _) ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    val performSignOut: () -> Unit = {
        AuthHelper.signOut(credentialManager = credentialManager, scope = scope)
    }

    when (val rState = roleState) {
        is UiState.Loading -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(color = EmeraldDeep)
                    Text("প্রোফাইল ও অনুমতি যাচাই হচ্ছে...", style = MaterialTheme.typography.bodyLarge)
                }
            }
            return
        }
        is UiState.Error -> {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    EmptyStateView(message = rState.message, hint = "দয়া করে পুনরায় চেষ্টা করুন অথবা লগআউট করুন।")
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        androidx.compose.material3.OutlinedButton(onClick = performSignOut, modifier = Modifier.weight(1f)) {
                            Text("লগআউট")
                        }
                        androidx.compose.material3.Button(onClick = { viewModel.refreshRole() }, modifier = Modifier.weight(1f)) {
                            Text("আবার চেষ্টা")
                        }
                    }
                }
            }
            return
        }
        is UiState.Success -> {
            val (role, _) = rState.data
            if (role == UserRole.UNLINKED) {
                UnlinkedAccountScreen(
                    email = currentUserEmail,
                    onRefresh = { viewModel.refreshRole() },
                    onSignOut = { showLogoutConfirm = true }
                )
                if (showLogoutConfirm) {
                    ConfirmationDialog(
                        title = "লগআউট",
                        message = "আপনি কি অ্যাকাউন্ট থেকে লগআউট করতে চান?",
                        onConfirm = {
                            showLogoutConfirm = false
                            performSignOut()
                        },
                        onDismiss = { showLogoutConfirm = false }
                    )
                }
                return
            }

            val isAdmin = role == UserRole.ADMIN
            val allowedRoutes = remember(isAdmin) {
                if (isAdmin) {
                    listOf(
                        AppRoute.DASHBOARD,
                        AppRoute.MEMBERS,
                        AppRoute.SAVINGS,
                        AppRoute.WITHDRAWALS,
                        AppRoute.LOANS,
                        AppRoute.INSTALLMENTS,
                        AppRoute.TRANSACTIONS,
                        AppRoute.REPORTS,
                        AppRoute.SETTINGS
                    )
                } else {
                    listOf(
                        AppRoute.DASHBOARD,
                        AppRoute.SAVINGS,
                        AppRoute.LOANS,
                        AppRoute.INSTALLMENTS,
                        AppRoute.TRANSACTIONS
                    )
                }
            }

            if (currentRoute !in allowedRoutes) {
                currentRoute = AppRoute.DASHBOARD
            }

            BackHandler(enabled = currentRoute != AppRoute.DASHBOARD) {
                currentRoute = AppRoute.DASHBOARD
            }

            val settings = (settingsState as? UiState.Success)?.data ?: SocietySettings()
            val members = (membersState as? UiState.Success)?.data ?: emptyList()
            val transactions = (transactionsState as? UiState.Success)?.data ?: emptyList()
            val loans = (loansState as? UiState.Success)?.data ?: emptyList()
            val installments = (installmentsState as? UiState.Success)?.data ?: emptyList()
            val auditLogs = (auditLogsState as? UiState.Success)?.data ?: emptyList()

            val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

            val drawerContent: @Composable () -> Unit = {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp)
                ) {
                    Surface(
                        color = EmeraldDeep,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_society_logo),
                                contentDescription = settings.societyName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                            )
                            Column {
                                Text(
                                    text = settings.societyName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (isAdmin) "প্রশাসক (Admin)" else "সদস্য (Member)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MintContainer
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    allowedRoutes.forEach { route ->
                        NavigationDrawerItem(
                            icon = { Icon(route.icon, contentDescription = route.bnTitle) },
                            label = { Text(route.bnTitle) },
                            selected = currentRoute == route,
                            onClick = {
                                currentRoute = route
                                scope.launch { drawerState.close() }
                            },
                            colors = NavigationDrawerItemDefaults.colors(
                                selectedContainerColor = MintContainer,
                                selectedIconColor = EmeraldDeep,
                                selectedTextColor = EmeraldDeep
                            ),
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                    NavigationDrawerItem(
                        icon = { Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = "লগআউট") },
                        label = { Text("লগআউট") },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            showLogoutConfirm = true
                        }
                    )
                }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isWide = maxWidth >= 840.dp

                val mainScaffold: @Composable () -> Unit = {
                    Scaffold(
                        contentWindowInsets = WindowInsets.safeDrawing,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        topBar = {
                            TopAppBar(
                                title = {
                                    Column {
                                        Text(
                                            text = currentRoute.bnTitle,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = settings.societyName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MintContainer
                                        )
                                    }
                                },
                                navigationIcon = {
                                    if (!isWide) {
                                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                            Icon(Icons.Outlined.Menu, contentDescription = "মেনু খুলুন")
                                        }
                                    }
                                },
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = EmeraldDeep,
                                    titleContentColor = Color.White,
                                    navigationIconContentColor = Color.White
                                )
                            )
                        }
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            when (currentRoute) {
                                AppRoute.DASHBOARD -> {
                                    if (isAdmin) {
                                        DashboardScreen(
                                            summary = dashboardSummary,
                                            recentTransactions = transactions,
                                            onNavigateRoute = { r ->
                                                currentRoute = AppRoute.entries.firstOrNull { it.route == r } ?: AppRoute.DASHBOARD
                                            },
                                            onOpenReceipt = { viewModel.openReceipt(it) }
                                        )
                                    } else {
                                        val myMember = members.firstOrNull() ?: rState.data.second
                                        if (myMember != null) {
                                            MemberPortalHomeScreen(
                                                member = myMember,
                                                loans = loans,
                                                transactions = transactions,
                                                settings = settings,
                                                onOpenReceipt = { viewModel.openReceipt(it) },
                                                onNavigateLoans = { currentRoute = AppRoute.LOANS },
                                                onFeedback = { viewModel.showSuccess(it) }
                                            )
                                        }
                                    }
                                }
                                AppRoute.MEMBERS -> if (isAdmin) {
                                    MembersScreen(
                                        members = members,
                                        loans = loans,
                                        transactions = transactions,
                                        settings = settings,
                                        isBusy = isBusy,
                                        onRegisterMember = viewModel::registerMember,
                                        onUpdateMember = viewModel::updateMember,
                                        onToggleStatus = viewModel::toggleMemberStatus,
                                        onFeedback = viewModel::showSuccess
                                    )
                                }
                                AppRoute.SAVINGS -> if (isAdmin) {
                                    SavingsScreen(
                                        isWithdrawalMode = false,
                                        members = members,
                                        transactions = transactions,
                                        isBusy = isBusy,
                                        onRecordTransaction = viewModel::recordSavingsTransaction,
                                        onReverseTransaction = viewModel::reverseTransaction,
                                        onOpenReceipt = viewModel::openReceipt
                                    )
                                } else {
                                    val myMember = members.firstOrNull() ?: rState.data.second
                                    if (myMember != null) {
                                        MemberSavingsHistoryScreen(
                                            member = myMember,
                                            transactions = transactions,
                                            onOpenReceipt = viewModel::openReceipt
                                        )
                                    }
                                }
                                AppRoute.WITHDRAWALS -> if (isAdmin) {
                                    SavingsScreen(
                                        isWithdrawalMode = true,
                                        members = members,
                                        transactions = transactions,
                                        isBusy = isBusy,
                                        onRecordTransaction = viewModel::recordSavingsTransaction,
                                        onReverseTransaction = viewModel::reverseTransaction,
                                        onOpenReceipt = viewModel::openReceipt
                                    )
                                }
                                AppRoute.LOANS -> LoansScreen(
                                    isAdmin = isAdmin,
                                    loans = loans,
                                    members = members,
                                    installments = installments,
                                    settings = settings,
                                    isBusy = isBusy,
                                    onApplyLoan = viewModel::submitLoanApplication,
                                    onApproveOrReject = viewModel::approveOrRejectLoan,
                                    onDisburse = viewModel::disburseLoan
                                )
                                AppRoute.INSTALLMENTS -> InstallmentsScreen(
                                    isAdmin = isAdmin,
                                    installments = installments,
                                    isBusy = isBusy,
                                    onPayInstallment = viewModel::payInstallment
                                )
                                AppRoute.TRANSACTIONS -> TransactionsScreen(
                                    transactions = transactions,
                                    onOpenReceipt = viewModel::openReceipt
                                )
                                AppRoute.REPORTS -> if (isAdmin) {
                                    ReportsScreen(
                                        members = members,
                                        transactions = transactions,
                                        loans = loans,
                                        installments = installments,
                                        settings = settings,
                                        isBusy = isBusy,
                                        onRecordIncomeExpense = viewModel::recordIncomeOrExpense,
                                        onFeedback = viewModel::showSuccess
                                    )
                                }
                                AppRoute.SETTINGS -> if (isAdmin) {
                                    SettingsScreen(
                                        settings = settings,
                                        auditLogs = auditLogs,
                                        isBusy = isBusy,
                                        onSaveSettings = viewModel::updateSettings,
                                        onExportBackup = viewModel::createBackupJson,
                                        onFeedback = viewModel::showSuccess
                                    )
                                }
                            }
                        }
                    }
                }

                if (isWide) {
                    PermanentNavigationDrawer(
                        drawerContent = {
                            PermanentDrawerSheet(modifier = Modifier.width(270.dp)) {
                                drawerContent()
                            }
                        },
                        content = mainScaffold
                    )
                } else {
                    ModalNavigationDrawer(
                        drawerState = drawerState,
                        drawerContent = {
                            ModalDrawerSheet(modifier = Modifier.width(280.dp)) {
                                drawerContent()
                            }
                        },
                        content = mainScaffold
                    )
                }
            }

            latestReceipt?.let { tx ->
                ReceiptDialog(
                    transaction = tx,
                    settings = settings,
                    onDismiss = { viewModel.dismissReceipt() },
                    onExportFeedback = { viewModel.showSuccess(it) }
                )
            }

            if (showLogoutConfirm) {
                ConfirmationDialog(
                    title = "লগআউট নিশ্চিতকরণ",
                    message = "আপনি কি নিশ্চিতভাবে জান্নাত সমবায় সমিতি থেকে লগআউট করতে চান?",
                    onConfirm = {
                        showLogoutConfirm = false
                        performSignOut()
                    },
                    onDismiss = { showLogoutConfirm = false }
                )
            }
        }
    }
}
