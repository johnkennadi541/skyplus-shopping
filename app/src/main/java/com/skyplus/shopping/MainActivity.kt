package com.skyplus.shopping

import android.content.Intent
import android.os.Bundle
import com.skyplus.shopping.auth.CognitoNativeAuth
import com.skyplus.shopping.auth.CognitoSignIn
import com.skyplus.shopping.auth.AuthTokenStore
import androidx.activity.ComponentActivity
import androidx.activity.viewModels
import androidx.fragment.app.FragmentActivity
import com.skyplus.shopping.ui.components.AppLockScreen
import com.skyplus.shopping.ui.components.rememberAppLock
import androidx.activity.compose.setContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.foundation.isSystemInDarkTheme
import com.skyplus.shopping.data.SettingsStore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import androidx.lifecycle.viewmodel.compose.viewModel
import com.skyplus.shopping.data.ShoppingItem
import com.skyplus.shopping.ui.Motion
import com.skyplus.shopping.ui.ShoppingViewModel
import com.skyplus.shopping.ui.motionDuration
import com.skyplus.shopping.ui.screens.AuthScreen
import com.skyplus.shopping.ui.screens.BalancesScreen
import com.skyplus.shopping.ui.screens.ExpenseDialog
import com.skyplus.shopping.ui.screens.BudgetDialog
import com.skyplus.shopping.ui.screens.ChatScreen
import com.skyplus.shopping.ui.screens.ItemEditorDialog
import com.skyplus.shopping.ui.screens.ListScreen
import com.skyplus.shopping.ui.screens.PlanDialog
import com.skyplus.shopping.ui.screens.PlansScreen
import com.skyplus.shopping.ui.screens.ProfileScreen
import com.skyplus.shopping.ui.screens.SetupScreen
import com.skyplus.shopping.ui.screens.WelcomeScreen
import com.skyplus.shopping.ui.screens.SummaryScreen
import com.skyplus.shopping.ui.theme.SkyPlusShoppingTheme

private data class DuplicateDraft(
    val existing: ShoppingItem,
    val name: String,
    val quantity: Double,
    val unit: String,
    val category: String,
    val note: String,
    val price: Double,
    val priority: String
)

class MainActivity : FragmentActivity() {

    /** The same instance the composable gets from viewModel(); reachable from the lifecycle. */
    private val vm: ShoppingViewModel by viewModels()

    override fun onResume() {
        super.onResume()
        // A notification for a chat the user is looking at is noise, so the view model needs to
        // know whether anything is on screen.
        vm.isAppVisible = true
        // Opening the app is the moment the old notification stops being useful.
        com.skyplus.shopping.data.ChatNotifications.clear(this)
    }

    override fun onPause() {
        vm.isAppVisible = false
        super.onPause()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The channel is created once, at high importance, because Android will not let an app
        // raise it later - a channel created quietly can only be fixed by reinstalling.
        com.skyplus.shopping.data.ChatNotifications.ensureChannel(this)

        // Android 13+ needs an explicit ask. Asked once, on first launch, because a prompt that
        // appears while someone is typing a message is a prompt they refuse.
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                this, android.Manifest.permission.POST_NOTIFICATIONS
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!granted) {
                androidx.core.app.ActivityCompat.requestPermissions(
                    this, arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 7_001
                )
            }
        }
        setContent {
            // The saved choice has to be read before the first frame, or the app flashes light and
            // then switches to dark - which looks like a bug even though nothing is wrong.
            val themeStore = remember { SettingsStore(applicationContext) }
            val mode by themeStore.themeMode.collectAsStateWithLifecycle(initialValue = "system")
            val dark =
                when (mode) {
                    "light" -> false
                    "dark" -> true
                    else -> isSystemInDarkTheme()
                }
            SkyPlusShoppingTheme(darkTheme = dark) {
                ShoppingRoot(activity = this@MainActivity)
            }
        }
    }
}

@Composable
private fun ShoppingRoot(
    activity: FragmentActivity? = null,
    viewModel: ShoppingViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val undoAction by viewModel.undo.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    // Cognito: one store, one scope, and a sheet that opens over whatever the user was doing.
    val tokenStore = remember { AuthTokenStore(context) }
    val scope = rememberCoroutineScope()
    var signedIn by remember { mutableStateOf(CognitoSignIn.isSignedIn(tokenStore)) }
    val claims = remember(signedIn) { tokenStore.claims() }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    // Set by the welcome screen, so "scan QR" lands on the join flow rather than the create one.
    var startJoinMode by rememberSaveable { mutableStateOf(false) }
    var showEditor by rememberSaveable { mutableStateOf(false) }
    var showBudgetDialog by rememberSaveable { mutableStateOf(false) }
    var showBalances by rememberSaveable { mutableStateOf(false) }
    var showExpenseDialog by rememberSaveable { mutableStateOf(false) }
    var showPlans by rememberSaveable { mutableStateOf(false) }
    var showPlanDialog by rememberSaveable { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<ShoppingItem?>(null) }
    var duplicateDraft by remember { mutableStateOf<DuplicateDraft?>(null) }
    val tabMotion = motionDuration(Motion.FAST)

    // Link the household that is already on this phone to the account that just signed in. A stamp,
    // not a copy: an existing list is not touched, it simply gains an owner.
    LaunchedEffect(signedIn) {
        val current = tokenStore.claims()
        if (signedIn && current != null && state.isSetupDone) {
            viewModel.linkHouseholdToAccount(current)
            viewModel.ensureMembership(current)
        }
    }

    val notice by viewModel.notice.collectAsStateWithLifecycle()
    val photoUpload by viewModel.photoUpload.collectAsStateWithLifecycle()
    val lists by viewModel.lists.collectAsStateWithLifecycle()
    val activeListId by viewModel.activeListId.collectAsStateWithLifecycle()
    val lists by viewModel.lists.collectAsStateWithLifecycle()
    val activeListId by viewModel.activeListId.collectAsStateWithLifecycle()
    val recording by viewModel.recording.collectAsStateWithLifecycle()
    val voicePlayback by viewModel.voicePlayer.playback.collectAsStateWithLifecycle()

    LaunchedEffect(notice) {
        val text = notice
        if (text != null) {
            snackbarHostState.showSnackbar(message = text, duration = SnackbarDuration.Short)
            viewModel.consumeNotice()
        }
    }

    LaunchedEffect(undoAction) {
        val action = undoAction
        if (action != null) {
            val message = action.messageArg
                ?.let { context.getString(action.messageRes, it) }
                ?: context.getString(action.messageRes)
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = context.getString(R.string.undo),
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.undoLast()
            } else {
                viewModel.dismissUndo()
            }
        }
    }

    // The lock sits in front of everything, including sign-in: they are different questions and
    // confusing them is how people get locked out of an account they can still authenticate.
    // Deliberately not a wrapper lambda - the early returns below are the whole routing, and a
    // lambda would forbid them.
    val lock = rememberAppLock(enabled = state.biometricLock, activity = activity)
    if (lock.locked) {
        AppLockScreen(lock)
        return
    }

    if (!signedIn) {
        AuthScreen(
            store = tokenStore,
            canDismiss = false,
            onClose = {},
            onSignedIn = {
                signedIn = true
                val current = tokenStore.claims()
                if (current != null) {
                    viewModel.linkHouseholdToAccount(current)
                    viewModel.ensureMembership(current)
                }
            },
        )
        return
    }

    if (state.isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    // The welcome comes before setup, and only once. It is not a tutorial - it is the one screen
    // that explains that a household is what makes the rest work.
    if (!state.welcomeSeen) {
        WelcomeScreen(
            onCreate = {
                viewModel.markWelcomeSeen()
                startJoinMode = false
            },
            onScanQr = {
                viewModel.markWelcomeSeen()
                startJoinMode = true
            },
            onEnterCode = {
                viewModel.markWelcomeSeen()
                startJoinMode = true
            }
        )
        return
    }

    if (!state.isSetupDone) {
        SetupScreen(
            state = state,
            startInJoinMode = startJoinMode,
            onCreate = viewModel::createHousehold,
            onJoin = viewModel::joinHousehold
        )
        return
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Filled.ShoppingCart, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_list)) }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Filled.Chat, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_chat)) }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Filled.List, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_summary)) }
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Filled.Person, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_profile)) }
                )
            }
        },
        floatingActionButton = {
            if (selectedTab == 0) {
                ExtendedFloatingActionButton(
                    onClick = {
                        editingItem = null
                        showEditor = true
                    },
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.add_item)) }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Crossfade(
                targetState = selectedTab,
                animationSpec = tween(tabMotion),
                label = "tab"
            ) { tab ->
            when (tab) {
                0 -> ListScreen(
                    state = state,
                    onToggle = viewModel::togglePurchased,
                    onEdit = { item ->
                        editingItem = item
                        showEditor = true
                    },
                    onDelete = viewModel::deleteItem,
                    onClearChecked = viewModel::clearChecked,
                    onFilter = viewModel::setFilter,
                    onQuery = viewModel::setQuery,
                    onSort = viewModel::setSort,
                    onEditBudget = { showBudgetDialog = true },
                    onQuickAdd = viewModel::quickAdd,
                    onAddStaple = viewModel::addStapleToList,
                    onAddAllStaples = viewModel::addAllStaplesToList,
                    onSyncNow = viewModel::syncNow,
                    onQuantityChange = viewModel::changeQuantity,
                    onImport = viewModel::importItems,
                    lists = lists,
                    activeListId = activeListId,
                    onSwitchList = viewModel::switchList,
                    onCreateList = viewModel::createList,
                    onShareList = {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, viewModel.buildShareText())
                        }
                        context.startActivity(
                            Intent.createChooser(
                                intent,
                                context.getString(R.string.share_sheet_title)
                            )
                        )
                    }
                )

                1 -> if (showPlans) {
                    PlansScreen(
                        plans = state.plans,
                        optionsByPlan = state.planOptions,
                        votes = state.planVotes,
                        members = state.members,
                        myMemberKey = state.members
                            .firstOrNull { it.displayName == state.memberName }?.memberKey
                            .orEmpty(),
                        onVote = { planId, optionId ->
                            val me = state.members
                                .firstOrNull { it.displayName == state.memberName }?.memberKey
                                .orEmpty()
                            viewModel.vote(planId, optionId, me)
                        },
                        onCreatePlan = { showPlanDialog = true }
                    )
                } else ChatScreen(
                    state = state,
                    onSend = viewModel::sendMessage,
                    onDelete = viewModel::deleteMessage,
                    onConvert = viewModel::convertMessageToItem,
                    onRetryMessage = viewModel::retryMessage,
                    onSyncNow = viewModel::syncNow,
                    onOpenPlans = { showPlans = true },
                    onChatOpened = viewModel::markChatRead,
                    onSendPhoto = viewModel::sendPhoto,
                    onSendVideo = viewModel::sendVideo,
                    photoUpload = photoUpload,
                    onDismissPhotoError = viewModel::clearPhotoUploadState,
                    recording = recording,
                    voicePlayback = voicePlayback,
                    onStartRecording = viewModel::startRecording,
                    onStopRecording = viewModel::stopAndSendRecording,
                    onCancelRecording = viewModel::cancelRecording,
                    onClearRecordingError = viewModel::clearRecordingError,
                    onToggleVoice = viewModel.voicePlayer::toggle,
                    onReleasePlayer = viewModel.voicePlayer::release
                )

                2 ->
                    if (showBalances) {
                        BalancesScreen(
                            expenses = state.expenses,
                            sharesByExpense = state.sharesByExpense,
                            members = state.members,
                            onAddExpense = { showExpenseDialog = true },
                        )
                    } else {
                        SummaryScreen(
                            state = state,
                            onEditBudget = { showBudgetDialog = true },
                            onOpenBalances = { showBalances = true },
                        )
                    }

                else -> ProfileScreen(
                    state = state,
                    onSaveName = viewModel::saveMemberName,
                    onSaveMobile = viewModel::setMobileNumber,
                    buildShareText = viewModel::buildShareText,
                    isSignInAvailable = CognitoNativeAuth.isConfigured,
                    isSignedIn = signedIn,
                    members = state.members,
                    themeMode = state.themeMode,
                    onThemeChange = viewModel::setThemeMode,
                    notificationSound = state.notificationSound,
                    biometricLock = state.biometricLock,
                    onBiometricLockChange = viewModel::setBiometricLock,
                    onNotificationSoundChange = viewModel::setNotificationSound,
                    accountIdentifier = claims?.identifier.orEmpty(),
                    accountIsVerified = !claims?.identifier.isNullOrBlank(),
                    onJoinWithCode = { code ->
                        // Joining from Profile is the same act as joining at setup: the name is
                        // already known here, so only the code has to arrive.
                        viewModel.joinHousehold(state.memberName, code)
                    },
                    onSignIn = { signedIn = false },
                    onSignOut = {
                        CognitoSignIn.signOut(tokenStore)
                        signedIn = false
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                message = context.getString(R.string.signin_out)
                            )
                        }
                    }
                )
            }
            }
        }
    }

    if (showEditor) {
        val target = editingItem
        ItemEditorDialog(
            initial = target,
            onDismiss = {
                showEditor = false
                editingItem = null
            },
            onConfirm = { name, quantity, unit, category, note, price, priority ->
                val existing = if (target == null) {
                    state.items.firstOrNull {
                        !it.isPurchased && it.name.equals(name.trim(), ignoreCase = true)
                    }
                } else {
                    null
                }

                if (target == null && existing != null) {
                    duplicateDraft = DuplicateDraft(
                        existing = existing,
                        name = name.trim(),
                        quantity = quantity,
                        unit = unit,
                        category = category,
                        note = note,
                        price = price,
                        priority = priority
                    )
                } else if (target == null) {
                    viewModel.addItem(
                        name = name,
                        quantity = quantity,
                        unit = unit,
                        category = category,
                        note = note,
                        price = price,
                        priority = priority
                    )
                } else {
                    viewModel.updateItem(
                        target.copy(
                            name = name.trim(),
                            quantity = if (quantity > 0.0) quantity else 1.0,
                            unit = unit,
                            category = category,
                            note = note.trim(),
                            priority = priority,
                            estimatedPrice = if (price > 0.0) price else 0.0
                        )
                    )
                }
                showEditor = false
                editingItem = null
            },
            onSaveAsStaple = viewModel::saveAsStaple,
            onSuggest = viewModel::findLastUsed
        )
    }

    duplicateDraft?.let { draft ->
        AlertDialog(
            onDismissRequest = { duplicateDraft = null },
            title = { Text(stringResource(R.string.duplicate_title)) },
            text = { Text(stringResource(R.string.duplicate_message, draft.name)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.updateItem(
                        draft.existing.copy(quantity = draft.existing.quantity + draft.quantity)
                    )
                    duplicateDraft = null
                }) { Text(stringResource(R.string.duplicate_merge)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    viewModel.addItem(
                        name = draft.name,
                        quantity = draft.quantity,
                        unit = draft.unit,
                        category = draft.category,
                        note = draft.note,
                        price = draft.price,
                        priority = draft.priority
                    )
                    duplicateDraft = null
                }) { Text(stringResource(R.string.duplicate_add_anyway)) }
            }
        )
    }

    if (showPlanDialog) {
        PlanDialog(
            onDismiss = { showPlanDialog = false },
            onCreate = { title, options ->
                viewModel.createPlan(title, options)
                showPlanDialog = false
            }
        )
    }

    if (showExpenseDialog) {
        ExpenseDialog(
            members = state.members,
            onDismiss = { showExpenseDialog = false },
            onConfirm = { description, amountMinor, paidBy, participants, customShares ->
                viewModel.addExpense(description, amountMinor, paidBy, participants, customShares)
                showExpenseDialog = false
            }
        )
    }

    if (showBudgetDialog) {
        BudgetDialog(
            currentBudget = state.budget,
            onDismiss = { showBudgetDialog = false },
            onConfirm = { value ->
                viewModel.setBudget(value)
                showBudgetDialog = false
            }
        )
    }
}
