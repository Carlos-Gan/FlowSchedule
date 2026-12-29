package com.mocas.ui.add.subject

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mocas.R
import com.mocas.data.local.AcademicPeriodEntity
import com.mocas.ui.add.CustomInputField
import com.mocas.ui.add.event.buildPeriodName
import com.mocas.ui.components.CalendarDateField
import com.mocas.ui.util.capitalizeFirstLetter
import com.mocas.util.DateTimeUtils
import java.util.Locale

@Composable
fun GeneralDetailsCard(
    name: String, onNameChange: (String) -> Unit,
    code: String, onCodeChange: (String) -> Unit,
    professor: String, onProfessorChange: (String) -> Unit,
    knownProfessors: List<String>,
    professorRating: String, onProfessorRatingChange: (String) -> Unit,
    defaultRoom: String, onRoomChange: (String) -> Unit,
    semesterStart: String, onStartChange: (String) -> Unit,
    semesterEnd: String, onEndChange: (String) -> Unit,
    academicPeriods: List<AcademicPeriodEntity>,
    onSavePeriod: (AcademicPeriodEntity) -> Unit
) {
    val context = LocalContext.current
    BaseCard(
        title = stringResource(R.string.detalles_generales_titulo),
        subtitle = stringResource(R.string.sub_detalles_generales)
    ) {
        // --- Sección de Periodo Académico ---
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.periodo_academico_mayus),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Black, letterSpacing = 1.sp),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.selecciona_periodo_o_fechas),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                }

                val canSavePeriod = DateTimeUtils.isValidDate(semesterStart) &&
                        DateTimeUtils.parseDate(semesterEnd)?.let { end ->
                            DateTimeUtils.parseDate(semesterStart)?.let { start ->
                                !end.isBefore(start)
                            } ?: false
                        } ?: false

                OutlinedButton(
                    onClick = {
                        onSavePeriod(
                            AcademicPeriodEntity(
                                name = buildPeriodName(context, semesterStart, semesterEnd),
                                startDate = semesterStart,
                                endDate = semesterEnd
                            )
                        )
                    },
                    enabled = canSavePeriod,
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier.height(32.dp)
                ) {
                    Text(stringResource(R.string.guardar_periodo_boton), fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
            }

            if (academicPeriods.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(academicPeriods, key = { it.id }) { period ->
                        val selected = period.startDate == semesterStart && period.endDate == semesterEnd
                        Surface(
                            modifier = Modifier.clickable {
                                onStartChange(period.startDate)
                                onEndChange(period.endDate)
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Text(
                                text = period.name,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Fechas de inicio y fin
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CalendarDateField(
                    value = semesterStart,
                    onDateSelected = onStartChange,
                    label = stringResource(R.string.inicio_periodo_label),
                    isError = !DateTimeUtils.isValidDate(semesterStart),
                    modifier = Modifier.weight(1f)
                )
                CalendarDateField(
                    value = semesterEnd,
                    onDateSelected = onEndChange,
                    label = stringResource(R.string.fin_periodo_label),
                    isError = !DateTimeUtils.isValidDate(semesterEnd),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // --- CAMPOS DE TEXTO ---
        CustomInputField(
            label = stringResource(R.string.nombre_materia_label) + " *",
            placeholder = stringResource(R.string.nombre_materia_placeholder),
            value = name,
            onValueChange = { onNameChange(capitalizeFirstLetter(it)) }
        )

        CustomInputField(
            label = stringResource(R.string.codigo_label),
            placeholder = stringResource(R.string.codigo_placeholder),
            value = code,
            onValueChange = { onCodeChange(it.uppercase(Locale.ROOT)) }
        )

        val professorMatches = knownProfessors
            .filter { it.contains(professor.trim(), ignoreCase = true) }
            .filterNot { it.equals(professor.trim(), ignoreCase = true) }
            .distinctBy { it.lowercase(Locale.ROOT) }
            .sortedWith(compareBy<String> { !it.startsWith(professor.trim(), ignoreCase = true) }.thenBy { it.lowercase(Locale.ROOT) })
            .take(5)

        CustomInputField(
            label = stringResource(R.string.profesor_label),
            placeholder = stringResource(R.string.profesor_placeholder),
            value = professor,
            onValueChange = { onProfessorChange(capitalizeFirstLetter(it)) },
            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)) }
        )
        if (professor.trim().length >= 2 && professorMatches.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(vertical = 4.dp)
            ) {
                professorMatches.forEach { suggestion ->
                    Text(
                        text = suggestion,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onProfessorChange(suggestion) }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        CustomInputField(
            label = stringResource(R.string.calificacion_maestro_label),
            placeholder = stringResource(R.string.calificacion_maestro_placeholder),
            value = professorRating,
            onValueChange = { value ->
                if (value.isEmpty() || value.matches(Regex("\\d{0,2}([.,]\\d{0,1})?"))) {
                    onProfessorRatingChange(value)
                }
            }
        )

        CustomInputField(
            label = stringResource(R.string.aula_principal_label),
            placeholder = stringResource(R.string.aula_principal_placeholder),
            value = defaultRoom,
            onValueChange = { onRoomChange(capitalizeFirstLetter(it)) },
            leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)) }
        )
    }
}
