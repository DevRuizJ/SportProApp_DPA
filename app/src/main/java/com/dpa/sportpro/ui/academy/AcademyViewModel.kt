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
                    )
                }
            }
        }
        viewModelScope.launch {
            repository.availableCoachesState.collect { coaches ->
                _uiState.update { it.copy(availableCoaches = coaches) }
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

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            try {
                firestoreAcademyService.saveAcademy(newAcademy)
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
        _uiState.update { state ->
            val academy = state.selectedAcademyForCoachAssignment
            val coachName = "${coach.names} ${coach.lastNames}".trim()
            state.copy(
                selectedCoach = coach,
                selectedCoachCategoryIds = academy?.categories
                    ?.filter {
                        coach.uid in it.assignedCoachIds ||
                            (it.assignedCoachIds.isEmpty() &&
                                coach.academyId == academy.id &&
                                it.coachName.equals(coachName, ignoreCase = true))
                    }
                    ?.map { it.id }
                    ?.toSet()
                    .orEmpty()
            )
        }
    }

    fun openCoachAssignmentDialog(academy: Academy) {
        _uiState.update {
            it.copy(
                selectedAcademyForCoachAssignment = academy,
                selectedCoach = null,
                selectedCoachCategoryIds = emptySet(),
                showCoachAssignmentDialog = true,
                categoryError = null
            )
        }
    }

    fun closeCoachAssignmentDialog() {
        _uiState.update {
            it.copy(
                showCoachAssignmentDialog = false,
                selectedAcademyForCoachAssignment = null,
                selectedCoach = null,
                selectedCoachCategoryIds = emptySet(),
                categoryError = null
            )
        }
    }

    fun toggleCoachCategory(categoryId: String) {
        _uiState.update { state ->
            val selected = state.selectedCoachCategoryIds
            state.copy(
                selectedCoachCategoryIds = if (categoryId in selected) {
                    selected - categoryId
                } else {
                    selected + categoryId
                },
                categoryError = null
            )
        }
    }

    fun assignCoachToCategories() {
        val state = _uiState.value
        if (state.isSaving) return
        val academy = state.selectedAcademyForCoachAssignment ?: return
        val coach = state.selectedCoach ?: run {
            _uiState.update { it.copy(categoryError = "Selecciona un entrenador.") }
            return
        }
        if (state.selectedCoachCategoryIds.isEmpty()) {
            _uiState.update { it.copy(categoryError = "Selecciona al menos una categoría.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null, categoryError = null) }
            try {
                val assignments = academy.categories.associate { category ->
                    val current = category.assignedCoachIds.toSet()
                    category.id to if (category.id in state.selectedCoachCategoryIds) {
                        current + coach.uid
                    } else {
                        current - coach.uid
                    }
                }
                firestoreAcademyService.saveCategoryCoachAssignments(
                    academyId = academy.id,
                    categoryCoachIds = assignments
                )
                _uiState.update {
                    it.copy(
                        showCoachAssignmentDialog = false,
                        isSaving = false,
                        selectedAcademyForCoachAssignment = null,
                        successMessage = "Entrenador asignado a ${state.selectedCoachCategoryIds.size} categoría(s) de ${academy.name}."
                    )
                }
            } catch (error: FirebaseFirestoreException) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = "Firebase no pudo guardar las asignaciones: ${error.message}"
                    )
                }
            } catch (error: IllegalArgumentException) {
                _uiState.update {
                    it.copy(isSaving = false, categoryError = error.message)
                }
            } catch (error: IllegalStateException) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = "No se pudieron guardar las asignaciones: ${error.message}"
                    )
                }
            }
        }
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
                coachId = null,
                coachName = ""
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
