package com.aghabanafshi.vertube

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import java.util.Locale

private val AppBackground = Color(0xFF000000)
private val Panel = Color(0xFF1C1C1E)
private val PanelGlass = Color(0xD91C1C1E)
private val Muted = Color(0xFF8E8E93)
private val Accent = Color(0xFF0A84FF)
private val Hairline = Color.White.copy(alpha = 0.10f)
private val CardShape = RoundedCornerShape(20.dp)

class MainActivity : ComponentActivity() {
    private val videoViewModel: VideoViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.BLACK
        window.navigationBarColor = android.graphics.Color.BLACK
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
        }
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Accent, secondary = Color(0xFF5AC8FA),
                    tertiary = Color(0xFFBF5AF2), background = AppBackground,
                    surface = Panel, onPrimary = Color.White,
                    onBackground = Color.White, onSurface = Color.White
                )
            ) {
                val state by videoViewModel.state.collectAsState()
                VerTubeApp(state = state, onRefresh = videoViewModel::refresh)
            }
        }
    }
}

private enum class MainTab(val label: String) {
    HOME("خانه"), SHORTS("شورتز"), PROFILE("من")
}

@Composable
private fun VerTubeApp(state: CatalogState, onRefresh: () -> Unit) {
    var selectedTab by rememberSaveable { mutableStateOf(MainTab.HOME.name) }
    var selectedVideo by remember { mutableStateOf<VideoItem?>(null) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    val currentTab = MainTab.valueOf(selectedTab)

    BackHandler(enabled = selectedVideo != null || searchOpen || currentTab != MainTab.HOME) {
        when {
            selectedVideo != null -> selectedVideo = null
            searchOpen -> searchOpen = false
            else -> selectedTab = MainTab.HOME.name
        }
    }

    Surface(Modifier.fillMaxSize(), color = AppBackground) {
        if (selectedVideo != null) {
            VideoPlayerScreen(video = selectedVideo!!, onBack = { selectedVideo = null })
        } else {
            Box(Modifier.fillMaxSize()) {
                AnimatedContent(targetState = if (searchOpen) "search" else selectedTab, label = "main-content") { destination ->
                    when (destination) {
                        "search" -> SearchScreen(
                            videos = state.catalog.videos,
                            onOpenVideo = { selectedVideo = it },
                            onBack = { searchOpen = false }
                        )
                        MainTab.HOME.name -> HomeScreen(state, onRefresh, { searchOpen = true }) { selectedVideo = it }
                        MainTab.SHORTS.name -> ShortsScreen(state.catalog.videos.filter { it.isShort }) { selectedVideo = it }
                        else -> ProfileScreen()
                    }
                }
                if (!searchOpen) {
                    FloatingBottomNavigation(
                        selected = currentTab,
                        onSelect = { selectedTab = it.name },
                        modifier = Modifier.align(Alignment.BottomCenter)
                            .padding(bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(
    state: CatalogState,
    onRefresh: () -> Unit,
    onSearch: () -> Unit,
    onOpenVideo: (VideoItem) -> Unit
) {
    val videos = state.catalog.videos.filter { !it.isShort }
    val featured = videos.firstOrNull { it.isFeatured }
    var category by rememberSaveable { mutableStateOf("all") }
    val filtered = if (category == "all") videos else videos.filter { it.categoryId == category }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                    .background(PanelGlass).border(0.7.dp, Hairline, RoundedCornerShape(22.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("VerTube", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text("ویدیوهایی برای دیدن", color = Muted, style = MaterialTheme.typography.bodySmall)
                }
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "تازه‌سازی", tint = Muted)
                }
                IconButton(onClick = onSearch) {
                    Icon(Icons.Rounded.Search, contentDescription = "جست‌وجو", tint = Color.White)
                }
            }
        }
        if (state.isOffline) item {
            Text("در حالت آفلاین؛ آخرین فهرست ذخیره‌شده نمایش داده می‌شود.", color = Color(0xFFFFC46B), style = MaterialTheme.typography.bodySmall)
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { CategoryChip("همه", category == "all") { category = "all" } }
                items(state.catalog.categories) { item -> CategoryChip(item.title, category == item.id) { category = item.id } }
            }
        }
        if (featured != null && category == "all") item {
            Text("پیشنهاد ورتیوب", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            FeaturedVideoCard(featured, onOpenVideo)
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("ویدیوهای تازه", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (state.isLoading) CircularProgressIndicator(Modifier.size(18.dp), color = Accent, strokeWidth = 2.dp)
            }
        }
        if (state.isLoading && state.catalog.videos.isEmpty()) item {
            Box(Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Accent)
            }
        } else if (filtered.isEmpty()) item {
            EmptyState(
                if (state.error != null) "دریافت ویدیوها ممکن نشد" else "هنوز ویدیویی اینجا نیست",
                state.error ?: "با انتشار ویدیوهای جدید، آن‌ها در این بخش نمایش داده می‌شوند.",
                onRefresh
            )
        } else {
            items(filtered, key = { it.id }) { video -> VideoRow(video) { onOpenVideo(video) } }
        }
    }
}

@Composable
private fun CategoryChip(title: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(24.dp),
        color = if (selected) Accent.copy(alpha = 0.20f) else PanelGlass,
        border = BorderStroke(0.7.dp, if (selected) Accent.copy(alpha = 0.62f) else Hairline)
    ) {
        Text(title, Modifier.padding(horizontal = 16.dp, vertical = 9.dp), color = if (selected) Color.White else Muted, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun FeaturedVideoCard(video: VideoItem, onOpenVideo: (VideoItem) -> Unit) {
    Column(
        Modifier.fillMaxWidth().shadow(10.dp, CardShape).clip(CardShape)
            .background(Panel).border(0.7.dp, Hairline, CardShape)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onOpenVideo(video) }
    ) {
        Box {
            AsyncImage(video.thumbnail, contentDescription = video.title, modifier = Modifier.fillMaxWidth().height(205.dp), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
            Box(
                Modifier.align(Alignment.BottomStart).padding(14.dp).size(44.dp).clip(CircleShape).background(Color(0xCC0A84FF)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = "پخش", tint = Color.White, modifier = Modifier.size(28.dp))
            }
        }
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(video.title, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("\${video.creator.name}  ·  \${video.views} بازدید", color = Muted, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun VideoRow(video: VideoItem, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(PanelGlass)
            .border(0.7.dp, Hairline, RoundedCornerShape(18.dp))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick).padding(9.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box {
            AsyncImage(
                video.thumbnail,
                contentDescription = video.title,
                modifier = Modifier.size(width = 132.dp, height = 88.dp).clip(RoundedCornerShape(14.dp)),
                contentScale = androidx.compose.ui.layout.ContentScale.Crop
            )
            if (video.duration > 0) {
                Text(
                    formatDuration(video.duration),
                    Modifier.align(Alignment.BottomEnd).padding(5.dp).clip(RoundedCornerShape(5.dp))
                        .background(Color(0xCC000000)).padding(horizontal = 5.dp, vertical = 2.dp),
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(video.title, color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(video.creator.name, color = Muted, style = MaterialTheme.typography.bodySmall, maxLines = 1)
            Text("\${formatViews(video.views)} بازدید", color = Muted, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ShortsScreen(videos: List<VideoItem>, onOpenVideo: (VideoItem) -> Unit) {
    if (videos.isEmpty()) {
        EmptyState("هنوز شورتزی منتشر نشده", "ویدیوهای کوتاه پس از اضافه شدن به کاتالوگ در این بخش نمایش داده می‌شوند.")
        return
    }
    val pagerState = rememberPagerState(pageCount = { videos.size })
    VerticalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
        val video = videos[page]
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            ShortVideoPlayer(video = video, isActive = page == pagerState.currentPage)
            Box(
                Modifier.align(Alignment.Center).size(66.dp).clip(CircleShape)
                    .background(Color(0x33000000)).clickable { onOpenVideo(video) },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = "باز کردن پخش‌کننده", tint = Color.White, modifier = Modifier.size(42.dp))
            }
            Column(
                Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Color(0x99000000))
                    .padding(start = 18.dp, end = 18.dp, top = 22.dp, bottom = 118.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(video.title, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(video.creator.name, color = Color.White.copy(alpha = 0.85f))
                if (video.description.isNotBlank()) Text(video.description, color = Color.White.copy(alpha = 0.8f), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun ProfileScreen() {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { Text("پروفایل من", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold) }
        item {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(
                    androidx.compose.ui.graphics.Brush.radialGradient(listOf(Accent.copy(alpha = 0.18f), Panel, AppBackground), radius = 620f)
                ).border(0.7.dp, Hairline, RoundedCornerShape(26.dp)).padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.AccountCircle, contentDescription = null, tint = Accent, modifier = Modifier.size(76.dp))
                Text("کاربر VerTube", color = Color.White, style = MaterialTheme.typography.titleLarge)
                Text("پروفایل محلی", color = Muted, style = MaterialTheme.typography.bodySmall)
            }
        }
        item { ProfileOption(Icons.Rounded.VideoLibrary, "تاریخچه تماشا", "ویدیوهایی که تماشا کرده‌اید") }
        item { ProfileOption(Icons.Rounded.BookmarkBorder, "ذخیره‌شده‌ها", "ویدیوهای نشان‌شده") }
        item { ProfileOption(Icons.Rounded.Settings, "تنظیمات", "ظاهر و تنظیمات برنامه") }
        item { Text("VerTube Android · نسخه \${BuildConfig.VERSION_NAME}", color = Muted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) }
    }
}

@Composable
private fun ProfileOption(icon: ImageVector, title: String, subtitle: String) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(PanelGlass)
            .border(0.7.dp, Hairline, RoundedCornerShape(18.dp)).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(icon, contentDescription = null, tint = Accent, modifier = Modifier.size(25.dp))
        Column {
            Text(title, color = Color.White, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, color = Muted, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun SearchScreen(videos: List<VideoItem>, onOpenVideo: (VideoItem) -> Unit, onBack: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val results = remember(query, videos) {
        if (query.isBlank()) emptyList() else videos.filter {
            it.title.contains(query, true) || it.description.contains(query, true) ||
                it.creator.name.contains(query, true) || it.tags.any { tag -> tag.contains(query, true) }
        }
    }
    Column(Modifier.fillMaxSize().padding(top = 18.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("جست‌وجو", color = Color.White, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            Text("بازگشت", color = Accent, modifier = Modifier.clickable(onClick = onBack).padding(10.dp))
        }
        TextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            placeholder = { Text("عنوان، سازنده یا موضوع ویدیو") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Panel, unfocusedContainerColor = Panel,
                focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent
            )
        )
        if (query.isNotBlank()) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(results, key = { it.id }) { video -> VideoRow(video) { onOpenVideo(video) } }
                if (results.isEmpty()) item { Text("نتیجه‌ای پیدا نشد.", color = Muted, modifier = Modifier.padding(18.dp)) }
            }
        }
    }
}

@Composable
private fun EmptyState(title: String, description: String, onRetry: (() -> Unit)? = null) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 52.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(Icons.Rounded.VideoLibrary, contentDescription = null, tint = Muted, modifier = Modifier.size(46.dp))
        Text(title, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(description, color = Muted, style = MaterialTheme.typography.bodyMedium)
        if (onRetry != null) Text("تلاش دوباره", color = Accent, modifier = Modifier.clickable(onClick = onRetry).padding(10.dp))
    }
}

@Composable
private fun FloatingBottomNavigation(selected: MainTab, onSelect: (MainTab) -> Unit, modifier: Modifier = Modifier) {
    val tabs = listOf(
        Triple(MainTab.HOME, Icons.Rounded.Home, "خانه"),
        Triple(MainTab.SHORTS, Icons.Rounded.PlayArrow, "شورتز"),
        Triple(MainTab.PROFILE, Icons.Rounded.AccountCircle, "من")
    )
    Row(
        modifier.fillMaxWidth(0.94f).widthIn(max = 520.dp).height(64.dp)
            .shadow(18.dp, RoundedCornerShape(32.dp)).clip(RoundedCornerShape(32.dp))
            .background(PanelGlass)
            .border(0.7.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(32.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        tabs.forEach { (tab, icon, label) ->
            val active = selected == tab
            val scale by animateFloatAsState(if (active) 1.08f else 1f, label = "nav-icon-scale")
            Column(
                Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(26.dp))
                    .background(if (active) Accent.copy(alpha = 0.16f) else Color.Transparent)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSelect(tab) }.padding(vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(icon, contentDescription = label, tint = if (active) Accent else Color(0xFF8E8E93), modifier = Modifier.size(22.dp).scale(scale))
                Text(label, color = if (active) Accent else Muted, style = MaterialTheme.typography.labelSmall, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium)
            }
        }
    }
}

private fun formatDuration(seconds: Long): String {
    if (seconds <= 0) return ""
    return String.format(Locale.US, "%d:%02d", seconds / 60, seconds % 60)
}

private fun formatViews(views: Long): String = when {
    views >= 1_000_000 -> String.format(Locale.US, "%.1fM", views / 1_000_000.0)
    views >= 1_000 -> String.format(Locale.US, "%.1fK", views / 1_000.0)
    else -> views.toString()
}