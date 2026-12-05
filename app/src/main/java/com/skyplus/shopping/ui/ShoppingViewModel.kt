package com.skyplus.shopping.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.skyplus.shopping.data.HouseholdCodes
import com.skyplus.shopping.data.SettingsStore
import com.skyplus.shopping.data.ShoppingDatabase
import com.skyplus.shopping.data.ShoppingItem
import com.skyplus.shopping.data.ShoppingRepository
import com.skyplus.shopping.data.SyncConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ItemFilter { ALL, TO_BUY, IN_CART }

enum class SortOrder { ADDED, NAME, CATEGORY }

data class ShoppingUiState(
    val items: List<ShoppingItem> = emptyList(),
    val budget: Double = 0.0,
    val memberName: String = "",
    val householdCode: String = "",
    val mobileNumber: String = "",
    val filter: ItemFilter = ItemFilter.TO_BUY,
    val query: String = "",
    val sort: SortOrder = SortOrder.ADDED,
    val cloudEnabled: Boolean = SyncConfig.isCloudEnabled,
    val isLoading: Boolean = true
) {
    val isSetupDone: Boolean
        get() = memberName.isNotBlank() && householdCode.isNotBlank()

    val toBuyCount: Int get() = items.count { !it.isPurchased }
    val inCartCount: Int get() = items.count { it.isPurchased }

    val spent: Double get() = items.filter { it.isPurchased }.sumOf { it.lineEstimate }
    val planned: Double get() = items.filter { !it.isPurchased }.sumOf { it.lineEstimate }
    val remaining: Double get() = budget - spent
    val isOverBudget: Boolean get() = budget > 0.0 && spent > budget

    val progress: Float
        get() = if (budget <= 0.0) 0f else (spent / budget).toFloat().coerceIn(0f, 1f)

    /** Names already used, for the one-tap quick-add row. */
    val quickAddNames: List<String>
        get() = items.map { it.name }.distinct().take(8)

    fun visibleItems(): List<ShoppingItem> {
        val byFilter = when (filter) {
            ItemFilter.ALL -> items
            ItemFilter.TO_BUY -> items.filter { !it.isPurchased }
            ItemFilter.IN_CART -> items.filter { it.isPurchased }
        }
        val byQuery = if (query.isBlank()) byFilter else byFilter.filter { item ->
            item.name.contains(query, ignoreCase = true) ||
                item.note.contains(query, ignoreCase = true)
        }
        return when (sort) {
            SortOrder.ADDED -> byQuery.sortedWith(
                compareBy<ShoppingItem> { it.isPurchased }.thenByDescending { it.createdAt }
            )

            SortOrder.NAME -> byQuery.sortedBy { it.name.lowercase() }
            SortOrder.CATEGORY -> byQuery.sortedWith(
                compareBy<ShoppingItem> { it.category }.thenBy { it.name.lowercase() }
            )
        }
    }

    fun spentByCategory(): List<Pair<String, Double>> =
        items.filter { it.isPurchased }
            .groupBy { it.category }
            .map { (category, rows) -> category to rows.sumOf { it.lineEstimate } }
            .sortedByDescending { it.second }
}

class ShoppingViewModel(application: Application) : AndroidViewModel(application) {

    private data class Controls(
        val filter: ItemFilter = ItemFilter.TO_BUY,
        val query: String = "",
        val sort: SortOrder = SortOrder.ADDED
    )

    private data class Profile(
        val budget: Double,
        val member: String,
        val code: String,
        val mobile: String
    )

    private val repository = ShoppingRepository(
        ShoppingDatabase.get(application).shoppingItemDao()
    )
    private val settings = SettingsStore(application)

    private val controls = MutableStateFlow(Controls())

    private val profileFlow = combine(
        settings.budget,
        settings.memberName,
        settings.householdCode,
        settings.mobileNumber
    ) { budget, member, code, mobile -> Profile(budget, member, code, mobile) }

    val uiState: StateFlow<ShoppingUiState> = combine(
        repository.observeItems(),
        profileFlow,
        controls
    ) { items, profile, control ->
        ShoppingUiState(
            items = items,
            budget = profile.budget,
            memberName = profile.member,
            householdCode = profile.code,
            mobileNumber = profile.mobile,
            filter = control.filter,
            query = control.query,
            sort = control.sort,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ShoppingUiState()
    )

    fun addItem(
        name: String,
        quantity: Double,
        unit: String,
        category: String,
        note: String,
        price: Double
    ) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        val current = uiState.value
        viewModelScope.launch {
            repository.add(
                ShoppingItem(
                    name = cleanName,
                    quantity = if (quantity > 0.0) quantity else 1.0,
                    unit = unit,
                    category = category,
                    note = note.trim(),
                    estimatedPrice = if (price > 0.0) price else 0.0,
                    addedBy = current.memberName,
                    householdId = current.householdCode
                )
            )
        }
    }

    fun quickAdd(name: String) {
        val existing = uiState.value.items.firstOrNull { it.name.equals(name, true) }
        if (existing != null) {
            if (existing.isPurchased) {
                viewModelScope.launch {
                    repository.update(existing.copy(isPurchased = false, checkedBy = ""))
                }
            }
            return
        }
        addItem(
            name = name,
            quantity = 1.0,
            unit = com.skyplus.shopping.data.ShoppingUnit.PCS.key,
            category = com.skyplus.shopping.data.ShoppingCategory.PANTRY.key,
            note = "",
            price = 0.0
        )
    }

    fun updateItem(item: ShoppingItem) {
        viewModelScope.launch { repository.update(item) }
    }

    fun togglePurchased(item: ShoppingItem) {
        val member = uiState.value.memberName
        viewModelScope.launch {
            repository.update(
                item.copy(
                    isPurchased = !item.isPurchased,
                    checkedBy = if (item.isPurchased) "" else member
                )
            )
        }
    }

    fun deleteItem(item: ShoppingItem) {
        viewModelScope.launch { repository.delete(item) }
    }

    fun clearChecked() {
        viewModelScope.launch { repository.clearChecked() }
    }

    fun setFilter(filter: ItemFilter) = controls.update { it.copy(filter = filter) }

    fun setQuery(query: String) = controls.update { it.copy(query = query) }

    fun setSort(sort: SortOrder) = controls.update { it.copy(sort = sort) }

    fun setBudget(value: Double) {
        viewModelScope.launch { settings.setBudget(value.coerceAtLeast(0.0)) }
    }

    fun saveMemberName(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch { settings.setMemberName(clean) }
    }

    fun setMobileNumber(value: String) {
        viewModelScope.launch { settings.setMobileNumber(value.trim()) }
    }

    fun createHousehold(memberName: String) {
        val clean = memberName.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            settings.setMemberName(clean)
            settings.setHouseholdCode(HouseholdCodes.generate())
        }
    }

    fun joinHousehold(memberName: String, code: String) {
        val clean = memberName.trim()
        val normalised = HouseholdCodes.normalise(code)
        if (clean.isEmpty() || !HouseholdCodes.isValid(normalised)) return
        viewModelScope.launch {
            settings.setMemberName(clean)
            settings.setHouseholdCode(normalised)
        }
    }

    /** Plain-text list, for the Android share sheet. */
    fun buildShareText(): String {
        val state = uiState.value
        val builder = StringBuilder()
        builder.appendLine("SkyPlus Shopping — ${state.householdCode}")
        builder.appendLine()
        builder.appendLine("வாங்க வேண்டியது (${state.toBuyCount}):")
        state.items.filter { !it.isPurchased }.forEach { item ->
            builder.appendLine(
                "• ${item.name} — ${formatQuantity(item.quantity)} ${item.unitEnum.key}"
            )
        }
        builder.appendLine()
        builder.appendLine("வாங்கியது (${state.inCartCount}) — ${state.spent.asRupees()}")
        return builder.toString()
    }
}
