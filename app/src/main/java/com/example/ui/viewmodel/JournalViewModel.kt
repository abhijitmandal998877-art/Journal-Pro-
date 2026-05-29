package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.Customer
import com.example.data.model.Owner
import com.example.data.model.Transaction
import com.example.data.repository.JournalRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

class JournalViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = JournalRepository(application.applicationContext)

    // Demo Mode toggle - starts as true so the app is instantly fully functional out of the box!
    // The user has a toggle to turn Sandbox / Demo Mode off to use real Firebase Auth and Firestore Database.
    private val _isDemoMode = MutableStateFlow(true)
    val isDemoMode: StateFlow<Boolean> = _isDemoMode.asStateFlow()

    // --- Authentication States ---
    private val _currentOwner = MutableStateFlow<Owner?>(null)
    val currentOwner: StateFlow<Owner?> = _currentOwner.asStateFlow()

    private val _authLoading = MutableStateFlow(false)
    val authLoading: StateFlow<Boolean> = _authLoading.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _authSuccess = MutableStateFlow(false)
    val authSuccess: StateFlow<Boolean> = _authSuccess.asStateFlow()

    // --- Customer States ---
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _rawCustomers = MutableStateFlow<List<Customer>>(emptyList())
    
    // Filtered customer list
    private val _customers = MutableStateFlow<List<Customer>>(emptyList())
    val customers: StateFlow<List<Customer>> = _customers.asStateFlow()

    private val _customerLoading = MutableStateFlow(false)
    val customerLoading: StateFlow<Boolean> = _customerLoading.asStateFlow()

    // --- Selected Customer & Transactions states ---
    private val _selectedCustomer = MutableStateFlow<Customer?>(null)
    val selectedCustomer: StateFlow<Customer?> = _selectedCustomer.asStateFlow()

    private val _selectedCustomerTransactions = MutableStateFlow<List<Transaction>>(emptyList())
    val selectedCustomerTransactions: StateFlow<List<Transaction>> = _selectedCustomerTransactions.asStateFlow()

    // --- Settings / Theme properties ---
    private val _currencySymbol = MutableStateFlow(repository.getCurrencySymbol())
    val currencySymbol: StateFlow<String> = _currencySymbol.asStateFlow()

    private val _isDarkTheme = MutableStateFlow(repository.isDarkTheme())
    val isDarkTheme: StateFlow<Boolean> = _isDarkTheme.asStateFlow()

    // --- Contact Developer Web3Forms API States ---
    private val _contactSending = MutableStateFlow(false)
    val contactSending: StateFlow<Boolean> = _contactSending.asStateFlow()

    private val _contactSuccess = MutableStateFlow(false)
    val contactSuccess: StateFlow<Boolean> = _contactSuccess.asStateFlow()

    private val _contactError = MutableStateFlow<String?>(null)
    val contactError: StateFlow<String?> = _contactError.asStateFlow()

    private val okHttpClient = OkHttpClient()

    init {
        // Auto-login checking
        if (repository.isUserLoggedIn()) {
            val isLoggedAsDemo = repository.getLoggedOwnerId() == "demo_owner"
            _isDemoMode.value = isLoggedAsDemo
            fetchOwnerProfile()
        }
        
        // Listen to Customer streams
        observeCustomers()
    }

    fun setDemoMode(enabled: Boolean) {
        _isDemoMode.value = enabled
        observeCustomers()
        fetchOwnerProfile()
    }

    private fun observeCustomers() {
        _customerLoading.value = true
        
        // Combine raw list with search query filter
        combine(_searchQuery, _isDemoMode) { query, isDemo ->
            Pair(query, isDemo)
        }.onEach { (query, isDemo) ->
            repository.getCustomersFlow(isDemo)
                .catch { err ->
                    _authError.value = "Failed to load customers: ${err.localizedMessage}"
                    _customerLoading.value = false
                }
                .collect { list ->
                    _rawCustomers.value = list
                    filterCustomers(list, query)
                    _customerLoading.value = false
                }
        }.launchIn(viewModelScope)
    }

    private fun filterCustomers(list: List<Customer>, query: String) {
        if (query.isBlank()) {
            _customers.value = list
        } else {
            _customers.value = list.filter {
                it.fullName.contains(query, ignoreCase = true) ||
                        it.phone.contains(query, ignoreCase = true) ||
                        it.location.contains(query, ignoreCase = true)
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        filterCustomers(_rawCustomers.value, query)
    }

    fun refreshCustomers() {
        observeCustomers()
    }

    private fun fetchOwnerProfile() {
        viewModelScope.launch {
            _currentOwner.value = repository.fetchCurrentOwner(_isDemoMode.value)
        }
    }

    // --- Actions ---

    fun login(email: String, password: String) {
        if (email.isBlank() || password.isBlank()) {
            _authError.value = "Email and Password cannot be empty"
            return
        }

        viewModelScope.launch {
            _authLoading.value = true
            _authError.value = null
            try {
                val owner = repository.login(email, password, _isDemoMode.value)
                _currentOwner.value = owner
                _authSuccess.value = true
                observeCustomers()
            } catch (e: Exception) {
                _authError.value = e.localizedMessage ?: "Invalid email or password credentials"
            } finally {
                _authLoading.value = false
            }
        }
    }

    fun register(
        fullName: String,
        email: String,
        shopName: String,
        shopLocation: String,
        mobileNumber: String,
        password: String,
        passwordConfirm: String
    ) {
        if (fullName.isBlank() || email.isBlank() || shopName.isBlank() || password.isBlank()) {
            _authError.value = "Please fill in all core fields"
            return
        }
        if (password != passwordConfirm) {
            _authError.value = "Passwords do not match"
            return
        }
        if (password.length < 6) {
            _authError.value = "Password must be at least 6 characters"
            return
        }

        viewModelScope.launch {
            _authLoading.value = true
            _authError.value = null
            try {
                val owner = repository.register(
                    fullName, email, shopName, shopLocation, mobileNumber, password, _isDemoMode.value
                )
                _currentOwner.value = owner
                _authSuccess.value = true
                observeCustomers()
            } catch (e: Exception) {
                _authError.value = e.localizedMessage ?: "Registration failed. Try again with a different email"
            } finally {
                _authLoading.value = false
            }
        }
    }

    fun clearAuthFlags() {
        _authError.value = null
        _authSuccess.value = false
    }

    fun logout() {
        repository.logout()
        _currentOwner.value = null
        _isDemoMode.value = true // Reset default fallback
        _selectedCustomer.value = null
        _selectedCustomerTransactions.value = emptyList()
    }

    fun addCustomer(fullName: String, phone: String, location: String, onComplete: () -> Unit) {
        if (fullName.isBlank()) {
            _authError.value = "Customer full name is required"
            return
        }

        viewModelScope.launch {
            try {
                repository.addCustomer(fullName, phone, location, _isDemoMode.value)
                onComplete()
            } catch (e: Exception) {
                _authError.value = "Failed to add customer: ${e.localizedMessage}"
            }
        }
    }

    fun loadCustomerDetails(customer: Customer) {
        _selectedCustomer.value = customer
        viewModelScope.launch {
            repository.getTransactionsFlow(customer.customerId, _isDemoMode.value)
                .catch { err ->
                    _authError.value = "Failed to retrieve transaction log: ${err.localizedMessage}"
                }
                .collect { txs ->
                    _selectedCustomerTransactions.value = txs
                    // Keep the single object synchrony updated in case balance shifts
                    val currentList = _rawCustomers.value
                    val refreshed = currentList.find { it.customerId == customer.customerId }
                    if (refreshed != null) {
                        _selectedCustomer.value = refreshed
                    }
                }
        }
    }

    fun addLedgerTransaction(type: String, amount: Double, note: String) {
        val cust = _selectedCustomer.value ?: return
        if (amount <= 0) {
            _authError.value = "Amount must be a valid positive transaction value"
            return
        }

        viewModelScope.launch {
            try {
                repository.addTransaction(cust.customerId, type, amount, note, _isDemoMode.value)
                // Reload synchrony details
                val currentList = _rawCustomers.value
                val refreshed = currentList.find { it.customerId == cust.customerId }
                if (refreshed != null) {
                    _selectedCustomer.value = refreshed
                }
            } catch (e: Exception) {
                _authError.value = "Transaction upload unsuccessful: ${e.localizedMessage}"
            }
        }
    }

    // --- Settings Updates ---

    fun updateSettings(shopName: String, shopLocation: String) {
        _currentOwner.value = _currentOwner.value?.copy(
            shopName = shopName,
            shopLocation = shopLocation
        )
        viewModelScope.launch {
            repository.updateOwnerSettings(shopName, shopLocation, _isDemoMode.value)
            fetchOwnerProfile()
        }
    }

    fun toggleTheme() {
        val current = _isDarkTheme.value
        val newState = !current
        _isDarkTheme.value = newState
        repository.saveDarkTheme(newState)
    }

    fun changeCurrency(symbol: String) {
        _currencySymbol.value = symbol
        repository.saveCurrencySymbol(symbol)
    }

    // --- Contact Developer submission via Web3Forms API ---

    fun contactDeveloper(name: String, email: String, message: String) {
        if (name.isBlank() || email.isBlank() || message.isBlank()) {
            _contactError.value = "All feedback fields are mandatory"
            return
        }

        _contactSending.value = true
        _contactSuccess.value = false
        _contactError.value = null

        viewModelScope.launch {
            val formBody = FormBody.Builder()
                .add("access_key", "1b84db46-8ff6-4b2a-84a1-65561f07545c")
                .add("name", name)
                .add("email", email)
                .add("message", message)
                .add("subject", "Feedback for Journal Pro App")
                .add("from_name", "Journal Pro Applet")
                .build()

            val request = Request.Builder()
                .url("https://api.web3forms.com/submit")
                .post(formBody)
                .build()

            try {
                okHttpClient.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        _contactSuccess.value = true
                    } else {
                        _contactError.value = "Submission unsuccessful. API returned response code: ${response.code}"
                    }
                }
            } catch (e: IOException) {
                _contactError.value = "Network failure. Check connection: ${e.localizedMessage}"
            } finally {
                _contactSending.value = false
            }
        }
    }

    fun resetContactFlags() {
        _contactSuccess.value = false
        _contactError.value = null
    }
}
