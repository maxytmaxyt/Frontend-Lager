package com.example.lagerverwaltung.ui.compose

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.lagerverwaltung.ui.models.Article

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArticleListScreen(
    articles: List<Article>,
    isLoading: Boolean,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit
) {
    var collapsedCategories by remember { mutableStateOf(setOf<String>()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Lagerbestand") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { paddingValues ->
        Column(modifier = Modifier.padding(paddingValues)) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                placeholder = { Text("Suchen...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true
            )

            if (isLoading) {
                LazyColumn {
                    items(10) { ArticleShimmerItem() }
                }
            } else {
                val grouped = articles.filter { 
                    (it.name?.contains(searchQuery, ignoreCase = true) ?: false) || 
                    (it.category?.contains(searchQuery, ignoreCase = true) ?: false) 
                }.groupBy { it.category ?: "Unsortiert" }

                LazyColumn {
                    grouped.forEach { (category, categoryArticles) ->
                        item {
                            CategoryHeader(
                                category = category,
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
                            items(categoryArticles) { article ->
                                ArticleItem(article = article)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CategoryHeader(category: String, isCollapsed: Boolean, onToggle: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle() },
        color = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = category,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Icon(
                imageVector = if (isCollapsed) Icons.Default.ArrowDropDown else Icons.Default.KeyboardArrowUp,
                contentDescription = null
            )
        }
    }
}
