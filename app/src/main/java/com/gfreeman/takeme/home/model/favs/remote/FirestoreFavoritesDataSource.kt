package com.gfreeman.takeme.home.model.favs.remote

import android.util.Log
import com.gfreeman.takeme.home.model.favs.FavoriteItem
import com.gfreeman.takeme.home.model.favs.ResultDBOperation
import com.gfreeman.takeme.home.model.favs.ResultError
import com.gfreeman.takeme.home.model.favs.ResultOk
import com.google.firebase.FirebaseException
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "FirestoreFavoritesDataSource"
private const val COLLECTION_USERS = "users"
private const val COLLECTION_FAVORITES = "favorites"
private const val FIELD_CREATED_AT = "createdAt"

class FirestoreFavoritesDataSource(
    private val firestore: FirebaseFirestore,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    fun observeFavorites(uid: String): Flow<List<FavoriteItem>> = callbackFlow {
        var hasEmitted = false

        val registration: ListenerRegistration = userFavoritesCollection(uid)
            .orderBy(FIELD_CREATED_AT, Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Error from Firestore favorites listener", error)
                    if (!hasEmitted) {
                        hasEmitted = true
                        trySend(emptyList())
                    }
                    return@addSnapshotListener
                }

                if (snapshot != null) {
                    val favorites = snapshot.documents.mapNotNull { doc ->
                        doc.toObject(FirestoreFavorite::class.java)
                            ?.toDomain(doc.id)
                    }
                    hasEmitted = true
                    trySend(favorites)
                }
            }

        awaitClose {
            registration.remove()
        }
    }
    suspend fun saveFavorite(uid: String, favorite: FavoriteItem): String? = withContext(ioDispatcher){
        try {
            val documentRef = userFavoritesCollection(uid).document()
            documentRef.set(favorite.toFirestoreDto()).await()
            documentRef.id
        } catch (e: FirebaseFirestoreException){
            Log.e(TAG, "Firestore error saving favorite", e)
            null
        } catch (e: FirebaseException){
            Log.e(TAG, "Firebase error saving favorite", e)
            null
        }
    }
    suspend fun deleteFavorite(uid: String, favoriteId: String): ResultDBOperation = withContext(ioDispatcher){
        try {
            userFavoritesCollection(uid).document(favoriteId).delete().await()
            ResultOk
        } catch (e: FirebaseFirestoreException){
            Log.e(TAG, "Firestore error deleting favorite", e)
            ResultError
        } catch (e: FirebaseException){
            Log.e(TAG, "Firebase error deleting favorite", e)
            ResultError
        }
    }
    suspend fun findFavoriteById(uid: String, favoriteId: String): FavoriteItem? = withContext(ioDispatcher){
        try {
            val snapshot = userFavoritesCollection(uid).document(favoriteId).get().await()
            if (!snapshot.exists()){
                return@withContext null
            } else {
                snapshot.toObject(FirestoreFavorite::class.java)?.toDomain(snapshot.id)
            }
        } catch (e: FirebaseFirestoreException){
            Log.e(TAG, "Firestore error finding favorite", e)
            null
        } catch (e: FirebaseException){
            Log.e(TAG, "Firebase error finding favorite", e)
            null
        }
    }
    private fun userFavoritesCollection(uid: String): CollectionReference {
        return firestore.collection(COLLECTION_USERS).document(uid).collection(COLLECTION_FAVORITES)
    }
}