package com.mocas.ui.components.horario

import android.annotation.SuppressLint
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mocas.R
import com.mocas.data.local.SubjectWithSlots
import com.mocas.data.local.AcademicPeriodEntity
import com.mocas.ui.components.EmptyStateCard
import com.mocas.ui.components.parseColorFromHex
import com.mocas.util.DateTimeUtils
import kotlin.text.isNotBlank

@SuppressLint("ConfigurationScreenWidthHeight")
@Composable
fun SubjectListView(
    subjectsWithSlots: List<SubjectWithSlots>,
    academicPeriods: List<AcademicPeriodEntity>,
    onSubjectClick: (Long) -> Unit,
    onAddNewSubject: () -> Unit,
    onManagePeriods: () -> Unit
) {
    val isTablet = LocalConfiguration.current.screenWidthDp >= 840
    val today = DateTimeUtils.todayString()
    val activePeriod = academicPeriods.firstOrNull { period ->
        period.startDate <= today && period.endDate >= today
    }
    val upcomingPeriod = academicPeriods
        .filter { it.startDate > today }
        .minByOrNull { it.startDate }
    val mostRecentEndedPeriod = academicPeriods
        .filter { it.endDate < today }
        .maxByOrNull { it.endDate }
    val visibleSubjects = activePeriod?.let { period ->
        subjectsWithSlots.filter { item ->
            item.subject.semesterStart <= period.endDate && item.subject.semesterEnd >= period.startDate
        }
    }.orEmpty()

    if (activePeriod == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            EmptyStateCard(
                title = when {
                    upcomingPeriod != null && mostRecentEndedPeriod != null -> stringResource(R.string.lista_periodo_finalizado, mostRecentEndedPeriod.name)
                    upcomingPeriod != null -> stringResource(R.string.lista_esperando_periodo, upcomingPeriod.name)
                    mostRecentEndedPeriod != null -> stringResource(R.string.lista_periodo_finalizado, mostRecentEndedPeriod.name)
                    else -> stringResource(R.string.lista_sin_periodo_activo)
                },
                message = when {
                    upcomingPeriod != null && mostRecentEndedPeriod != null -> stringResource(
                        R.string.lista_periodo_finalizado_proximo,
                        mostRecentEndedPeriod.name,
                        DateTimeUtils.formatDate(mostRecentEndedPeriod.endDate),
                        upcomingPeriod.name,
                        DateTimeUtils.formatDate(upcomingPeriod.startDate)
                    )
                    upcomingPeriod != null -> stringResource(
                        R.string.lista_periodo_inicia_fecha,
                        DateTimeUtils.formatDate(upcomingPeriod.startDate)
                    )
                    mostRecentEndedPeriod != null -> stringResource(
                        R.string.lista_periodo_termino_fecha,
                        DateTimeUtils.formatDate(mostRecentEndedPeriod.endDate)
                    )
                    else -> stringResource(R.string.lista_configura_periodo)
                },
                icon = Icons.Default.CalendarMonth,
                actionButtonText = stringResource(R.string.lista_ver_periodos),
                onActionClick = onManagePeriods
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "active_period_banner") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text(
                        stringResource(R.string.lista_periodo_actual),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        activePeriod.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
        if (visibleSubjects.isEmpty()) {
            item(key = "empty_active_period") {
                EmptyStateCard(
                    title = stringResource(R.string.lista_periodo_sin_materias),
                    message = stringResource(R.string.mensaje_primera_materia),
                    icon = Icons.Default.School,
                    actionButtonText = stringResource(R.string.agregar_materia_boton),
                    onActionClick = onAddNewSubject
                )
            }
        }
        items(visibleSubjects, key = { it.subject.id }) { subWithSlots ->
            val sub = subWithSlots.subject
            val color = parseColorFromHex(sub.colorHex)

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSubjectClick(sub.id) }
                    .testTag("subject_list_card_${sub.id}"),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceDim),
                elevation = CardDefaults.cardElevation(1.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(if (isTablet) 28.dp else 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (isTablet) 72.dp else 48.dp)
                            .clip(RoundedCornerShape(if (isTablet) 20.dp else 14.dp))
                            .background(color),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = sub.name.take(2).uppercase(),
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = if (isTablet) 24.sp else 16.sp
                        )
                    }

                    Spacer(modifier = Modifier.width(if (isTablet) 24.dp else 14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = sub.name,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = if (isTablet) 26.sp else 16.sp,
                                    lineHeight = if (isTablet) 31.sp else 19.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )

                            if (sub.code.isNotBlank()) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.widthIn(min = 48.dp, max = 76.dp)
                                ) {
                                    Text(
                                        text = sub.code,
                                        fontSize = if (isTablet) 14.sp else 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(
                                            horizontal = if (isTablet) 10.dp else 4.dp,
                                            vertical = if (isTablet) 7.dp else 4.dp
                                        )
                                    )
                                }
                            }
                        }

                        if (sub.professor.isNotBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(if (isTablet) 20.dp else 14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = sub.professor,
                                    fontSize = if (isTablet) 17.sp else 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(if (isTablet) 14.dp else 6.dp))

                        // Schedule badges summary
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(if (isTablet) 10.dp else 6.dp),
                            verticalArrangement = Arrangement.spacedBy(if (isTablet) 10.dp else 6.dp),
                            itemVerticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            subWithSlots.slots.forEach { slot ->
                                val dayAbbr = when (slot.dayOfWeek) {
                                    1 -> stringResource(R.string.dia_l)
                                    2 -> stringResource(R.string.dia_m)
                                    3 -> stringResource(R.string.dia_mi)
                                    4 -> stringResource(R.string.dia_j)
                                    5 -> stringResource(R.string.dia_v)
                                    6 -> stringResource(R.string.dia_s)
                                    else -> stringResource(R.string.dia_d)
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = color.copy(alpha = 0.12f)
                                ) {
                                    Text(
                                        text = "$dayAbbr ${slot.startTime}",
                                        color = color,
                                        fontSize = if (isTablet) 15.sp else 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(
                                            horizontal = if (isTablet) 12.dp else 6.dp,
                                            vertical = if (isTablet) 6.dp else 2.dp
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
