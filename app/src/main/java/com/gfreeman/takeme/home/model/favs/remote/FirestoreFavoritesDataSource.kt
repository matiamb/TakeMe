package com.gfreeman.takeme.home.model.favs.remote

import android.util.Log
import com.gfreeman.takeme.home.model.favs.FavoriteRoute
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
    fun observeFavorites(uid: String): Flow<List<FavoriteRoute>> = callbackFlow {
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
                    val routes = snapshot.documents.mapNotNull { doc ->
                        doc.toObject(FirestoreFavoriteRoute::class.java)
                            ?.toDomain(doc.id)
                    }
                    hasEmitted = true
                    trySend(routes)
                }
            }

        awaitClose {
            registration.remove()
        }
    }
    suspend fun saveFavorite(uid: String, favoriteRoute: FavoriteRoute): String? = withContext(ioDispatcher){
        try {
            val documentRef = userFavoritesCollection(uid).document()
            documentRef.set(favoriteRoute.toFirestoreDto()).await()
            documentRef.id
        } catch (e: FirebaseFirestoreException){
            Log.e(TAG, "Firestore error saving favorite route", e)
            null
        } catch (e: FirebaseException){
            Log.e(TAG, "Firebase error saving favorite route", e)
            null
        }
    }
    suspend fun deleteFavorite(uid: String, routeId: String): ResultDBOperation = withContext(ioDispatcher){
        try {
            userFavoritesCollection(uid).document(routeId).delete().await()
            ResultOk
        } catch (e: FirebaseFirestoreException){
            Log.e(TAG, "Firestore error deleting favorite route", e)
            ResultError
        } catch (e: FirebaseException){
            Log.e(TAG, "Firebase error deleting favorite route", e)
            ResultError
        }
    }
    suspend fun findFavoriteById(uid: String, routeId: String): FavoriteRoute? = withContext(ioDispatcher){
        try {
            val snapshot = userFavoritesCollection(uid).document(routeId).get().await()
            if (!snapshot.exists()){
                return@withContext null
            } else {
                snapshot.toObject(FirestoreFavoriteRoute::class.java)?.toDomain(snapshot.id)
            }
        } catch (e: FirebaseFirestoreException){
            Log.e(TAG, "Firestore error finding favorite route", e)
            null
        } catch (e: FirebaseException){
            Log.e(TAG, "Firebase error finding favorite route", e)
            null
        }
    }
    private fun userFavoritesCollection(uid: String): CollectionReference {
        return firestore.collection(COLLECTION_USERS).document(uid).collection(COLLECTION_FAVORITES)
    }
}