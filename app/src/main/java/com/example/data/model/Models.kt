package com.example.data.model

import java.util.UUID

data class Owner(
    val ownerId: String = "",
    val fullName: String = "",
    val email: String = "",
    val shopName: String = "",
    val shopLocation: String = "",
    val mobileNumber: String = ""
)

data class Customer(
    val customerId: String = UUID.randomUUID().toString(),
    val fullName: String = "",
    val phone: String = "",
    val location: String = "",
    val totalDue: Double = 0.0,
    val createdAt: Long = System.currentTimeMillis()
) {
    // Convert to map for Firestore
    fun toMap(): Map<String, Any> {
        return mapOf(
            "customerId" to customerId,
            "fullName" to fullName,
            "phone" to phone,
            "location" to location,
            "totalDue" to totalDue,
            "createdAt" to createdAt
        )
    }

    companion object {
        fun fromMap(map: Map<String, Any>): Customer {
            return Customer(
                customerId = map["customerId"] as? String ?: "",
                fullName = map["fullName"] as? String ?: "",
                phone = map["phone"] as? String ?: "",
                location = map["location"] as? String ?: "",
                totalDue = (map["totalDue"] as? Number)?.toDouble() ?: 0.0,
                createdAt = (map["createdAt"] as? Number)?.toLong() ?: System.currentTimeMillis()
            )
        }
    }
}

data class Transaction(
    val transactionId: String = UUID.randomUUID().toString(),
    val customerId: String = "",
    val type: String = "due", // "due" or "payment"
    val amount: Double = 0.0,
    val note: String = "",
    val dateTime: Long = System.currentTimeMillis(),
    val createdBy: String = ""
) {
    fun toMap(): Map<String, Any> {
        return mapOf(
            "transactionId" to transactionId,
            "customerId" to customerId,
            "type" to type,
            "amount" to amount,
            "note" to note,
            "dateTime" to dateTime,
            "createdBy" to createdBy
        )
    }

    companion object {
        fun fromMap(map: Map<String, Any>): Transaction {
            return Transaction(
                transactionId = map["transactionId"] as? String ?: "",
                customerId = map["customerId"] as? String ?: "",
                type = map["type"] as? String ?: "due",
                amount = (map["amount"] as? Number)?.toDouble() ?: 0.0,
                note = map["note"] as? String ?: "",
                dateTime = (map["dateTime"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                createdBy = map["createdBy"] as? String ?: ""
            )
        }
    }
}
