package com.example.data.location

import com.example.core.location.EgyptLocationDataset
import com.example.data.backend.BackendError
import com.example.data.backend.BackendResult
import com.example.data.remote.dto.CityDto
import com.example.data.remote.dto.DistrictDto
import com.example.data.remote.dto.GovernorateDto
import com.example.data.remote.dto.LocationDto
import com.example.data.remote.firebase.FirestoreCollections
import com.example.data.remote.firebase.FirestoreErrorMapper
import com.example.data.remote.mappers.EntityMappers
import com.example.models.City
import com.example.models.District
import com.example.models.Governorate
import com.example.models.Location
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Production Cloud Firestore implementation of LocationRepository.
 * Gracefully falls back to EgyptLocationDataset on empty or offline conditions.
 */
class FirestoreLocationRepository(
    private val firestoreProvider: () -> FirebaseFirestore? = {
        com.example.data.remote.firebase.FirestoreDatabaseProvider.getInstanceOrNull()
    }
) : LocationRepository {

    override fun getGovernorates(): Flow<List<Governorate>> = callbackFlow {
        val fs = firestoreProvider()
        if (fs == null) {
            trySend(EgyptLocationDataset.GOVERNORATES)
            awaitClose { }
            return@callbackFlow
        }
        val listener = fs.collection(FirestoreCollections.GOVERNORATES)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(EgyptLocationDataset.GOVERNORATES)
                    return@addSnapshotListener
                }
                if (snapshot != null && !snapshot.isEmpty) {
                    val list = snapshot.documents.mapNotNull { doc ->
                        doc.toObject(GovernorateDto::class.java)?.let { EntityMappers.toDomain(it) }
                    }
                    trySend(if (list.isNotEmpty()) list else EgyptLocationDataset.GOVERNORATES)
                } else {
                    trySend(EgyptLocationDataset.GOVERNORATES)
                }
            }
        awaitClose { listener.remove() }
    }

    override suspend fun getGovernorate(id: String): BackendResult<Governorate> {
        val fs = firestoreProvider() ?: return MockLocationRepository().getGovernorate(id)
        return try {
            val doc = fs.collection(FirestoreCollections.GOVERNORATES).document(id).get().await()
            val dto = doc.toObject(GovernorateDto::class.java)
            if (dto != null) {
                BackendResult.Success(EntityMappers.toDomain(dto))
            } else {
                val fallback = EgyptLocationDataset.getGovernorate(id)
                if (fallback != null) BackendResult.Success(fallback)
                else BackendResult.Error(BackendError.NotFound("Governorate", id))
            }
        } catch (e: Exception) {
            val fallback = EgyptLocationDataset.getGovernorate(id)
            if (fallback != null) BackendResult.Success(fallback)
            else BackendResult.Error(FirestoreErrorMapper.mapException(e, "governorates", id))
        }
    }

    override fun getCities(governorateId: String): Flow<List<City>> = callbackFlow {
        val fs = firestoreProvider()
        if (fs == null) {
            trySend(EgyptLocationDataset.getCitiesByGovernorate(governorateId))
            awaitClose { }
            return@callbackFlow
        }
        val listener = fs.collection(FirestoreCollections.CITIES)
            .whereEqualTo("governorateId", governorateId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(EgyptLocationDataset.getCitiesByGovernorate(governorateId))
                    return@addSnapshotListener
                }
                if (snapshot != null && !snapshot.isEmpty) {
                    val list = snapshot.documents.mapNotNull { doc ->
                        doc.toObject(CityDto::class.java)?.let { EntityMappers.toDomain(it) }
                    }
                    trySend(if (list.isNotEmpty()) list else EgyptLocationDataset.getCitiesByGovernorate(governorateId))
                } else {
                    trySend(EgyptLocationDataset.getCitiesByGovernorate(governorateId))
                }
            }
        awaitClose { listener.remove() }
    }

    override suspend fun getCity(id: String): BackendResult<City> {
        val fs = firestoreProvider() ?: return MockLocationRepository().getCity(id)
        return try {
            val doc = fs.collection(FirestoreCollections.CITIES).document(id).get().await()
            val dto = doc.toObject(CityDto::class.java)
            if (dto != null) {
                BackendResult.Success(EntityMappers.toDomain(dto))
            } else {
                val fallback = EgyptLocationDataset.getCity(id)
                if (fallback != null) BackendResult.Success(fallback)
                else BackendResult.Error(BackendError.NotFound("City", id))
            }
        } catch (e: Exception) {
            val fallback = EgyptLocationDataset.getCity(id)
            if (fallback != null) BackendResult.Success(fallback)
            else BackendResult.Error(FirestoreErrorMapper.mapException(e, "cities", id))
        }
    }

    override fun getDistricts(cityId: String): Flow<List<District>> = callbackFlow {
        val fs = firestoreProvider()
        if (fs == null) {
            trySend(EgyptLocationDataset.getDistrictsByCity(cityId))
            awaitClose { }
            return@callbackFlow
        }
        val listener = fs.collection(FirestoreCollections.DISTRICTS)
            .whereEqualTo("cityId", cityId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(EgyptLocationDataset.getDistrictsByCity(cityId))
                    return@addSnapshotListener
                }
                if (snapshot != null && !snapshot.isEmpty) {
                    val list = snapshot.documents.mapNotNull { doc ->
                        doc.toObject(DistrictDto::class.java)?.let { EntityMappers.toDomain(it) }
                    }
                    trySend(if (list.isNotEmpty()) list else EgyptLocationDataset.getDistrictsByCity(cityId))
                } else {
                    trySend(EgyptLocationDataset.getDistrictsByCity(cityId))
                }
            }
        awaitClose { listener.remove() }
    }

    override suspend fun resolveLocation(locationId: String): BackendResult<Location> {
        val fs = firestoreProvider() ?: return MockLocationRepository().resolveLocation(locationId)
        return try {
            val doc = fs.collection(FirestoreCollections.LOCATIONS).document(locationId).get().await()
            val dto = doc.toObject(LocationDto::class.java)
            if (dto != null) {
                BackendResult.Success(EntityMappers.toDomain(dto))
            } else {
                BackendResult.Error(BackendError.NotFound("Location", locationId))
            }
        } catch (e: Exception) {
            BackendResult.Error(FirestoreErrorMapper.mapException(e, "locations", locationId))
        }
    }
}
