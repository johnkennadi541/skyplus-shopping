package com.skyplus.shopping

import android.os.Bundle
import com.skyplus.shopping.auth.CognitoSignIn
import com.skyplus.shopping.auth.AuthTokenStore
import android.net.Uri
import androidx.activity.ComponentActivity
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
import com.skyplus.shopping.ui.screens.BudgetDialog
import com.skyplus.shopping.ui.screens.ChatScreen
import com.skyplus.shopping.ui.screens.ItemEditorDialog
import com.skyplus.shopping.ui.screens.ListScreen
import com.skyplus.shopping.ui.screens.ProfileScreen
import com.skyplus.shopping.ui.screens.SetupScreen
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

class MainActivity : ComponentActivity() {

    /**
     * The Cognito redirect arrives as an intent, possibly while the app is already open (the
     * browser comes back to a running task), so it is held here and read by the Compose tree rather
     * than consumed once in onCreate and lost on the second attempt.
     */
    private val signInRedirect = mutableStateOf<Uri?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        signInRedirect.value = intent.data
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        signInRedirect.value = intent?.data
        setContent {
            SkyPlusShoppingTheme {
                ShoppingRoot()
            }
        }
    }
}

@Composable
private fun ShoppingRoot(viewModel: ShoppingViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val undoAction by viewModel.undo.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    // Cognito: one store, one scope, and a redirect that may arrive long after the browser opened.
    val tokenStore = remember { AuthTokenStore(context) }
    val scope = rememberCoroutineScope()
    val redirect = signInRedirect.value

    LaunchedEffect(redirect) {
        if (redirect != null) {
            // Consume it: a code works once, and exchanging it twice fails the second time.
            signInRedirect.value = null
            // Each failure says what to do about it, because the causes need different actions.
            val message =
                when (val result = CognitoSignIn.complete(context, tokenStore, redirect)) {
                    is CognitoSignIn.Outcome.Success -> context.getString(R.string.signin_done)
                    is CognitoSignIn.Outcome.Failed ->
                        when (result.failure) {
                            CognitoSignIn.Failure.ATTEMPT_EXPIRED ->
                                context.getString(R.string.signin_error_expired)
                            CognitoSignIn.Failure.REFUSED ->
                                context.getString(R.string.signin_error_refused)
                            CognitoSignIn.Failure.NETWORK ->
                                context.getString(R.string.signin_error_network)
                            CognitoSignIn.Failure.NOT_A_REDIRECT ->
                                context.getString(R.string.signin_failed)
                        }
                }
            snackbarHostState.showSnackbar(message = message, duration = SnackbarDuration.Long)
        }
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showEditor by rememberSaveable { mutableStateOf(false) }
    var showBudgetDialog by rememberSaveable { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<ShoppingItem?>(null) }
    var duplicateDraft by remember { mutableStateOf<DuplicateDraft?>(null) }
    val tabMotion = motionDuration(Motion.FAST)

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

    if (state.isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    if (!state.isSetupDone) {
        SetupScreen(
            state = state,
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
                    onSyncNow = viewModel::syncNow,
                    onQuantityChange = viewModel::changeQuantity,
                    onImport = viewModel::importItems
                )

                1 -> ChatScreen(
                    state = state,
                    onSend = viewModel::sendMessage,
                    onDelete = viewModel::deleteMessage,
                    onConvert = viewModel::convertMessageToItem,
                    onRetryMessage = viewModel::retryMessage,
                    onSyncNow = viewModel::syncNow
                )

                2 -> SummaryScreen(state = state, onEditBudget = { showBudgetDialog = true })

                else -> ProfileScreen(
                    state = state,
                    onSaveName = viewModel::saveMemberName,
                    onSaveMobile = viewModel::setMobileNumber,
                    buildShareText = viewModel::buildShareText,
                    isSignInAvailable = CognitoSignIn.isConfigured(),
                    isSignedIn = tokenStore.tokens() != null,
                    onSignIn = {
                        val started = CognitoSignIn.start(context, tokenStore)
                        if (!started) {
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    message = context.getString(R.string.signin_failed)
                                )
                            }
                        }
                    },
                    onSignOut = {
                        CognitoSignIn.signOut(tokenStore)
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
