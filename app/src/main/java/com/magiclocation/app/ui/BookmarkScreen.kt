package com.magiclocation.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.magiclocation.app.data.DemoLocations
import com.magiclocation.app.model.LocationBookmark
import com.magiclocation.app.ui.theme.CoordinateTextStyle

@Composable
fun BookmarkScreen(
    bookmarks: List<LocationBookmark>,
    onUse: (LocationBookmark) -> Unit,
    onDelete: (LocationBookmark) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "我的收藏",
                subtitle = if (bookmarks.isEmpty()) {
                    "收藏目标坐标后会显示在这里"
                } else {
                    "${bookmarks.size} 个地点，点击卡片填入坐标"
                }
            )
        }
        if (bookmarks.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    ListItem(
                        headlineContent = { Text("还没有收藏坐标") },
                        supportingContent = { Text("可以先试试下面的示例地点") },
                        leadingContent = {
                            Icon(
                                Icons.Rounded.BookmarkBorder,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                    )
                }
            }
        } else {
            items(bookmarks, key = { it.id }) { bookmark ->
                BookmarkCard(
                    bookmark = bookmark,
                    onUse = { onUse(bookmark) },
                    onDelete = { onDelete(bookmark) }
                )
            }
        }
        item {
            Spacer(Modifier.size(4.dp))
            SectionHeader(
                title = "示例地点",
                subtitle = "城市中心与地标，点击即可填入目标坐标"
            )
        }
        items(DemoLocations.entries, key = { it.id }) { bookmark ->
            BookmarkCard(
                bookmark = bookmark,
                onUse = { onUse(bookmark) },
                onDelete = null,
                demo = true
            )
        }
    }
}

@Composable
private fun SectionHeader(title: String, subtitle: String) {
    ListItem(
        headlineContent = { Text(title, style = MaterialTheme.typography.titleLarge) },
        supportingContent = { Text(subtitle) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
    )
}

@Composable
private fun BookmarkCard(
    bookmark: LocationBookmark,
    onUse: () -> Unit,
    onDelete: (() -> Unit)?,
    demo: Boolean = false
) {
    Card(
        onClick = onUse,
        colors = CardDefaults.cardColors(
            containerColor = if (demo) {
                MaterialTheme.colorScheme.surfaceContainerLowest
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        ListItem(
            headlineContent = { Text(bookmark.name) },
            supportingContent = {
                Text(
                    bookmark.point.coordinates(),
                    style = CoordinateTextStyle.copy(fontSize = 13.sp)
                )
            },
            leadingContent = {
                Icon(
                    imageVector = if (demo) Icons.Rounded.LocationCity else Icons.Rounded.Bookmarks,
                    contentDescription = null,
                    tint = if (demo) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                )
            },
            trailingContent = {
                if (onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "删除 ${bookmark.name}"
                        )
                    }
                } else {
                    Icon(
                        Icons.Rounded.NearMe,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.outline
                    )
                }
            },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent)
        )
    }
}
