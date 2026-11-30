package com.dpa.sportpro.data.repository

import android.content.Context
import com.dpa.sportpro.data.model.Academy
import com.dpa.sportpro.data.model.AcademyCategory
import com.dpa.sportpro.data.model.UserProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.CancellationException
import com.google.firebase.firestore.FirebaseFirestoreException

class AcademyRepository(context: Context? = null) {

    private val _academiesState = MutableStateFlow<List<Academy>>(emptyList())
    private val _loadError = MutableStateFlow<String?>(null)
    private val _isLoading = MutableStateFlow(true)
    private val firestoreService = FirestoreAcademyService()

    private val academyListenerRegistration = firestoreService.listenToAcademies(
        onChange = {
            _academiesState.value = it
            _loadError.value = null
            _isLoading.value = false
        },
        onError = {
            _loadError.value = it
            _isLoading.value = false
        }
    )

    val academiesState: StateFlow<List<Academy>> = _academiesState.asStateFlow()
    val loadError: StateFlow<String?> = _loadError.asStateFlow()
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    val academies: List<Academy>
        get() = _academiesState.value

    fun replaceAll(academies: List<Academy>) {
        _academiesState.value = academies
    }

    suspend fun refreshFromServer() {
        _isLoading.value = true
        _loadError.value = null
        try {
            _academiesState.value = firestoreService.fetchAcademiesFromServer()
            _isLoading.value = false
        } catch (error: CancellationException) {
            _isLoading.value = false
            throw error
        } catch (error: FirebaseFirestoreException) {
            _isLoading.value = false
            _loadError.value =
                "No se pudieron consultar los clubes de Firebase: ${error.message}"
        } catch (error: IllegalStateException) {
            _isLoading.value = false
            _loadError.value =
                "Firebase no está inicializado: ${error.message}"
        }
    }

    fun addAcademy(
        name: String,
        crestUri: String,
        venue: String,
        description: String,
        categoryDrafts: List<Any> = emptyList()
    ) {
        val convertedCategories = categoryDrafts.mapIndexed { index, draft ->
            val catName = try {
                draft.javaClass.getMethod("getName").invoke(draft) as? String ?: "Categoría ${index + 1}"
            } catch (e: Exception) {
                "Categoría ${index + 1}"
            }
            val coachName = try {
                draft.javaClass.getMethod("getCoachName").invoke(draft) as? String ?: ""
            } catch (e: Exception) {
                ""
            }
            AcademyCategory(
                id = "cat_${System.currentTimeMillis()}_$index",
                name = catName,
                coachName = coachName
            )
        }

        val newAcademy = Academy(
            id = "acad_${System.currentTimeMillis()}",
            name = name,
            shieldUrl = crestUri,
            crestUri = crestUri,
            mainVenue = venue,
            venue = venue,
            description = description,
            categories = convertedCategories
        )

        _academiesState.update { current ->
            current + newAcademy
        }
    }

    fun addAcademy(academy: Academy) {
        _academiesState.update { current ->
            current + academy
        }
    }

    fun replaceAcademy(academy: Academy) {
        _academiesState.update { current ->
            current.map { if (it.id == academy.id) academy else it }
        }
    }

    fun addCategory(
        academyId: String,
        categoryName: String,
        coachId: String?,
        coachName: String?
    ) {
        _academiesState.update { currentList ->
            currentList.map { academy ->
                if (academy.id == academyId) {
                    val newCategory = AcademyCategory(
                        id = "cat_${System.currentTimeMillis()}",
                        name = categoryName,
                        coachId = coachId,
                        coachName = coachName ?: ""
                    )
                    academy.copy(categories = academy.categories + newCategory)
                } else {
                    academy
                }
            }
        }
    }

    fun getAvailableCoaches(): List<UserProfile> = emptyList()

    companion object {
        @Volatile
        private var instance: AcademyRepository? = null

        fun getInstance(context: Context? = null): AcademyRepository {
            return instance ?: synchronized(this) {
                instance ?: AcademyRepository(context).also { instance = it }
            }
        }
    }
}
