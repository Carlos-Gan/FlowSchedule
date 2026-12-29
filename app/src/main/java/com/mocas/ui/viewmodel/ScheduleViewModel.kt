package com.mocas.ui.viewmodel

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.Observer
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.mocas.BuildConfig
import com.mocas.R
import com.mocas.data.backup.AutomaticBackupInfo
import com.mocas.data.backup.AutomaticBackupManager
import com.mocas.data.backup.AutomaticBackupScheduler
import com.mocas.data.local.AcademicPeriodEntity
import com.mocas.data.local.AppDatabase
import com.mocas.data.local.ClassExceptionEntity
import com.mocas.data.local.ClassExceptionType
import com.mocas.data.local.ScheduleSlotEntity
import com.mocas.data.local.SchoolEventEntity
import com.mocas.data.local.SchoolEventType
import com.mocas.data.local.SchoolEventWithSubject
import com.mocas.data.local.SubjectEntity
import com.mocas.data.local.SubjectWithSlots
import com.mocas.data.local.GradeCategoryEntity
import com.mocas.data.local.GradeItemEntity
import com.mocas.data.local.GradeUnitCategoryWeightEntity
import com.mocas.data.local.GradeUnitEntity
import com.mocas.data.preferences.AppSettingsStore
import com.mocas.data.notifications.ReminderRescheduler
import com.mocas.data.widget.ScheduleWidgetProvider
import com.mocas.data.widget.DailyScheduleWidgetProvider
import com.mocas.data.widget.AcademicPeriodWidgetProvider
import com.mocas.data.repository.ScheduleRepository
import com.mocas.data.repository.SharedAvailability
import com.mocas.data.repository.CalendarSyncManager
import com.mocas.data.repository.CalendarSyncScheduler
import com.mocas.data.repository.CalendarSyncWorker
import com.mocas.ui.model.AppSettings
import com.mocas.ui.model.ClassOccurrenceInfo
import com.mocas.ui.model.BottomNavTab
import com.mocas.ui.model.DayClassItem
import com.mocas.ui.model.NextClassInfo
import com.mocas.ui.model.TimetableDisplayMode
import com.mocas.ui.model.DailyClassStats
import com.mocas.util.DateTimeUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime
import java.time.DayOfWeek
import java.time.temporal.TemporalAdjusters

class ScheduleViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = ScheduleRepository(application, AppDatabase.getDatabase(application))
    private val settingsStore = AppSettingsStore(application)
    private val automaticBackupManager = AutomaticBackupManager(application)

    private val _currentTab = MutableStateFlow(BottomNavTab.INICIO)
    val currentTab = _currentTab.asStateFlow()
    private val _timetableMode = MutableStateFlow(TimetableDisplayMode.SEMANAL)
    val timetableMode = _timetableMode.asStateFlow()
    private val _selectedDayOfWeek = MutableStateFlow(getCurrentDayOfWeekNumber())
    val selectedDayOfWeek = _selectedDayOfWeek.asStateFlow()
    private val _selectedWeekStart = MutableStateFlow(startOfWeek(LocalDate.now()))
    val selectedWeekStart = _selectedWeekStart.asStateFlow()
    private val _selectedCalendarDate = MutableStateFlow(getTodayDateString())
    val selectedCalendarDate = _selectedCalendarDate.asStateFlow()
    private val _eventFilter = MutableStateFlow(settingsStore.getEventFilter())
    val eventFilter = _eventFilter.asStateFlow()
    private val _eventStatusFilter = MutableStateFlow(settingsStore.getEventStatusFilter())
    val eventStatusFilter = _eventStatusFilter.asStateFlow()
    private val _appSettings = MutableStateFlow(settingsStore.load())
    val appSettings = _appSettings.asStateFlow()

    private val currentVersionCode = BuildConfig.VERSION_CODE
    private val _showWhatsNew = MutableStateFlow(settingsStore.getLastSeenVersionCode() < currentVersionCode)
    val showWhatsNew = _showWhatsNew.asStateFlow()

    fun dismissWhatsNew() {
        settingsStore.setLastSeenVersionCode(currentVersionCode)
        _showWhatsNew.value = false
    }

    private val _isAddSubjectOpen = MutableStateFlow(false)
    val isAddSubjectOpen = _isAddSubjectOpen.asStateFlow()
    private val _isAddEventOpen = MutableStateFlow(false)
    val isAddEventOpen = _isAddEventOpen.asStateFlow()
    private val _isGlobalSearchOpen = MutableStateFlow(false)
    val isGlobalSearchOpen = _isGlobalSearchOpen.asStateFlow()
    private val _isAppearanceOpen = MutableStateFlow(false)
    val isAppearanceOpen = _isAppearanceOpen.asStateFlow()
    private val _selectedSubjectDetailId = MutableStateFlow<Long?>(null)
    val selectedSubjectDetailId = _selectedSubjectDetailId.asStateFlow()
    private val _editingSubject = MutableStateFlow<SubjectWithSlots?>(null)
    val editingSubject = _editingSubject.asStateFlow()
    private val _editingEvent = MutableStateFlow<SchoolEventWithSubject?>(null)
    val editingEvent = _editingEvent.asStateFlow()
    private val _newEventSubjectId = MutableStateFlow<Long?>(null)
    val newEventSubjectId = _newEventSubjectId.asStateFlow()
    private val _newEventDate = MutableStateFlow<String?>(null)
    val newEventDate = _newEventDate.asStateFlow()
    private val _newEventType = MutableStateFlow<SchoolEventType?>(null)
    val newEventType = _newEventType.asStateFlow()
    private val _newEventTitle = MutableStateFlow<String?>(null)
    val newEventTitle = _newEventTitle.asStateFlow()
    private val _selectedClassOccurrence = MutableStateFlow<ClassOccurrenceInfo?>(null)
    val selectedClassOccurrence = _selectedClassOccurrence.asStateFlow()
    private val _eventAwaitingGrade = MutableStateFlow<SchoolEventWithSubject?>(null)
    val eventAwaitingGrade = _eventAwaitingGrade.asStateFlow()

    private val _userMessage = MutableStateFlow<String?>(null)
    val userMessage = _userMessage.asStateFlow()

    private val _pendingSharedAvailability = MutableStateFlow<SharedAvailability?>(null)
    val pendingSharedAvailability = _pendingSharedAvailability.asStateFlow()

    fun setIncomingAvailability(availability: SharedAvailability) {
        _pendingSharedAvailability.value = availability
    }

    fun consumeIncomingAvailability() {
        _pendingSharedAvailability.value = null
    }

    private val _isScheduleComparisonOpen = MutableStateFlow(false)
    val isScheduleComparisonOpen = _isScheduleComparisonOpen.asStateFlow()

    fun openScheduleComparison() {
        _isScheduleComparisonOpen.value = true
    }

    fun closeScheduleComparison() {
        _isScheduleComparisonOpen.value = false
    }

    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage = _syncMessage.asStateFlow()
    private val syncWorkInfoLiveData = WorkManager.getInstance(application)
        .getWorkInfosForUniqueWorkLiveData(CalendarSyncScheduler.ONE_TIME_WORK_NAME)
    private val syncWorkObserver = Observer<List<WorkInfo>> { workInfos ->
        val workInfo = workInfos.lastOrNull { it.state == WorkInfo.State.RUNNING }
            ?: workInfos.lastOrNull {
                it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.BLOCKED
            }
            ?: workInfos.lastOrNull()
        _syncMessage.value = when (workInfo?.state) {
            WorkInfo.State.RUNNING -> application.getString(R.string.calendar_sync_running)
            WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> {
                if (workInfo.runAttemptCount > 0) {
                    application.getString(R.string.calendar_sync_retrying)
                } else {
                    application.getString(R.string.calendar_sync_queued)
                }
            }
            WorkInfo.State.SUCCEEDED -> {
                val count = workInfo.outputData.getInt(CalendarSyncWorker.OUTPUT_EVENT_COUNT, 0)
                application.getString(R.string.calendar_sync_success_count, count)
            }
            WorkInfo.State.FAILED -> application.getString(
                R.string.calendar_sync_error,
                workInfo.outputData.getString(CalendarSyncWorker.OUTPUT_ERROR)
                    ?: application.getString(R.string.calendar_sync_unknown_error)
            )
            else -> null
        }
    }

    fun syncWithDeviceCalendar() {
        val context = getApplication<Application>()
        if (!CalendarSyncManager.hasCalendarPermissions(context)) {
            _syncMessage.value = context.getString(R.string.calendar_sync_permission_error)
            return
        }
        CalendarSyncScheduler.triggerImmediateSync(context)
    }


    val subjectsWithSlots: StateFlow<List<SubjectWithSlots>> = repository.allSubjectsWithSlots
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val allEventsWithSubject: StateFlow<List<SchoolEventWithSubject>> = repository.allEventsWithSubject
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val academicPeriods: StateFlow<List<AcademicPeriodEntity>> = repository.allAcademicPeriods
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val classExceptions: StateFlow<List<ClassExceptionEntity>> = repository.allClassExceptions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val deletedSubjects: StateFlow<List<SubjectEntity>> = repository.deletedSubjects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val deletedEvents: StateFlow<List<SchoolEventEntity>> = repository.deletedEvents
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val canceledClassExceptions: StateFlow<List<Pair<ClassExceptionEntity, String>>> = combine(
        repository.allClassExceptions,
        repository.allSubjectsWithSlots
    ) { exceptions, subjects ->
        exceptions.filter { it.type == ClassExceptionType.CANCELED && it.isInTrash }
            .map { exc ->
                val subName = subjects.find { it.subject.id == exc.subjectId }?.subject?.name
                    ?: getApplication<Application>().getString(R.string.materia)
                exc to subName
            }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val gradeCategories: StateFlow<List<GradeCategoryEntity>> = repository.gradeCategories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val gradeItems: StateFlow<List<GradeItemEntity>> = repository.gradeItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val gradeUnits: StateFlow<List<GradeUnitEntity>> = repository.gradeUnits
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val gradeUnitCategoryWeights: StateFlow<List<GradeUnitCategoryWeightEntity>> = repository.gradeUnitCategoryWeights
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    private val _automaticBackups = MutableStateFlow<List<AutomaticBackupInfo>>(emptyList())
    val automaticBackups = _automaticBackups.asStateFlow()
    private val _automaticBackupEnabled = MutableStateFlow(AutomaticBackupScheduler.isEnabled(application))
    val automaticBackupEnabled = _automaticBackupEnabled.asStateFlow()
    private val _automaticBackupInterval = MutableStateFlow(AutomaticBackupScheduler.getInterval(application))
    val automaticBackupInterval = _automaticBackupInterval.asStateFlow()
    val todayClasses: StateFlow<List<DayClassItem>> = combine(
        subjectsWithSlots,
        _selectedDayOfWeek,
        _selectedWeekStart,
        classExceptions
    ) { subjects, day, weekStart, exceptions ->
        computeClassesForDate(
            subjects,
            weekStart.plusDays((day - 1).toLong()),
            exceptions
        )
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val todayClassStats: StateFlow<DailyClassStats> = combine(
        subjectsWithSlots,
        classExceptions
    ) { subjects, exceptions ->
        computeDailyClassStats(subjects, LocalDate.now(), exceptions)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DailyClassStats())
    
    val currentStreak: StateFlow<Int> = allEventsWithSubject
        .map { list -> com.mocas.data.repository.StreakCalculator.calculateCurrentStreak(list.map { it.event }) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)
    
    val nextClassInfo: StateFlow<NextClassInfo?> = subjectsWithSlots
        .combine(_selectedDayOfWeek) { subjects, _ -> computeNextClass(subjects) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        syncWorkInfoLiveData.observeForever(syncWorkObserver)
        viewModelScope.launch {
            repository.purgeExpiredTrash()
            refreshAutomaticBackups()
        }
        viewModelScope.launch {
            combine(
                repository.allSubjectsWithSlots,
                repository.allEventsWithSubject,
                repository.allClassExceptions,
                repository.allAcademicPeriods,
                _appSettings
            ) { _, _, _, _, _ -> }
                .collectLatest {
                    ReminderRescheduler.reschedule(application)
                    ScheduleWidgetProvider.requestUpdate(application)
                    DailyScheduleWidgetProvider.requestUpdate(application)
                    AcademicPeriodWidgetProvider.requestUpdate(application)
                }
        }
    }

    override fun onCleared() {
        syncWorkInfoLiveData.removeObserver(syncWorkObserver)
    }

    fun setTab(tab: BottomNavTab) { _currentTab.value = tab }
    fun setTimetableMode(mode: TimetableDisplayMode) { _timetableMode.value = mode }
    fun selectTimetableDate(date: LocalDate) {
        _selectedWeekStart.value = startOfWeek(date)
        _selectedDayOfWeek.value = date.dayOfWeek.value
    }
    fun showPreviousWeek() { _selectedWeekStart.value = _selectedWeekStart.value.minusWeeks(1) }
    fun showNextWeek() { _selectedWeekStart.value = _selectedWeekStart.value.plusWeeks(1) }
    fun showCurrentWeek() {
        _selectedWeekStart.value = startOfWeek(LocalDate.now())
        _selectedDayOfWeek.value = getCurrentDayOfWeekNumber()
    }
    fun setSelectedCalendarDate(date: String) {
        if (DateTimeUtils.isValidDate(date)) _selectedCalendarDate.value = date
    }
    fun setEventFilter(filter: String) {
        _eventFilter.value = filter
        settingsStore.setEventFilter(filter)
    }
    fun setEventStatusFilter(filter: String) {
        _eventStatusFilter.value = filter
        settingsStore.setEventStatusFilter(filter)
    }
    fun updateSettings(newSettings: AppSettings) {
        _appSettings.value = newSettings
        settingsStore.save(newSettings)
    }
    fun completeOnboarding(settings: AppSettings) {
        updateSettings(
            settings.copy(
                userName = settings.userName.trim(),
                onboardingCompleted = true
            )
        )
    }
    fun clearUserMessage() { _userMessage.value = null }

    fun openAddSubject(subjectToEdit: SubjectWithSlots? = null) {
        _editingSubject.value = subjectToEdit
        _isAddSubjectOpen.value = true
    }
    fun closeAddSubject() {
        _isAddSubjectOpen.value = false
        _editingSubject.value = null
    }
    fun openAddEvent(
        eventToEdit: SchoolEventWithSubject? = null,
        subjectId: Long? = null,
        defaultDate: String? = null,
        defaultType: SchoolEventType? = null,
        defaultTitle: String? = null
    ) {
        _editingEvent.value = eventToEdit
        
        // Si no se especifica materia y no se está editando, intentamos detectar la clase actual
        val detectedSubjectId = if (eventToEdit == null && subjectId == null) {
            nextClassInfo.value?.let { info ->
                if (info.isHappeningNow) info.subject.id else null
            }
        } else null

        _newEventSubjectId.value = eventToEdit?.event?.subjectId ?: subjectId ?: detectedSubjectId
        _newEventDate.value = defaultDate?.takeIf(DateTimeUtils::isValidDate)
        _newEventType.value = defaultType
        _newEventTitle.value = defaultTitle
        _isAddEventOpen.value = true
    }
    fun closeAddEvent() {
        _isAddEventOpen.value = false
        _editingEvent.value = null
        _newEventSubjectId.value = null
        _newEventDate.value = null
        _newEventType.value = null
        _newEventTitle.value = null
    }
    fun openGlobalSearch() { _isGlobalSearchOpen.value = true }
    fun closeGlobalSearch() { _isGlobalSearchOpen.value = false }
    fun openAppearance() { _isAppearanceOpen.value = true }
    fun closeAppearance() { _isAppearanceOpen.value = false }
    fun openSubjectDetail(subjectId: Long) { _selectedSubjectDetailId.value = subjectId }
    fun closeSubjectDetail() { _selectedSubjectDetailId.value = null }
    fun openClassOccurrence(
        subject: SubjectEntity,
        slot: ScheduleSlotEntity,
        date: LocalDate,
        exception: ClassExceptionEntity? = null
    ) {
        _selectedClassOccurrence.value = ClassOccurrenceInfo(subject, slot, date.toString(), exception)
    }
    fun closeClassOccurrence() { _selectedClassOccurrence.value = null }

    fun saveClassException(item: ClassExceptionEntity) {
        viewModelScope.launch {
            runOperation {
                repository.saveClassException(item)
                closeClassOccurrence()
                _userMessage.value = if (item.type == ClassExceptionType.CANCELED) {
                    getApplication<Application>().getString(R.string.msg_clase_cancelada_fecha)
                } else {
                    getApplication<Application>().getString(R.string.msg_cambio_aplicado_fecha)
                }
            }
        }
    }

    fun deleteClassException(id: Long) {
        viewModelScope.launch {
            runOperation {
                check(repository.deleteClassException(id)) { getApplication<Application>().getString(R.string.error_sesion_no_existe) }
                closeClassOccurrence()
                _userMessage.value = getApplication<Application>().getString(R.string.msg_clase_horario_habitual)
            }
        }
    }

    fun permanentlyDeleteCanceledExceptionFromTrash(id: Long) {
        viewModelScope.launch {
            runOperation {
                check(repository.removeCanceledExceptionFromTrash(id)) {
                    getApplication<Application>().getString(R.string.error_sesion_no_existe)
                }
            }
        }
    }

    fun saveSubject(subject: SubjectEntity, slots: List<ScheduleSlotEntity>) {
        viewModelScope.launch {
            runOperation {
                if (subject.id == 0L) repository.insertSubjectWithSlots(subject, slots)
                else repository.updateSubjectWithSlots(subject, slots)
                closeAddSubject()
            }
        }
    }

    fun updateProfessorContact(professor: String, email: String, phone: String) {
        viewModelScope.launch {
            runOperation {
                repository.updateProfessorContact(professor, email, phone)
            }
        }
    }

    fun deleteSubject(subjectId: Long) {
        viewModelScope.launch {
            runOperation {
                check(repository.deleteSubject(subjectId)) { getApplication<Application>().getString(R.string.error_materia_no_existe) }
                closeSubjectDetail()
                _userMessage.value = getApplication<Application>().getString(R.string.msg_materia_papelera)
            }
        }
    }

    fun saveEvent(event: SchoolEventEntity, subtasks: List<com.mocas.data.local.SubtaskEntity>) {
        viewModelScope.launch {
            runOperation {
                if (event.id == 0L) repository.insertEvent(event, subtasks)
                else repository.updateEvent(event, subtasks)
                closeAddEvent()
            }
        }
    }

    fun restoreDeletedSubject(subjectId: Long) {
        viewModelScope.launch {
            runOperation {
                check(repository.restoreSubject(subjectId)) { getApplication<Application>().getString(R.string.error_materia_no_existe) }
                _userMessage.value = getApplication<Application>().getString(R.string.msg_materia_restaurada)
            }
        }
    }

    fun restoreDeletedEvent(eventId: Long) {
        viewModelScope.launch {
            runOperation {
                check(repository.restoreEvent(eventId)) { getApplication<Application>().getString(R.string.error_evento_no_existe) }
                _userMessage.value = getApplication<Application>().getString(R.string.msg_actividad_restaurada)
            }
        }
    }

    fun permanentlyDeleteSubject(subjectId: Long) {
        viewModelScope.launch {
            runOperation { repository.permanentlyDeleteSubject(subjectId) }
        }
    }

    fun permanentlyDeleteEvent(eventId: Long) {
        viewModelScope.launch {
            runOperation { repository.permanentlyDeleteEvent(eventId) }
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            runOperation {
                repository.emptyTrash()
                _userMessage.value = getApplication<Application>().getString(R.string.msg_papelera_vaciada)
            }
        }
    }

    fun saveAcademicPeriod(period: AcademicPeriodEntity) {
        viewModelScope.launch {
            runOperation {
                repository.saveAcademicPeriod(period)
                _userMessage.value = if (period.id == 0L) getApplication<Application>().getString(R.string.msg_periodo_guardado) else getApplication<Application>().getString(R.string.msg_periodo_actualizado)
            }
        }
    }

    fun deleteAcademicPeriod(periodId: Long) {
        viewModelScope.launch {
            runOperation {
                repository.deleteAcademicPeriod(periodId)
                _userMessage.value = getApplication<Application>().getString(R.string.msg_periodo_eliminado)
            }
        }
    }

    fun toggleEventCompleted(eventId: Long, completed: Boolean) {
        viewModelScope.launch {
            runOperation {
                val event = allEventsWithSubject.value.firstOrNull { it.event.id == eventId }
                if (completed && event?.event?.countsTowardGrade == true) {
                    _eventAwaitingGrade.value = event
                    return@runOperation
                }
                check(repository.setEventCompleted(eventId, completed)) { getApplication<Application>().getString(R.string.error_evento_no_existe) }
            }
        }
    }

    fun dismissGradeEntry() {
        _eventAwaitingGrade.value = null
    }

    fun openGradeEntry(eventId: Long) {
        viewModelScope.launch {
            repository.getAllEventsWithSubjectOnce().firstOrNull { it.event.id == eventId }?.let {
                _eventAwaitingGrade.value = it
            }
        }
    }

    fun completeEventWithGrade(eventId: Long, categoryId: Long, score: Double) {
        viewModelScope.launch {
            runOperation {
                check(repository.completeEventWithGrade(eventId, categoryId, score)) { getApplication<Application>().getString(R.string.error_evento_no_existe) }
                _eventAwaitingGrade.value = null
            }
        }
    }

    fun completeEventWithoutGrade(eventId: Long) {
        viewModelScope.launch {
            runOperation {
                check(repository.markEventGradePending(eventId)) { getApplication<Application>().getString(R.string.error_evento_no_existe) }
                _eventAwaitingGrade.value = null
            }
        }
    }

    fun toggleSubtaskCompleted(eventId: Long, subtaskId: Long, completed: Boolean) {
        viewModelScope.launch {
            runOperation {
                check(repository.setSubtaskCompleted(eventId, subtaskId, completed)) {
                    getApplication<Application>().getString(R.string.error_evento_no_existe)
                }
            }
        }
    }

    fun addGradeCategory(item: GradeCategoryEntity) {
        viewModelScope.launch { runOperation { repository.addGradeCategory(item) } }
    }

    fun addGradeItem(item: GradeItemEntity) {
        viewModelScope.launch { runOperation { repository.addGradeItem(item) } }
    }

    fun addGradeUnit(item: GradeUnitEntity) {
        viewModelScope.launch { runOperation { repository.addGradeUnit(item) } }
    }

    fun deleteGradeUnit(item: GradeUnitEntity) {
        viewModelScope.launch { runOperation { repository.deleteGradeUnit(item) } }
    }

    fun saveUnitCategoryWeights(unitId: Long, weights: List<GradeUnitCategoryWeightEntity>) {
        viewModelScope.launch { runOperation { repository.saveUnitCategoryWeights(unitId, weights) } }
    }

    fun resetUnitCategoryWeights(unitId: Long) {
        viewModelScope.launch { runOperation { repository.resetUnitCategoryWeights(unitId) } }
    }

    fun deleteGradeCategory(item: GradeCategoryEntity) {
        viewModelScope.launch { runOperation { repository.deleteGradeCategory(item) } }
    }

    fun deleteGradeItem(item: GradeItemEntity) {
        viewModelScope.launch { runOperation { repository.deleteGradeItem(item) } }
    }

    fun exportScheduleBackup(uri: Uri) {
        viewModelScope.launch {
            runOperation {
                val json = withContext(Dispatchers.IO) {
                    repository.exportScheduleBackup()
                }
                withContext(Dispatchers.IO) {
                    val resolver = getApplication<Application>().contentResolver
                    requireNotNull(resolver.openOutputStream(uri, "wt")) {
                        "No se pudo abrir el archivo de destino."
                    }.bufferedWriter().use { writer -> writer.write(json) }
                }
                _userMessage.value = getApplication<Application>().getString(R.string.msg_respaldo_exportado)
            }
        }
    }

    fun createFlowShareIntent(context: Context, onIntentReady: (Intent) -> Unit) {
        viewModelScope.launch {
            runOperation {
                val json = withContext(Dispatchers.IO) {
                    repository.exportScheduleBackup()
                }
                val intent = withContext(Dispatchers.IO) {
                    com.mocas.data.repository.ScheduleShareExporter.shareFlow(context, json)
                }
                onIntentReady(intent)
            }
        }
    }

    fun importScheduleBackup(uri: Uri) {
        viewModelScope.launch {
            runOperation {
                val json = withContext(Dispatchers.IO) {
                    val resolver = getApplication<Application>().contentResolver
                    requireNotNull(resolver.openInputStream(uri)) {
                        "No se pudo abrir el respaldo seleccionado."
                    }.bufferedReader().use { reader -> reader.readText() }
                }
                createAutomaticBackup("import")
                val summary = repository.importScheduleBackup(json)
                _userMessage.value = getApplication<Application>().getString(
                    R.string.msg_respaldo_restaurado_full,
                    summary.subjects,
                    summary.sessions,
                    summary.activities
                )
            }
        }
    }

    fun restoreAutomaticBackup(fileName: String) {
        viewModelScope.launch {
            runOperation {
                val json = withContext(Dispatchers.IO) { automaticBackupManager.read(fileName) }
                createAutomaticBackup("restore")
                val summary = repository.importScheduleBackup(json)
                refreshAutomaticBackups()
                _userMessage.value = getApplication<Application>().getString(
                    R.string.msg_respaldo_restaurado_simple,
                    summary.subjects,
                    summary.activities
                )
            }
        }
    }

    fun deleteAutomaticBackup(fileName: String) {
        viewModelScope.launch {
            runOperation {
                withContext(Dispatchers.IO) { automaticBackupManager.delete(fileName) }
                refreshAutomaticBackups()
            }
        }
    }

    fun setAutomaticBackupEnabled(enabled: Boolean) {
        _automaticBackupEnabled.value = enabled
        AutomaticBackupScheduler.configure(
            getApplication(),
            enabled = enabled,
            interval = _automaticBackupInterval.value
        )
    }

    fun setAutomaticBackupInterval(interval: String) {
        _automaticBackupInterval.value = interval
        AutomaticBackupScheduler.configure(
            getApplication(),
            enabled = _automaticBackupEnabled.value,
            interval = interval
        )
    }

    fun refreshAutomaticBackupsNow() {
        viewModelScope.launch { refreshAutomaticBackups() }
    }

    private suspend fun createAutomaticBackup(reasonCode: String) {
        withContext(Dispatchers.IO) {
            automaticBackupManager.create(repository.exportScheduleBackup(), reasonCode)
        }
        refreshAutomaticBackups()
    }

    private suspend fun refreshAutomaticBackups() {
        _automaticBackups.value = withContext(Dispatchers.IO) {
            automaticBackupManager.listFiles()
        }
    }

    private suspend fun runOperation(block: suspend () -> Unit) {
        try {
            block()
        } catch (error: Exception) {
            _userMessage.value = error.message ?: getApplication<Application>().getString(R.string.msg_error_inesperado)
        }
    }

    companion object {
        fun getCurrentDayOfWeekNumber(): Int = DateTimeUtils.currentDayOfWeek()
        fun getTodayDateString(): String = DateTimeUtils.todayString()

        fun getGreetingText(application: Application, name: String): String {
            val greetingRes = when (LocalTime.now().hour) {
                in 6..11 -> R.string.greeting_morning
                in 12..19 -> R.string.greeting_afternoon
                else -> R.string.greeting_night
            }
            val greeting = application.getString(greetingRes)
            return if (name.isBlank()) "¡$greeting!" else "¡$greeting, $name!"
        }

        fun startOfWeek(date: LocalDate): LocalDate =
            date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

        private fun computeClassesForDate(
            subjects: List<SubjectWithSlots>,
            date: LocalDate,
            exceptions: List<ClassExceptionEntity>
        ): List<DayClassItem> {
            val today = LocalDate.now()
            val nowMinutes = LocalTime.now().let { it.hour * 60 + it.minute }
            return subjects.filter { item ->
                val start = DateTimeUtils.parseDate(item.subject.semesterStart)
                val end = DateTimeUtils.parseDate(item.subject.semesterEnd)
                start != null && end != null && date in start..end
            }.flatMap { item ->
                item.slots.filter { it.dayOfWeek == date.dayOfWeek.value }.mapNotNull { slot ->
                    val exception = exceptions.firstOrNull {
                        it.slotId == slot.id && it.date == date.toString()
                    }
                    if (exception?.type == ClassExceptionType.CANCELED) return@mapNotNull null
                    val effectiveSlot = if (exception?.type == ClassExceptionType.MODIFIED) {
                        slot.copy(
                            startTime = exception.newStartTime ?: slot.startTime,
                            endTime = exception.newEndTime ?: slot.endTime,
                            room = exception.newRoom ?: slot.room
                        )
                    } else slot
                    val start = parseTimeToMinutes(effectiveSlot.startTime)
                    val end = parseTimeToMinutes(effectiveSlot.endTime)
                    val isToday = date == today
                    DayClassItem(
                        subject = item.subject,
                        slot = effectiveSlot,
                        isLiveNow = isToday && nowMinutes >= start && nowMinutes < end,
                        isCompletedToday = isToday && nowMinutes >= end
                    )
                }
            }.sortedBy { parseTimeToMinutes(it.slot.startTime) }
        }

        private fun computeDailyClassStats(
            subjects: List<SubjectWithSlots>,
            date: LocalDate,
            exceptions: List<ClassExceptionEntity>
        ): DailyClassStats {
            val classes = computeClassesForDate(subjects, date, exceptions)
            if (classes.isEmpty()) return DailyClassStats()

            val nowMinutes = LocalTime.now().let { it.hour * 60 + it.minute }
            
            var totalMinutes = 0.0
            var completedMinutes = 0.0
            
            classes.forEach { item ->
                val start = parseTimeToMinutes(item.slot.startTime)
                val end = parseTimeToMinutes(item.slot.endTime)
                val duration = (end - start).toDouble()
                
                totalMinutes += duration
                
                if (nowMinutes >= end) {
                    completedMinutes += duration
                } else if (nowMinutes > start) {
                    completedMinutes += (nowMinutes - start).toDouble()
                }
            }
            
            val remainingMinutes = (totalMinutes - completedMinutes).coerceAtLeast(0.0)
            val progress = if (totalMinutes > 0) (completedMinutes / totalMinutes).toFloat() else 0f
            
            return DailyClassStats(
                totalHours = totalMinutes / 60.0,
                remainingHours = remainingMinutes / 60.0,
                progress = progress
            )
        }

        private fun computeNextClass(subjects: List<SubjectWithSlots>): NextClassInfo? {
            val today = LocalDate.now()
            val nowMinutes = LocalTime.now().let { it.hour * 60 + it.minute }
            
            // Solo buscamos clases para el día de hoy para evitar mostrar clases de días futuros 
            // en el dashboard, según lo solicitado.
            val date = today
            
            val candidates = subjects.flatMap { item ->
                val semesterStart = DateTimeUtils.parseDate(item.subject.semesterStart)
                val semesterEnd = DateTimeUtils.parseDate(item.subject.semesterEnd)
                if (semesterStart == null || semesterEnd == null || date !in semesterStart..semesterEnd) {
                    emptyList()
                } else {
                    item.slots.filter { it.dayOfWeek == date.dayOfWeek.value }
                        .map { item.subject to it }
                }
            }.sortedBy { parseTimeToMinutes(it.second.startTime) }

            candidates.forEach { (subject, slot) ->
                val start = parseTimeToMinutes(slot.startTime)
                val end = parseTimeToMinutes(slot.endTime)
                
                // Si la clase no ha terminado todavía
                if (nowMinutes < end) {
                    val happening = nowMinutes >= start
                    val dayName = "Hoy"
                    
                    return NextClassInfo(
                        subject = subject,
                        slot = slot,
                        dayName = dayName,
                        timeRange = "${slot.startTime} - ${slot.endTime}",
                        room = slot.room.ifBlank { subject.defaultRoom },
                        // minutesUntil será >= 0 ya que happening=true -> 0, y !happening -> start-nowMinutes > 0
                        minutesUntil = if (!happening) start - nowMinutes else 0,
                        isHappeningNow = happening
                    )
                }
            }
            return null
        }

        fun parseTimeToMinutes(timeStr: String): Int = DateTimeUtils.timeToMinutes(timeStr) ?: 0
    }
}
