package com.skyplus.shopping.ui

import android.app.Application
import com.skyplus.shopping.BuildConfig
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.skyplus.shopping.R
import com.skyplus.shopping.data.media.HttpMediaUploader
import com.skyplus.shopping.data.media.MediaType
import com.skyplus.shopping.data.media.MediaUploader
import com.skyplus.shopping.data.media.NotConfiguredUploader
import com.skyplus.shopping.data.media.PhotoCompressor
import com.skyplus.shopping.data.media.PhotoUploadState
import com.skyplus.shopping.data.media.VideoInspector
import com.skyplus.shopping.data.media.RecordingState
import com.skyplus.shopping.data.media.VideoRules
import com.skyplus.shopping.data.media.VoicePlayer
import com.skyplus.shopping.data.media.VoiceRecorder
import com.skyplus.shopping.data.media.VoiceRules
import com.skyplus.shopping.data.media.CameraFiles
import com.skyplus.shopping.data.sync.SyncException
import com.skyplus.shopping.data.ChatMessage
import com.skyplus.shopping.data.Deal
import com.skyplus.shopping.data.DEFAULT_LIST_ID
import com.skyplus.shopping.data.ChatNotifications
import com.skyplus.shopping.data.Expense
import com.skyplus.shopping.data.ExpenseShare
import com.skyplus.shopping.data.HouseholdMember
import com.skyplus.shopping.data.ChatRepository
import com.skyplus.shopping.data.HouseholdCodes
import com.skyplus.shopping.data.ListParser
import com.skyplus.shopping.data.SettingsStore
import com.skyplus.shopping.data.toShoppingItem
import com.skyplus.shopping.data.ShoppingCategory
import com.skyplus.shopping.data.ShoppingDatabase
import com.skyplus.shopping.data.ShoppingItem
import com.skyplus.shopping.data.ShoppingPriority
import com.skyplus.shopping.data.ShoppingRepository
import com.skyplus.shopping.data.ShoppingUnit
import com.skyplus.shopping.data.StapleItem
import com.skyplus.shopping.data.StapleRepository
import com.skyplus.shopping.data.Plan
import com.skyplus.shopping.data.PlanOption
import com.skyplus.shopping.data.PlanVote
import com.skyplus.shopping.data.SplitCalculator
import com.skyplus.shopping.data.SyncConfig
import com.skyplus.shopping.auth.CognitoClaims
import com.skyplus.shopping.data.sync.AppSyncClient
import com.skyplus.shopping.data.sync.SyncEngine
import com.skyplus.shopping.data.sync.SyncResult
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ItemFilter(val key: String) {
    ALL("all"),
    TO_BUY("to_buy"),
    IN_CART("in_cart");

    companion object {
        fun fromKey(key: String): ItemFilter = entries.firstOrNull { it.key == key } ?: TO_BUY
    }
}

enum class SortOrder(val key: String) {
    ADDED("added"),
    NAME("name"),
    CATEGORY("category");

    companion object {
        fun fromKey(key: String): SortOrder = entries.firstOrNull { it.key == key } ?: ADDED
    }
}

/** What the last write did, so the snackbar can offer a real Undo. */
sealed interface UndoAction {
    val messageRes: Int

    /** Passed to getString: an item name, or a count. */
    val messageArg: Any?

    data class RestoreItems(
        val items: List<ShoppingItem>,
        override val messageRes: Int = R.string.undo_deleted,
        override val messageArg: Any? = items.size
    ) : UndoAction

    data class UncheckItem(
        val item: ShoppingItem,
        override val messageRes: Int = R.string.undo_checked,
        override val messageArg: Any? = item.name
    ) : UndoAction
}

data class ShoppingUiState(
    val items: List<ShoppingItem> = emptyList(),
    val chatMessages: List<ChatMessage> = emptyList(),
    val staples: List<StapleItem> = emptyList(),
    val budget: Double = 0.0,
    val memberName: String = "",
    val householdCode: String = "",
    val mobileNumber: String = "",
    val filter: ItemFilter = ItemFilter.TO_BUY,
    val query: String = "",
    val sort: SortOrder = SortOrder.ADDED,
    val pendingSyncCount: Int = 0,
    val isSyncing: Boolean = false,
    val lastSyncedAt: Long = 0L,
    val lastSyncError: String? = null,
    /** What the last successful sync actually moved. Shown so a silent no-op cannot hide. */
    val lastSyncPushed: Int = 0,
    val lastSyncPulled: Int = 0,
    val cloudEnabled: Boolean = SyncConfig.isCloudEnabled,
    val isLoading: Boolean = true,
    /** The account this household belongs to, empty until it has been linked. */
    val ownerIdentifier: String = "",
    val themeMode: String = "system",
    val notificationSound: String = "default",
    val members: List<HouseholdMember> = emptyList(),
    val biometricLock: Boolean = false,
    /** Whether this build can actually reach a backend. Off is a state, not a failure. */
    val syncReady: Boolean = false,
    val expenses: List<Expense> = emptyList(),
    val sharesByExpense: Map<String, List<ExpenseShare>> = emptyMap(),
    val plans: List<Plan> = emptyList(),
    val planOptions: Map<String, List<PlanOption>> = emptyMap(),
    val planVotes: List<PlanVote> = emptyList(),
    /**
     * True once the welcome screen has been shown. Defaults to true so any state built without the
     * store - a preview, a test - is not gated behind a screen it never asked for.
     */
    val welcomeSeen: Boolean = true,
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

    /**
     * Rough in-store time: about two minutes per item plus three minutes for
     * every separate aisle. Deliberately a label, not a promise.
     */
    val estimateMinutes: Int
        get() {
            val pending = items.filter { !it.isPurchased }
            if (pending.isEmpty()) return 0
            val aisles = pending.map { it.category }.distinct().size
            return pending.size * 2 + aisles * 3
        }

    val estimateAisles: Int
        get() = items.filter { !it.isPurchased }.map { it.category }.distinct().size

    val purchasedItems: List<ShoppingItem>
        get() = items.filter { it.isPurchased }

    val pendingItems: List<ShoppingItem>
        get() = items.filter { !it.isPurchased }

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

    private val appContext: android.content.Context = application.applicationContext

    private data class Base(
        val budget: Double,
        val member: String,
        val code: String,
        val mobile: String
    )

    private data class Profile(
        val budget: Double,
        val member: String,
        val code: String,
        val mobile: String,
        val filterKey: String,
        val sortKey: String,
        val ownerIdentifier: String,
        val themeMode: String,
        val notificationSound: String,
        val lock: Boolean,
        val welcomeSeen: Boolean
    )

    private data class Extras(
        val pendingSync: Int,
        val members: List<HouseholdMember>,
        val chat: List<ChatMessage>,
        val staples: List<StapleItem>,
        val expenses: List<Expense>,
        val shares: Map<String, List<ExpenseShare>>,
        val plans: List<Plan>,
        val options: Map<String, List<PlanOption>>,
        val votes: List<PlanVote>
    )

    private val database = ShoppingDatabase.get(application)
    private val itemDao = database.shoppingItemDao()
    private val chatDao = database.chatMessageDao()
    private val stapleDao = database.stapleItemDao()
    private val memberDao = database.householdMemberDao()
    private val expenseDao = database.expenseDao()
    private val planDao = database.planDao()
    private val dealDao = database.dealDao()

    private val repository = ShoppingRepository(itemDao)
    private val chatRepository = ChatRepository(chatDao)
    private val stapleRepository = StapleRepository(stapleDao)
    private val settings = SettingsStore(application)

    private val queryFlow = MutableStateFlow("")

    // The token is read per request, not once at construction: a session that starts after the
    // view model is created must still be able to sync, and a 60-minute token must be refreshable.
    private val tokenStore = com.skyplus.shopping.auth.AuthTokenStore(application)

    private val syncEngine = SyncEngine(
        client =
            AppSyncClient(
                endpoint = SyncConfig.endpoint,
                apiKey = SyncConfig.apiKey,
                idTokenProvider = {
                    com.skyplus.shopping.auth.CognitoSignIn.validIdToken(tokenStore)
                }
            ),
        itemDao = itemDao,
        chatDao = chatDao,
        stapleDao = stapleDao,
        memberDao = memberDao
    )

    /** Progress for the photo being sent, so the composer can show it. */
    private val photoUploadState = MutableStateFlow<PhotoUploadState>(PhotoUploadState.Idle)
    val photoUpload: StateFlow<PhotoUploadState> = photoUploadState.asStateFlow()

    /** Photo upload, configured from the build or absent. The UI asks before offering the action. */
    val mediaUploader: MediaUploader = if (BuildConfig.MEDIA_UPLOAD_URL.isNotBlank()) {
        HttpMediaUploader(
            endpoint = BuildConfig.MEDIA_UPLOAD_URL,
            authTokenProvider = { com.skyplus.shopping.auth.CognitoSignIn.validIdToken(tokenStore) }
        )
    } else {
        NotConfiguredUploader()
    }

    private data class SyncUiState(
        val isSyncing: Boolean = false,
        val lastSyncedAt: Long = 0L,
        val lastError: String? = null,
        val pushed: Int = 0,
        val pulled: Int = 0
    )

    private val syncState = MutableStateFlow(SyncUiState())
    private val syncTrigger = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    private val undoState = MutableStateFlow<UndoAction?>(null)

    /** One-line feedback for actions that change several rows at once. */
    private val noticeState = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = noticeState.asStateFlow()

    /** The lists this household keeps, starting with the one everybody has. */
    val lists: StateFlow<List<Pair<String, String>>> =
        settings.namedLists.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val activeListId: StateFlow<String> =
        settings.activeListId.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = DEFAULT_LIST_ID
        )

    /**
     * When the notifications screen was last opened.
     *
     * Deliberately a flow of its own rather than a field on [ShoppingUiState]: the state object is
     * built by one large combine, and adding a field to it would mean threading a new source
     * through every branch of that chain to carry a single number that only one screen reads.
     */
    val notificationsSeenAt: StateFlow<Long> =
        settings.notificationsSeenAt.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = 0L
        )

    /** Marks the feed seen. The screen passes the newest entry's time, not "now". */
    /**
     * Records a price someone saw.
     *
     * Refuses an empty name or a price of zero rather than writing a row nobody can read: a deal
     * with no price is a note, and the app already has notes.
     */
    fun addDeal(
        itemName: String,
        priceMinor: Long,
        store: String,
        note: String,
        expiresAt: Long
    ) {
        val clean = itemName.trim().take(40)
        if (clean.isEmpty() || priceMinor <= 0L) return
        val current = uiState.value
        if (current.householdCode.isBlank()) return
        val me = current.members.firstOrNull { it.displayName == current.memberName }?.memberKey
            ?: current.memberName
        viewModelScope.launch {
            dealDao.upsert(
                Deal(
                    householdId = current.householdCode,
                    itemName = clean,
                    priceMinor = priceMinor,
                    store = store.trim().take(40),
                    note = note.trim().take(120),
                    addedBy = me,
                    expiresAt = expiresAt
                )
            )
        }
    }

    /** Soft delete, so the removal can reach the server later. */
    fun deleteDeal(id: String) {
        viewModelScope.launch { dealDao.softDelete(id) }
    }

    fun markNotificationsSeen(at: Long) {
        if (at <= 0L) return
        viewModelScope.launch { settings.setNotificationsSeen(at) }
    }

    /** Creates a named list and switches to it, because that is why it was created. */
    fun createList(name: String) {
        val clean = name.trim().take(30)
        if (clean.isEmpty()) return
        val id = "list-" + System.currentTimeMillis()
        viewModelScope.launch {
            settings.addNamedList(id, clean)
            settings.setActiveListId(id)
        }
    }

    fun switchList(id: String) {
        viewModelScope.launch { settings.setActiveListId(id) }
    }

    /** Records that the welcome has been shown, so it never appears twice. */
    fun markWelcomeSeen() {
        viewModelScope.launch { settings.setWelcomeSeen() }
    }

    fun consumeNotice() {
        noticeState.value = null
    }
    val undo: StateFlow<UndoAction?> = undoState.asStateFlow()

    private val baseFlow = combine(
        settings.budget,
        settings.memberName,
        settings.householdCode,
        settings.mobileNumber
    ) { budget, member, code, mobile -> Base(budget, member, code, mobile) }

    private data class ViewPrefs(
        val filter: String,
        val sort: String,
        val owner: String,
        val theme: String,
        val sound: String,
        val lock: Boolean
    )

    // combine() has no six-flow overload, so the three appearance settings are folded together
    // first. Two combines instead of one, and no reflection or array plumbing.
    private val appearanceFlow =
        combine(settings.themeMode, settings.notificationSound, settings.biometricLock) { theme, sound, lock ->
            Triple(theme, sound, lock)
        }

    private val viewPrefsFlow =
        combine(settings.filter, settings.sort, settings.ownerIdentifier, appearanceFlow) {
            filter, sort, owner, appearance ->
            ViewPrefs(
                filter = filter,
                sort = sort,
                owner = owner,
                theme = appearance.first,
                sound = appearance.second,
                lock = appearance.third
            )
        }

    // welcomeSeen rides along with the profile rather than becoming a sixth flow in uiState's
    // combine, which has no six-flow overload and would need the same fold the appearance settings
    // already use.
    private val profileFlow = combine(baseFlow, viewPrefsFlow, settings.welcomeSeen) { base, prefs, seen ->
        Profile(
            welcomeSeen = seen,
            budget = base.budget,
            member = base.member,
            code = base.code,
            mobile = base.mobile,
            filterKey = prefs.filter,
            sortKey = prefs.sort,
            ownerIdentifier = prefs.owner,
            themeMode = prefs.theme,
            notificationSound = prefs.sound,
            lock = prefs.lock
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val chatFlow: Flow<List<ChatMessage>> =
        settings.householdCode.flatMapLatest { code ->
            if (code.isBlank()) flowOf(emptyList<ChatMessage>())
            else chatRepository.observe(code)
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val expenseFlow: Flow<List<Expense>> =
        settings.householdCode.flatMapLatest { code ->
            if (code.isBlank()) flowOf(emptyList<Expense>()) else expenseDao.observe(code)
        }

    /**
     * The prices this household has recorded, newest first.
     *
     * A flow of its own rather than a field on ShoppingUiState for the same reason the notification
     * timestamp is: one screen reads it, and threading it through the state combine would cost more
     * than it explains.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val deals: StateFlow<List<Deal>> =
        settings.householdCode
            .flatMapLatest { code ->
                if (code.isBlank()) flowOf(emptyList<Deal>()) else dealDao.observeDeals(code)
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList()
            )

    @OptIn(ExperimentalCoroutinesApi::class)
    private val planFlow: Flow<List<Plan>> =
        settings.householdCode.flatMapLatest { code ->
            if (code.isBlank()) flowOf(emptyList<Plan>()) else planDao.observePlans(code)
        }

    private val planOptionsFlow: Flow<Map<String, List<PlanOption>>> =
        planDao.observeOptions().map { options -> options.groupBy { it.planId } }

    private val sharesFlow: Flow<Map<String, List<ExpenseShare>>> =
        expenseDao.observeAllShares().map { shares -> shares.groupBy { it.expenseId } }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val memberFlow: Flow<List<HouseholdMember>> =
        settings.householdCode.flatMapLatest { code ->
            if (code.isBlank()) flowOf(emptyList<HouseholdMember>())
            else memberDao.observe(code)
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val stapleFlow: Flow<List<StapleItem>> =
        settings.householdCode.flatMapLatest { code ->
            if (code.isBlank()) flowOf(emptyList<StapleItem>())
            else stapleRepository.observe(code)
        }

    private val pendingSyncFlow: Flow<Int> =
        combine(itemDao.observePendingCount(), chatDao.observePendingCount()) { items, chat ->
            items + chat
        }

    private val extrasFlow = combine(
        pendingSyncFlow,
        chatFlow,
        stapleFlow,
        memberFlow,
        expenseFlow,
        sharesFlow,
        planFlow,
        planOptionsFlow,
        planDao.observeVotes()
    ) { values ->
        // The array form: combine() has no six-argument overload, and this keeps the mapping in one
        // readable place instead of nesting two combines.
        @Suppress("UNCHECKED_CAST")
        Extras(
            pendingSync = values[0] as Int,
            chat = values[1] as List<ChatMessage>,
            staples = values[2] as List<StapleItem>,
            members = values[3] as List<HouseholdMember>,
            expenses = values[4] as List<Expense>,
            shares = values[5] as Map<String, List<ExpenseShare>>,
            plans = values[6] as List<Plan>,
            options = values[7] as Map<String, List<PlanOption>>,
            votes = values[8] as List<PlanVote>,
        )
    }

    init {
        viewModelScope.launch {
            syncTrigger.collect {
                delay(1_500)
                performSync()
            }
        }

        // Nothing pulled changes in on its own.
        //
        // The trigger above fires when this phone changes something, so a message or a price sent
        // from another phone only appeared when someone tapped the sync pill. That reads as a chat
        // that is dead, and it is the reason a household of two could sit on the same list and see
        // different things.
        //
        // One small GraphQL query every twenty seconds while the app is open: cheap enough to leave
        // running, frequent enough that a reply feels like a reply. performSync already refuses to
        // run twice at once, so this can never stack up behind a slow request.
        viewModelScope.launch {
            while (true) {
                kotlinx.coroutines.delay(SYNC_POLL_MS)
                if (syncEngine.isConfigured) performSync()
            }
        }

        // The live connection. AppSync pushes a change the moment another phone writes one, and all
        // this does with it is run the same sync — a nudge, not a second copy of the merge rules.
        // The poll above stays as the fallback for when the socket is down.
        viewModelScope.launch {
            settings.householdCode.collect { code ->
                if (code.isBlank() || !syncEngine.isConfigured) return@collect
                realtime.connect(code)
            }
        }
    }

    private val realtime = com.skyplus.shopping.data.sync.AppSyncRealtime(
        endpoint = com.skyplus.shopping.data.SyncConfig.endpoint,
        tokenProvider = { com.skyplus.shopping.auth.CognitoSignIn.validIdToken(tokenStore) },
        onChange = { syncTrigger.tryEmit(Unit) }
    )

    private companion object {
        /** How often an open app asks the server for other people's changes. */
        const val SYNC_POLL_MS = 20_000L
    }

    // flatMapLatest is still experimental in this coroutines version. Opting in here, at the one
    // place that uses it, is what the compiler asks for - and it clears the last warning in the app.
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<ShoppingUiState> = combine(
        settings.activeListId.flatMapLatest { listId -> repository.observeItems(listId) },
        profileFlow,
        queryFlow,
        extrasFlow,
        syncState
    ) { items, profile, query, extras, sync ->
        ShoppingUiState(
            items = items,
            chatMessages = extras.chat,
            staples = extras.staples,
            members = extras.members,
            expenses = extras.expenses,
            sharesByExpense = extras.shares,
            plans = extras.plans,
            planOptions = extras.options,
            planVotes = extras.votes,
            budget = profile.budget,
            memberName = profile.member,
            householdCode = profile.code,
            mobileNumber = profile.mobile,
            filter = ItemFilter.fromKey(profile.filterKey),
            query = query,
            sort = SortOrder.fromKey(profile.sortKey),
            ownerIdentifier = profile.ownerIdentifier,
            themeMode = profile.themeMode,
            notificationSound = profile.notificationSound,
            biometricLock = profile.lock,
            syncReady = syncEngine.isConfigured,
            pendingSyncCount = extras.pendingSync,
            isSyncing = sync.isSyncing,
            lastSyncedAt = sync.lastSyncedAt,
            lastSyncError = sync.lastError,
            lastSyncPushed = sync.pushed,
            lastSyncPulled = sync.pulled,
            welcomeSeen = profile.welcomeSeen,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ShoppingUiState()
    )

    // ---- list ----

    fun addItem(
        name: String,
        quantity: Double,
        unit: String,
        category: String,
        note: String,
        price: Double,
        priority: String = ShoppingPriority.ANYTIME.key
    ) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        val current = uiState.value
        viewModelScope.launch {
            repository.add(
                ShoppingItem(
                    listId = activeListId.value,
                    name = cleanName,
                    quantity = if (quantity > 0.0) quantity else 1.0,
                    unit = unit,
                    category = category,
                    note = note.trim(),
                    priority = priority,
                    estimatedPrice = if (price > 0.0) price else 0.0,
                    addedBy = current.memberName,
                    householdId = current.householdCode
                )
            )
            scheduleSync()
        }
    }

    /** One tap on - / + on a checklist row. */
    fun changeQuantity(item: ShoppingItem, increase: Boolean) {
        val fractional = item.unitEnum == ShoppingUnit.KG ||
            item.unitEnum == ShoppingUnit.LITRE
        val step = if (fractional) 0.5 else 1.0
        val minimum = if (fractional) 0.5 else 1.0
        val next = (if (increase) item.quantity + step else item.quantity - step)
            .coerceAtLeast(minimum)
        if (next == item.quantity) return
        updateItem(item.copy(quantity = next))
    }

    /** Paste a message, get a list. One coroutine, one sync trigger. */
    fun importItems(rawText: String) {
        val parsed = ListParser.parse(rawText)
        if (parsed.isEmpty()) return
        val current = uiState.value
        viewModelScope.launch {
            parsed.forEach { entry ->
                repository.add(
                    ShoppingItem(
                        name = entry.name,
                        quantity = entry.quantity,
                        unit = entry.unit,
                        category = entry.category,
                        addedBy = current.memberName,
                        householdId = current.householdCode,
                        listId = activeListId.value
                    )
                )
            }
            scheduleSync()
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
            unit = ShoppingUnit.PCS.key,
            category = ShoppingCategory.PANTRY.key,
            note = "",
            price = 0.0
        )
    }

    fun updateItem(item: ShoppingItem) {
        viewModelScope.launch {
            repository.update(item)
            scheduleSync()
        }
    }

    fun togglePurchased(item: ShoppingItem) {
        val member = uiState.value.memberName
        val becomingPurchased = !item.isPurchased
        viewModelScope.launch {
            repository.update(
                item.copy(
                    isPurchased = becomingPurchased,
                    checkedBy = if (becomingPurchased) member else ""
                )
            )
            if (becomingPurchased) {
                undoState.value = UndoAction.UncheckItem(item)
            }
            scheduleSync()
        }
    }

    fun deleteItem(item: ShoppingItem) {
        viewModelScope.launch {
            repository.delete(item)
            undoState.value = UndoAction.RestoreItems(listOf(item))
            scheduleSync()
        }
    }

    fun clearChecked() {
        val checked = uiState.value.items.filter { it.isPurchased }
        viewModelScope.launch {
            repository.clearChecked()
            if (checked.isNotEmpty()) {
                undoState.value = UndoAction.RestoreItems(checked, R.string.undo_cleared)
            }
            scheduleSync()
        }
    }

    fun undoLast() {
        val action = undoState.value ?: return
        viewModelScope.launch {
            when (action) {
                is UndoAction.RestoreItems ->
                    action.items.forEach { repository.update(it.copy(isDeleted = false)) }

                is UndoAction.UncheckItem ->
                    repository.update(action.item.copy(isPurchased = false, checkedBy = ""))
            }
            undoState.value = null
        }
    }

    fun dismissUndo() {
        undoState.value = null
    }

    // ---- sync ----

    fun syncNow() {
        viewModelScope.launch { performSync() }
    }

    private fun scheduleSync() {
        if (syncEngine.isConfigured) syncTrigger.tryEmit(Unit)
    }

    private suspend fun performSync() {
        if (syncState.value.isSyncing) return
        if (!syncEngine.isConfigured) {
            // Deliberately no error. Nothing failed: sync is switched off because the build has no
            // backend credentials. Calling that a failure sent people looking for a network fault
            // that was never there.
            syncState.value = syncState.value.copy(isSyncing = false, lastError = null)
            return
        }

        syncState.value = syncState.value.copy(isSyncing = true, lastError = null)
        when (val result = syncEngine.sync(uiState.value.householdCode, uiState.value.memberName)) {
            is SyncResult.Success -> {
                syncState.value = syncState.value.copy(
                    isSyncing = false,
                    lastSyncedAt = result.at,
                    lastError = null,
                    pushed = result.pushed,
                    pulled = result.pulled
                )
                notifyNewMessagesIfAway()
            }

            is SyncResult.Failure -> syncState.value = syncState.value.copy(
                isSyncing = false,
                lastError = result.message
            )

            SyncResult.NotConfigured -> syncState.value = syncState.value.copy(
                isSyncing = false,
                lastError = null
            )
        }
    }

    /** True while a screen is visible; set by the activity, so a notification is never a duplicate. */
    var isAppVisible: Boolean = false

    private var lastSeenMessageAt: Long = 0L

    /**
     * Posts one notification for the newest message this phone has not shown yet.
     *
     * Only when the app is not in front of the user: a notification for a chat you are looking at is
     * noise, and noise is how people turn notifications off.
     */
    private fun notifyNewMessagesIfAway() {
        if (isAppVisible) return
        val current = uiState.value
        val me = current.memberName
        val newest = current.chatMessages
            .filter { it.senderName != me && !it.isDeleted }
            .maxByOrNull { it.createdAt }
            ?: return
        if (newest.createdAt <= lastSeenMessageAt) return
        lastSeenMessageAt = newest.createdAt
        val preview = when {
            newest.text.isNotBlank() -> newest.text
            newest.mediaType == MediaType.IMAGE -> "Sent a photo"
            newest.mediaType == MediaType.VIDEO -> "Sent a video"
            newest.mediaType == MediaType.AUDIO -> "Sent a voice note"
            else -> "Sent a message"
        }
        ChatNotifications.postMessage(appContext, newest.senderName, preview)
    }

    fun setFilter(filter: ItemFilter) {
        viewModelScope.launch { settings.setFilter(filter.key) }
    }

    fun setQuery(query: String) {
        queryFlow.value = query
    }

    fun setSort(sort: SortOrder) {
        viewModelScope.launch { settings.setSort(sort.key) }
    }

    /** Last time this name was on the list: quantity, unit and price to suggest. */
    fun findLastUsed(name: String): ShoppingItem? {
        val clean = name.trim()
        if (clean.length < 2) return null
        val matches = uiState.value.items.filter { it.name.equals(clean, ignoreCase = true) }
        return matches.firstOrNull { it.isPurchased } ?: matches.firstOrNull()
    }

    // ---- staples ----

    fun saveAsStaple(name: String, quantity: Double, unit: String, category: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val code = uiState.value.householdCode
        viewModelScope.launch {
            stapleRepository.save(
                StapleItem(
                    householdId = code,
                    name = clean,
                    quantity = if (quantity > 0.0) quantity else 1.0,
                    unit = unit,
                    category = category
                )
            )
            scheduleSync()
        }
    }

    /**
     * Adds one staple to the list, unless something with the same name is already waiting to be
     * bought.
     *
     * The guard is by name and only among unpurchased items: buying milk last week should not stop
     * you adding milk this week, but tapping the same chip twice should not produce two rows.
     */
    fun addStapleToList(staple: StapleItem) {
        val current = uiState.value
        viewModelScope.launch {
            if (alreadyOnList(current.items, staple.name)) {
                noticeState.value = staple.name + " is already on the list"
                return@launch
            }
            repository.add(staple.toShoppingItem(current.memberName, current.householdCode, activeListId.value))
            scheduleSync()
        }
    }

    /**
     * Adds every staple that is not already waiting on the list, and says how many of each.
     *
     * The count matters: "6 added, 2 already there" tells you the action worked and that nothing
     * was doubled. A silent button that adds an unknown number of rows is a button you stop trusting.
     */
    fun addAllStaplesToList() {
        val current = uiState.value
        if (current.staples.isEmpty()) return
        viewModelScope.launch {
            var added = 0
            var skipped = 0
            // One snapshot of the list, updated as we go: two staples with the same name must not
            // both be added because the check ran against the original list each time.
            val onList = current.items.filter { !it.isPurchased }.map { it.name.trim().lowercase() }
                .toMutableSet()

            current.staples.forEach { staple ->
                val key = staple.name.trim().lowercase()
                if (key in onList) {
                    skipped++
                } else {
                    repository.add(staple.toShoppingItem(current.memberName, current.householdCode, activeListId.value))
                    onList.add(key)
                    added++
                }
            }
            noticeState.value =
                when {
                    added == 0 -> "All staples are already on the list"
                    skipped == 0 -> "$added added to the list"
                    else -> "$added added, $skipped already on the list"
                }
            if (added > 0) scheduleSync()
        }
    }

    private fun alreadyOnList(items: List<ShoppingItem>, name: String): Boolean {
        val key = name.trim().lowercase()
        return items.any { !it.isPurchased && it.name.trim().lowercase() == key }
    }

    fun removeStaple(staple: StapleItem) {
        viewModelScope.launch { stapleRepository.remove(staple.id) }
    }

    // ---- chat ----

    fun sendMessage(text: String, linkedItem: ShoppingItem? = null, isStatus: Boolean = false) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val current = uiState.value
        viewModelScope.launch {
            chatRepository.send(
                ChatMessage(
                    householdId = current.householdCode,
                    senderName = current.memberName,
                    text = clean,
                    linkedItemId = linkedItem?.id ?: "",
                    linkedItemName = linkedItem?.name ?: "",
                    isStatus = isStatus
                )
            )
            scheduleSync()
        }
    }

    /**
     * Records that this member has seen the incoming messages in the chat.
     *
     * Called when the chat screen is open, not when the app starts: a receipt that fires from a
     * notification would be a lie about what was actually read.
     */
    fun markChatRead() {
        val current = uiState.value
        val me = current.memberName.ifBlank { return }
        viewModelScope.launch {
            current.chatMessages
                .filter { it.senderName != me && it.readBy.isBlank() && !it.isDeleted }
                .forEach { chatDao.markRead(it.id, me) }
        }
    }

    /**
     * Retries a message that failed to send.
     *
     * The message is not recreated: it keeps its id, its position in the conversation and its time.
     * A retry that produced a second copy of the same message would be worse than the failure.
     */
    /**
     * Sends a photo: compress, upload, then create the message.
     *
     * In that order, and the message is only created once the upload has a URL. A message that
     * appears before its file exists would show a broken image to everyone else and look, from this
     * phone, like it had worked.
     */
    fun sendPhoto(uri: Uri, caption: String = "") {
        val current = uiState.value
        viewModelScope.launch {
            photoUploadState.value = PhotoUploadState.Uploading(0f)
            try {
                // A uri from another app can be revoked the moment that app is closed, so the first
                // read is the honest place to find out.
                appContext.contentResolver.openInputStream(uri)?.close()
                val compressed = PhotoCompressor.compress(appContext, uri)
                    ?: throw SyncException(
                        "That photo could not be read. Try a different one, or a screenshot of it."
                    )
                android.util.Log.d(
                    "SkyPlusChat",
                    "Photo compressed to ${compressed.bytes.size} bytes at " +
                        "${compressed.width}x${compressed.height}, rotated " +
                        "${compressed.rotationDegrees} degrees"
                )
                val name = "photo-" + System.currentTimeMillis() + ".jpg"
                val url = mediaUploader.upload(
                    bytes = compressed.bytes,
                    fileName = name,
                    mimeType = compressed.mimeType,
                    onProgress = { progress -> photoUploadState.value = PhotoUploadState.Uploading(progress) }
                )
                chatRepository.send(
                    ChatMessage(
                        householdId = current.householdCode,
                        senderName = current.memberName,
                        text = caption,
                        createdAt = System.currentTimeMillis(),
                        mediaType = MediaType.IMAGE,
                        mediaUrl = url,
                        thumbnailUrl = url,
                        mediaName = name,
                        mediaMimeType = compressed.mimeType,
                        mediaSize = compressed.bytes.size.toLong()
                    )
                )
                photoUploadState.value = PhotoUploadState.Idle
                scheduleSync()
            } catch (error: Exception) {
                // The message is not created, so there is nothing half-sent to explain.
                photoUploadState.value = PhotoUploadState.Failed(
                    error.message ?: "The photo could not be sent"
                )
            }
        }
    }

    /**
     * Sends a video: inspect, refuse if it is too big or too long, upload the clip and one frame,
     * then create the message.
     *
     * The order is the same as photos and for the same reason: no message exists until both uploads
     * have returned a URL. A video bubble whose clip never landed would look sent on this phone and
     * broken on every other.
     */
    fun sendVideo(uri: Uri, caption: String = "") {
        val current = uiState.value
        viewModelScope.launch {
            photoUploadState.value = PhotoUploadState.Uploading(0f)
            try {
                appContext.contentResolver.openInputStream(uri)?.close()
                val meta = VideoInspector.inspect(appContext, uri)
                    ?: throw SyncException("That video could not be read")

                when (val check = VideoRules.check(meta.sizeBytes, meta.durationMs)) {
                    is VideoRules.Check.Rejected -> {
                        // Refused before a single byte is uploaded, which is the point of the limit.
                        photoUploadState.value = PhotoUploadState.Failed(check.message)
                        return@launch
                    }
                    VideoRules.Check.Ok -> Unit
                }

                val bytes = appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw SyncException("That video could not be read")

                val videoUrl = mediaUploader.upload(
                    bytes = bytes,
                    fileName = meta.displayName,
                    mimeType = meta.mimeType,
                    onProgress = { p -> photoUploadState.value = PhotoUploadState.Uploading(p * 0.8f) }
                )

                // The frame is uploaded after the clip so its progress does not jump backwards.
                val thumbBytes = VideoInspector.thumbnail(appContext, uri)
                val thumbUrl = if (thumbBytes != null) {
                    mediaUploader.upload(
                        bytes = thumbBytes,
                        fileName = meta.displayName + "-thumb.jpg",
                        mimeType = "image/jpeg",
                        onProgress = { p ->
                            photoUploadState.value = PhotoUploadState.Uploading(0.8f + p * 0.2f)
                        }
                    )
                } else {
                    // A video without a preview still plays; it just shows a placeholder.
                    ""
                }

                chatRepository.send(
                    ChatMessage(
                        householdId = current.householdCode,
                        senderName = current.memberName,
                        text = caption,
                        createdAt = System.currentTimeMillis(),
                        mediaType = MediaType.VIDEO,
                        mediaUrl = videoUrl,
                        thumbnailUrl = thumbUrl,
                        mediaName = meta.displayName,
                        mediaMimeType = meta.mimeType,
                        mediaSize = meta.sizeBytes,
                        durationMs = meta.durationMs
                    )
                )
                photoUploadState.value = PhotoUploadState.Idle
                scheduleSync()
            } catch (error: Exception) {
                photoUploadState.value = PhotoUploadState.Failed(
                    error.message ?: "The video could not be sent"
                )
            }
        }
    }

    // ---- voice notes ----

    private val recorder = VoiceRecorder(appContext)
    val voicePlayer = VoicePlayer(viewModelScope)

    private val recordingState = MutableStateFlow<RecordingState>(RecordingState.Idle)
    val recording: StateFlow<RecordingState> = recordingState.asStateFlow()

    private var recordingTicker: Job? = null

    /**
     * Opens the microphone and starts recording.
     *
     * The recorder is created off the main thread: prepare() touches the audio HAL, and on some
     * devices doing that on the UI thread fails with a bare RuntimeException that looks like a
     * permission problem. The return value is only about whether the attempt began - the state flow
     * carries the outcome, because the work is asynchronous.
     */
    fun startRecording(): Boolean {
        if (recorder.isRecording || recordingState.value is RecordingState.Recording) return true
        recordingState.value = RecordingState.Recording(elapsedMs = 0L)

        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) { recorder.start() }
            if (file == null) {
                recordingState.value = RecordingState.Failed(
                    recorder.lastError ?: "The microphone could not be opened"
                )
                return@launch
            }
            lastRecordingFile = file

            // A recorder can start and write nothing - a microphone held by another app, or a
            // device whose audio HAL accepts the call and produces silence. Checking the file after
            // a second turns "nothing happens" into a sentence the user can act on.
            delay(1_200)
            if (file.length() <= 0L) {
                recorder.cancel()
                lastRecordingFile = null
                recordingState.value = RecordingState.Failed(
                    "The microphone produced no audio. Check that no other app is using it."
                )
                return@launch
            }

            recordingTicker?.cancel()
            recordingTicker = launch {
                while (recorder.isRecording) {
                    val elapsed = recorder.elapsed()
                    recordingState.value = RecordingState.Recording(elapsedMs = elapsed)
                    if (elapsed >= VoiceRules.MAX_DURATION_MS) {
                        stopAndSendRecording()
                        break
                    }
                    delay(100)
                }
            }
        }
        return true
    }

    private var lastRecordingFile: java.io.File? = null

    /** Stops, validates, uploads, and only then creates the message. */
    fun stopAndSendRecording() {
        recordingTicker?.cancel()
        recordingTicker = null
        val result = recorder.stop()
        recordingState.value = RecordingState.Idle
        if (result == null) {
            lastRecordingFile?.let { CameraFiles.discard(it) }
            lastRecordingFile = null
            recordingState.value = RecordingState.Failed("Nothing was recorded")
            return
        }
        val (file, duration) = result
        lastRecordingFile = null

        val size = file.length()
        when (val check = VoiceRules.check(duration, size)) {
            is VoiceRules.Check.Rejected -> {
                CameraFiles.discard(file)
                recordingState.value = RecordingState.Failed(check.message)
                return
            }
            VoiceRules.Check.Ok -> Unit
        }

        val current = uiState.value
        viewModelScope.launch {
            photoUploadState.value = PhotoUploadState.Uploading(0f)
            try {
                val bytes = file.readBytes()
                val name = "voice-" + System.currentTimeMillis() + ".m4a"
                val url = mediaUploader.upload(
                    bytes = bytes,
                    fileName = name,
                    mimeType = "audio/mp4",
                    onProgress = { p -> photoUploadState.value = PhotoUploadState.Uploading(p) }
                )
                chatRepository.send(
                    ChatMessage(
                        householdId = current.householdCode,
                        senderName = current.memberName,
                        text = "",
                        createdAt = System.currentTimeMillis(),
                        mediaType = MediaType.AUDIO,
                        mediaUrl = url,
                        mediaName = name,
                        mediaMimeType = "audio/mp4",
                        mediaSize = size,
                        durationMs = duration
                    )
                )
                photoUploadState.value = PhotoUploadState.Idle
                scheduleSync()
            } catch (error: Exception) {
                photoUploadState.value = PhotoUploadState.Failed(
                    error.message ?: "The voice note could not be sent"
                )
            } finally {
                CameraFiles.discard(file)
            }
        }
    }

    /** Throws the recording away: no upload, no message, no trace. */
    fun cancelRecording() {
        recordingTicker?.cancel()
        recordingTicker = null
        recorder.cancel()
        lastRecordingFile?.let { CameraFiles.discard(it) }
        lastRecordingFile = null
        recordingState.value = RecordingState.Idle
    }

    fun clearRecordingError() {
        recordingState.value = RecordingState.Idle
    }

    fun clearPhotoUploadState() {
        photoUploadState.value = PhotoUploadState.Idle
    }

    fun retryMessage(message: ChatMessage) {
        viewModelScope.launch {
            chatRepository.send(message.copy(isFailed = false))
            scheduleSync()
        }
    }

    /**
     * Links the household already on this phone to the account that just signed in.
     *
     * A stamp, not a copy: the list, the chat and the budget stay exactly where they are and simply
     * gain an owner. Copying would need a merge rule for a list that may have changed since the
     * sign-in screen appeared, and a copy that fails halfway leaves two half-lists with no way to
     * tell which is real.
     *
     * The display name is filled from the account only when it is still blank, so someone who has
     * already typed "Amma" is not renamed to their email address.
     */
    fun setThemeMode(mode: String) {
        viewModelScope.launch { settings.setThemeMode(mode) }
    }

    /**
     * Records a shared expense and divides it equally among everyone in the household.
     *
     * Equal by default because that is what a household actually does; custom shares can come later
     * without changing the storage, since the shares table already holds an amount per person.
     */
    fun addExpense(
        description: String,
        amountMinor: Long,
        paidBy: String,
        participants: List<String> = emptyList(),
        customShares: Map<String, Long> = emptyMap(),
    ) {
        val current = uiState.value
        val code = current.householdCode
        if (code.isBlank() || description.isBlank() || amountMinor <= 0 || paidBy.isBlank()) return
        viewModelScope.launch {
            val chosen = participants.ifEmpty { current.members.map { it.memberKey } }
                .ifEmpty { listOf(paidBy) }
            // Custom shares are only used when they actually add up; anything else falls back to an
            // equal split rather than recording a debt that does not match the amount paid.
            val splits =
                if (customShares.isNotEmpty() && customShares.values.sum() == amountMinor) {
                    customShares
                } else {
                    SplitCalculator.splitEqually(amountMinor, chosen)
                }
            val expense =
                Expense(
                    householdId = code,
                    description = description.trim(),
                    amountMinor = amountMinor,
                    paidBy = paidBy,
                )
            expenseDao.save(
                expense,
                splits.map { (member, amount) ->
                    ExpenseShare(expenseId = expense.id, memberKey = member, shareMinor = amount)
                }
            )
            scheduleSync()
        }
    }

    fun createPlan(title: String, options: List<String>) {
        val code = uiState.value.householdCode
        val clean = options.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (code.isBlank() || title.isBlank() || clean.size < 2) return
        viewModelScope.launch {
            planDao.create(Plan(householdId = code, title = title.trim()), clean)
            scheduleSync()
        }
    }

    /** One vote per member per plan; voting again replaces the previous choice. */
    fun vote(planId: String, optionId: String, memberKey: String) {
        if (memberKey.isBlank()) return
        viewModelScope.launch {
            planDao.vote(planId, optionId, memberKey)
            scheduleSync()
        }
    }

    fun closePlan(planId: String, decidedOptionId: String) {
        viewModelScope.launch {
            planDao.close(planId, Plan.STATUS_CLOSED, decidedOptionId)
            scheduleSync()
        }
    }

    fun deleteExpense(expense: Expense) {
        viewModelScope.launch {
            expenseDao.delete(expense.id)
            scheduleSync()
        }
    }

    fun setBiometricLock(enabled: Boolean) {
        viewModelScope.launch { settings.setBiometricLock(enabled) }
    }

    fun setNotificationSound(value: String) {
        viewModelScope.launch { settings.setNotificationSound(value) }
    }

    /**
     * Records the signed-in person as a member of the household they are looking at.
     *
     * Called on join, on create, and after sign-in. Upsert on the unique key means running it twice
     * is harmless, which matters because all three of those can happen in any order.
     */
    fun ensureMembership(claims: CognitoClaims) {
        val current = uiState.value
        val code = current.householdCode
        if (code.isBlank() || claims.subject.isBlank()) return
        viewModelScope.launch {
            val name = current.memberName.ifBlank { claims.name.ifBlank { claims.identifier } }
            if (name.isBlank()) return@launch
            val key = HouseholdMember.keyFor(claims.subject, name)
            val existing = memberDao.list(code)
            val isFirst = existing.isEmpty()
            memberDao.upsert(
                HouseholdMember(
                    householdId = code,
                    memberKey = key,
                    displayName = name,
                    role = if (isFirst) HouseholdMember.ROLE_OWNER else HouseholdMember.ROLE_MEMBER,
                    accountId = claims.subject,
                )
            )
            scheduleSync()
        }
    }

    fun linkHouseholdToAccount(claims: CognitoClaims) {
        if (claims.subject.isBlank()) return
        viewModelScope.launch {
            settings.setOwner(claims.subject, claims.identifier)
            if (uiState.value.memberName.isBlank()) {
                val fallback = claims.name.ifBlank { claims.identifier }
                if (fallback.isNotBlank()) settings.setMemberName(fallback)
            }
            scheduleSync()
        }
    }

    fun deleteMessage(message: ChatMessage) {
        viewModelScope.launch {
            chatRepository.delete(message)
            scheduleSync()
        }
    }

    fun convertMessageToItem(message: ChatMessage) {
        addItem(
            name = message.text.take(60),
            quantity = 1.0,
            unit = ShoppingUnit.PCS.key,
            category = ShoppingCategory.PANTRY.key,
            note = "",
            price = 0.0
        )
    }

    // ---- settings ----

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
        val normalised = HouseholdCodes.normalise(code)
        if (!HouseholdCodes.isValid(normalised)) return
        // A name is a label, not a credential.
        //
        // This used to refuse the join when the name was blank, and refuse it silently. On a phone
        // signed in with an account but with no name saved yet, that is exactly what a scan looked
        // like: the camera closed, the code was valid, and nothing whatsoever happened. Joining
        // matters more than the label, so the label gets a placeholder the person can change.
        val clean = memberName.trim().ifBlank { "Member" }
        viewModelScope.launch {
            settings.setMemberName(clean)
            settings.setHouseholdCode(normalised)
            // Join, then prove it.
            //
            // Saving the code locally is invisible: the screen looks the same whether the join
            // worked or not, which is exactly what "I scanned it and nothing happened" looks like
            // from the other side. Running the sync here makes the header say Synced - or says
            // why it could not - so the scan ends in something the person can see.
            performSync()
        }
    }

    /** Readable list for the share sheet: grouped by aisle, with prices and totals. */
    fun buildShareText(): String {
        val state = uiState.value
        val builder = StringBuilder()
        builder.appendLine("SkyPlus Shopping — ${state.householdCode}")
        builder.appendLine()

        val pending = state.pendingItems
        if (pending.isNotEmpty()) {
            builder.appendLine("To buy (${pending.size}):")
            pending.groupBy { it.category }.forEach { (category, rows) ->
                builder.appendLine("[${categoryName(category)}]")
                rows.forEach { item ->
                    val line = StringBuilder("• ${item.name} — ")
                    line.append(formatQuantity(item.quantity))
                    line.append(' ')
                    line.append(item.unitEnum.key)
                    if (item.lineEstimate > 0.0) {
                        line.append(" · ")
                        line.append(item.lineEstimate.asRupees())
                    }
                    builder.appendLine(line)
                }
            }
            builder.appendLine()
            builder.appendLine("Estimated total: ${state.planned.asRupees()}")
            builder.appendLine()
        }

        builder.appendLine("Bought (${state.inCartCount}) — ${state.spent.asRupees()}")
        if (state.budget > 0.0) {
            builder.appendLine(
                "Budget ${state.budget.asRupees()} · Remaining ${state.remaining.asRupees()}"
            )
        }
        return builder.toString()
    }

    private fun categoryName(key: String): String =
        getApplication<Application>().getString(categoryLabelRes(key))
}
