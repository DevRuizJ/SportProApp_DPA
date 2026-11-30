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
import com.dpa.sportpro.ui.theme.CardBackground
import com.dpa.sportpro.ui.theme.InputBorder
import com.dpa.sportpro.ui.theme.NeonGreen
import com.dpa.sportpro.ui.theme.TextMuted
import com.dpa.sportpro.ui.theme.TextWhite

val familyRelationshipOptions =
    listOf("Tío(a)", "Padre", "Madre", "Abuelo(a)", "Padrino/Madrina", "Otros")

@Composable
fun FamilyRelationshipDropdown(
    value: String,
    onValueChange: (String) -> Unit,
    label: String = "Parentesco",
) {
    var expanded by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = true }
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            label = { Text(label, color = TextMuted) },
            placeholder = { Text("Selecciona el parentesco", color = TextMuted) },
            modifier = Modifier.fillMaxWidth(),
            readOnly = true,
            enabled = false,
            singleLine = true,
            trailingIcon = {
                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = "Seleccionar parentesco",
                    tint = TextMuted
                )
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = TextWhite,
                unfocusedTextColor = TextWhite,
                disabledTextColor = TextWhite,
                focusedBorderColor = NeonGreen,
                unfocusedBorderColor = InputBorder,
                disabledBorderColor = InputBorder,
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
            familyRelationshipOptions.forEach { relationship ->
                DropdownMenuItem(
                    text = { Text(relationship) },
                    onClick = {
                        onValueChange(relationship)
                        expanded = false
                    }
                )
            }
        }
    }
}
