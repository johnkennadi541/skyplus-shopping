package com.skyplus.shopping

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.skyplus.shopping.data.ShoppingItem
import com.skyplus.shopping.ui.ShoppingViewModel
import com.skyplus.shopping.ui.screens.BudgetDialog
import com.skyplus.shopping.ui.screens.ItemEditorDialog
import com.skyplus.shopping.ui.screens.ListScreen
import com.skyplus.shopping.ui.screens.ProfileScreen
import com.skyplus.shopping.ui.screens.SetupScreen
import com.skyplus.shopping.ui.screens.SummaryScreen
import com.skyplus.shopping.ui.theme.SkyPlusShoppingTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showEditor by rememberSaveable { mutableStateOf(false) }
    var showBudgetDialog by rememberSaveable { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<ShoppingItem?>(null) }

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
                    icon = { Icon(Icons.Filled.List, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_summary)) }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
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
            when (selectedTab) {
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
                    onQuickAdd = viewModel::quickAdd
                )

                1 -> SummaryScreen(state = state)

                else -> ProfileScreen(
                    state = state,
                    onSaveName = viewModel::saveMemberName,
                    onSaveMobile = viewModel::setMobileNumber,
                    buildShareText = viewModel::buildShareText
                )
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
            onConfirm = { name, quantity, unit, category, note, price ->
                if (target == null) {
                    viewModel.addItem(name, quantity, unit, category, note, price)
                } else {
                    viewModel.updateItem(
                        target.copy(
                            name = name.trim(),
                            quantity = if (quantity > 0.0) quantity else 1.0,
                            unit = unit,
                            category = category,
                            note = note.trim(),
                            estimatedPrice = if (price > 0.0) price else 0.0
                        )
                    )
                }
                showEditor = false
                editingItem = null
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
