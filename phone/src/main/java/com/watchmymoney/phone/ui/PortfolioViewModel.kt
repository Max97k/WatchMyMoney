package com.watchmymoney.phone.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.Wearable
import com.watchmymoney.model.HoldingItemSnapshotDto
import com.watchmymoney.model.PortfolioSnapshotDto
import com.watchmymoney.model.WearSyncConstants
import com.watchmymoney.phone.data.local.AppDatabase
import com.watchmymoney.phone.data.local.HoldingEntity
import com.watchmymoney.phone.data.remote.MarketRemoteDataSource
import com.watchmymoney.phone.data.repository.PhonePortfolioRepository
import com.watchmymoney.phone.data.repository.PortfolioSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.TimeUnit

data class HoldingUiItem(
    val entity: HoldingEntity,
    val snapshotItem: HoldingItemSnapshotDto? = null
)

data class QuotePreviewState(
    val symbol: String,
    val price: Double = 0.0,
    val currency: String = "USD",
    val shortName: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

data class PortfolioUiState(
    val snapshot: PortfolioSnapshotDto? = null,
    val holdings: List<HoldingUiItem> = emptyList(),
    val settings: PortfolioSettings = PortfolioSettings(),
    val selectedHorizon: String = WearSyncConstants.HORIZON_TOTAL,
    val isSyncing: Boolean = false,
    val connectedWatchName: String? = null,
    val quotePreview: QuotePreviewState? = null
)

class PortfolioViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getDatabase(application)
    private val holdingDao = database.holdingDao()
    private val repository = PhonePortfolioRepository.getInstance(application)
    private val remoteDataSource = MarketRemoteDataSource(database.historicalPriceDao())

    private val _selectedHorizon = MutableStateFlow(WearSyncConstants.HORIZON_TOTAL)
    private val _isSyncing = MutableStateFlow(false)
    private val _connectedWatchName = MutableStateFlow<String?>(null)
    private val _quotePreview = MutableStateFlow<QuotePreviewState?>(null)

    private val baseDataFlow = combine(
        holdingDao.getAllHoldings(),
        repository.snapshotFlow,
        repository.settingsFlow
    ) { holdings, snapshot, settings ->
        val uiHoldings = holdings.map { entity ->
            val itemSnapshot = snapshot?.items?.find {
                it.symbol.equals(entity.symbol, ignoreCase = true)
            }
            HoldingUiItem(entity = entity, snapshotItem = itemSnapshot)
        }
        Triple(uiHoldings, snapshot, settings)
    }

    private val secondaryStateFlow = combine(
        _selectedHorizon,
        _isSyncing,
        _connectedWatchName,
        _quotePreview
    ) { horizon, isSyncing, watchName, quotePreview ->
        Tuple4(horizon, isSyncing, watchName, quotePreview)
    }

    val uiState: StateFlow<PortfolioUiState> = combine(
        baseDataFlow,
        secondaryStateFlow
    ) { (holdings, snapshot, settings), (horizon, isSyncing, watchName, quotePreview) ->
        PortfolioUiState(
            snapshot = snapshot,
            holdings = holdings,
            settings = settings,
            selectedHorizon = horizon,
            isSyncing = isSyncing,
            connectedWatchName = watchName,
            quotePreview = quotePreview
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = PortfolioUiState()
    )

    init {
        refreshConnectedWatch()
    }

    fun selectHorizon(horizon: String) {
        _selectedHorizon.value = horizon
    }

    fun clearQuotePreview() {
        _quotePreview.value = null
    }

    fun verifyTickerQuote(symbol: String) {
        val cleanSymbol = symbol.trim().uppercase(Locale.US)
        if (cleanSymbol.isBlank()) return

        viewModelScope.launch {
            _quotePreview.value = QuotePreviewState(symbol = cleanSymbol, isLoading = true)
            val result = remoteDataSource.getQuote(cleanSymbol)
            result.onSuccess { quote ->
                _quotePreview.value = QuotePreviewState(
                    symbol = cleanSymbol,
                    price = quote.currentPrice,
                    currency = quote.currency.ifBlank { "USD" },
                    shortName = quote.shortName,
                    isLoading = false
                )
            }.onFailure { error ->
                _quotePreview.value = QuotePreviewState(
                    symbol = cleanSymbol,
                    isLoading = false,
                    errorMessage = error.message ?: "Failed to verify ticker"
                )
            }
        }
    }

    fun saveHolding(
        id: Long,
        symbol: String,
        name: String,
        shares: Double,
        costBasis: Double,
        currency: String
    ) {
        val cleanSymbol = symbol.trim().uppercase(Locale.US)
        val cleanName = if (name.isBlank()) cleanSymbol else name.trim()
        val cleanCurrency = currency.trim().uppercase(Locale.US).ifBlank { "USD" }

        viewModelScope.launch(Dispatchers.IO) {
            val entity = HoldingEntity(
                id = id,
                symbol = cleanSymbol,
                name = cleanName,
                shares = shares,
                costBasis = costBasis,
                currency = cleanCurrency
            )
            if (id == 0L) {
                holdingDao.insertHolding(entity)
            } else {
                holdingDao.updateHolding(entity)
            }
            syncNow()
        }
    }

    fun deleteHolding(entity: HoldingEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            holdingDao.deleteHolding(entity)
            syncNow()
        }
    }

    fun updateSettings(baseCurrency: String, colorConvention: String, preferredMetric: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateSettings(
                baseCurrency = baseCurrency,
                colorConvention = colorConvention,
                preferredMetric = preferredMetric
            )
            syncNow()
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            _isSyncing.value = true
            try {
                repository.triggerImmediateSync()
            } catch (_: Exception) {
            } finally {
                _isSyncing.value = false
            }
            refreshConnectedWatch()
        }
    }

    fun refreshConnectedWatch() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val nodesTask = Wearable.getNodeClient(getApplication()).connectedNodes
                val nodes = Tasks.await(nodesTask, 3, TimeUnit.SECONDS)
                val nearbyWatch = nodes.firstOrNull { it.isNearby } ?: nodes.firstOrNull()
                _connectedWatchName.value = nearbyWatch?.displayName
            } catch (_: Exception) {
                _connectedWatchName.value = null
            }
        }
    }

    private data class Tuple4<A, B, C, D>(
        val a: A,
        val b: B,
        val c: C,
        val d: D
    )
}
