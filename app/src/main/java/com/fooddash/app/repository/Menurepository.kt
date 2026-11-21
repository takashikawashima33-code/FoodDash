package com.fooddash.app.repository

import android.util.Log
import com.fooddash.app.model.Category
import com.fooddash.app.model.MenuItem
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

private const val TAG = "FoodDashDebug"

class MenuRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    private val menuCollection = firestore.collection("menuItems")
    private val categoryCollection = firestore.collection("categories")

    // --- LANDING FEED METHODS (Logged-out friendly) ---

    suspend fun getLandingFeedItems(limit: Long = 8): List<MenuItem> {
        return try {
            val snapshot = menuCollection
                .get()
                .await()

            snapshot.documents
                .mapNotNull { doc ->
                    doc.toObject(MenuItem::class.java)?.copy(id = doc.id)
                }
                .sortedBy { it.sortOrder }
                .take(limit.toInt())
        } catch (e: Exception) {
            Log.e(TAG, "getLandingFeedItems() error: ${e.message}", e)
            emptyList()
        }
    }

    suspend fun getLandingItemById(id: String): MenuItem? {
        return try {
            val doc = menuCollection.document(id).get().await()
            doc.toObject(MenuItem::class.java)?.copy(id = doc.id)
        } catch (e: Exception) {
            Log.e(TAG, "getLandingItemById() error: ${e.message}", e)
            null
        }
    }

    suspend fun getLandingPreviewItems(limit: Long = 6): List<MenuItem> {
        return try {
            val snapshot = menuCollection
                .get()
                .await()

            snapshot.documents
                .mapNotNull { doc ->
                    doc.toObject(MenuItem::class.java)?.copy(id = doc.id)
                }
                .sortedBy { it.sortOrder }
                .take(limit.toInt())
        } catch (e: Exception) {
            Log.e(TAG, "getLandingPreviewItems() error: ${e.message}", e)
            emptyList()
        }
    }

    // --- READ / OBSERVE METHODS ---

    fun observeAllItems(): Flow<List<MenuItem>> = callbackFlow {
        Log.d(TAG, "observeAllItems() -> attaching open listener to 'menuItems'")

        val firestoreListener = menuCollection
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "observeAllItems() listener ERROR: ${error.message}", error)
                    close(error)
                    return@addSnapshotListener
                }

                val items = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(MenuItem::class.java)?.copy(id = doc.id)
                }?.sortedBy { it.sortOrder } ?: emptyList()

                Log.d(TAG, "observeAllItems() -> EMITTING items (${items.size})")
                trySend(items)
            }

        awaitClose {
            Log.d(TAG, "observeAllItems() -> removing listener")
            firestoreListener.remove()
        }
    }

    fun observeVisibleItems(): Flow<List<MenuItem>> = callbackFlow {
        Log.d(TAG, "observeVisibleItems() -> attaching open listener to 'menuItems'")

        val firestoreListener = menuCollection
            .whereEqualTo("available", true)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "observeVisibleItems() listener ERROR: ${error.message}", error)
                    close(error)
                    return@addSnapshotListener
                }

                val items = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(MenuItem::class.java)?.copy(id = doc.id)
                }?.sortedBy { it.sortOrder } ?: emptyList()

                Log.d(TAG, "observeVisibleItems() -> EMITTING available items (${items.size})")
                trySend(items)
            }

        awaitClose {
            Log.d(TAG, "observeVisibleItems() -> removing listener")
            firestoreListener.remove()
        }
    }

    fun observeCategories(): Flow<List<Category>> = callbackFlow {
        Log.d(TAG, "observeCategories() -> attaching listener")

        val firestoreListener = categoryCollection
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "observeCategories() listener ERROR: ${error.message}", error)
                    close(error)
                    return@addSnapshotListener
                }

                val categories = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(Category::class.java)?.copy(id = doc.id)
                }?.sortedBy { it.sortOrder } ?: emptyList()

                Log.d(TAG, "observeCategories() -> EMITTING categories (${categories.size})")
                trySend(categories)
            }

        awaitClose {
            Log.d(TAG, "observeCategories() -> removing listener")
            firestoreListener.remove()
        }
    }

    suspend fun getMenuItems(): Result<List<MenuItem>> {
        return try {
            val snapshot = menuCollection.get().await()
            val items = snapshot.documents.mapNotNull { doc ->
                doc.toObject(MenuItem::class.java)?.copy(id = doc.id)
            }.sortedBy { it.sortOrder }
            Result.success(items)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getMenuItemsFromServer(): Result<List<MenuItem>> {
        return try {
            val snapshot = menuCollection.get(Source.SERVER).await()
            val items = snapshot.documents.mapNotNull { doc ->
                doc.toObject(MenuItem::class.java)?.copy(id = doc.id)
            }.sortedBy { it.sortOrder }
            Result.success(items)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getMenuItemById(id: String): MenuItem? {
        return try {
            val doc = menuCollection.document(id).get().await()
            doc.toObject(MenuItem::class.java)?.copy(id = doc.id)
        } catch (e: Exception) {
            null
        }
    }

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
    }

    suspend fun updateAvailability(itemId: String, available: Boolean): Result<Unit> = runCatching {
        menuCollection.document(itemId).update(
            mapOf(
                "available" to available,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun updateSoldOutStatus(itemId: String, soldOut: Boolean): Result<Unit> = runCatching {
        val newStock = if (soldOut) 0 else 1
        menuCollection.document(itemId).update(
            mapOf(
                "soldOut"           to soldOut,
                "stock"             to newStock,
                "servingsAvailable" to newStock,
                "updatedAt"         to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun updateBulkAvailability(available: Boolean): Result<Unit> = runCatching {
        val snapshot = menuCollection.get().await()
        val batch = firestore.batch()
        for (doc in snapshot.documents) {
            batch.update(
                doc.reference,
                mapOf(
                    "available" to available,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.commit().await()
    }

    suspend fun deleteMenuItem(itemId: String): Result<Unit> = runCatching {
        menuCollection.document(itemId).delete().await()
    }

    // --- CATEGORY METHODS ---

    suspend fun addCategory(categoryName: String): Result<Unit> = runCatching {
        val docRef = categoryCollection.document()
        val category = Category(
            id = docRef.id,
            name = categoryName.trim(),
            sortOrder = 0,
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )
        docRef.set(category).await()
    }

    suspend fun updateCategory(category: Category): Result<Unit> = runCatching {
        categoryCollection.document(category.id).update(
            mapOf(
                "name"      to category.name,
                "sortOrder" to category.sortOrder,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun deleteCategory(categoryId: String): Result<Unit> = runCatching {
        categoryCollection.document(categoryId).delete().await()
    }

    suspend fun getItemsForCategory(categoryName: String): List<MenuItem> {
        val snapshot = menuCollection.whereEqualTo("category", categoryName).get().await()
        return snapshot.documents.mapNotNull { it.toObject(MenuItem::class.java)?.copy(id = it.id) }
            .sortedBy { it.sortOrder }
    }

    suspend fun reorderItems(item1: MenuItem, item2: MenuItem): Result<Unit> = runCatching {
        val batch = firestore.batch()
        batch.update(menuCollection.document(item1.id), "sortOrder", item2.sortOrder)
        batch.update(menuCollection.document(item2.id), "sortOrder", item1.sortOrder)
        batch.commit().await()
    }
}