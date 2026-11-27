package com.dpa.sportpro.data.repository

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.dpa.sportpro.data.model.PhysicalMeasurement
import com.dpa.sportpro.data.model.PlayerTechnicalProfile
import java.util.Calendar

class PlayerTechnicalProfileRepository(context: Context) {

    var playerProfiles by mutableStateOf(loadMockProfiles())
        private set

    val profile: PlayerTechnicalProfile
        get() = playerProfiles.firstOrNull() ?: demoProfiles().first()

    fun getProfileById(playerId: String): PlayerTechnicalProfile? {
        return playerProfiles.find { it.id == playerId }
    }

    fun updateProfile(updated: PlayerTechnicalProfile) {
        val current = playerProfiles.find { it.id == updated.id || it.fullName == updated.fullName } ?: updated
        val physicalDataChanged = updated.heightMeters != current.heightMeters || updated.weightKilograms != current.weightKilograms

        val newPhysicalHistory = if (physicalDataChanged) {
            updated.physicalHistory + PhysicalMeasurement(
                heightMeters = updated.heightMeters,
                weightKilograms = updated.weightKilograms,
                recordedAt = System.currentTimeMillis()
            )
        } else {
            updated.physicalHistory
        }

        val finalProfile = updated.copy(physicalHistory = newPhysicalHistory)

        playerProfiles = playerProfiles.map { item ->
            if (item.id == finalProfile.id || item.fullName == finalProfile.fullName) {
                finalProfile
            } else {
                item
            }
        }
    }

    private fun loadMockProfiles(): List<PlayerTechnicalProfile> {
        return demoProfiles()
    }

    private fun demoProfiles(): List<PlayerTechnicalProfile> {
        val measuredAt = Calendar.getInstance().apply {
            set(2026, Calendar.OCTOBER, 15, 9, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        return listOf(
            PlayerTechnicalProfile(
                id = "player_mateo",
                fullName = "Mateo Silva Rossi",
                category = "Sub-15",
                dateOfBirth = "2010-04-12",
                primaryPosition = "Mediocampista",
                secondaryPosition = "Extremo",
                dominantFoot = "Derecha (Diestro)",
                heightMeters = 1.72,
                weightKilograms = 65.0,
                profilePhotoUri = "",
                contactPhone = "+51 987 654 321",
                emergencyContactName = "Juan Silva Rossi",
                emergencyRelationship = "Padre",
                emergencyPhone = "+51 912 345 678",
                physicalHistory = listOf(
                    PhysicalMeasurement(heightMeters = 1.72, weightKilograms = 65.0, recordedAt = measuredAt)
                )
            ),
            PlayerTechnicalProfile(
                id = "player_thiago",
                fullName = "Thiago Rossi Castro",
                category = "Sub-15",
                dateOfBirth = "2010-08-22",
                primaryPosition = "Extremo",
                secondaryPosition = "Delantero",
                dominantFoot = "Izquierda (Zurdo)",
                heightMeters = 1.68,
                weightKilograms = 60.5,
                profilePhotoUri = "",
                contactPhone = "+51 976 543 210",
                emergencyContactName = "Elena Castro",
                emergencyRelationship = "Madre",
                emergencyPhone = "+51 923 456 789",
                physicalHistory = listOf(
                    PhysicalMeasurement(heightMeters = 1.68, weightKilograms = 60.5, recordedAt = measuredAt)
                )
            ),
            PlayerTechnicalProfile(
                id = "player_lucas",
                fullName = "Lucas Castro Vega",
                category = "Sub-15",
                dateOfBirth = "2010-02-14",
                primaryPosition = "Defensa central",
                secondaryPosition = "Lateral",
                dominantFoot = "Derecha (Diestro)",
                heightMeters = 1.78,
                weightKilograms = 70.0,
                profilePhotoUri = "",
                contactPhone = "+51 965 432 109",
                emergencyContactName = "Marcos Castro",
                emergencyRelationship = "Padre",
                emergencyPhone = "+51 934 567 890",
                physicalHistory = listOf(
                    PhysicalMeasurement(heightMeters = 1.78, weightKilograms = 70.0, recordedAt = measuredAt)
                )
            ),
            PlayerTechnicalProfile(
                id = "player_gabriel",
                fullName = "Gabriel Fernández Quispe",
                category = "Sub-17",
                dateOfBirth = "2008-11-05",
                primaryPosition = "Arquero",
                secondaryPosition = "Defensa central",
                dominantFoot = "Derecha (Diestro)",
                heightMeters = 1.83,
                weightKilograms = 74.0,
                profilePhotoUri = "",
                contactPhone = "+51 954 321 098",
                emergencyContactName = "Rosa Quispe",
                emergencyRelationship = "Madre",
                emergencyPhone = "+51 945 678 901",
                physicalHistory = listOf(
                    PhysicalMeasurement(heightMeters = 1.83, weightKilograms = 74.0, recordedAt = measuredAt)
                )
            ),
            PlayerTechnicalProfile(
                id = "player_diego",
                fullName = "Diego Morales Rivas",
                category = "Sub-17",
                dateOfBirth = "2008-05-19",
                primaryPosition = "Delantero",
                secondaryPosition = "Extremo",
                dominantFoot = "Ambas (Ambidiestro)",
                heightMeters = 1.75,
                weightKilograms = 68.0,
                profilePhotoUri = "",
                contactPhone = "+51 943 210 987",
                emergencyContactName = "Pedro Morales",
                emergencyRelationship = "Padre",
                emergencyPhone = "+51 956 789 012",
                physicalHistory = listOf(
                    PhysicalMeasurement(heightMeters = 1.75, weightKilograms = 68.0, recordedAt = measuredAt)
                )
            )
        )
    }
}
