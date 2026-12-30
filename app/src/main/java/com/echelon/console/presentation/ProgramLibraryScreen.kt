package com.echelon.console.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.echelon.console.domain.HeroProgram
import com.echelon.console.domain.Program
import com.echelon.console.domain.ProgramCategory
import com.echelon.console.domain.ProgramId
import com.echelon.console.domain.averageIncline
import com.echelon.console.domain.peakEffort

@Composable
fun ProgramLibraryRoute(
    viewModel: ProgramLibraryViewModel,
    onOpenProgram: (ProgramId) -> Unit = {},
    onExit: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ProgramLibraryScreen(
        state = state,
        onAction = viewModel::onAction,
        onOpenProgram = onOpenProgram,
        onExit = onExit,
        modifier = modifier,
    )
}

@Composable
fun ProgramLibraryScreen(
    state: ProgramLibraryUiState,
    onAction: (ProgramLibraryAction) -> Unit,
    onOpenProgram: (ProgramId) -> Unit = {},
    onExit: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    ConsoleScaffold(
        modifier = modifier,
    ) {
        ProgramLibraryContent(
            state = state,
            onAction = onAction,
            onOpenProgram = onOpenProgram,
            onExit = onExit,
        )
    }
}

@Composable
private fun ProgramLibraryContent(
    state: ProgramLibraryUiState,
    onAction: (ProgramLibraryAction) -> Unit,
    onOpenProgram: (ProgramId) -> Unit,
    onExit: (() -> Unit)?,
) {
    when (state) {
        ProgramLibraryUiState.Loading -> ProgramLibraryStatus(
            title = "LOADING PROGRAM LIBRARY",
            message = "Loading programs.",
        )

        is ProgramLibraryUiState.Error -> ProgramLibraryEmptyPage(
            headerAction = { onExit?.let { ExitButton(it) } },
        ) {
            ConsoleEmptyState(
                icon = ConsoleIcon.CLOUD_OFF,
                tint = Amber,
                title = "Programs couldn't load",
                message = "Check the connection and try again.",
                actionLabel = "Try Again",
                actionIcon = ConsoleIcon.REFRESH,
                onAction = { onAction(ProgramLibraryAction.Retry) },
                modifier = Modifier.fillMaxSize(),
            )
        }

        is ProgramLibraryUiState.Ready -> if (state.visiblePrograms.isEmpty()) {
            ProgramLibraryEmptyPage(headerAction = { FilterButton(state, onAction) }) {
                ConsoleEmptyState(
                    icon = ConsoleIcon.NO_MATCH,
                    tint = MutedText,
                    title = "No programs match this filter",
                    actionLabel = "Show All Programs",
                    onAction = { onAction(ProgramLibraryAction.FilterPrograms(ProgramCategory.ALL)) },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        } else {
            ProgramLibraryReadyContent(
                state = state,
                onAction = onAction,
                onOpenProgram = onOpenProgram,
                onExit = onExit,
            )
        }
    }
}

@Composable
private fun ProgramLibraryEmptyPage(headerAction: @Composable () -> Unit, content: @Composable () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LibraryTitle()
            headerAction()
        }
        content()
    }
}

@Composable
private fun LibraryTitle() {
    Text(text = "What do you want today?", color = PrimaryText, fontSize = 28.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun ExitButton(onExit: () -> Unit) {
    ConsoleButton(
        label = "Exit",
        onClick = onExit,
        style = ConsoleButtonStyle.DANGER,
        sound = ConsoleSoundKind.END,
        icon = ConsoleIcon.CLOSE,
        description = "Exit app",
    )
}

@Composable
private fun ProgramLibraryStatus(
    title: String,
    message: String,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .semantics { contentDescription = "$title. $message" },
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.Start,
    ) {
        Text(
            text = title,
            color = Sky,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(text = message, color = MutedText, fontSize = 16.sp)
    }
}

@Composable
private fun ProgramLibraryReadyContent(
    state: ProgramLibraryUiState.Ready,
    onAction: (ProgramLibraryAction) -> Unit,
    onOpenProgram: (ProgramId) -> Unit,
    onExit: (() -> Unit)?,
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        val isWideLandscape = maxWidth >= 1000.dp &&
            (maxHeight.value.isInfinite() || maxWidth / maxHeight >= 1.45f)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                // Two more than the gap below, so the featured cards start where the client draws them.
                modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LibraryTitle()
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Bar height shows effort for each block.",
                        color = MutedText,
                        fontSize = 14.sp,
                    )
                    onExit?.let { ExitButton(it) }
                }
            }
            HeroGrid(
                programs = state.heroPrograms,
                selectedHeroId = state.selectedHeroId,
                heroHeight = HERO_HEIGHT,
                onSelect = {
                    onAction(ProgramLibraryAction.SelectHero(it))
                    onOpenProgram(it)
                },
            )
            AllProgramsSection(
                state = state,
                columns = if (isWideLandscape) 6 else 3,
                onAction = onAction,
                onOpenProgram = onOpenProgram,
            )
        }
    }
}

@Composable
private fun HeroGrid(
    programs: List<HeroProgram>,
    selectedHeroId: com.echelon.console.domain.ProgramId?,
    heroHeight: Dp,
    onSelect: (com.echelon.console.domain.ProgramId) -> Unit,
) {
    val fatBurn = programs.getOrNull(0)
    val gluteBlast = programs.getOrNull(1)
    val vertical = programs.getOrNull(2)
    val surpriseMe = programs.getOrNull(3)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(heroHeight),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        fatBurn?.let { program ->
            HeroCard(
                program = program,
                selected = program.id == selectedHeroId,
                size = HeroCardSize.Large,
                modifier = Modifier.weight(2f),
                onClick = { onSelect(program.id) },
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            gluteBlast?.let { program ->
                HeroCard(
                    program = program,
                    selected = program.id == selectedHeroId,
                    size = HeroCardSize.Medium,
                    modifier = Modifier.weight(1f),
                    onClick = { onSelect(program.id) },
                )
            }
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                vertical?.let { program ->
                    HeroCard(
                        program = program,
                        selected = program.id == selectedHeroId,
                        size = HeroCardSize.Compact,
                        modifier = Modifier.weight(1f),
                        onClick = { onSelect(program.id) },
                    )
                }
                surpriseMe?.let { program ->
                    HeroCard(
                        program = program,
                        selected = program.id == selectedHeroId,
                        size = HeroCardSize.Compact,
                        modifier = Modifier.weight(1f),
                        onClick = { onSelect(program.id) },
                    )
                }
            }
        }
    }
}

private enum class HeroCardSize {
    Large,
    Medium,
    Compact,
}

@Composable
private fun HeroCard(
    program: HeroProgram,
    selected: Boolean,
    size: HeroCardSize,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val borderColor = if (selected) ActionBorder else RuleColor
    Card(
        onClick = withClickSound(onClick),
        modifier = modifier
            .fillMaxSize()
            .semantics { contentDescription = program.title },
        shape = CardShape,
        border = BorderStroke(1.dp, borderColor),
        colors = CardDefaults.cardColors(containerColor = CarbonLow),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 0.dp,
            pressedElevation = 0.dp,
            focusedElevation = 0.dp,
            hoveredElevation = 0.dp,
            draggedElevation = 0.dp,
            disabledElevation = 0.dp,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(if (size == HeroCardSize.Large) 16.dp else 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val intensityLabel = program.intensity?.let { "INTENSITY: ${it.name}" }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                if (size != HeroCardSize.Compact && intensityLabel != null) {
                    HeroCaption(intensityLabel)
                }
                Text(
                    text = program.durationLabel,
                    color = Sky,
                    fontSize = if (size == HeroCardSize.Large) 28.sp else 18.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            if (program.profile.isEmpty()) {
                Spacer(modifier = Modifier.weight(1f))
            } else {
                ProgramProfileBars(
                    title = program.title,
                    profile = program.profile,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                )
            }
            Text(
                text = program.title,
                color = PrimaryText,
                fontSize = if (size == HeroCardSize.Large) 24.sp else 18.sp,
                fontWeight = FontWeight.Bold,
            )
            if (size == HeroCardSize.Compact && intensityLabel != null) {
                HeroCaption(intensityLabel)
            }
            if (size == HeroCardSize.Large) {
                Text(
                    text = program.promise,
                    color = SecondaryText,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (size == HeroCardSize.Large && program.profile.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                    Metric(label = "SEGMENTS", value = program.profile.size.toString())
                    program.profile.averageIncline()?.let { Metric(label = "AVG INCLINE", value = "${it.oneDecimal()}%") }
                    program.profile.peakEffort()?.let { Metric(label = "PEAK EFFORT", value = it.label) }
                }
            }
        }
    }
}

@Composable
private fun HeroCaption(text: String) {
    Text(
        text = text,
        color = MutedText,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 1.sp,
    )
}

@Composable
private fun Metric(label: String, value: String) {
    Column {
        ConsoleLabel(label)
        Text(text = value, color = PrimaryText, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun AllProgramsSection(
    state: ProgramLibraryUiState.Ready,
    columns: Int,
    onAction: (ProgramLibraryAction) -> Unit,
    onOpenProgram: (ProgramId) -> Unit,
) {
    val programs = state.visiblePrograms
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = "All Programs", color = PrimaryText, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                val countLabel = if (state.activeCategory == ProgramCategory.ALL) {
                    val heroCount = state.heroPrograms.size
                    "${heroCount + programs.size} programs ($heroCount featured + ${programs.size} below)"
                } else {
                    "${programs.size} ${state.activeCategory.label.lowercase()}"
                }
                Text(
                    text = countLabel,
                    color = MutedText,
                    fontSize = 15.sp,
                )
            }
            FilterButton(state, onAction)
        }
        programs.chunked(columns).forEach { rowPrograms ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                rowPrograms.forEach { program ->
                    ProgramCard(
                        program = program,
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenProgram(program.id) },
                    )
                }
                repeat(columns - rowPrograms.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun FilterButton(state: ProgramLibraryUiState.Ready, onAction: (ProgramLibraryAction) -> Unit) {
    var filterOpen by remember { mutableStateOf(false) }
    Box {
        val filtering = filterOpen || state.activeCategory != ProgramCategory.ALL
        ConsoleButton(
            label = "Filter",
            onClick = { filterOpen = !filterOpen },
            style = if (filtering) ConsoleButtonStyle.SELECTED else ConsoleButtonStyle.SECONDARY,
            icon = ConsoleIcon.TUNE,
        )
        FilterMenu(
            open = filterOpen,
            // A category whose only program is featured would open an empty page.
            categories = ProgramCategory.entries.filter { category ->
                category == ProgramCategory.ALL || state.allPrograms.any { it.category == category }
            },
            activeCategory = state.activeCategory,
            onDismiss = { filterOpen = false },
            onFilter = {
                filterOpen = false
                onAction(ProgramLibraryAction.FilterPrograms(it))
            },
        )
    }
}

@Composable
private fun FilterMenu(
    open: Boolean,
    categories: List<ProgramCategory>,
    activeCategory: ProgramCategory,
    onDismiss: () -> Unit,
    onFilter: (ProgramCategory) -> Unit,
) {
    DropdownMenu(
        expanded = open,
        onDismissRequest = onDismiss,
        modifier = Modifier
            .width(230.dp)
            // Short enough to open below the button on the 800dp console.
            .heightIn(max = 280.dp),
        shape = CardShape,
        containerColor = CarbonHigh,
        tonalElevation = 0.dp,
        border = BorderStroke(1.dp, ControlRule),
    ) {
        categories.forEach { category ->
            val active = category == activeCategory
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .heightIn(min = 48.dp)
                    .consoleClickable { onFilter(category) }
                    .background(if (active) SelectedFill else CarbonHigh, ControlShape)
                    .semantics {
                        role = Role.Button
                        contentDescription = "Filter ${category.label}"
                        selected = active
                    }
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = category.label,
                    color = if (active) Sky else PrimaryText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.5.sp,
                )
            }
        }
    }
}

@Composable
private fun ProgramCard(
    program: Program,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Card(
        onClick = withClickSound(onClick),
        modifier = modifier
            .height(PROGRAM_CARD_HEIGHT)
            .widthIn(min = 120.dp)
            .semantics { contentDescription = "Open ${program.title}" },
        shape = CardShape,
        border = BorderStroke(1.dp, RuleColor),
        colors = CardDefaults.cardColors(containerColor = CarbonLow),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 0.dp,
            pressedElevation = 0.dp,
            focusedElevation = 0.dp,
            hoveredElevation = 0.dp,
            draggedElevation = 0.dp,
            disabledElevation = 0.dp,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = program.category.label,
                    color = MutedText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clearAndSetSemantics {
                            contentDescription = "${program.category.label} category"
                        },
                )
                Text(
                    text = program.durationLabel,
                    color = Sky,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
            if (program.profile.isEmpty()) {
                Spacer(modifier = Modifier.weight(1f))
            } else {
                ProgramProfileBars(
                    title = program.title,
                    profile = program.profile,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                )
            }
            Text(
                text = program.title,
                color = PrimaryText,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private val HERO_HEIGHT = 304.dp
private val PROGRAM_CARD_HEIGHT = 116.dp
