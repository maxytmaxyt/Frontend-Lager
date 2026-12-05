package de.smartlager.app.ui.compose

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.ManageHistory
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.smartlager.app.model.HistoryEntry
import de.smartlager.app.ui.compose.components.SmartLagerTopBar

private enum class HistoryFilter(val label: String) {
    ALL("Alle"),
    ADD("Zugang"),
    REMOVE("Entnahme"),
    CHANGES("Änderungen")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    historyList: List<HistoryEntry>,
    onBackClick: () -> Unit
) {
    var selectedFilter by rememberSaveable { mutableStateOf(HistoryFilter.ALL) }
    val gridState = rememberLazyGridState()
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    val layoutDirection = LocalLayoutDirection.current
    val isDark = isSystemInDarkTheme()

    val snapshotHistory = (historyList as? SnapshotStateList<HistoryEntry>)?.toList() ?: historyList
    val filtered = remember(snapshotHistory, selectedFilter) {
        snapshotHistory.filter { entry ->
            val act = entry.action.orEmpty().lowercase()
            when (selectedFilter) {
                HistoryFilter.ALL -> true
                HistoryFilter.ADD -> act.contains("zugefügt") || act.contains("angelegt")
                HistoryFilter.REMOVE -> act.contains("entnommen") || act.contains("gelöscht")
                HistoryFilter.CHANGES -> act.contains("bearbeitet") || act.contains("angepasst") || act.contains("lagerort")
            }
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            SmartLagerTopBar(
                title = "Audit-Log & Historie",
                subtitle = "${snapshotHistory.size} Einträge protokolliert",
                icon = Icons.Default.ManageHistory,
                onBackClick = onBackClick,
                scrollBehavior = scrollBehavior
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(
                    top = padding.calculateTopPadding(),
                    start = padding.calculateStartPadding(layoutDirection),
                    end = padding.calculateEndPadding(layoutDirection)
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HistoryFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = {
                            Text(
                                filter.label,
                                fontWeight = if (selectedFilter == filter) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
            }

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            start = 32.dp,
                            end = 32.dp,
                            top = 32.dp,
                            bottom = 32.dp + padding.calculateBottomPadding()
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.History,
                            contentDescription = null,
                            modifier = Modifier.size(64.dp),
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (snapshotHistory.isEmpty()) "Noch keine Aktivitäten" else "Keine passenden Einträge",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Bestandsbuchungen und Artikeländerungen erscheinen hier automatisch.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 340.dp),
                    state = gridState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 2.dp,
                        bottom = 24.dp + padding.calculateBottomPadding()
                    ),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(
                        items = filtered,
                        key = { idx, item -> "${idx}_${item.timestamp}_${item.action}" },
                        contentType = { _, _ -> "history_item" }
                    ) { _, entry ->
                        val style = historyActionStyle(entry.action.orEmpty(), isDark)
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier
                                    .padding(14.dp)
                                    .fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    modifier = Modifier.size(40.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    color = style.bgColor
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            style.icon,
                                            contentDescription = null,
                                            tint = style.fgColor,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = entry.action ?: "",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = style.fgColor
                                        )
                                        Text(
                                            text = entry.timestamp ?: "",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = entry.details ?: "",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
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

private data class HistoryActionStyle(
    val icon: ImageVector,
    val fgColor: Color,
    val bgColor: Color
)

private fun historyActionStyle(action: String, isDark: Boolean): HistoryActionStyle {
    val lower = action.lowercase()
    return when {
        lower.contains("zugefügt") || lower.contains("angelegt") -> HistoryActionStyle(
            icon = Icons.Default.AddCircleOutline,
            fgColor = if (isDark) Color(0xFF4ADE80) else Color(0xFF15803D),
            bgColor = if (isDark) Color(0xFF14532D) else Color(0xFFDCFCE7)
        )
        lower.contains("entnommen") -> HistoryActionStyle(
            icon = Icons.Default.RemoveCircleOutline,
            fgColor = if (isDark) Color(0xFFFBBF24) else Color(0xFFD97706),
            bgColor = if (isDark) Color(0xFF78350F) else Color(0xFFFEF3C7)
        )
        lower.contains("gelöscht") -> HistoryActionStyle(
            icon = Icons.Default.DeleteOutline,
            fgColor = if (isDark) Color(0xFFF87171) else Color(0xFFDC2626),
            bgColor = if (isDark) Color(0xFF7F1D1D) else Color(0xFFFEE2E2)
        )
        else -> HistoryActionStyle(
            icon = Icons.Default.Edit,
            fgColor = if (isDark) Color(0xFF38BDF8) else Color(0xFF0284C7),
            bgColor = if (isDark) Color(0xFF0C4A6E) else Color(0xFFE0F2FE)
        )
    }
}
