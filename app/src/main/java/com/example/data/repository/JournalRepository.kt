package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.data.model.Customer
import com.example.data.model.Owner
import com.example.data.model.Transaction
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

class JournalRepository(private val context: Context) {

    private val auth by lazy { FirebaseAuth.getInstance() }
    private val firestore by lazy { FirebaseFirestore.getInstance() }

    // local preferences for settings
    private val prefs = context.getSharedPreferences("journal_pro_prefs", Context.MODE_PRIVATE)

    // local state placeholder for full demo capability (Sandbox Mode)
    private var localOwner: Owner? = null
    private val localCustomers = mutableListOf<Customer>()
    private val localTransactions = mutableListOf<Transaction>()

    init {
        // Prepopulate sandbox with realistic customer ledger examples for visual inspection
        setupDemoData()
    }

    private fun setupDemoData() {
        val c1 = Customer(
            customerId = "cust_1",
            fullName = "Rajesh Sharma",
            phone = "+91 98765 43210",
            location = "Rampurhat Market",
            totalDue = 4500.0,
            createdAt = System.currentTimeMillis() - 86400000 * 5
        )
        val c2 = Customer(
            customerId = "cust_2",
            fullName = "Ananya Das",
            phone = "+91 87654 32109",
            location = "Suri Bus Stand",
            totalDue = 1200.0,
            createdAt = System.currentTimeMillis() - 86400000 * 3
        )
        val c3 = Customer(
            customerId = "cust_3",
            fullName = "Vikram Singh",
            phone = "+91 76543 21098",
            location = "Birbhum Chowk",
            totalDue = -500.0, // Payment advance (credit)
            createdAt = System.currentTimeMillis() - 86400000 * 1
        )
        localCustomers.addAll(listOf(c1, c2, c3))

        // c1 transactions
        localTransactions.addAll(listOf(
            Transaction(
                transactionId = "tx_1",
                customerId = "cust_1",
                type = "due",
                amount = 5000.0,
                note = "Groceries supply bulk order",
                dateTime = System.currentTimeMillis() - 86400000 * 5,
                createdBy = "demo_owner"
            ),
            Transaction(
                transactionId = "tx_2",
                customerId = "cust_1",
                type = "payment",
                amount = 500.0,
                note = "Partial payment cash",
                dateTime = System.currentTimeMillis() - 86400000 * 2,
                createdBy = "demo_owner"
            )
        ))

        // c2 transactions
        localTransactions.add(
            Transaction(
                transactionId = "tx_3",
                customerId = "cust_2",
                type = "due",
                amount = 1200.0,
                note = "Rice bags & spices",
                dateTime = System.currentTimeMillis() - 86400000 * 3,
                createdBy = "demo_owner"
            )
        )

        // c3 transactions
        localTransactions.add(
            Transaction(
                transactionId = "tx_4",
                customerId = "cust_3",
                type = "payment",
                amount = 500.0,
                note = "Advance booking deposit",
                dateTime = System.currentTimeMillis() - 86400000 * 1,
                createdBy = "demo_owner"
            )
        )
    }

    // --- Authentication ---

    suspend fun login(email: String, password: String, isDemo: Boolean): Owner {
        if (isDemo) {
            localOwner = Owner(
                ownerId = "demo_owner",
                fullName = "Abhijit Mandal",
                email = email.ifEmpty { "imm.abhijit@gmail.com" },
                shopName = "Mandal Grocers",
                shopLocation = "Rampurhat, Birbhum, WB",
                mobileNumber = "+91 94321 09876"
            )
            prefs.edit().putBoolean("is_logged_in", true).putString("logged_owner_id", "demo_owner").apply()
            return localOwner!!
        }

        val result = auth.signInWithEmailAndPassword(email, password).await()
        val userId = result.user?.uid ?: throw Exception("Auth failed: empty profile")
        
        // Fetch owner details from Firestore
        val documentSnapshot = firestore.collection("owners").document(userId).get().await()
        val owner = documentSnapshot.toObject(Owner::class.java) 
            ?: Owner(ownerId = userId, fullName = "Owner", email = email)
        
        prefs.edit().putBoolean("is_logged_in", true).putString("logged_owner_id", userId).apply()
        return owner
    }

    suspend fun register(
        fullName: String,
        email: String,
        shopName: String,
        shopLocation: String,
        mobileNumber: String,
        password: String,
        isDemo: Boolean
    ): Owner {
        if (isDemo) {
            localOwner = Owner(
                ownerId = "demo_owner",
                fullName = fullName,
                email = email,
                shopName = shopName,
                shopLocation = shopLocation,
                mobileNumber = mobileNumber
            )
            prefs.edit().putBoolean("is_logged_in", true).putString("logged_owner_id", "demo_owner").apply()
            return localOwner!!
        }

        // Real Firebase register
        val result = auth.createUserWithEmailAndPassword(email, password).await()
        val userId = result.user?.uid ?: throw Exception("Auth registration returned no user")

        val owner = Owner(
            ownerId = userId,
            fullName = fullName,
            email = email,
            shopName = shopName,
            shopLocation = shopLocation,
            mobileNumber = mobileNumber
        )

        // Save to Firestore
        firestore.collection("owners").document(userId).set(owner).await()
        
        prefs.edit().putBoolean("is_logged_in", true).putString("logged_owner_id", userId).apply()
        return owner
    }

    fun isUserLoggedIn(): Boolean {
        return prefs.getBoolean("is_logged_in", false) && (auth.currentUser != null || prefs.getString("logged_owner_id", "") == "demo_owner")
    }

    fun getLoggedOwnerId(): String {
        return prefs.getString("logged_owner_id", "") ?: ""
    }

    fun logout() {
        auth.signOut()
        prefs.edit().putBoolean("is_logged_in", false).putString("logged_owner_id", "").apply()
    }

    suspend fun fetchCurrentOwner(isDemo: Boolean): Owner? {
        val ownerId = getLoggedOwnerId()
        if (ownerId.isEmpty()) return null
        
        if (isDemo || ownerId == "demo_owner") {
            if (localOwner == null) {
                localOwner = Owner(
                    ownerId = "demo_owner",
                    fullName = "Abhijit Mandal",
                    email = "imm.abhijit@gmail.com",
                    shopName = prefs.getString("shop_name", "Mandal Grocers") ?: "Mandal Grocers",
                    shopLocation = prefs.getString("shop_location", "Rampurhat, Birbhum, WB") ?: "Rampurhat, Birbhum, WB",
                    mobileNumber = "+91 94321 09876"
                )
            }
            return localOwner
        }

        return try {
            val doc = firestore.collection("owners").document(ownerId).get().await()
            val fetched = doc.toObject(Owner::class.java)
            if (fetched != null) {
                // Keep local prefs in sync
                prefs.edit()
                    .putString("shop_name", fetched.shopName)
                    .putString("shop_location", fetched.shopLocation)
                    .apply()
            }
            fetched
        } catch (e: Exception) {
            Log.e("JournalRepo", "Error fetching owner", e)
            null
        }
    }

    suspend fun updateOwnerSettings(shopName: String, shopLocation: String, isDemo: Boolean) {
        val ownerId = getLoggedOwnerId()
        if (ownerId.isEmpty()) return

        // Save local configs
        prefs.edit()
            .putString("shop_name", shopName)
            .putString("shop_location", shopLocation)
            .apply()

        if (isDemo || ownerId == "demo_owner") {
            localOwner = localOwner?.copy(shopName = shopName, shopLocation = shopLocation)
            return
        }

        try {
            firestore.collection("owners").document(ownerId).update(
                mapOf(
                    "shopName" to shopName,
                    "shopLocation" to shopLocation
                )
            ).await()
        } catch (e: Exception) {
            Log.e("JournalRepo", "Failed to upload settings update", e)
        }
    }

    // --- Customers ---

    fun getCustomersFlow(isDemo: Boolean): Flow<List<Customer>> = callbackFlow {
        val ownerId = getLoggedOwnerId()
        if (ownerId.isEmpty()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        if (isDemo || ownerId == "demo_owner") {
            // Demo real-time simulation
            trySend(localCustomers.sortedByDescending { it.createdAt })
            
            // Periodically keep sending in a standard dynamic state response
            // No listener needed for local memory as updates are posted manually
            awaitClose { }
        } else {
            // Stream Firestore updates in real-time with offline support
            val query = firestore.collection("owners")
                .document(ownerId)
                .collection("customers")
                .orderBy("createdAt", Query.Direction.DESCENDING)

            val subscription = query.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e("JournalRepo", "Snapshot err", error)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val customersList = snapshot.documents.mapNotNull { doc ->
                        doc.data?.let { Customer.fromMap(it) }
                    }
                    trySend(customersList)
                }
            }
            awaitClose { subscription.remove() }
        }
    }

    suspend fun addCustomer(fullName: String, phone: String, location: String, isDemo: Boolean): Customer {
        val ownerId = getLoggedOwnerId()
        if (ownerId.isEmpty()) throw Exception("Not logged in")

        val newCustomer = Customer(
            customerId = UUID.randomUUID().toString(),
            fullName = fullName,
            phone = phone,
            location = location,
            totalDue = 0.0,
            createdAt = System.currentTimeMillis()
        )

        if (isDemo || ownerId == "demo_owner") {
            localCustomers.add(newCustomer)
            return newCustomer
        }

        // Save directly inside Firestore owners document hierarchy as a sub-collection
        firestore.collection("owners")
            .document(ownerId)
            .collection("customers")
            .document(newCustomer.customerId)
            .set(newCustomer.toMap())
            .await()

        return newCustomer
    }

    // --- Transactions ---

    fun getTransactionsFlow(customerId: String, isDemo: Boolean): Flow<List<Transaction>> = callbackFlow {
        val ownerId = getLoggedOwnerId()
        if (ownerId.isEmpty()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        if (isDemo || ownerId == "demo_owner") {
            val txList = localTransactions.filter { it.customerId == customerId }
                .sortedByDescending { it.dateTime }
            trySend(txList)
            awaitClose { }
        } else {
            val query = firestore.collection("owners")
                .document(ownerId)
                .collection("customers")
                .document(customerId)
                .collection("transactions")
                .orderBy("dateTime", Query.Direction.DESCENDING)

            val subscription = query.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e("JournalRepo", "Transactions Snapshot err", error)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val list = snapshot.documents.mapNotNull { doc ->
                        doc.data?.let { Transaction.fromMap(it) }
                    }
                    trySend(list)
                }
            }
            awaitClose { subscription.remove() }
        }
    }

    suspend fun addTransaction(
        customerId: String,
        type: String, // "due" or "payment"
        amount: Double,
        note: String,
        isDemo: Boolean
    ): Transaction {
        val ownerId = getLoggedOwnerId()
        if (ownerId.isEmpty()) throw Exception("Not logged in")

        val newTx = Transaction(
            transactionId = UUID.randomUUID().toString(),
            customerId = customerId,
            type = type,
            amount = amount,
            note = note,
            dateTime = System.currentTimeMillis(),
            createdBy = ownerId
        )

        // Calculate delta for customer totalDue
        // If type is "due", due amount increases (+), if "payment", due decreases (-)
        val delta = if (type == "due") amount else -amount

        if (isDemo || ownerId == "demo_owner") {
            // Update local memory cache
            val index = localCustomers.indexOfFirst { it.customerId == customerId }
            if (index != -index) {
                val updated = localCustomers[index].copy(
                    totalDue = localCustomers[index].totalDue + delta
                )
                localCustomers[index] = updated
            }
            localTransactions.add(newTx)
            return newTx
        }

        // Firestore batch transaction updating to keep calculations robustly locked
        val batch = firestore.batch()
        
        val ownerDocRef = firestore.collection("owners").document(ownerId)
        val customerDocRef = ownerDocRef.collection("customers").document(customerId)
        val txDocRef = customerDocRef.collection("transactions").document(newTx.transactionId)

        // Write the transaction
        batch.set(txDocRef, newTx.toMap())

        // Fetch customer and update balance field
        val snapshot = customerDocRef.get().await()
        val currentDue = (snapshot.get("totalDue") as? Number)?.toDouble() ?: 0.0
        val nextDue = currentDue + delta

        batch.update(customerDocRef, "totalDue", nextDue)
        batch.commit().await()

        return newTx
    }

    // --- Shared Preferences Utility getters/setters ---

    fun getCurrencySymbol(): String {
        return prefs.getString("currency_symbol", "₹") ?: "₹"
    }

    fun saveCurrencySymbol(symbol: String) {
        prefs.edit().putString("currency_symbol", symbol).apply()
    }

    fun isDarkTheme(): Boolean {
        return prefs.getBoolean("dark_theme", false)
    }

    fun saveDarkTheme(enabled: Boolean) {
        prefs.edit().putBoolean("dark_theme", enabled).apply()
    }
}
