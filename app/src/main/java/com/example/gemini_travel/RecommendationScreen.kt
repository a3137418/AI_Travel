package com.example.gemini_travel

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecommendationScreen(
    initialType: String = "all",
    onBackClick: () -> Unit
) {
    var selectedFilter by remember { mutableStateOf(initialType) } // all, food, spot
    // 使用 MockData 中的資料
    val places = when(selectedFilter) {
        "food" -> MockData.places.filter { it.type == PlaceType.RESTAURANT }
        "spot" -> MockData.places.filter { it.type == PlaceType.ATTRACTION }
        else -> MockData.places
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("推薦好去處") },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = JapaneseColor.Surface)
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            // Filter Chips (篩選器)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedFilter == "all",
                    onClick = { selectedFilter = "all" },
                    label = { Text("全部") }
                )
                FilterChip(
                    selected = selectedFilter == "food",
                    onClick = { selectedFilter = "food" },
                    label = { Text("美食") },
                    leadingIcon = { Icon(Icons.Filled.Restaurant, null) }
                )
                FilterChip(
                    selected = selectedFilter == "spot",
                    onClick = { selectedFilter = "spot" },
                    label = { Text("景點") },
                    leadingIcon = { Icon(Icons.Filled.PhotoCamera, null) }
                )
            }

            // List (推薦列表)
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(places) { place ->
                    PlaceItem(place)
                }
            }
        }
    }
}

@Composable
fun PlaceItem(place: Place) {
    Card(
        colors = CardDefaults.cardColors(containerColor = JapaneseColor.Surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // 圖片佔位符 (用 Emoji 代替)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFFEEEEEE)),
                contentAlignment = Alignment.Center
            ) {
                Text(place.imageEmoji, style = MaterialTheme.typography.displayLarge)
            }
            Spacer(Modifier.height(8.dp))

            // 地點名稱
            Text(
                place.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            // 評分與位置
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Star, null, tint = Color(0xFFFFD54F), modifier = Modifier.size(16.dp))
                Text(place.rating.toString(), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(4.dp))
                Text("· ${place.location}", style = MaterialTheme.typography.bodySmall, color = JapaneseColor.TextSecondary)
            }
            Spacer(Modifier.height(4.dp))

            // 描述
            Text(
                place.description,
                style = MaterialTheme.typography.bodySmall,
                color = JapaneseColor.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}