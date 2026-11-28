package com.dpa.sportpro.data.repository

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await

data class TeamLineup(
    val formation: String = "4-3-3",
    val starters: List<String> = emptyList(),
    val substitutes: List<String> = emptyList(),
    val captain: String = "",
    val squad: List<String> = emptyList(),
    val published: Boolean = false,
)

data class MatchLineupSource(val team: SportsTeam, val callup: TeamCallup, val lineup: TeamLineup)

class TeamLineupRepository {
    private fun ref(teamId: String, callupId: String) = SportProFirestore.instance.collection("sportsTeams")
        .document(teamId).collection("convocations").document(callupId).collection("lineups").document("current")

    suspend fun load(team: SportsTeam, callup: TeamCallup): TeamLineup {
        val snapshot = ref(team.id, callup.id).get(Source.SERVER).await()
        fun list(field: String) = (snapshot.get(field) as? List<*>)?.filterIsInstance<String>().orEmpty()
        if (!snapshot.exists()) return TeamLineup()
        return TeamLineup(snapshot.getString("formation") ?: "4-3-3", list("starters"), list("substitutes"),
            snapshot.getString("captain").orEmpty(), list("squad"), snapshot.getString("status") == "PUBLISHED")
    }

    suspend fun save(team: SportsTeam, callup: TeamCallup, lineup: TeamLineup) {
        val ids = lineup.starters + lineup.substitutes
        require(callup.published && ids.distinct().size == ids.size && callup.players.containsAll(ids))
        require(!lineup.published || lineup.starters.size == 11 && lineup.captain in lineup.starters) {
            "Elige once titulares y un capitán titular antes de publicar."
        }
        ref(team.id, callup.id).set(mapOf(
            "formation" to lineup.formation, "starters" to lineup.starters,
            "substitutes" to lineup.substitutes, "captain" to lineup.captain, "squad" to lineup.squad,
            "status" to if (lineup.published) "PUBLISHED" else "DRAFT", "updatedAt" to FieldValue.serverTimestamp(),
        )).await()
    }
}
