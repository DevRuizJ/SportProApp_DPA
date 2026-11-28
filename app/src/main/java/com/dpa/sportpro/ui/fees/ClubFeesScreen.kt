package com.dpa.sportpro.ui.fees

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.dpa.sportpro.data.model.FeeStatus
import com.dpa.sportpro.data.repository.ClubFee
import com.dpa.sportpro.data.repository.ClubFeesRepository
import com.dpa.sportpro.ui.components.SportProScreenHeader
import com.dpa.sportpro.ui.theme.CardBackground
import com.dpa.sportpro.ui.theme.ErrorRed
import com.dpa.sportpro.ui.theme.NeonGreen
import com.dpa.sportpro.ui.theme.TextMuted
import com.dpa.sportpro.ui.theme.TextWhite
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.math.BigDecimal
import java.time.Month
import java.time.Year
import java.time.format.TextStyle
import java.util.Locale

private val peru = Locale.forLanguageTag("es-PE")

@Composable
fun ClubFeesScreen(playerId: String, playerName: String, canEdit: Boolean, onBack: () -> Unit) {
    val repository = remember { ClubFeesRepository() }
    val scope = rememberCoroutineScope()
    var year by rememberSaveable(playerId) { mutableIntStateOf(Year.now().value) }
    var revision by remember { mutableIntStateOf(0) }
    var loaded by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var data by remember { mutableStateOf<Map<Int, ClubFee>>(emptyMap()) }
    var editing by remember { mutableStateOf<ClubFee?>(null) }
    LaunchedEffect(playerId, year, revision) {
        loaded = false
        error = null
        data = emptyMap()
        try {
            data = withTimeout(20_000) { repository.year(playerId, year).associateBy { it.month } }
            loaded = true
        } catch (exception: Exception) {
            error = feeError(exception)
        }
    }

    LazyColumn(
        Modifier.fillMaxSize(), contentPadding = PaddingValues(24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            SportProScreenHeader("Mensualidades", subtitle = playerName, onBack = onBack)
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(enabled = !saving && year > 2000, onClick = { year-- }) { Text("Anterior") }
                Text(year.toString(), color = TextWhite, fontWeight = FontWeight.Bold)
                TextButton(enabled = !saving && year < 2099, onClick = { year++ }) { Text("Siguiente") }
            }
            if (!loaded && error == null) LinearProgressIndicator(Modifier.fillMaxWidth())
            error?.let {
                Text(it, color = ErrorRed)
                TextButton(enabled = !saving, onClick = { revision++ }) { Text("Recargar") }
            }
        }
        if (loaded) {
            items((1..12).toList()) { month ->
                val fee = data[month]
                Card(colors = CardDefaults.cardColors(containerColor = CardBackground)) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(Month.of(month).getDisplayName(TextStyle.FULL, peru).replaceFirstChar { it.titlecase(peru) },
                                color = TextWhite, fontWeight = FontWeight.Bold)
                            Text(fee?.status?.label ?: "Sin registrar", color = if (fee == null) TextMuted else NeonGreen)
                        }
                        if (fee != null) Text("S/ ${BigDecimal.valueOf(fee.amountCents, 2)}", color = TextWhite)
                        if (canEdit) TextButton(enabled = !saving, onClick = {
                            editing = fee ?: ClubFee(month, 0L, FeeStatus.PENDING)
                        }) { Text("Editar") }
                    }
                }
            }
        }
    }

    editing?.let { fee ->
        var amount by remember(fee) { mutableStateOf(BigDecimal.valueOf(fee.amountCents, 2).toPlainString()) }
        var status by remember(fee) { mutableStateOf(fee.status) }
        var inputError by remember(fee) { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { if (!saving) editing = null },
            containerColor = CardBackground,
            title = { Text("Editar mensualidad") },
            text = {
                Column {
                    OutlinedTextField(amount, { amount = it }, label = { Text("Monto en soles") },
                        enabled = !saving, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    FeeStatus.entries.forEach { option ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(status == option, { status = option }, enabled = !saving)
                            Text(option.label)
                        }
                    }
                    inputError?.let { Text(it, color = ErrorRed) }
                }
            },
            confirmButton = {
                TextButton(enabled = !saving, onClick = {
                    val normalized = amount.trim().replace(',', '.')
                    if (!normalized.matches(Regex("[0-9]{1,7}(?:[.][0-9]{1,2})?"))) {
                        inputError = "Ingresa un monto positivo o cero con hasta dos decimales."
                        return@TextButton
                    }
                    val cents = BigDecimal(normalized).movePointRight(2).longValueExact()
                    if (cents > 100_000_000L) {
                        inputError = "El monto excede el máximo permitido."
                        return@TextButton
                    }
                    saving = true
                    inputError = null
                    scope.launch {
                        try {
                            withTimeout(20_000) { repository.save(playerId, year, fee.copy(amountCents = cents, status = status)) }
                            editing = null
                            revision++
                        } catch (exception: Exception) {
                            inputError = feeError(exception)
                        } finally {
                            saving = false
                        }
                    }
                }) { Text(if (saving) "Guardando…" else "Guardar") }
            },
            dismissButton = { TextButton(enabled = !saving, onClick = { editing = null }) { Text("Cancelar") } },
        )
    }
}

private fun feeError(exception: Exception): String = when (exception) {
    is TimeoutCancellationException -> "El servidor tardó demasiado. Vuelve a intentar."
    is CancellationException -> throw exception
    else -> "No se pudieron cargar o guardar las mensualidades. Verifica tu conexión y acceso."
}
