package com.dpa.sportpro.data.repository

import com.dpa.sportpro.data.model.Academy
import com.dpa.sportpro.data.model.AcademyCategory
import com.dpa.sportpro.data.model.EventType
import com.dpa.sportpro.data.model.MatchEvent
import com.dpa.sportpro.data.model.MatchEventStatus
import com.dpa.sportpro.data.model.MatchRecord
import com.dpa.sportpro.data.model.MatchStatus
import com.dpa.sportpro.data.model.PlayerTechnicalProfile
import com.dpa.sportpro.data.model.RegisteredPlayer
import com.dpa.sportpro.data.model.UserProfile
import com.dpa.sportpro.data.model.sortedByCategoryName
import com.dpa.sportpro.model.UserRole
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.DocumentSnapshot
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class FirestoreAcademyService(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    suspend fun saveAcademy(academy: Academy) {
        validateUniqueCategories(academy)
        val academyData = mapOf(
            "id" to academy.id,
            "name" to academy.name,
            "shieldUrl" to academy.shieldUrl,
            "crestUri" to academy.shieldUrl,
            "mainVenue" to academy.mainVenue,
            "venue" to academy.mainVenue,
            "description" to academy.description,
            "createdAtMillis" to System.currentTimeMillis(),
            "categories" to academy.categories.sortedByCategoryName().map {
                mapOf(
                    "id" to it.id,
                    "name" to it.name,
                    "coachId" to it.assignedCoachIds.firstOrNull().orEmpty(),
                    "coachName" to it.assignedCoachNames.firstOrNull().orEmpty(),
                    "coachIds" to it.assignedCoachIds,
                    "coachNames" to it.assignedCoachNames
                )
            }
        )
        firestore.collection("academies").document(academy.id).set(academyData).await()
    }

    suspend fun updateAcademy(academy: Academy) {
        validateUniqueCategories(academy)
        val academyData = mapOf(
            "id" to academy.id,
            "name" to academy.name,
            "shieldUrl" to academy.shieldUrl,
            "crestUri" to academy.shieldUrl,
            "mainVenue" to academy.mainVenue,
            "venue" to academy.mainVenue,
            "description" to academy.description,
            "categories" to academy.categories.sortedByCategoryName().map {
                mapOf(
                    "id" to it.id,
                    "name" to it.name,
                    "coachId" to it.assignedCoachIds.firstOrNull().orEmpty(),
                    "coachName" to it.assignedCoachNames.firstOrNull().orEmpty(),
                    "coachIds" to it.assignedCoachIds,
                    "coachNames" to it.assignedCoachNames
                )
            }
        )
        firestore.collection("academies")
            .document(academy.id)
            .set(academyData, SetOptions.merge())
            .await()
    }

    fun listenToCoaches(
        onChange: (List<UserProfile>) -> Unit,
        onError: (String) -> Unit
    ): ListenerRegistration =
        firestore.collection("users")
            .whereEqualTo("role", UserRole.COACH.code)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onError("No se pudieron cargar los entrenadores desde Firebase: ${error.message}")
                } else if (snapshot != null) {
                    onChange(
                        snapshot.documents.map { document ->
                            UserProfile(
                                uid = document.id,
                                email = document.getString("email").orEmpty(),
                                names = document.getString("names").orEmpty(),
                                lastNames = document.getString("lastNames").orEmpty(),
                                role = UserRole.COACH,
                                isActive = document.getBoolean("isActive") ?: true,
                                isVerified = document.getBoolean("isVerified") ?: false,
                                academyId = document.getString("academyId").orEmpty(),
                                academyName = document.getString("academyName").orEmpty()
                            )
                        }.filter { it.isActive }
                    )
                }
            }

    suspend fun saveCategoryCoachAssignments(
        academyId: String,
        categoryCoachIds: Map<String, Set<String>>,
    ) {
        require(academyId.isNotBlank()) { "No se seleccionó un club válido." }
        require(categoryCoachIds.keys.none(String::isBlank)) {
            "La selección contiene una categoría no válida."
        }
        require(categoryCoachIds.values.flatten().none(String::isBlank)) {
            "La selección contiene un entrenador no válido."
        }
        val selectedCoachIds = categoryCoachIds.values.flatten().toSet()
        val coachReferences = selectedCoachIds.associateWith { coachId ->
            firestore.collection("users").document(coachId)
        }
        val academyReferences = firestore.collection("academies").get().await()
            .documents
            .map { it.reference }

        firestore.runTransaction { transaction ->
            val academySnapshots = academyReferences.map(transaction::get)
            val target = academySnapshots.firstOrNull { it.id == academyId }
            require(target != null) { "No se encontró el club seleccionado." }
            val targetCategories = (target.get("categories") as? List<*>).orEmpty()
            val availableCategoryIds = targetCategories.mapNotNull { item ->
                (item as? Map<*, *>)?.get("id") as? String
            }.toSet()
            require(categoryCoachIds.keys.all { it in availableCategoryIds }) {
                "Una o más categorías ya no pertenecen a este club."
            }

            val coachSnapshots = coachReferences.mapValues { (_, reference) ->
                transaction.get(reference)
            }
            val coachDetails = coachSnapshots.mapValues { (coachId, snapshot) ->
                require(snapshot.exists() &&
                    snapshot.getString("role") == UserRole.COACH.code
                ) { "El entrenador seleccionado ya no es válido." }
                val name = listOf(
                    snapshot.getString("names").orEmpty(),
                    snapshot.getString("lastNames").orEmpty()
                ).filter(String::isNotBlank).joinToString(" ")
                require(name.isNotBlank()) { "Un entrenador seleccionado no tiene un nombre válido." }
                val registeredAcademyId = snapshot.getString("academyId").orEmpty()
                val registeredAcademyName = snapshot.getString("academyName").orEmpty()
                require(
                    registeredAcademyId == academyId ||
                        (registeredAcademyId.isBlank() &&
                            registeredAcademyName.equals(target.getString("name"), ignoreCase = true))
                ) {
                    "Solo puedes asignar entrenadores registrados para ${target.getString("name").orEmpty()}."
                }
                CoachAssignmentData(
                    name = name,
                    academyId = registeredAcademyId
                )
            }
            val previousCoachNamesByAcademy = coachDetails
                .filterValues { it.academyId != academyId }
                .entries
                .groupBy({ it.value.academyId }, { it.value.name })

            academySnapshots.forEach { academySnapshot ->
                val oldCategories = (academySnapshot.get("categories") as? List<*>).orEmpty()
                var changed = false
                val updatedCategories = oldCategories.mapNotNull { item ->
                    val data = item as? Map<*, *> ?: return@mapNotNull null
                    val categoryId = data["id"] as? String ?: return@mapNotNull null
                    val currentlyAssignedIds = (
                        (data["coachIds"] as? List<*>)?.filterIsInstance<String>().orEmpty() +
                            listOfNotNull((data["coachId"] as? String)?.takeIf(String::isNotBlank))
                        ).distinct()
                    val currentlyAssignedNames = (
                        (data["coachNames"] as? List<*>)?.filterIsInstance<String>().orEmpty() +
                            listOfNotNull((data["coachName"] as? String)?.takeIf(String::isNotBlank))
                        ).distinct()

                    val assignedIds = if (academySnapshot.id == academyId) {
                        categoryCoachIds[categoryId].orEmpty().toList()
                    } else {
                        currentlyAssignedIds.filterNot { coachId ->
                            coachDetails[coachId]?.academyId?.let { it != academyId } == true
                        }
                    }
                    val assignedNames = if (academySnapshot.id == academyId) {
                        assignedIds.mapNotNull { coachDetails[it]?.name }
                    } else {
                        currentlyAssignedNames.filterNot { name ->
                            previousCoachNamesByAcademy[academySnapshot.id]
                                .orEmpty()
                                .any { it.equals(name, ignoreCase = true) }
                        }
                    }
                    val updated = data.toMutableMap()
                    updated["coachIds"] = assignedIds
                    updated["coachNames"] = assignedNames
                    updated["coachId"] = assignedIds.firstOrNull().orEmpty()
                    updated["coachName"] = assignedNames.firstOrNull().orEmpty()
                    if (updated != data) changed = true
                    updated
                }
                if (changed) {
                    transaction.update(academySnapshot.reference, "categories", updatedCategories)
                }
            }

            selectedCoachIds.forEach { coachId ->
                transaction.update(
                    coachReferences.getValue(coachId),
                    mapOf(
                        "academyId" to academyId,
                        "academyName" to (target.getString("name") ?: "")
                    )
                )
            }
        }.await()
    }

    suspend fun updateCoachProfileAndCategories(
        coachId: String,
        names: String,
        lastNames: String,
        academyId: String,
        categoryIds: Set<String>,
    ) {
        require(names.isNotBlank()) { "Ingresa los nombres del entrenador." }
        require(lastNames.isNotBlank()) { "Ingresa los apellidos del entrenador." }
        require(academyId.isNotBlank()) { "Selecciona el club del entrenador." }
        require(categoryIds.none(String::isBlank)) { "La selección contiene una categoría no válida." }

        val coachReference = firestore.collection("users").document(coachId)
        val academyReferences = firestore.collection("academies").get().await()
            .documents
            .map { it.reference }

        firestore.runTransaction { transaction ->
            val academySnapshots = academyReferences.map(transaction::get)
            val coachSnapshot = transaction.get(coachReference)
            require(coachSnapshot.exists() &&
                coachSnapshot.getString("role") == UserRole.COACH.code
            ) { "El usuario seleccionado ya no es un entrenador válido." }
            val target = academySnapshots.firstOrNull { it.id == academyId }
            require(target != null) { "No se encontró el club seleccionado." }
            val targetCategories = (target.get("categories") as? List<*>).orEmpty()
            val availableCategoryIds = targetCategories.mapNotNull { item ->
                (item as? Map<*, *>)?.get("id") as? String
            }.toSet()
            require(categoryIds.all { it in availableCategoryIds }) {
                "Una o más categorías ya no pertenecen a este club."
            }

            val previousName = listOf(
                coachSnapshot.getString("names").orEmpty(),
                coachSnapshot.getString("lastNames").orEmpty()
            ).filter(String::isNotBlank).joinToString(" ")
            val previousAcademyId = coachSnapshot.getString("academyId").orEmpty()
            val updatedName = "$names $lastNames".trim()

            academySnapshots.forEach { academySnapshot ->
                val oldCategories = (academySnapshot.get("categories") as? List<*>).orEmpty()
                var changed = false
                val updatedCategories = oldCategories.mapNotNull { item ->
                    val data = item as? Map<*, *> ?: return@mapNotNull null
                    val categoryId = data["id"] as? String ?: return@mapNotNull null
                    val ids = (
                        (data["coachIds"] as? List<*>)?.filterIsInstance<String>().orEmpty() +
                            listOfNotNull((data["coachId"] as? String)?.takeIf(String::isNotBlank))
                        ).distinct()
                    val namesList = (
                        (data["coachNames"] as? List<*>)?.filterIsInstance<String>().orEmpty() +
                            listOfNotNull((data["coachName"] as? String)?.takeIf(String::isNotBlank))
                        ).distinct()
                    val wasAssignedByLegacyName = previousAcademyId == academySnapshot.id &&
                        namesList.any { it.equals(previousName, ignoreCase = true) }
                    val assignedIds = when {
                        academySnapshot.id == academyId && categoryId in categoryIds ->
                            (ids + coachId).distinct()
                        else -> ids.filterNot { it == coachId }
                    }
                    val assignedNames = when {
                        academySnapshot.id == academyId && categoryId in categoryIds ->
                            (namesList.filterNot { it.equals(previousName, ignoreCase = true) } +
                                updatedName).distinct()
                        else -> namesList.filterNot {
                            it.equals(previousName, ignoreCase = true) &&
                                (coachId in ids || wasAssignedByLegacyName)
                        }
                    }
                    val updated = data.toMutableMap()
                    updated["coachIds"] = assignedIds
                    updated["coachNames"] = assignedNames
                    updated["coachId"] = assignedIds.firstOrNull().orEmpty()
                    updated["coachName"] = assignedNames.firstOrNull().orEmpty()
                    if (updated != data) changed = true
                    updated
                }
                if (changed) {
                    transaction.update(academySnapshot.reference, "categories", updatedCategories)
                }
            }

            transaction.update(
                coachReference,
                mapOf(
                    "names" to names.trim(),
                    "lastNames" to lastNames.trim(),
                    "academyId" to academyId,
                    "academyName" to target.getString("name").orEmpty()
                )
            )
        }.await()
    }

    private data class CoachAssignmentData(
        val name: String,
        val academyId: String,
    )

    private fun validateUniqueCategories(academy: Academy) {
        val names = academy.categories.map { it.name.trim() }
        require(names.none(String::isBlank)) { "Cada categoría debe tener un nombre." }
        require(names.map { it.lowercase(Locale.ROOT) }.distinct().size == names.size) {
            "No se puede registrar la misma categoría más de una vez en el club."
        }
    }

    fun listenToAcademies(
        onChange: (List<Academy>) -> Unit,
        onError: (String) -> Unit
    ): ListenerRegistration =
        firestore.collection("academies")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onError("No se pudieron cargar las academias desde Firebase: ${error.message}")
                } else if (snapshot != null) {
                    onChange(snapshot.documents.mapNotNull(::toAcademy))
                }
            }

    suspend fun fetchAcademiesFromServer(): List<Academy> =
        firestore.collection("academies")
            .get(Source.SERVER)
            .await()
            .documents
            .mapNotNull(::toAcademy)

    private fun toAcademy(
        document: com.google.firebase.firestore.DocumentSnapshot
    ): Academy? {
        val name = document.getString("name") ?: return null
        val categories = (document.get("categories") as? List<*>)
            .orEmpty()
            .mapNotNull { item ->
                val data = item as? Map<*, *> ?: return@mapNotNull null
                val categoryName = data["name"] as? String ?: return@mapNotNull null
                AcademyCategory(
                    id = data["id"] as? String ?: "",
                    name = categoryName,
                    coachId = (data["coachId"] as? String)?.takeIf(String::isNotBlank),
                    coachName = data["coachName"] as? String ?: "",
                    coachIds = (data["coachIds"] as? List<*>)
                        .orEmpty()
                        .filterIsInstance<String>()
                        .filter(String::isNotBlank),
                    coachNames = (data["coachNames"] as? List<*>)
                        .orEmpty()
                        .filterIsInstance<String>()
                        .filter(String::isNotBlank)
                )
            }
        return Academy(
            id = document.id,
            name = name,
            shieldUrl = document.getString("shieldUrl")
                ?: document.getString("crestUri").orEmpty(),
            crestUri = document.getString("crestUri")
                ?: document.getString("shieldUrl").orEmpty(),
            venue = document.getString("venue")
                ?: document.getString("mainVenue").orEmpty(),
            mainVenue = document.getString("mainVenue")
                ?: document.getString("venue").orEmpty(),
            description = document.getString("description").orEmpty(),
            categories = categories.sortedByCategoryName()
        )
    }
}

class FirestorePlayerService(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    fun listenToRegisteredPlayer(
        playerId: String,
        onChange: (RegisteredPlayer) -> Unit,
        onError: (String) -> Unit
    ): ListenerRegistration {
        var registeredPlayer: RegisteredPlayer? = null
        var technicalProfile: PlayerTechnicalProfile? = null

        fun publish() {
            registeredPlayer?.let { player ->
                onChange(player.copy(technicalProfile = technicalProfile))
            }
        }

        val userRegistration = firestore.collection("users")
            .document(playerId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onError("No se pudo cargar tu perfil desde Firebase: ${error.message}")
                } else if (snapshot != null && snapshot.exists()) {
                    registeredPlayer = toRegisteredPlayer(snapshot)
                    publish()
                } else if (snapshot != null) {
                    onError("No se encontró el perfil de jugador en Firebase.")
                }
            }
        val profileRegistration = firestore.collection("player_profiles")
            .document(playerId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onError("No se pudo cargar tu ficha técnica: ${error.message}")
                } else if (snapshot != null) {
                    technicalProfile = if (snapshot.exists()) toTechnicalProfile(snapshot) else null
                    publish()
                }
            }
        return object : ListenerRegistration {
            override fun remove() {
                userRegistration.remove()
                profileRegistration.remove()
            }
        }
    }

    fun listenToRegisteredPlayers(
        onChange: (List<RegisteredPlayer>) -> Unit,
        onError: (String) -> Unit
    ): ListenerRegistration {
        var registeredPlayers = emptyList<RegisteredPlayer>()
        var technicalProfiles = emptyMap<String, PlayerTechnicalProfile>()

        fun publishPlayers() {
            onChange(registeredPlayers.map { player ->
                player.copy(technicalProfile = technicalProfiles[player.id])
            })
        }

        val usersRegistration = firestore.collection("users")
            .whereEqualTo("role", "JUG")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onError("No se pudieron cargar los jugadores desde Firebase: ${error.message}")
                } else if (snapshot != null) {
                    registeredPlayers = snapshot.documents.map(::toRegisteredPlayer)
                    publishPlayers()
                }
            }
        val profilesRegistration = firestore.collection("player_profiles")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onError("No se pudieron cargar las fichas técnicas: ${error.message}")
                } else if (snapshot != null) {
                    technicalProfiles = snapshot.documents.mapNotNull { document ->
                        toTechnicalProfile(document)?.let { document.id to it }
                    }.toMap()
                    publishPlayers()
                }
            }
        return object : ListenerRegistration {
            override fun remove() {
                usersRegistration.remove()
                profilesRegistration.remove()
            }
        }
    }

    private fun toRegisteredPlayer(document: DocumentSnapshot): RegisteredPlayer {
        val firstName = document.getString("names").orEmpty()
        val lastName = document.getString("lastNames").orEmpty()
        return RegisteredPlayer(
            id = document.id,
            fullName = "$firstName $lastName".trim().ifBlank {
                document.getString("fullName").orEmpty()
            },
            email = document.getString("email").orEmpty(),
            academyId = document.getString("academyId").orEmpty(),
            academyName = document.getString("academyName").orEmpty(),
            birthDate = document.getString("birthDate").orEmpty(),
            categoryId = document.getString("categoryId").orEmpty(),
            category = document.getString("category").orEmpty(),
            contactPhone = document.getString("guardianPhone")
                ?: document.getString("adultContactPhone").orEmpty(),
            emergencyContactName = document.getString("guardianName")
                ?: document.getString("adultContactName").orEmpty(),
            emergencyRelationship = document.getString("guardianRelationship")
                ?: document.getString("adultContactRelationship").orEmpty(),
            emergencyPhone = document.getString("guardianPhone")
                ?: document.getString("adultContactPhone").orEmpty(),
            dateOfBirthIso = document.getLong("birthDateMillis")?.let { millis ->
                SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))
            }.orEmpty()
        )
    }

    private fun toTechnicalProfile(document: DocumentSnapshot): PlayerTechnicalProfile? {
        val name = document.getString("fullName") ?: return null
        val physicalHistory = (document.get("physicalHistory") as? List<*>)
            .orEmpty()
            .mapNotNull { item ->
                val data = item as? Map<*, *> ?: return@mapNotNull null
                val height = (data["heightMeters"] as? Number)?.toDouble()
                    ?: return@mapNotNull null
                val weight = (data["weightKilograms"] as? Number)?.toDouble()
                    ?: return@mapNotNull null
                val recordedAt = (data["recordedAt"] as? Number)?.toLong()
                    ?: return@mapNotNull null
                com.dpa.sportpro.data.model.PhysicalMeasurement(height, weight, recordedAt)
            }
        return PlayerTechnicalProfile(
            id = document.id,
            fullName = name,
            category = document.getString("category").orEmpty(),
            dateOfBirth = document.getString("dateOfBirth").orEmpty(),
            primaryPosition = document.getString("primaryPosition").orEmpty(),
            secondaryPosition = document.getString("secondaryPosition").orEmpty(),
            dominantFoot = document.getString("dominantFoot").orEmpty(),
            heightMeters = document.getDouble("heightMeters") ?: 0.0,
            weightKilograms = document.getDouble("weightKilograms") ?: 0.0,
            profilePhotoUri = document.getString("profilePhotoUri").orEmpty(),
            contactPhone = document.getString("contactPhone").orEmpty(),
            emergencyContactName = document.getString("emergencyContactName").orEmpty(),
            emergencyRelationship = document.getString("emergencyRelationship").orEmpty(),
            emergencyPhone = document.getString("emergencyPhone").orEmpty(),
            physicalHistory = physicalHistory,
            email = document.getString("email").orEmpty(),
            academyName = document.getString("academyName").orEmpty(),
            academyId = document.getString("academyId").orEmpty(),
            categoryId = document.getString("categoryId").orEmpty()
        )
    }

    suspend fun savePlayerProfile(
        profile: PlayerTechnicalProfile,
        syncAccount: Boolean = false
    ) {
        val playerData = mapOf(
            "id" to profile.id,
            "fullName" to profile.fullName,
            "category" to profile.category,
            "dateOfBirth" to profile.dateOfBirth,
            "primaryPosition" to profile.primaryPosition,
            "secondaryPosition" to profile.secondaryPosition,
            "dominantFoot" to profile.dominantFoot,
            "heightMeters" to profile.heightMeters,
            "weightKilograms" to profile.weightKilograms,
            "profilePhotoUri" to profile.profilePhotoUri,
            "contactPhone" to profile.contactPhone,
            "emergencyContactName" to profile.emergencyContactName,
            "emergencyRelationship" to profile.emergencyRelationship,
            "emergencyPhone" to profile.emergencyPhone,
            "email" to profile.email,
            "academyName" to profile.academyName,
            "academyId" to profile.academyId,
            "categoryId" to profile.categoryId,
            "physicalHistory" to profile.physicalHistory.map {
                mapOf(
                    "heightMeters" to it.heightMeters,
                    "weightKilograms" to it.weightKilograms,
                    "recordedAt" to it.recordedAt
                )
            }
        )
        val batch = firestore.batch()
        batch.set(firestore.collection("player_profiles").document(profile.id), playerData)
        val accountUpdates = mutableMapOf<String, Any>()
        if (syncAccount) {
            val nameParts = profile.fullName.trim().split(Regex("\\s+"), limit = 2)
            accountUpdates["names"] = nameParts.firstOrNull().orEmpty()
            accountUpdates["lastNames"] = nameParts.getOrElse(1) { "" }
            accountUpdates["birthDateTechnical"] = profile.dateOfBirth
        }
        if (profile.academyId.isNotBlank()) accountUpdates["academyId"] = profile.academyId
        if (profile.academyName.isNotBlank()) accountUpdates["academyName"] = profile.academyName
        if (profile.categoryId.isNotBlank()) accountUpdates["categoryId"] = profile.categoryId
        if (profile.category.isNotBlank()) accountUpdates["category"] = profile.category
        if (accountUpdates.isNotEmpty()) {
            batch.update(firestore.collection("users").document(profile.id), accountUpdates)
        }
        batch.commit().await()
    }
}

class FirestoreMatchEventService(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    fun listenToMatches(
        onChange: (List<MatchRecord>) -> Unit,
        onError: (String) -> Unit,
    ): ListenerRegistration =
        firestore.collection("matches")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onError("No se pudieron cargar los partidos desde Firebase: ${error.message}")
                } else if (snapshot != null) {
                    onChange(
                        snapshot.documents.mapNotNull { document ->
                            if (document.id == "demo_match_1") return@mapNotNull null
                            val data = document.data ?: return@mapNotNull null
                            data.toMatchRecord(document.id)
                        }.sortedBy { it.startedAtMillis }
                    )
                }
            }

    suspend fun saveMatchEvent(event: MatchEvent, matchId: String) {
        val eventData = event.toFirestoreData() + ("matchId" to matchId)
        firestore.collection("match_events").document(event.id).set(eventData).await()
    }

    suspend fun saveMatch(match: MatchRecord) {
        val matchData = mapOf(
            "id" to match.id,
            "homeTeamName" to match.homeTeamName,
            "awayTeamName" to match.awayTeamName,
            "status" to match.status.name,
            "durationMinutes" to match.durationMinutes,
            "startingPlayers" to match.startingPlayers,
            "startedAtMillis" to match.startedAtMillis,
            "finishedAtMillis" to match.finishedAtMillis,
            "events" to match.events.map { it.toFirestoreData() },
            "elapsedSeconds" to match.elapsedSeconds,
            "isTimerRunning" to match.isTimerRunning,
            "timerUpdatedAtMillis" to match.timerUpdatedAtMillis,
        )
        firestore.collection("matches").document(match.id).set(matchData).await()
    }

    private fun Map<String, Any?>.toMatchRecord(documentId: String): MatchRecord? {
        val homeTeamName = this["homeTeamName"] as? String ?: return null
        val awayTeamName = this["awayTeamName"] as? String ?: return null
        val statusName = this["status"] as? String ?: return null
        val status = MatchStatus.entries.firstOrNull { it.name == statusName } ?: return null
        val startedAtMillis = (this["startedAtMillis"] as? Number)?.toLong() ?: return null
        val durationMinutes = (this["durationMinutes"] as? Number)?.toInt() ?: 0
        val events = (this["events"] as? List<*>)
            .orEmpty()
            .mapNotNull { value ->
                val data = value as? Map<*, *> ?: return@mapNotNull null
                val id = data["id"] as? String ?: return@mapNotNull null
                val eventTypeName = data["eventType"] as? String ?: return@mapNotNull null
                val eventType = EventType.entries.firstOrNull { it.name == eventTypeName }
                    ?: return@mapNotNull null
                val eventStatusName = data["status"] as? String
                val eventStatus = MatchEventStatus.entries
                    .firstOrNull { it.name == eventStatusName }
                    ?: MatchEventStatus.ACTIVE
                MatchEvent(
                    id = id,
                    minute = (data["minute"] as? Number)?.toInt() ?: 0,
                    eventType = eventType,
                    teamName = data["teamName"] as? String ?: "",
                    playerName = data["playerName"] as? String ?: "Jugador no identificado",
                    assistantPlayerName = (data["assistantPlayerName"] as? String)
                        ?.takeIf(String::isNotBlank),
                    notes = data["notes"] as? String ?: "",
                    status = eventStatus,
                    modifiedByUserId = (data["modifiedByUserId"] as? String)
                        ?.takeIf(String::isNotBlank),
                    modifiedAtMillis = (data["modifiedAtMillis"] as? Number)?.toLong()
                        ?.takeIf { it > 0 },
                    correctionReason = (data["correctionReason"] as? String)
                        ?.takeIf(String::isNotBlank),
                )
            }
        return MatchRecord(
            id = this["id"] as? String ?: documentId,
            homeTeamName = homeTeamName,
            awayTeamName = awayTeamName,
            status = status,
            durationMinutes = durationMinutes,
            startingPlayers = (this["startingPlayers"] as? List<*>)
                .orEmpty()
                .filterIsInstance<String>(),
            events = events.sortedByDescending { it.minute },
            startedAtMillis = startedAtMillis,
            finishedAtMillis = (this["finishedAtMillis"] as? Number)?.toLong()
                ?.takeIf { it > 0 },
            elapsedSeconds = (this["elapsedSeconds"] as? Number)?.toInt()
                ?: durationMinutes * 60,
            isTimerRunning = this["isTimerRunning"] as? Boolean ?: false,
            timerUpdatedAtMillis = (this["timerUpdatedAtMillis"] as? Number)?.toLong()
                ?: startedAtMillis,
        )
    }

    private fun MatchEvent.toFirestoreData(): Map<String, Any> = mapOf(
        "id" to id,
        "minute" to minute,
        "eventType" to eventType.name,
        "teamName" to teamName,
        "playerName" to playerName,
        "assistantPlayerName" to (assistantPlayerName ?: ""),
        "notes" to notes,
        "status" to status.name,
        "modifiedByUserId" to (modifiedByUserId ?: ""),
        "modifiedAtMillis" to (modifiedAtMillis ?: 0L),
        "correctionReason" to (correctionReason ?: "")
    )
}
