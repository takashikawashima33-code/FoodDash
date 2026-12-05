package com.fooddash.app.repository

import android.util.Log
import com.fooddash.app.model.Category
import com.fooddash.app.model.MenuItem
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.Locale

class MenuRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    private val menuCollection = firestore.collection("menuItems")
    private val categoryCollection = firestore.collection("categories")

    private suspend fun logActivity(title: String, details: String, type: String) {
        try {
            val user = FirebaseAuth.getInstance().currentUser
            val performedBy = user?.displayName?.ifBlank { user.email } ?: "Admin"
            val ref = firestore.collection("activity_logs").document()
            val now = System.currentTimeMillis()
            val data = hashMapOf<String, Any?>(
                "id" to ref.id,
                "title" to title,
                "details" to details,
                "type" to type,
                "performedBy" to performedBy,
                "timestamp" to FieldValue.serverTimestamp(),
                "createdAtMillis" to now
            )
            ref.set(data).await()
        } catch (_: Exception) {}
    }

    suspend fun getAllVisibleItems(): List<MenuItem> = try {
        val snapshot = menuCollection.get().await()
        snapshot.documents.mapNotNull { doc ->
            val item = doc.toObject(MenuItem::class.java)?.copy(id = doc.id)
            if (item != null && item.available) item else null
        }.sortedBy { it.sortOrder }
    } catch (e: Exception) {
        Log.e("MenuRepository", "Error getting visible items", e)
        emptyList()
    }

    fun observeVisibleItems(): Flow<List<MenuItem>> = callbackFlow {
        val registration = menuCollection
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) {
                    Log.e("MenuRepository", "Error observing visible items", error)
                    return@addSnapshotListener
                }

                if (snapshot != null) {
                    val items = snapshot.documents.mapNotNull { doc ->
                        val item = doc.toObject(MenuItem::class.java)?.copy(id = doc.id)
                        if (item != null && item.available) item else null
                    }.sortedBy { it.sortOrder }

                    trySend(items)
                }
            }
        awaitClose { registration.remove() }
    }

    suspend fun getAllItems(): List<MenuItem> = try {
        val snapshot = menuCollection.get().await()
        snapshot.documents.mapNotNull { doc ->
            doc.toObject(MenuItem::class.java)?.copy(id = doc.id)
        }.sortedBy { it.sortOrder }
    } catch (e: Exception) {
        Log.e("MenuRepository", "Error getting all items", e)
        emptyList()
    }

    suspend fun getMenuItemsFromServer(): Result<List<MenuItem>> = runCatching {
        val snapshot = menuCollection.get(Source.SERVER).await()
        snapshot.documents.mapNotNull { doc ->
            doc.toObject(MenuItem::class.java)?.copy(id = doc.id)
        }.sortedBy { it.sortOrder }
    }

    fun observeAllItems(): Flow<List<MenuItem>> = callbackFlow {
        val registration = menuCollection
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) {
                    Log.e("MenuRepository", "Error observing all items", error)
                    return@addSnapshotListener
                }

                if (snapshot != null) {
                    val items = snapshot.documents.mapNotNull { doc ->
                        doc.toObject(MenuItem::class.java)?.copy(id = doc.id)
                    }.sortedBy { it.sortOrder }

                    trySend(items)
                }
            }
        awaitClose { registration.remove() }
    }

    suspend fun getCategories(): List<Category> = try {
        val snapshot = categoryCollection.orderBy("sortOrder", Query.Direction.ASCENDING).get().await()
        snapshot.documents.mapNotNull { doc ->
            doc.toObject(Category::class.java)?.copy(id = doc.id)
        }
    } catch (e: Exception) {
        Log.e("MenuRepository", "Error getting categories", e)
        emptyList()
    }

    fun observeCategories(): Flow<List<Category>> = callbackFlow {
        val registration = categoryCollection.orderBy("sortOrder", Query.Direction.ASCENDING)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) {
                    Log.e("MenuRepository", "Error observing categories", error)
                    return@addSnapshotListener
                }

                if (snapshot != null) {
                    val categories = snapshot.documents.mapNotNull { doc ->
                        doc.toObject(Category::class.java)?.copy(id = doc.id)
                    }
                    trySend(categories)
                }
            }
        awaitClose { registration.remove() }
    }

    suspend fun getItemById(itemId: String): MenuItem? {
        return try {
            val doc = menuCollection.document(itemId).get().await()
            doc.toObject(MenuItem::class.java)?.copy(id = doc.id)
        } catch (e: Exception) {
            null
        }
    }

    suspend fun getLandingItemById(itemId: String): MenuItem? = getItemById(itemId)

    suspend fun getLandingFeedItems(limit: Int = 10): List<MenuItem> = try {
        getAllVisibleItems().take(limit)
    } catch (_: Exception) { emptyList() }

    // --- WRITE / UPDATE / DELETE METHODS ---

    suspend fun addMenuItem(item: MenuItem): Result<Unit> = runCatching {
        val docRef = menuCollection.document()
        val data = hashMapOf<String, Any?>(
            "id"                to docRef.id,
            "name"              to item.name.trim(),
            "description"       to item.description.trim(),
            "price"             to item.price,
            "category"          to item.category,
            "imageUrl"          to item.imageUrl.trim(),
            "available"         to item.available,
            "soldOut"           to item.soldOut,
            "stock"             to item.stock,
            "servingsAvailable" to item.stock,
            "prepTimeMinutes"   to item.prepTimeMinutes,
            "featured"          to item.featured,
            "sortOrder"         to item.sortOrder,
            "rating"            to item.rating,
            "ratingCount"       to item.ratingCount,
            "createdAt"         to FieldValue.serverTimestamp(),
            "updatedAt"         to FieldValue.serverTimestamp()
        )
        docRef.set(data).await()

        val stockInfo = if (item.stock != null) " with ${item.stock} initial servings" else ""
        logActivity(
            title = "Added New Dish",
            details = "Added '${item.name.trim()}' (${item.category}) for ₱${String.format(Locale.US, "%.2f", item.price)}$stockInfo",
            type = "ADD_MENU"
        )
    }

    suspend fun updateMenuItem(item: MenuItem): Result<Unit> = runCatching {
        val docRef = menuCollection.document(item.id)
        val data = hashMapOf<String, Any?>(
            "name"              to item.name.trim(),
            "description"       to item.description.trim(),
            "price"             to item.price,
            "category"          to item.category,
            "imageUrl"          to item.imageUrl.trim(),
            "available"         to item.available,
            "soldOut"           to item.soldOut,
            "stock"             to item.stock,
            "servingsAvailable" to item.stock,
            "prepTimeMinutes"   to item.prepTimeMinutes,
            "featured"          to item.featured,
            "sortOrder"         to item.sortOrder,
            "updatedAt"         to FieldValue.serverTimestamp()
        )
        docRef.set(data, SetOptions.merge()).await()

        val stockInfo = if (item.stock != null) " — set stock to ${item.stock} servings" else ""
        logActivity(
            title = "Restocked / Updated Servings",
            details = "Updated '${item.name.trim()}' (${item.category})$stockInfo",
            type = "RESTOCK"
        )
    }

    suspend fun deleteMenuItem(itemId: String): Result<Unit> = runCatching {
        menuCollection.document(itemId).delete().await()
    }

    suspend fun updateAvailability(itemId: String, available: Boolean): Result<Unit> = runCatching {
        menuCollection.document(itemId)
            .update("available", available, "updatedAt", FieldValue.serverTimestamp())
            .await()
    }

    suspend fun updateBulkAvailability(available: Boolean): Result<Unit> = runCatching {
        val snapshot = menuCollection.get().await()
        val batch = firestore.batch()
        snapshot.documents.forEach { doc ->
            batch.update(doc.reference, "available", available, "updatedAt", FieldValue.serverTimestamp())
        }
        batch.commit().await()
    }

    suspend fun updateBulkAvailability(available: Boolean, itemIds: List<String>): Result<Unit> = runCatching {
        val batch = firestore.batch()
        itemIds.forEach { id ->
            val ref = menuCollection.document(id)
            batch.update(ref, "available", available, "updatedAt", FieldValue.serverTimestamp())
        }
        batch.commit().await()
    }

    suspend fun updateBulkAvailability(itemIds: List<String>, available: Boolean): Result<Unit> =
        updateBulkAvailability(available, itemIds)

    suspend fun updateSoldOutStatus(itemId: String, soldOut: Boolean): Result<Unit> = runCatching {
        menuCollection.document(itemId)
            .update(
                mapOf(
                    "soldOut" to soldOut,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            .await()
    }

    suspend fun addCategory(categoryName: String): Result<Unit> = runCatching {
        val docRef = categoryCollection.document()
        val data = hashMapOf(
            "id" to docRef.id,
            "name" to categoryName.trim(),
            "sortOrder" to 99,
            "createdAt" to FieldValue.serverTimestamp()
        )
        docRef.set(data).await()
    }

    suspend fun getItemsForCategory(categoryName: String): List<MenuItem> = try {
        val snapshot = menuCollection.whereEqualTo("category", categoryName).get().await()
        snapshot.documents.mapNotNull { doc ->
            doc.toObject(MenuItem::class.java)?.copy(id = doc.id)
        }
    } catch (_: Exception) { emptyList() }

    suspend fun deleteCategory(categoryId: String): Result<Unit> = runCatching {
        categoryCollection.document(categoryId).delete().await()
    }

    suspend fun reorderItems(item1: MenuItem, item2: MenuItem): Result<Unit> = runCatching {
        val batch = firestore.batch()
        val ref1 = menuCollection.document(item1.id)
        val ref2 = menuCollection.document(item2.id)
        batch.update(ref1, "sortOrder", item2.sortOrder)
        batch.update(ref2, "sortOrder", item1.sortOrder)
        batch.commit().await()
    }

    suspend fun reorderItems(items: List<MenuItem>): Result<Unit> = runCatching {
        val batch = firestore.batch()
        items.forEachIndexed { index, item ->
            val ref = menuCollection.document(item.id)
            batch.update(ref, "sortOrder", index)
        }
        batch.commit().await()
    }
}