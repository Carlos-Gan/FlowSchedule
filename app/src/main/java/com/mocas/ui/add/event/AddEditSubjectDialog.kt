package com.mocas.ui.add.event

import android.content.Context
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mocas.R
import com.mocas.data.local.AcademicPeriodEntity
import com.mocas.data.local.ScheduleSlotEntity
import com.mocas.data.local.SubjectEntity
import com.mocas.data.local.SubjectWithSlots
import com.mocas.ui.add.subject.GeneralDetailsCard
import com.mocas.ui.add.subject.PersonalizationCard
import com.mocas.ui.add.subject.SchedulesCard
import com.mocas.ui.add.subject.SessionTimePickerDialog
import androidx.compose.material3.MaterialTheme
import com.mocas.util.DateTimeUtils
import java.util.Locale

// --- Clases de Datos ---
data class SlotDraft(
    val idsByDay: Map<Int, Long> = emptyMap(),
    val selectedDays: Set<Int> = setOf(1),
    val startTime: String = "08:00",
    val endTime: String = "09:00",
    val room: String = ""
)

private data class TimePickerTarget(
    val slotIndex: Int,
    val isStartTime: Boolean
)

@Composable
fun AddEditSubjectScreen(
    editingSubject: SubjectWithSlots?,
    academicPeriods: List<AcademicPeriodEntity>,
    existingSubjects: List<SubjectWithSlots>,
    onBack: () -> Unit,
    onSavePeriod: (AcademicPeriodEntity) -> Unit,
    onSave: (SubjectEntity, List<ScheduleSlotEntity>) -> Unit
) {
    BackHandler(enabled = true, onBack = onBack)

    val initialSub = editingSubject?.subject

    var name by remember { mutableStateOf(initialSub?.name ?: "") }
    var code by remember { mutableStateOf(initialSub?.code ?: "") }
    var professor by remember { mutableStateOf(initialSub?.professor ?: "") }
    var professorRating by remember { mutableStateOf(initialSub?.professorRating?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } ?: "") }
    var defaultRoom by remember { mutableStateOf(initialSub?.defaultRoom ?: "") }
    var colorHex by remember { mutableStateOf(initialSub?.colorHex ?: "#3B82F6") }
    val universityTag = stringResource(R.string.tag_universidad).uppercase(Locale.ROOT)
    var organizationTag by remember { mutableStateOf(initialSub?.organizationTag ?: universityTag) }
    var isImportant by remember { mutableStateOf(initialSub?.isImportant ?: false) }

    val suggestedPeriod = remember(academicPeriods) {
        val today = DateTimeUtils.today()
        academicPeriods.firstOrNull { period ->
            val start = DateTimeUtils.parseDate(period.startDate)
            val end = DateTimeUtils.parseDate(period.endDate)
            start != null && end != null && today in start..end
        } ?: academicPeriods.firstOrNull()
    }

    var semesterStart by remember { mutableStateOf(initialSub?.semesterStart ?: suggestedPeriod?.startDate ?: DateTimeUtils.todayString()) }
    var semesterEnd by remember { mutableStateOf(initialSub?.semesterEnd ?: suggestedPeriod?.endDate ?: DateTimeUtils.today().plusMonths(4).toString()) }

    var timePickerTarget by remember { mutableStateOf<TimePickerTarget?>(null) }

    val slotsList = remember {
        mutableStateListOf<SlotDraft>().apply {
            if (editingSubject?.slots.isNullOrEmpty()) {
                add(SlotDraft())
            } else {
                editingSubject.slots.groupBy { Triple(it.startTime, it.endTime, it.room) }.values.forEach { groupedSlots ->
                    val firstSlot = groupedSlots.first()
                    add(SlotDraft(
                        idsByDay = groupedSlots.associate { it.dayOfWeek to it.id },
                        selectedDays = groupedSlots.mapTo(sortedSetOf()) { it.dayOfWeek },
                        startTime = firstSlot.startTime,
                        endTime = firstSlot.endTime,
                        room = firstSlot.room
                    ))
                }
            }
        }
    }

    val slotConflicts = detectScheduleConflicts(slotsList, existingSubjects, initialSub?.id, semesterStart, semesterEnd)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (initialSub == null) stringResource(R.string.nueva_materia_titulo) else stringResource(R.string.editar_materia_titulo),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.volver_desc))
                    }
                },
                actions = {
                    val isValid = name.isNotBlank() && slotsList.isNotEmpty() &&
                            (professorRating.isBlank() || professorRating.replace(',', '.').toDoubleOrNull()?.let { it in 0.0..10.0 } == true) &&
                            DateTimeUtils.isValidDate(semesterStart) && DateTimeUtils.isValidDate(semesterEnd) &&
                            slotsList.all { it.selectedDays.isNotEmpty() } &&
                            slotsList.all { DateTimeUtils.endIsAfterStart(it.startTime, it.endTime) } &&
                            slotConflicts.isEmpty()

                    Button(
                        onClick = {
                            if (isValid) {
                                val subject = SubjectEntity(
                                    id = initialSub?.id ?: 0L,
                                    name = name.trim(),
                                    code = code.trim(),
                                    professor = professor.trim(),
                                    professorEmail = if (professor.trim().equals(initialSub?.professor?.trim(), ignoreCase = true)) initialSub?.professorEmail.orEmpty() else "",
                                    professorPhone = if (professor.trim().equals(initialSub?.professor?.trim(), ignoreCase = true)) initialSub?.professorPhone.orEmpty() else "",
                                    professorRating = professorRating.replace(',', '.').toDoubleOrNull(),
                                    defaultRoom = defaultRoom.trim(),
                                    colorHex = colorHex,
                                    organizationTag = organizationTag,
                                    isImportant = isImportant,
                                    semesterStart = semesterStart.trim(),
                                    semesterEnd = semesterEnd.trim(),
                                    reminderMinutesBefore = initialSub?.reminderMinutesBefore ?: 15,
                                    syncCalendar = initialSub?.syncCalendar ?: false,
                                    createdAtMillis = initialSub?.createdAtMillis ?: System.currentTimeMillis(),
                                    updatedAtMillis = initialSub?.updatedAtMillis ?: System.currentTimeMillis()
                                )
                                val slots = slotsList.flatMap { draft ->
                                    draft.selectedDays.sorted().map { dayOfWeek ->
                                        ScheduleSlotEntity(
                                            id = draft.idsByDay[dayOfWeek] ?: 0L,
                                            subjectId = subject.id,
                                            dayOfWeek = dayOfWeek,
                                            startTime = draft.startTime.trim(),
                                            endTime = draft.endTime.trim(),
                                            room = draft.room.trim().ifBlank { defaultRoom.trim() }
                                        )
                                    }
                                }
                                onSave(subject, slots)
                            }
                        },
                        enabled = isValid,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.padding(end = 16.dp)
                    ) {
                        Text(stringResource(R.string.guardar), fontWeight = FontWeight.Medium)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            GeneralDetailsCard(
                name = name, onNameChange = { name = it },
                code = code, onCodeChange = { code = it },
                professor = professor, onProfessorChange = { professor = it },
                knownProfessors = existingSubjects.map { it.subject.professor.trim() }.filter { it.isNotBlank() },
                professorRating = professorRating, onProfessorRatingChange = { professorRating = it },
                defaultRoom = defaultRoom, onRoomChange = { defaultRoom = it },
                semesterStart = semesterStart, onStartChange = { semesterStart = it },
                semesterEnd = semesterEnd, onEndChange = { semesterEnd = it },
                academicPeriods = academicPeriods,
                onSavePeriod = onSavePeriod
            )

            PersonalizationCard(
                colorHex = colorHex, onColorChange = { colorHex = it },
                organizationTag = organizationTag, onTagChange = { organizationTag = it },
                isImportant = isImportant, onImportantChange = { isImportant = it }
            )

            SchedulesCard(
                slotsList = slotsList,
                slotConflicts = slotConflicts,
                defaultRoom = defaultRoom,
                onTimeClick = { index, isStart -> timePickerTarget = TimePickerTarget(index, isStart) },
                onAddSlot = { slotsList.add(SlotDraft(selectedDays = setOf(1), startTime = "10:00", endTime = "11:00")) },
                onRemoveSlot = { index -> slotsList.removeAt(index) },
                onUpdateSlot = { index, newDraft -> slotsList[index] = newDraft }
            )
        }
    }

    timePickerTarget?.let { target ->
        val draft = slotsList.getOrNull(target.slotIndex)
        if (draft != null) {
            SessionTimePickerDialog(
                title = if (target.isStartTime) stringResource(R.string.hora_inicio_titulo) else stringResource(R.string.hora_fin_titulo),
                initialTime = if (target.isStartTime) draft.startTime else draft.endTime,
                onDismiss = { timePickerTarget = null },
                onTimeSelected = { selectedTime ->
                    val currentDraft = slotsList.getOrNull(target.slotIndex)
                    if (currentDraft != null) {
                        slotsList[target.slotIndex] = if (target.isStartTime) {
                            // Al cambiar el inicio, siempre sumamos una hora automáticamente
                            currentDraft.copy(startTime = selectedTime, endTime = DateTimeUtils.getEndTime(selectedTime))
                        } else {
                            currentDraft.copy(endTime = selectedTime)
                        }
                    }
                    timePickerTarget = null
                }
            )
        }
    }
}


// --- Funciones Auxiliares ---

fun parseTime(value: String): Pair<Int, Int> {
    val parts = value.split(":")
    val hour = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 8
    val minute = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
    return hour to minute
}

fun formatTime(hour: Int, minute: Int): String =
    String.format(Locale.ROOT, "%02d:%02d", hour, minute)

fun buildPeriodName(context: Context, startDate: String, endDate: String): String {
    val start = DateTimeUtils.parseDate(startDate) ?: return context.getString(R.string.periodo_academico_default)
    val end = DateTimeUtils.parseDate(endDate) ?: return context.getString(R.string.periodo_academico_default)
    val locale = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        context.resources.configuration.locales[0]
    } else {
        @Suppress("DEPRECATION")
        context.resources.configuration.locale
    }
    val startMonthName = start.month.getDisplayName(java.time.format.TextStyle.FULL, locale)
        .replaceFirstChar { it.titlecase(locale) }
    val endMonthName = end.month.getDisplayName(java.time.format.TextStyle.FULL, locale)
        .replaceFirstChar { it.titlecase(locale) }

    return if (start.year == end.year) {
        "$startMonthName – $endMonthName ${start.year}"
    } else {
        "$startMonthName ${start.year} – $endMonthName ${end.year}"
    }
}

@Composable
internal fun detectScheduleConflicts(
    drafts: List<SlotDraft>,
    existingSubjects: List<SubjectWithSlots>,
    excludedSubjectId: Long?,
    periodStart: String,
    periodEnd: String
): Map<Int, List<String>> {
    val conflicts = mutableMapOf<Int, MutableList<String>>()

    drafts.forEachIndexed { firstIndex, first ->
        drafts.drop(firstIndex + 1).forEachIndexed { offset, second ->
            val secondIndex = firstIndex + offset + 1
            if (!timeRangesOverlap(first.startTime, first.endTime, second.startTime, second.endTime)) {
                return@forEachIndexed
            }
            val sharedDays = first.selectedDays intersect second.selectedDays
            sharedDays.forEach { day ->
                val dayNameStr = shortDayName(day)
                conflicts.getOrPut(firstIndex) { mutableListOf() }.add(
                    stringResource(R.string.error_cruce_sesion, secondIndex + 1, dayNameStr)
                )
                conflicts.getOrPut(secondIndex) { mutableListOf() }.add(
                    stringResource(R.string.error_cruce_sesion, firstIndex + 1, dayNameStr)
                )
            }
        }
    }

    val newStart = DateTimeUtils.parseDate(periodStart)
    val newEnd = DateTimeUtils.parseDate(periodEnd)
    if (newStart != null && newEnd != null) {
        existingSubjects
            .filter { it.subject.id != excludedSubjectId }
            .filter { existing ->
                val existingStart = DateTimeUtils.parseDate(existing.subject.semesterStart)
                val existingEnd = DateTimeUtils.parseDate(existing.subject.semesterEnd)
                existingStart != null && existingEnd != null &&
                        !existingEnd.isBefore(newStart) && !newEnd.isBefore(existingStart)
            }
            .forEach { existing ->
                drafts.forEachIndexed { draftIndex, draft ->
                    existing.slots.forEach { savedSlot ->
                        if (
                            savedSlot.dayOfWeek in draft.selectedDays &&
                            timeRangesOverlap(
                                draft.startTime,
                                draft.endTime,
                                savedSlot.startTime,
                                savedSlot.endTime
                            )
                        ) {
                            conflicts.getOrPut(draftIndex) { mutableListOf() }.add(
                                stringResource(
                                    R.string.error_cruce_materia,
                                    existing.subject.name,
                                    shortDayName(savedSlot.dayOfWeek),
                                    savedSlot.startTime,
                                    savedSlot.endTime
                                )
                            )
                        }
                    }
                }
            }
    }

    return conflicts.mapValues { (_, messages) -> messages.distinct() }
}

private fun timeRangesOverlap(
    firstStart: String,
    firstEnd: String,
    secondStart: String,
    secondEnd: String
): Boolean {
    return !(!DateTimeUtils.isValidTime(firstStart) ||
            !DateTimeUtils.isValidTime(firstEnd) ||
            !DateTimeUtils.isValidTime(secondStart) ||
            !DateTimeUtils.isValidTime(secondEnd)) && firstStart < secondEnd && firstEnd > secondStart
}

@Composable
private fun shortDayName(day: Int): String = when (day) {
    1 -> stringResource(R.string.lunes).lowercase()
    2 -> stringResource(R.string.martes).lowercase()
    3 -> stringResource(R.string.miercoles).lowercase()
    4 -> stringResource(R.string.jueves).lowercase()
    5 -> stringResource(R.string.viernes).lowercase()
    6 -> stringResource(R.string.sabado).lowercase()
    else -> stringResource(R.string.domingo).lowercase()
}
