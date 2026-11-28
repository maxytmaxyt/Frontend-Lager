package de.smartlager.app.ui.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.smartlager.app.model.Article
import de.smartlager.app.model.MhdEntry
import de.smartlager.app.ui.compose.components.ArticleShimmerItem
import de.smartlager.app.ui.compose.components.CategoryHeader
import de.smartlager.app.ui.compose.components.isMhdUrgent
import de.smartlager.app.utils.ProductCategory

private enum class ArticleFilter(val label: String) {
    ALL("Alle"),
    EXPIRING("Bald / Abgelaufen"),
    LOW_STOCK("Knapper Bestand")
}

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
    var collapsedCategories by remember { mutableStateOf(setOf<String>()) }
    var selectedFilter by remember { mutableStateOf(ArticleFilter.ALL) }
    val totalUnits = remember(articles.size, articles.sumOf { it.menge }) {
        articles.sumOf { it.menge.coerceAtLeast(0) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Inventory2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(end = 12.dp)
                        )
                        Column {
                            Text("Lagerbestand", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(
                                "${articles.size} Artikel · $totalUnits Einheiten",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück", tint = MaterialTheme.colorScheme.onPrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary
                )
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
                .padding(paddingValues)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp),
                placeholder = { Text("Artikel, Kategorie, Barcode oder Lagerort...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Default.Clear, contentDescription = "Löschen", tint = MaterialTheme.colorScheme.onSurfaceVariant)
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

            // Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ArticleFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text(filter.label, fontWeight = if (selectedFilter == filter) FontWeight.Bold else FontWeight.Medium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
            }

            if (isLoading) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    items(6) { ArticleShimmerItem() }
                }
            } else {
                val filtered = articles.filter { article ->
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

                if (filtered.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                if (articles.isEmpty()) Icons.Default.Inventory2 else Icons.Default.SearchOff,
                                contentDescription = null,
                                modifier = Modifier.size(64.dp),
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = if (articles.isEmpty()) "Noch keine Artikel im Lager" else "Keine Artikel gefunden",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (articles.isEmpty()) {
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
                    val grouped = filtered.groupBy { ProductCategory.display(it.category) }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 88.dp)
                    ) {
                        grouped.forEach { (category, categoryArticles) ->
                            val locations = categoryArticles
                                .flatMap { article -> article.mhdEntries.orEmpty().mapNotNull { it.lagerort?.takeIf(String::isNotBlank) } }
                                .distinct()
                            item(key = "cat_$category") {
                                CategoryHeader(
                                    category = category,
                                    locations = locations,
                                    count = categoryArticles.size,
                                    isCollapsed = collapsedCategories.contains(category),
                                    onToggle = {
                                        collapsedCategories = if (collapsedCategories.contains(category)) {
                                            collapsedCategories - category
                                        } else {
                                            collapsedCategories + category
                                        }
                                    }
                                )
                            }

                            if (!collapsedCategories.contains(category)) {
                                items(categoryArticles, key = { it.id }) { article ->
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
}
