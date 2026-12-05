package com.skyplus.shopping.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.skyplus.shopping.data.SettingsStore
import com.skyplus.shopping.data.ShoppingDatabase
import com.skyplus.shopping.data.ShoppingItem
import com.skyplus.shopping.data.ShoppingRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ShoppingUiState(
    val items: List<ShoppingItem> = emptyList(),
    val budget: Double = 0.0,
    val mobileNumber: String = "",
    val isLoading: Boolean = true
) {
    val pendingItems: List<ShoppingItem> get() = items.filter { !it.isPurchased }
    val purchasedItems: List<ShoppingItem> get() = items.filter { it.isPurchased }

    val spent: Double get() = purchasedItems.sumOf { it.spentAmount }
    val plannedEstimate: Double get() = pendingItems.sumOf { it.lineEstimate }
    val remaining: Double get() = budget - spent

    val budgetProgress: Float
        get() = if (budget <= 0.0) 0f else (spent / budget).toFloat().coerceIn(0f, 1f)

    fun spentByCategory(): Map<String, Double> =
        purchasedItems.groupBy { it.category }
            .mapValues { (_, rows) -> rows.sumOf { it.spentAmount } }
            .toList()
            .sortedByDescending { (_, total) -> total }
            .toMap()
}

class ShoppingViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ShoppingRepository(ShoppingDatabase.get(application).shoppingItemDao())
    private val settings = SettingsStore(application)

    val uiState: StateFlow<ShoppingUiState> = combine(
        repository.observeItems(),
        settings.budget,
        settings.mobileNumber
    ) { items, budget, mobile ->
        ShoppingUiState(items = items, budget = budget, mobileNumber = mobile, isLoading = false)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ShoppingUiState()
    )

    fun addItem(name: String, quantity: Int, estimatedPrice: Double, category: String) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        viewModelScope.launch {
            repository.add(
                ShoppingItem(
                    name = cleanName,
                    quantity = quantity.coerceAtLeast(1),
                    estimatedPrice = estimatedPrice.coerceAtLeast(0.0),
                    category = category
                )
            )
        }
    }

    fun togglePurchased(item: ShoppingItem) {
        viewModelScope.launch {
            repository.update(
                item.copy(
                    isPurchased = !item.isPurchased,
                    purchasedAt = if (item.isPurchased) null else System.currentTimeMillis()
                )
            )
        }
    }

    fun deleteItem(item: ShoppingItem) {
        viewModelScope.launch { repository.delete(item) }
    }

    fun clearPurchased() {
        viewModelScope.launch { repository.clearPurchased() }
    }

    fun setBudget(value: Double) {
        viewModelScope.launch { settings.setBudget(value.coerceAtLeast(0.0)) }
    }

    fun setMobileNumber(value: String) {
        viewModelScope.launch { settings.setMobileNumber(value.trim()) }
    }
}
