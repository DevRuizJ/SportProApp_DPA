package com.dpa.sportpro.ui.academy

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dpa.sportpro.data.model.Academy
import com.dpa.sportpro.data.model.AcademyCategory
import com.dpa.sportpro.data.model.UserProfile
import com.dpa.sportpro.data.repository.AcademyRepository
import com.dpa.sportpro.data.repository.FirestoreAcademyService
import com.dpa.sportpro.data.repository.SupabaseStorageRepository
import com.dpa.sportpro.data.repository.SupabaseStorageRepositoryImpl
import com.google.firebase.firestore.FirebaseFirestoreException
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AcademyViewModel(
    private val repository: AcademyRepository = AcademyRepository.getInstance(),
    private val storageRepository: SupabaseStorageRepository = SupabaseStorageRepositoryImpl(),
    private val firestoreAcademyService: FirestoreAcademyService = FirestoreAcademyService()
) : ViewModel() {

    private val _uiState = MutableStateFlow(AcademyUiState())
    val uiState: StateFlow<AcademyUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.academiesState.collect { academyList ->
                _uiState.update {
                    it.copy(
                        academies = academyList,
                        availableCoaches = repository.getAvailableCoaches()
                    )
                }
            }
        }
    }

    fun onAcademyNameChanged(name: String) {
        _uiState.update { it.copy(academyName = name, nameError = null, errorMessage = null) }
    }

    fun onShieldUrlChanged(url: String) {
        _uiState.update { it.copy(shieldUrl = url, errorMessage = null) }
    }

    fun uploadShieldImage(context: Context, imageUri: Uri) {
        if (_uiState.value.isUploadingImage) return
        viewModelScope.launch {
            _uiState.update { it.copy(isUploadingImage = true, errorMessage = null) }
            try {
                val fileName = "shield_${System.currentTimeMillis()}.jpg"
                val publicUrl = storageRepository.uploadImage(context, imageUri, fileName)
                    ?: throw IOException("No se pudo leer la imagen seleccionada.")
                _uiState.update { it.copy(shieldUrl = publicUrl, isUploadingImage = false) }
            } catch (error: IOException) {
                _uiState.update {
                    it.copy(
                        isUploadingImage = false,
                        errorMessage = error.message ?: "No se pudo subir la imagen a Supabase."
                    )
                }
            }
        }
    }

    fun onMainVenueChanged(venue: String) {
        _uiState.update { it.copy(mainVenue = venue, venueError = null) }
    }

    fun onDescriptionChanged(desc: String) {
        _uiState.update { it.copy(description = desc) }
    }

    fun registerAcademy() {
        val state = _uiState.value
        if (state.isSaving) return
        var isValid = true

        val nameErr = if (state.academyName.isBlank()) {
            isValid = false
            "Ingrese el nombre de la academia."
        } else null

        val venueErr = if (state.mainVenue.isBlank()) {
            isValid = false
            "Ingrese la sede principal."
        } else null

        if (!isValid) {
            _uiState.update {
                it.copy(nameError = nameErr, venueError = venueErr)
            }
            return
        }

        val newAcademy = Academy(
            id = "acad_${System.currentTimeMillis()}",
            name = state.academyName,
            shieldUrl = state.shieldUrl,
            crestUri = state.shieldUrl,
            mainVenue = state.mainVenue,
            venue = state.mainVenue,
            description = state.description,
            categories = emptyList()
        )

        repository.addAcademy(newAcademy)

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            try {
                firestoreAcademyService.saveAcademy(newAcademy)
                repository.addAcademy(newAcademy)
                _uiState.update {
                    it.copy(
                        academyName = "",
                        shieldUrl = "",
                        mainVenue = "",
                        description = "",
                        isSaving = false,
                        successMessage = "Academia ${newAcademy.name} guardada en Firebase."
                    )
                }
            } catch (error: FirebaseFirestoreException) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = "Firebase no guardo la academia: ${error.message}"
                    )
                }
            } catch (error: IllegalStateException) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = "Firebase no esta inicializado: ${error.message}"
                    )
                }
            }
        }
    }

    fun openAddCategoryDialog(academy: Academy) {
        _uiState.update {
            it.copy(
                selectedAcademyForCategory = academy,
                showAddCategoryDialog = true,
                newCategoryName = "",
                selectedCoach = null,
                categoryError = null
            )
        }
    }

    fun closeAddCategoryDialog() {
        _uiState.update { it.copy(showAddCategoryDialog = false) }
    }

    fun onNewCategoryNameChanged(name: String) {
        _uiState.update { it.copy(newCategoryName = name, categoryError = null) }
    }

    fun onCoachSelected(coach: UserProfile) {
        _uiState.update { it.copy(selectedCoach = coach) }
    }

    fun addCategoryToAcademy() {
        val state = _uiState.value
        if (state.isSaving) return
        val academy = state.selectedAcademyForCategory ?: return

        if (state.newCategoryName.isBlank()) {
            _uiState.update { it.copy(categoryError = "Ingrese el nombre de la categoría.") }
            return
        }

        val updatedAcademy = repository.academies.find { it.id == academy.id } ?: academy
        val updated = updatedAcademy.copy(
            categories = updatedAcademy.categories + AcademyCategory(
                id = "cat_${System.currentTimeMillis()}",
                name = state.newCategoryName,
                coachId = state.selectedCoach?.uid,
                coachName = state.selectedCoach?.let { "${it.names} ${it.lastNames}" }.orEmpty()
            )
        )

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            try {
                firestoreAcademyService.saveAcademy(updated)
                repository.replaceAcademy(updated)
                _uiState.update {
                    it.copy(
                        showAddCategoryDialog = false,
                        isSaving = false,
                        successMessage = "Categoria ${state.newCategoryName} guardada en Firebase."
                    )
                }
            } catch (error: FirebaseFirestoreException) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = "Firebase no guardo la categoria: ${error.message}"
                    )
                }
            } catch (error: IllegalStateException) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = "Firebase no esta inicializado: ${error.message}"
                    )
                }
            }
        }
    }

    fun dismissSuccessMessage() {
        _uiState.update { it.copy(successMessage = null) }
    }

    fun dismissErrorMessage() {
        _uiState.update { it.copy(errorMessage = null) }
    }
}
