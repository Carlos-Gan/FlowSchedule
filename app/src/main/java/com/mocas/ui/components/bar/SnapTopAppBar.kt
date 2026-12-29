package com.mocas.ui.components.bar

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.mocas.R
import com.mocas.data.local.OrganizationTag
import com.mocas.data.local.SchoolEventWithSubject
import com.mocas.data.local.SubjectWithSlots

@Composable
fun SnapTopAppBar(
    title: String,
    subtitle: String? = null,
    searchQuery: String = "",
    onQueryChange: ((String) -> Unit)? = null,
    isSearchActive: Boolean = false,
    onSearchActiveChange: ((Boolean) -> Unit)? = null,
    subjects: List<SubjectWithSlots> = emptyList(),
    events: List<SchoolEventWithSubject> = emptyList(),
    onSubjectClick: ((Long) -> Unit)? = null,
    onProfessorClick: ((String) -> Unit)? = null,
    onEventClick: ((SchoolEventWithSubject) -> Unit)? = null,
    onSearchClick: (() -> Unit)? = null,
    onAddClick: (() -> Unit)? = null
) {
    val isBrandHeader = title == "FlowSchedule"
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(isSearchActive) {
        if (isSearchActive) {
            focusRequester.requestFocus()
        }
    }

    val normalizedQuery by remember(searchQuery) { derivedStateOf { searchQuery.trim() } }

    val filteredSubjects by remember(subjects, normalizedQuery) {
        derivedStateOf {
            if (normalizedQuery.isEmpty()) emptyList()
            else subjects.filter { item ->
                listOf(
                    item.subject.name,
                    item.subject.code,
                    item.subject.professor,
                    item.subject.defaultRoom
                )
                    .any { it.contains(normalizedQuery, ignoreCase = true) }
            }
        }
    }

    val filteredEvents by remember(events, normalizedQuery) {
        derivedStateOf {
            if (normalizedQuery.isEmpty()) emptyList()
            else events.filter { item ->
                listOf(
                    item.event.title,
                    item.event.description,
                    item.event.location,
                    item.subject?.name.orEmpty()
                ).any { it.contains(normalizedQuery, ignoreCase = true) }
            }
        }
    }

    val filteredProfessors by remember(subjects, normalizedQuery) {
        derivedStateOf {
            if (normalizedQuery.isEmpty()) emptyList()
            else subjects.map { it.subject.professor.trim() }
                .filter { it.isNotBlank() && it.contains(normalizedQuery, ignoreCase = true) }
                .distinctBy { it.lowercase() }
                .sortedBy { it.lowercase() }
        }
    }

    val showDropdown by remember(normalizedQuery, isSearchActive) {
        derivedStateOf { isSearchActive && normalizedQuery.isNotEmpty() }
    }

    var barWidthPx by remember { mutableIntStateOf(0) }
    var surfaceTopPx by remember { mutableIntStateOf(0) }
    var searchFieldBottomPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current



    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned {
                barWidthPx = it.size.width
                surfaceTopPx = it.positionInRoot().y.roundToInt()
            },
        color = MaterialTheme.colorScheme.background,
        tonalElevation = 0.dp

    ) {
        AnimatedContent(
            targetState = isSearchActive,
            transitionSpec = {
                if (targetState) {
                    (fadeIn(animationSpec = tween(280, easing = LinearOutSlowInEasing)) +
                     expandHorizontally(
                         expandFrom = Alignment.End,
                         animationSpec = spring(
                             dampingRatio = Spring.DampingRatioLowBouncy,
                             stiffness = Spring.StiffnessLow
                         )
                     ) +
                     scaleIn(
                         initialScale = 0.92f,
                         transformOrigin = TransformOrigin(0.9f, 0.5f),
                         animationSpec = tween(280)
                     )) togetherWith (
                     fadeOut(animationSpec = tween(180)) +
                     shrinkHorizontally(
                         shrinkTowards = Alignment.Start,
                         animationSpec = tween(200)
                     ))
                } else {
                    (fadeIn(animationSpec = tween(280, easing = LinearOutSlowInEasing)) +
                     expandHorizontally(
                         expandFrom = Alignment.Start,
                         animationSpec = spring(
                             dampingRatio = Spring.DampingRatioNoBouncy,
                             stiffness = Spring.StiffnessMediumLow
                         )
                     )) togetherWith (
                     fadeOut(animationSpec = tween(180)) +
                     shrinkHorizontally(
                         shrinkTowards = Alignment.End,
                         animationSpec = tween(200)
                     ) +
                     scaleOut(
                         targetScale = 0.92f,
                         transformOrigin = TransformOrigin(0.9f, 0.5f),
                         animationSpec = tween(180)
                     ))
                }
            },
            label = "TopAppBarSearchAnimation",
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) { searchActive ->
            if (searchActive) {
                BackHandler {
                    onSearchActiveChange?.invoke(false)
                    focusManager.clearFocus()
                }
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { newValue ->
                                onQueryChange?.invoke(newValue)
                            },
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.buscar_placeholder),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            },
                            textStyle = MaterialTheme.typography.bodyMedium,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                            shape = RoundedCornerShape(16.dp),
                            leadingIcon = {
                                IconButton(onClick = {
                                    onSearchActiveChange?.invoke(false)
                                    focusManager.clearFocus()
                                }) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = stringResource(R.string.cerrar_busqueda_desc),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = {
                                        onQueryChange?.invoke("")
                                    }) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = stringResource(R.string.limpiar_texto_desc),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 52.dp)
                                .focusRequester(focusRequester)
                                .onGloballyPositioned {
                                    searchFieldBottomPx = it.positionInRoot().y.roundToInt() + it.size.height
                                }
                        )
                    }

                    // Menú Flotante de Resultados sobre la pantalla
                    if (showDropdown) {
                        Popup(
                            alignment = Alignment.TopStart,
                            offset = IntOffset(
                                0,
                                (searchFieldBottomPx - surfaceTopPx).coerceAtLeast(0)
                            ),
                            properties = PopupProperties(focusable = false)
                        ) {
                            AnimatedVisibility(
                                visible = true,
                                enter = fadeIn(animationSpec = tween(200)) + expandVertically(
                                    expandFrom = Alignment.Top,
                                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                                ),
                                exit = fadeOut(animationSpec = tween(150)) + shrinkVertically(
                                    shrinkTowards = Alignment.Top,
                                    animationSpec = tween(150)
                                )
                            ) {
                                Card(
                                modifier = Modifier
                                    .width(with(density) { barWidthPx.toDp() })
                                    .padding(horizontal = 20.dp, vertical = 5.dp)
                                    .heightIn(max = 350.dp),
                                shape = RoundedCornerShape(16.dp),
                                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surface
                                )
                            ) {
                                LazyColumn(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (filteredSubjects.isNotEmpty()) {
                                        item {
                                            Text(
                                                text = stringResource(R.string.materias_con_conteo, filteredSubjects.size),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(
                                                    horizontal = 4.dp,
                                                    vertical = 4.dp
                                                )
                                            )
                                        }
                                        items(
                                            filteredSubjects,
                                            key = { "subject-${it.subject.id}" }) { item ->
                                            val orgTag = OrganizationTag.fromStored(item.subject.organizationTag)
                                            val subtitle = listOf(
                                                stringResource(orgTag.titleRes),
                                                item.subject.code,
                                                item.subject.professor
                                            ).filter { it.isNotBlank() }.joinToString(" · ")
                                            
                                            SearchResultRow(
                                                title = item.subject.name,
                                                subtitle = subtitle,
                                                isImportant = item.subject.isImportant,
                                                isSubject = true,
                                                onClick = {
                                                    onSubjectClick?.invoke(item.subject.id)
                                                    onSearchActiveChange?.invoke(false)
                                                    onQueryChange?.invoke("")
                                                    focusManager.clearFocus()
                                                }
                                            )
                                        }
                                    }

                                    if (filteredProfessors.isNotEmpty()) {
                                        item {
                                            Text(
                                                text = stringResource(R.string.profesores_con_conteo, filteredProfessors.size),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                                            )
                                        }
                                        items(filteredProfessors, key = { "professor-${it.lowercase()}" }) { professor ->
                                            val classCount = subjects.count { it.subject.professor.equals(professor, ignoreCase = true) }
                                            SearchResultRow(
                                                title = professor,
                                                subtitle = stringResource(R.string.clases_maestro_con_conteo, classCount),
                                                isImportant = false,
                                                isSubject = false,
                                                isTeacher = true,
                                                onClick = {
                                                    onProfessorClick?.invoke(professor)
                                                    onSearchActiveChange?.invoke(false)
                                                    onQueryChange?.invoke("")
                                                    focusManager.clearFocus()
                                                }
                                            )
                                        }
                                    }

                                    if (filteredEvents.isNotEmpty()) {
                                        item {
                                            Text(
                                                text = stringResource(R.string.actividades_con_conteo, filteredEvents.size),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(
                                                    horizontal = 4.dp,
                                                    vertical = 4.dp
                                                )
                                            )
                                        }
                                        items(
                                            filteredEvents,
                                            key = { "event-${it.event.id}" }) { item ->
                                            val orgTag = OrganizationTag.fromStored(item.event.organizationTag)
                                            val subtitle = listOf(
                                                stringResource(orgTag.titleRes),
                                                item.event.startDate,
                                                item.subject?.name.orEmpty()
                                            ).filter { it.isNotBlank() }.joinToString(" · ")

                                            SearchResultRow(
                                                title = item.event.title,
                                                subtitle = subtitle,
                                                isImportant = item.event.isImportant,
                                                isSubject = false,
                                                onClick = {
                                                    onEventClick?.invoke(item)
                                                    onSearchActiveChange?.invoke(false)
                                                    onQueryChange?.invoke("")
                                                    focusManager.clearFocus()
                                                }
                                            )
                                        }
                                    }

                                    if (filteredSubjects.isEmpty() && filteredEvents.isEmpty() && filteredProfessors.isEmpty()) {
                                        item {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(24.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                    Icon(
                                                        imageVector = Icons.Default.SearchOff,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.outline,
                                                        modifier = Modifier.size(36.dp)
                                                    )
                                                    Spacer(modifier = Modifier.height(8.dp))
                                                    Text(
                                                        text = stringResource(R.string.no_se_encontraron_resultados),
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        textAlign = TextAlign.Center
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
                }

            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = if (isBrandHeader) 23.sp else 20.sp,
                                letterSpacing = (-0.5).sp
                            ),
                            color = if (isBrandHeader) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (subtitle != null) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    IconButton(onClick = {
                        onSearchActiveChange?.invoke(true)
                        onSearchClick?.invoke()
                    }) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = stringResource(R.string.buscar_materias_actividades_desc),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    if (onAddClick != null) {
                        FilledIconButton(
                            onClick = onAddClick,
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("top_bar_add_button"),
                            shape = RoundedCornerShape(24.dp),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = stringResource(R.string.agregar_desc),
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
