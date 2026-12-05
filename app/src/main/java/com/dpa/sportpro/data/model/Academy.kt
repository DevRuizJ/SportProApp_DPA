package com.dpa.sportpro.data.model

import java.math.BigInteger

data class AcademyCategory(
    val id: String = "",
    val name: String,
    val coachId: String? = null,
    val coachName: String = "",
    val coachIds: List<String> = emptyList(),
    val coachNames: List<String> = emptyList()
) {
    val assignedCoachIds: List<String>
        get() = (coachIds + listOfNotNull(coachId)).filter(String::isNotBlank).distinct()

    val assignedCoachNames: List<String>
        get() = (coachNames + listOf(coachName))
            .filter(String::isNotBlank)
            .distinct()
}

data class Academy(
    val id: String = "",
    val name: String,
    val shieldUrl: String = "",
    val crestUri: String = "",
    val venue: String = "",
    val mainVenue: String = "",
    val description: String = "",
    val categories: List<AcademyCategory> = emptyList()
)

fun List<AcademyCategory>.sortedByCategoryName(): List<AcademyCategory> =
    sortedWith(Comparator { first, second ->
        compareCategoryNamesNaturally(first.name, second.name)
    })

private fun compareCategoryNamesNaturally(first: String, second: String): Int {
    val firstParts = Regex("\\d+|\\D+").findAll(first.trim()).map { it.value }.toList()
    val secondParts = Regex("\\d+|\\D+").findAll(second.trim()).map { it.value }.toList()

    for (index in 0 until minOf(firstParts.size, secondParts.size)) {
        val firstPart = firstParts[index]
        val secondPart = secondParts[index]
        val firstNumber = firstPart.toBigIntegerOrNull()
        val secondNumber = secondPart.toBigIntegerOrNull()
        val comparison = if (firstNumber != null && secondNumber != null) {
            firstNumber.compareTo(secondNumber)
        } else {
            firstPart.compareTo(secondPart, ignoreCase = true)
        }
        if (comparison != 0) return comparison
    }

    val partCountComparison = firstParts.size.compareTo(secondParts.size)
    if (partCountComparison != 0) return partCountComparison
    return first.compareTo(second, ignoreCase = true)
}
