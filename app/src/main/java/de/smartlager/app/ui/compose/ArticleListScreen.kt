package de.smartlager.app.ui.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.smartlager.app.model.Article
import de.smartlager.app.model.MhdEntry
import de.smartlager.app.ui.compose.components.ArticleShimmerItem
import de.smartlager.app.ui.compose.components.CategoryHeader
import de.smartlager.app.ui.compose.components.SmartLagerTopBar
import de.smartlager.app.ui.compose.components.isMhdUrgent
import de.smartlager.app.utils.ProductCategory

private enum class ArticleFilter(val label: String) {
    ALL("Alle"),
    EXPIRING("Bald / Abgelaufen"),
    LOW_STOCK("Knapper Bestand")
}

private val StringSetSaver = Saver<Set<String>, List<String>>(
    save = { it.toList() },
    restore = { it.toSet() }
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArticleListScreen(
    articles: List<Article>,
    isLoading: Boolean,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onBackClick: () -> Unit,
    onEditArticle: (Article) -> Unit,
    onEditStock: (Article, MhdEntry) -> Unit,
    onAddManualArticle: () -> Unit = {},
    onQuickStockDelta: (Article, Int) -> Unit = { _, _ -> }
) {
    var collapsedCategories by rememberSaveable(stateSaver = StringSetSaver) {
        mutableStateOf(emptySet())
    }
    var selectedFilter by rememberSaveable { mutableStateOf(ArticleFilter.ALL) }
    val gridState = rememberLazyGridState()
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    val layoutDirection = LocalLayoutDirection.current

    val snapshotArticles = (articles as? SnapshotStateList<Article>)?.toList() ?: articles
    val totalUnits = remember(snapshotArticles) {
        snapshotArticles.sumOf { it.menge.coerceAtLeast(0) }
    }
    val expiringCount = remember(snapshotArticles) {
        snapshotArticles.count { article ->
            article.mhdEntries.orEmpty().any { it.menge > 0 && isMhdUrgent(it.mhd) }
        }
    }
    val lowStockCount = remember(snapshotArticles) {
        snapshotArticles.count { it.menge <= it.minStock }
    }

    val grouped = remember(snapshotArticles, searchQuery, selectedFilter) {
        val filtered = snapshotArticles.filter { article ->
            val matchesQuery = searchQuery.isBlank() ||
                (article.name?.contains(searchQuery, ignoreCase = true) ?: false) ||
                (article.category?.contains(searchQuery, ignoreCase = true) ?: false) ||
                ProductCategory.display(article.category).contains(searchQuery, ignoreCase = true) ||
                (article.barcode?.contains(searchQuery, ignoreCase = true) ?: false) ||
                article.mhdEntries.orEmpty().any {
                    (it.lagerort?.contains(searchQuery, ignoreCase = true) ?: false) ||
                        (it.variant?.contains(searchQuery, ignoreCase = true) ?: false)
                }

            val matchesFilter = when (selectedFilter) {
                ArticleFilter.ALL -> true
                ArticleFilter.EXPIRING -> article.mhdEntries.orEmpty().any { it.menge > 0 && isMhdUrgent(it.mhd) }
                ArticleFilter.LOW_STOCK -> article.menge <= article.minStock
            }

            matchesQuery && matchesFilter
        }
        filtered.groupBy { ProductCategory.display(it.category) }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            SmartLagerTopBar(
                title = "Lagerbestand",
                subtitle = "${snapshotArticles.size} Artikel · $totalUnits Einheiten",
                icon = Icons.Default.Inventory2,
                onBackClick = onBackClick,
                scrollBehavior = scrollBehavior
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddManualArticle,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Neu anlegen", fontWeight = FontWeight.Bold) }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(
                    top = paddingValues.calculateTopPadding(),
                    start = paddingValues.calculateStartPadding(layoutDirection),
                    end = paddingValues.calculateEndPadding(layoutDirection)
                )
                .consumeWindowInsets(paddingValues)
                .imePadding()
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp),
                placeholder = { Text("Artikel, Kategorie, Barcode oder Lagerort...") },
                leadingIcon = {
                    Icon(
                        Icons.Default.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(
                                Icons.Default.Clear,
                                contentDescription = "Löschen",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                ),
                singleLine = true
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ArticleFilter.entries.forEach { filter ->
                    val countSuffix = when (filter) {
                        ArticleFilter.ALL -> " (${snapshotArticles.size})"
                        ArticleFilter.EXPIRING -> if (expiringCount > 0) " ($expiringCount)" else ""
                        ArticleFilter.LOW_STOCK -> if (lowStockCount > 0) " ($lowStockCount)" else ""
                    }
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = {
                            Text(
                                text = "${filter.label}$countSuffix",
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

            if (isLoading) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 340.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = 24.dp + paddingValues.calculateBottomPadding()
                    ),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(
                        count = 6,
                        key = { "shimmer_$it" },
                        contentType = { "shimmer_item" }
                    ) {
                        ArticleShimmerItem()
                    }
                }
            } else if (grouped.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            start = 32.dp,
                            end = 32.dp,
                            top = 32.dp,
                            bottom = 32.dp + paddingValues.calculateBottomPadding()
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            if (snapshotArticles.isEmpty()) Icons.Default.Inventory2 else Icons.Default.SearchOff,
                            contentDescription = null,
                            modifier = Modifier.size(64.dp),
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (snapshotArticles.isEmpty()) "Noch keine Artikel im Lager" else "Keine Artikel gefunden",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (snapshotArticles.isEmpty()) {
                                "Tippe unten auf \"Neu anlegen\" oder scanne einen Barcode."
                            } else {
                                "Suchbegriff oder Filter anpassen."
                            },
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
                        top = 4.dp,
                        bottom = 88.dp + paddingValues.calculateBottomPadding()
                    ),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    grouped.forEach { (category, categoryArticles) ->
                        val locations = categoryArticles
                            .flatMap { article ->
                                article.mhdEntries.orEmpty().mapNotNull { it.lagerort?.takeIf(String::isNotBlank) }
                            }
                            .distinct()
                        val isCollapsed = collapsedCategories.contains(category)

                        item(
                            key = "cat_$category",
                            span = { GridItemSpan(maxLineSpan) },
                            contentType = "category_header"
                        ) {
                            CategoryHeader(
                                category = category,
                                locations = locations,
                                count = categoryArticles.size,
                                isCollapsed = isCollapsed,
                                onToggle = {
                                    collapsedCategories = if (isCollapsed) {
                                        collapsedCategories - category
                                    } else {
                                        collapsedCategories + category
                                    }
                                }
                            )
                        }

                        if (!isCollapsed) {
                            items(
                                items = categoryArticles,
                                key = { it.id },
                                contentType = { "article_item" }
                            ) { article ->
                                ArticleItem(
                                    article = article,
                                    onEditArticle = onEditArticle,
                                    onEditStock = onEditStock,
                                    onQuickStockDelta = onQuickStockDelta
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
