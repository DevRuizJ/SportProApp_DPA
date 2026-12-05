package com.dpa.sportpro.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.dpa.sportpro.data.model.Academy
import com.dpa.sportpro.data.model.AcademyCategory
import com.dpa.sportpro.ui.theme.CardBackground
import com.dpa.sportpro.ui.theme.ErrorRed
import com.dpa.sportpro.ui.theme.InputBorder
import com.dpa.sportpro.ui.theme.NeonGreen
import com.dpa.sportpro.ui.theme.TextMuted
import com.dpa.sportpro.ui.theme.TextWhite

@Composable
fun AcademySelector(
    academies: List<Academy>,
    selectedAcademyId: String,
    errorMessage: String?,
    onAcademySelected: (Academy) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedName = academies.firstOrNull { it.id == selectedAcademyId }?.name.orEmpty()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = academies.isNotEmpty()) { expanded = true }
    ) {
        OutlinedTextField(
            value = selectedName,
            onValueChange = {},
            label = { Text("Club al que perteneces", color = TextMuted) },
            placeholder = {
                Text(
                    if (academies.isEmpty()) "No hay clubes registrados"
                    else "Selecciona un club",
                    color = TextMuted
                )
            },
            modifier = Modifier.fillMaxWidth(),
            readOnly = true,
            enabled = false,
            singleLine = true,
            isError = errorMessage != null,
            supportingText = errorMessage?.let { message ->
                { Text(message, color = ErrorRed) }
            },
            trailingIcon = {
                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = "Seleccionar club",
                    tint = TextMuted
                )
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = TextWhite,
                unfocusedTextColor = TextWhite,
                disabledTextColor = TextWhite,
                focusedBorderColor = NeonGreen,
                unfocusedBorderColor = InputBorder,
                disabledBorderColor = errorMessage?.let { ErrorRed } ?: InputBorder,
                focusedContainerColor = CardBackground,
                unfocusedContainerColor = CardBackground,
                disabledContainerColor = CardBackground,
                disabledLabelColor = TextMuted,
                disabledPlaceholderColor = TextMuted,
                disabledTrailingIconColor = TextMuted
            )
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            academies.forEach { academy ->
                DropdownMenuItem(
                    text = { Text(academy.name) },
                    onClick = {
                        onAcademySelected(academy)
                        expanded = false
                    }
                )
            }
        }

    }
}

@Composable
fun RegistrationCategorySelector(
    categories: List<AcademyCategory>,
    selectedCategoryId: String,
    errorMessage: String?,
    onCategorySelected: (AcademyCategory) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val availableCategories = categories.filter { it.name.isNotBlank() }
    val selectedName = availableCategories
        .firstOrNull { it.id == selectedCategoryId }
        ?.name
        .orEmpty()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = availableCategories.isNotEmpty()) { expanded = true }
    ) {
        OutlinedTextField(
            value = selectedName,
            onValueChange = {},
            label = { Text("Categoría del jugador", color = TextMuted) },
            placeholder = {
                Text(
                    when {
                        selectedCategoryId.isNotBlank() && selectedName.isBlank() ->
                            "La categoría seleccionada ya no está disponible"
                        availableCategories.isEmpty() ->
                            "El club seleccionado no tiene categorías"
                        else -> "Selecciona una categoría"
                    },
                    color = TextMuted
                )
            },
            modifier = Modifier.fillMaxWidth(),
            readOnly = true,
            enabled = false,
            singleLine = true,
            isError = errorMessage != null,
            supportingText = errorMessage?.let { message ->
                { Text(message, color = ErrorRed) }
            },
            trailingIcon = {
                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = "Seleccionar categoría",
                    tint = TextMuted
                )
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = TextWhite,
                unfocusedTextColor = TextWhite,
                disabledTextColor = TextWhite,
                focusedBorderColor = NeonGreen,
                unfocusedBorderColor = InputBorder,
                disabledBorderColor = errorMessage?.let { ErrorRed } ?: InputBorder,
                focusedContainerColor = CardBackground,
                unfocusedContainerColor = CardBackground,
                disabledContainerColor = CardBackground,
                disabledLabelColor = TextMuted,
                disabledPlaceholderColor = TextMuted,
                disabledTrailingIconColor = TextMuted
            )
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            availableCategories.forEach { category ->
                DropdownMenuItem(
                    text = { Text(category.name) },
                    onClick = {
                        onCategorySelected(category)
                        expanded = false
                    }
                )
            }
        }
    }
}
