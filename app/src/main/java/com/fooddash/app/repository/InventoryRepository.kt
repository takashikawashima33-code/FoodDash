package com.fooddash.app.repository

import com.fooddash.app.model.Ingredient
import com.fooddash.app.model.InventoryLog
import com.fooddash.app.model.MenuItem
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class InventoryRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    private val ingredientsCollection = db.collection("ingredients")
    private val logsCollection = db.collection("inventoryLogs")
    private val menuItemsCollection = db.collection("menuItems")

    fun observeIngredients(): Flow<List<Ingredient>> = callbackFlow {
        var firestoreListener: ListenerRegistration? = null

        val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            val user = firebaseAuth.currentUser
            firestoreListener?.remove()

            if (user != null) {
                firestoreListener = ingredientsCollection
                    .orderBy("name", Query.Direction.ASCENDING)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            close(error)
                            return@addSnapshotListener
                        }
                        val items = snapshot?.documents?.mapNotNull { doc ->
                            doc.toObject(Ingredient::class.java)?.copy(id = doc.id)
                        } ?: emptyList()
                        trySend(items)
                    }
            } else {
                trySend(emptyList())
            }
        }

        auth.addAuthStateListener(authListener)

        awaitClose {
            auth.removeAuthStateListener(authListener)
            firestoreListener?.remove()
        }
    }

    fun observeInventoryLogs(ingredientIdFilter: String? = null): Flow<List<InventoryLog>> = callbackFlow {
        var firestoreListener: ListenerRegistration? = null

        val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            val user = firebaseAuth.currentUser
            firestoreListener?.remove()

            if (user != null) {
                var query: Query = logsCollection.orderBy("timestamp", Query.Direction.DESCENDING)
                if (!ingredientIdFilter.isNullOrBlank()) {
                    query = query.whereEqualTo("ingredientId", ingredientIdFilter)
                }

                firestoreListener = query.addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        close(error)
                        return@addSnapshotListener
                    }
                    val logs = snapshot?.documents?.mapNotNull { doc ->
                        doc.toObject(InventoryLog::class.java)?.copy(id = doc.id)
                    } ?: emptyList()
                    trySend(logs)
                }
            } else {
                trySend(emptyList())
            }
        }

        auth.addAuthStateListener(authListener)

        awaitClose {
            auth.removeAuthStateListener(authListener)
            firestoreListener?.remove()
        }
    }

    suspend fun getMenuItemsWithIngredients(): List<MenuItem> {
        val snapshot = menuItemsCollection.get().await()
        return snapshot.documents.mapNotNull { doc ->
            doc.toObject(MenuItem::class.java)?.copy(id = doc.id)
        }
    }

    suspend fun deductIngredients(menuItemId: String): Result<Unit> = runCatching {
        val now = Timestamp.now()
        val performer = auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
            ?: auth.currentUser?.email
            ?: auth.currentUser?.uid
            ?: "Admin"

        // Fetch menu item document directly to safely parse ingredients map
        val menuDoc = menuItemsCollection.document(menuItemId).get().await()
        if (!menuDoc.exists()) {
            throw IllegalStateException("Menu item not found.")
        }

        val menuItemName = menuDoc.getString("name") ?: "Dish"

        // Safely map Firestore raw map entries to Map<String, Double>
        val rawMap = menuDoc.get("ingredients") as? Map<*, *> ?: emptyMap<Any, Any>()
        val recipeIngredients = rawMap.entries.associate {
            (it.key?.toString() ?: "") to ((it.value as? Number)?.toDouble() ?: 0.0)
        }.filterKeys { it.isNotBlank() }

        if (recipeIngredients.isEmpty()) {
            throw IllegalArgumentException("No ingredients configured for $menuItemName.")
        }

        // Fetch all ingredients to map by name
        val ingredientsSnapshot = ingredientsCollection.get().await()
        val ingredientDocsByName = ingredientsSnapshot.documents.associateBy {
            it.getString("name") ?: ""
        }

        db.runTransaction { transaction ->
            val updates = mutableListOf<Pair<com.google.firebase.firestore.DocumentReference, Double>>()
            val logsToCreate = mutableListOf<InventoryLog>()

            for ((ingredientName, requiredAmount) in recipeIngredients) {
                val ingredientDoc = ingredientDocsByName[ingredientName]
                    ?: throw IllegalStateException("Not enough stock for $ingredientName")

                val currentIngredient = ingredientDoc.toObject(Ingredient::class.java)
                    ?: throw IllegalStateException("Ingredient data invalid for $ingredientName")

                val newStock = currentIngredient.stockQuantity - requiredAmount

                if (newStock < 0) {
                    throw IllegalArgumentException("Not enough stock for $ingredientName")
                }

                val logRef = logsCollection.document()
                val log = InventoryLog(
                    id = logRef.id,
                    ingredientId = currentIngredient.id,
                    ingredientName = currentIngredient.name,
                    type = "usage",
                    changeAmount = -requiredAmount,
                    quantityBefore = currentIngredient.stockQuantity,
                    quantityAfter = newStock,
                    reason = "Recipe preparation: $menuItemName",
                    performedBy = performer,
                    timestamp = now
                )

                updates.add(ingredientDoc.reference to newStock)
                logsToCreate.add(log)
            }

            // Apply all updates and log entries atomically
            for ((docRef, newStock) in updates) {
                transaction.update(docRef, mapOf("stockQuantity" to newStock, "updatedAt" to now))
            }
            for (log in logsToCreate) {
                val logRef = logsCollection.document(log.id)
                transaction.set(logRef, log)
            }
        }.await()
    }

    suspend fun addIngredient(ingredient: Ingredient): Result<Unit> = runCatching {
        val now = Timestamp.now()
        val docRef = ingredientsCollection.document()
        val logRef = logsCollection.document()

        val performer = auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
            ?: auth.currentUser?.email
            ?: auth.currentUser?.uid
            ?: "Admin"

        val newIngredient = ingredient.copy(
            id = docRef.id,
            createdAt = now,
            updatedAt = now
        )

        val log = InventoryLog(
            id = logRef.id,
            ingredientId = docRef.id,
            ingredientName = ingredient.name,
            type = "edit",
            changeAmount = ingredient.stockQuantity,
            quantityBefore = 0.0,
            quantityAfter = ingredient.stockQuantity,
            reason = "Initial ingredient creation",
            performedBy = performer,
            timestamp = now
        )

        db.runTransaction { transaction ->
            transaction.set(docRef, newIngredient)
            transaction.set(logRef, log)
        }.await()
    }

    suspend fun updateIngredient(ingredient: Ingredient, reason: String): Result<Unit> = runCatching {
        val now = Timestamp.now()
        val docRef = ingredientsCollection.document(ingredient.id)
        val logRef = logsCollection.document()

        val performer = auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
            ?: auth.currentUser?.email
            ?: auth.currentUser?.uid
            ?: "Admin"

        db.runTransaction { transaction ->
            val snapshot = transaction.get(docRef)
            val current = snapshot.toObject(Ingredient::class.java)
                ?: throw IllegalStateException("Ingredient with ID ${ingredient.id} not found.")

            val updatedIngredient = ingredient.copy(
                createdAt = current.createdAt ?: now,
                updatedAt = now
            )

            val log = InventoryLog(
                id = logRef.id,
                ingredientId = ingredient.id,
                ingredientName = ingredient.name,
                type = "edit",
                changeAmount = ingredient.stockQuantity - current.stockQuantity,
                quantityBefore = current.stockQuantity,
                quantityAfter = ingredient.stockQuantity,
                reason = reason.ifBlank { "Ingredient details updated" },
                performedBy = performer,
                timestamp = now
            )

            transaction.set(docRef, updatedIngredient)
            transaction.set(logRef, log)
        }.await()
    }

    suspend fun deleteIngredient(ingredientId: String): Result<Unit> = runCatching {
        ingredientsCollection.document(ingredientId).delete().await()
    }

    suspend fun restockIngredient(
        ingredientId: String,
        amount: Double,
        note: String
    ): Result<Unit> = runCatching {
        require(amount > 0) { "Restock amount must be greater than zero." }
        val now = Timestamp.now()
        val docRef = ingredientsCollection.document(ingredientId)
        val logRef = logsCollection.document()

        val performer = auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
            ?: auth.currentUser?.email
            ?: auth.currentUser?.uid
            ?: "Admin"

        db.runTransaction { transaction ->
            val snapshot = transaction.get(docRef)
            val current = snapshot.toObject(Ingredient::class.java)
                ?: throw IllegalStateException("Ingredient not found.")

            val newQuantity = current.stockQuantity + amount
            val log = InventoryLog(
                id = logRef.id,
                ingredientId = ingredientId,
                ingredientName = current.name,
                type = "restock",
                changeAmount = amount,
                quantityBefore = current.stockQuantity,
                quantityAfter = newQuantity,
                reason = note.ifBlank { "Restock added" },
                performedBy = performer,
                timestamp = now
            )

            transaction.update(docRef, mapOf("stockQuantity" to newQuantity, "updatedAt" to now))
            transaction.set(logRef, log)
        }.await()
    }

    suspend fun recordUsage(
        ingredientId: String,
        amount: Double,
        note: String
    ): Result<Unit> = runCatching {
        require(amount > 0) { "Usage amount must be greater than zero." }
        val now = Timestamp.now()
        val docRef = ingredientsCollection.document(ingredientId)
        val logRef = logsCollection.document()

        val performer = auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
            ?: auth.currentUser?.email
            ?: auth.currentUser?.uid
            ?: "Admin"

        db.runTransaction { transaction ->
            val snapshot = transaction.get(docRef)
            val current = snapshot.toObject(Ingredient::class.java)
                ?: throw IllegalStateException("Ingredient not found.")

            if (amount > current.stockQuantity) {
                throw IllegalArgumentException("Usage amount ($amount) exceeds available stock (${current.stockQuantity}).")
            }

            val newQuantity = current.stockQuantity - amount

            val log = InventoryLog(
                id = logRef.id,
                ingredientId = ingredientId,
                ingredientName = current.name,
                type = "usage",
                changeAmount = -amount,
                quantityBefore = current.stockQuantity,
                quantityAfter = newQuantity,
                reason = note.ifBlank { "Kitchen usage" },
                performedBy = performer,
                timestamp = now
            )

            transaction.update(docRef, mapOf("stockQuantity" to newQuantity, "updatedAt" to now))
            transaction.set(logRef, log)
        }.await()
    }

    suspend fun adjustStock(
        ingredientId: String,
        newQuantity: Double,
        reason: String
    ): Result<Unit> = runCatching {
        require(reason.isNotBlank()) { "Adjustment reason is required." }
        val now = Timestamp.now()
        val docRef = ingredientsCollection.document(ingredientId)
        val logRef = logsCollection.document()

        val performer = auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
            ?: auth.currentUser?.email
            ?: auth.currentUser?.uid
            ?: "Admin"

        db.runTransaction { transaction ->
            val snapshot = transaction.get(docRef)
            val current = snapshot.toObject(Ingredient::class.java)
                ?: throw IllegalStateException("Ingredient not found.")

            val diff = newQuantity - current.stockQuantity
            val log = InventoryLog(
                id = logRef.id,
                ingredientId = ingredientId,
                ingredientName = current.name,
                type = "adjustment",
                changeAmount = diff,
                quantityBefore = current.stockQuantity,
                quantityAfter = newQuantity,
                reason = reason,
                performedBy = performer,
                timestamp = now
            )

            transaction.update(docRef, mapOf("stockQuantity" to newQuantity, "updatedAt" to now))
            transaction.set(logRef, log)
        }.await()
    }
}