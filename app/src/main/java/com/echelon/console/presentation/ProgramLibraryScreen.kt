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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.echelon.console.domain.HeroProgram
import com.echelon.console.domain.InclineTenths
import com.echelon.console.domain.Program
import com.echelon.console.domain.ProgramCategory
import com.echelon.console.domain.ProgramId
import com.echelon.console.domain.averageIncline
import com.echelon.console.domain.peakEffort
import java.util.Locale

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
            message = "Reading program telemetry profiles.",
        )

        is ProgramLibraryUiState.Error -> ProgramLibraryStatus(
            title = "PROGRAM LIBRARY ERROR",
            message = state.message,
        )

        is ProgramLibraryUiState.Ready -> ProgramLibraryReadyContent(
            state = state,
            onAction = onAction,
            onOpenProgram = onOpenProgram,
            onExit = onExit,
        )
    }
}

@Composable
private fun ProgramLibraryStatus(
    title: String,
    message: String,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
            .semantics { contentDescription = "$title. $message" },
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.Start,
    ) {
        Text(
            text = title,
            color = Cyan,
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
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "WHAT DO YOU WANT TODAY?",
                    color = PrimaryText,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Bar height shows effort for each block.",
                        color = MutedText,
                        fontSize = 14.sp,
                    )
                    if (onExit != null) {
                        ExitAppButton(onExit = onExit)
                    }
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
                programs = state.visiblePrograms,
                heroCount = state.heroPrograms.size,
                activeCategory = state.activeCategory,
                columns = if (isWideLandscape) 6 else 3,
                onFilter = { onAction(ProgramLibraryAction.FilterPrograms(it)) },
                onOpenProgram = onOpenProgram,
            )
        }
    }
}

@Composable
private fun ExitAppButton(onExit: () -> Unit) {
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .widthIn(min = 96.dp)
            .background(LiveEndFill, RoundedCornerShape(4.dp))
            .border(1.dp, LiveWorkoutError, RoundedCornerShape(4.dp))
            .consoleClickable(role = Role.Button, sound = ConsoleSoundKind.END, onClick = onExit)
            .semantics { contentDescription = "Exit app" }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "EXIT",
            color = LiveWorkoutError,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
        )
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
    val borderColor = if (selected) Cyan else RuleColor
    Card(
        onClick = withClickSound(onClick),
        modifier = modifier
            .fillMaxSize()
            .semantics { contentDescription = program.title },
        shape = RoundedCornerShape(4.dp),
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
                    color = Cyan,
                    fontFamily = FontFamily.Monospace,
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
                    color = MutedText,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (size == HeroCardSize.Large && program.profile.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                    Metric(label = "SEGMENTS", value = program.profile.size.toString())
                    program.profile.averageIncline()?.let { Metric(label = "AVG INCLINE", value = "${it.asDecimal()}%") }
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
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.5.sp,
    )
}

@Composable
private fun Metric(label: String, value: String) {
    Column {
        Text(text = label, color = MutedText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Text(text = value, color = PrimaryText, fontFamily = FontFamily.Monospace, fontSize = 20.sp)
    }
}

@Composable
private fun AllProgramsSection(
    programs: List<Program>,
    heroCount: Int,
    activeCategory: ProgramCategory,
    columns: Int,
    onFilter: (ProgramCategory) -> Unit,
    onOpenProgram: (ProgramId) -> Unit,
) {
    var filterOpen by remember { mutableStateOf(false) }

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
                Text(text = "ALL PROGRAMS", color = PrimaryText, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                val countLabel = if (activeCategory == ProgramCategory.ALL) {
                    val total = heroCount + programs.size
                    "$total PROGRAMS ($heroCount FEATURED + ${programs.size} BELOW)"
                } else {
                    "${programs.size} ${activeCategory.label}"
                }
                Text(
                    text = countLabel,
                    color = MutedText,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Medium,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                TextButton(
                    onClick = withClickSound { filterOpen = !filterOpen },
                    colors = ButtonDefaults.textButtonColors(contentColor = Cyan),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(text = "FILTER", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                if (filterOpen) {
                    Surface(
                        modifier = Modifier.width(180.dp),
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, RuleColor),
                        color = CarbonHigh,
                    ) {
                        Column {
                            ProgramCategory.values().forEach { category ->
                                Text(
                                    text = category.label,
                                    color = PrimaryText,
                                    fontSize = 13.sp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .consoleClickable {
                                            filterOpen = false
                                            onFilter(category)
                                        }
                                        .semantics {
                                            role = Role.Button
                                            contentDescription = "Filter ${category.label}"
                                        }
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
        if (programs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp)
                    .border(width = 1.dp, color = RuleColor),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = "NO MATCHING PROGRAMS", color = PrimaryText, fontWeight = FontWeight.Bold)
                    Text(
                        text = "No ${activeCategory.label} profiles are available.",
                        color = MutedText,
                        fontSize = 14.sp,
                    )
                }
            }
        } else {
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
        shape = RoundedCornerShape(4.dp),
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
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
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
                    color = PrimaryText,
                    fontFamily = FontFamily.Monospace,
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

private val HERO_HEIGHT = 300.dp
private val PROGRAM_CARD_HEIGHT = 108.dp

private fun InclineTenths.asDecimal(): String = String.format(Locale.US, "%.1f", value / 10f)
