package com.skyplus.shopping

import android.content.Intent
import android.os.Bundle
import com.skyplus.shopping.auth.CognitoNativeAuth
import com.skyplus.shopping.auth.CognitoSignIn
import com.skyplus.shopping.auth.AuthTokenStore
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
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
import com.skyplus.shopping.ui.screens.HomeScreen
import com.skyplus.shopping.ui.screens.DealsScreen
import com.skyplus.shopping.ui.screens.HouseholdScreen
import com.skyplus.shopping.ui.screens.NotificationsScreen
import com.skyplus.shopping.ui.DealHighlights
import com.skyplus.shopping.ui.buildNotificationFeed
import com.skyplus.shopping.ui.screens.ItemEditorDialog
import com.skyplus.shopping.ui.screens.ListScreen
import com.skyplus.shopping.ui.screens.PlanDialog
import com.skyplus.shopping.ui.screens.PlansScreen
import com.skyplus.shopping.ui.screens.ProfileScreen
import com.skyplus.shopping.ui.screens.SettingsScreen
import com.skyplus.shopping.ui.screens.SetupScreen
import com.skyplus.shopping.ui.screens.WelcomeScreen
import com.skyplus.shopping.ui.screens.SummaryScreen
import com.skyplus.shopping.ui.components.PillNavItem
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import com.skyplus.shopping.ui.components.PillNavigation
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
        // From targetSdk 35, Android 15 draws every app edge to edge whether it asks or not. Asking
        // makes the behaviour the same on older versions instead of only on the newest phone, and
        // it lets the system choose the right status bar icon colour for the theme.
        enableEdgeToEdge()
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

    // A saved tab index from before Home existed means a different screen now: 0 was the list and
    // is now Home. The saver tags the value with a version so an old install is shifted once and a
    // new one is not shifted at all.
    var selectedTab by rememberSaveable(stateSaver = TabIndexSaver) { mutableIntStateOf(0) }
    // Set by the welcome screen, so "scan QR" lands on the join flow rather than the create one.
    var startJoinMode by rememberSaveable { mutableStateOf(false) }
    var showEditor by rememberSaveable { mutableStateOf(false) }
    var showBudgetDialog by rememberSaveable { mutableStateOf(false) }
    var showBalances by rememberSaveable { mutableStateOf(false) }
    var showExpenseDialog by rememberSaveable { mutableStateOf(false) }
    var showPlans by rememberSaveable { mutableStateOf(false) }
    var showHousehold by rememberSaveable { mutableStateOf(false) }
    var showNotifications by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showDeals by rememberSaveable { mutableStateOf(false) }
    var showPlanDialog by rememberSaveable { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<ShoppingItem?>(null) }
    var duplicateDraft by remember { mutableStateOf<DuplicateDraft?>(null) }
    val tabMotion = motionDuration(Motion.FAST)

    // The audit found no BackHandler anywhere in the app: from a sub-screen, the system back
    // gesture closed the app instead of going back. This one covers every sub-screen that lives
    // inside a tab - Plans inside Chat, Balances inside Summary, Household inside Profile - and it
    // answers for the tab that is actually on screen. A sheet or a dialog is not listed here:
    // Material closes those itself, and intercepting them would break that.
    val openSubScreen = when (selectedTab) {
        0 -> showNotifications
        1 -> showDeals
        2 -> showPlans
        3 -> showBalances
        4 -> showHousehold || showSettings
        else -> false
    }
    androidx.activity.compose.BackHandler(enabled = openSubScreen) {
        when (selectedTab) {
            0 -> showNotifications = false
            1 -> showDeals = false
            2 -> showPlans = false
            3 -> showBalances = false
            4 -> if (showHousehold) showHousehold = false else showSettings = false
        }
    }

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
    val notificationsSeenAt by viewModel.notificationsSeenAt.collectAsStateWithLifecycle()
    val deals by viewModel.deals.collectAsStateWithLifecycle()

    // Recomputing when the deals change is enough: a highlight is about a deal's own expiry, not
    // about the clock passing, and the window is two days wide.
    val soonDeals = remember(deals) {
        DealHighlights.soonExpiring(deals, System.currentTimeMillis())
    }

    // The feed is derived, not stored: one pass over the four lists the state already carries.
    val notificationsFeed = remember(
        state.chatMessages,
        state.items,
        state.expenses,
        state.plans,
        state.members,
        notificationsSeenAt
    ) {
        buildNotificationFeed(
            messages = state.chatMessages,
            items = state.items,
            expenses = state.expenses,
            plans = state.plans,
            members = state.members,
            myMemberKey = state.members
                .firstOrNull { it.displayName == state.memberName }?.memberKey.orEmpty(),
            myDisplayName = state.memberName,
            lastSeenAt = notificationsSeenAt
        )
    }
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
        Box(Modifier.fillMaxSize().systemBarsPadding()) { AppLockScreen(lock) }
        return
    }

    if (!signedIn) {
        Box(Modifier.fillMaxSize().systemBarsPadding()) {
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
        }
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
        Box(Modifier.fillMaxSize().systemBarsPadding()) {
            SetupScreen(
                state = state,
                startInJoinMode = startJoinMode,
                onCreate = viewModel::createHousehold,
                onJoin = viewModel::joinHousehold
            )
        }
        return
    }

    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            // No tab bar while the keyboard is up.
            //
            // The chat lifts its composer above the keyboard, but the tab bar kept its own height
            // underneath, so the composer floated a tab bar's worth of space above the keyboard.
            // Hiding it while typing removes the gap, and it is what every chat app does.
            if (WindowInsets.isImeVisible) return@Scaffold
            PillNavigation(
                items = listOf(
                    PillNavItem(stringResource(R.string.tab_home), Icons.Filled.Home),
                    PillNavItem(stringResource(R.string.tab_list), Icons.Filled.ShoppingCart),
                    PillNavItem(stringResource(R.string.tab_chat), Icons.AutoMirrored.Filled.Chat),
                    PillNavItem(stringResource(R.string.tab_summary), Icons.Filled.BarChart),
                    PillNavItem(stringResource(R.string.tab_profile), Icons.Filled.Person)
                ),
                selectedIndex = selectedTab,
                onSelect = { selectedTab = it }
            )
        },
        floatingActionButton = {
            if (selectedTab == 1) {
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
                0 -> if (showNotifications) {
                    NotificationsScreen(
                        entries = notificationsFeed,
                        onBack = { showNotifications = false },
                        onSeen = viewModel::markNotificationsSeen
                    )
                } else HomeScreen(
                    state = state,
                    lists = lists,
                    activeListId = activeListId,
                    onAddItem = {
                        editingItem = null
                        showEditor = true
                    },
                    onOpenChat = { selectedTab = 2 },
                    onOpenSummary = { selectedTab = 3 },
                    onOpenHousehold = { selectedTab = 4; showHousehold = true },
                    onOpenPlans = { selectedTab = 2; showPlans = true },
                    onOpenList = { selectedTab = 1 },
                    onOpenNotifications = { showNotifications = true },
                    unreadCount = notificationsFeed.count { it.isUnread },
                    soonDeals = soonDeals,
                    onOpenDeals = {
                        selectedTab = 1
                        showDeals = true
                    }
                )

                1 -> if (showDeals) {
                    DealsScreen(
                        deals = deals,
                        myMemberName = state.memberName,
                        onAddDeal = viewModel::addDeal,
                        onDeleteDeal = viewModel::deleteDeal,
                        onBack = { showDeals = false }
                    )
                } else ListScreen(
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
                    onOpenDeals = { showDeals = true },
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

                2 -> if (showPlans) {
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

                3 ->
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

                else -> if (showHousehold) {
                    HouseholdScreen(
                        state = state,
                        members = state.members,
                        buildShareText = viewModel::buildShareText,
                        onJoinWithCode = { code -> viewModel.joinHousehold(state.memberName, code) },
                        onBack = { showHousehold = false }
                    )
                } else if (showSettings) {
                    SettingsScreen(
                        themeMode = state.themeMode,
                        onThemeChange = viewModel::setThemeMode,
                        notificationSound = state.notificationSound,
                        onNotificationSoundChange = viewModel::setNotificationSound,
                        biometricLock = state.biometricLock,
                        onBiometricLockChange = viewModel::setBiometricLock,
                        onBack = { showSettings = false }
                    )
                } else ProfileScreen(
                    state = state,
                    onSaveName = viewModel::saveMemberName,
                    onSaveMobile = viewModel::setMobileNumber,
                    buildShareText = viewModel::buildShareText,
                    isSignInAvailable = CognitoNativeAuth.isConfigured,
                    isSignedIn = signedIn,
                    members = state.members,
                    accountIdentifier = claims?.identifier.orEmpty(),
                    accountIsVerified = !claims?.identifier.isNullOrBlank(),
                    onJoinWithCode = { code ->
                        // Joining from Profile is the same act as joining at setup: the name is
                        // already known here, so only the code has to arrive.
                        viewModel.joinHousehold(state.memberName, code)
                    },
                    onOpenHousehold = { showHousehold = true },
                    onOpenSettings = { showSettings = true },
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

/**
 * Saves the selected tab together with the scheme it belongs to.
 *
 * Before Home existed the value was a bare Int where 0 meant the list. After Home, 0 means Home, so
 * a saved value restored unchanged would open the wrong screen once for every existing install. The
 * tag makes that a one-time shift instead of a permanent misread.
 */
private val TabIndexSaver: androidx.compose.runtime.saveable.Saver<Int, Any> =
    androidx.compose.runtime.saveable.Saver(
        save = { listOf(TAB_SCHEME_HOME, it) },
        restore = { saved ->
            when {
                saved is Int -> (saved + 1).coerceIn(0, 4)
                saved is List<*> -> (saved.getOrNull(1) as? Int)?.coerceIn(0, 4) ?: 0
                else -> 0
            }
        }
    )

/** 1 = the scheme with Home at index 0. */
private const val TAB_SCHEME_HOME = 1
