package id.zayi.films.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import id.zayi.films.data.ApiException
import id.zayi.films.data.AppStore
import id.zayi.films.data.FilmCard
import id.zayi.films.data.FilterOption
import id.zayi.films.data.advancedServerField
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

// ---------------------------------------------------------------- login

@Composable
fun LoginScreen(store: AppStore) {
    var username by remember { mutableStateOf(store.secrets.username) }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var advanced by remember { mutableStateOf(false) }
    var server by remember { mutableStateOf(advancedServerField(store.secrets.savedServerUrl)) }
    var token by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(store.notice) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { store.notice = null }

    fun signIn() {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try {
                if (token.isNotBlank()) {
                    store.loginWithToken(server, token)
                } else {
                    store.login(server, username, password)
                }
                password = ""
                store.notice = null
            } catch (e: ApiException) {
                error = e.message
            } catch (e: Exception) {
                error = "Sign-in did not work. Try again."
            } finally {
                busy = false
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(48.dp))
        Text("Zayi Films", style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(8.dp))
        Text(
            "Sign in with the same ID and password as the sites.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(32.dp))
        Column(Modifier.fillMaxWidth().width(420.dp)) {
            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                label = { Text("ID") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Password") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                visualTransformation = if (showPassword) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { signIn() }),
                trailingIcon = {
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(
                            if (showPassword) Icons.Filled.VisibilityOff
                            else Icons.Filled.Visibility,
                            contentDescription = if (showPassword) {
                                "Hide password"
                            } else {
                                "Show password"
                            },
                        )
                    }
                },
            )
            if (error != null) {
                Spacer(Modifier.height(12.dp))
                Text(error.orEmpty(), color = MaterialTheme.colorScheme.error)
            }
            Spacer(Modifier.height(20.dp))
            PrimaryButton(
                text = if (busy) "Signing in" else "Sign in",
                onClick = { signIn() },
                enabled = !busy && (token.isNotBlank() ||
                    (username.isNotBlank() && password.isNotBlank())),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            BorderedButton(
                text = if (advanced) "Hide advanced" else "Advanced",
                onClick = { advanced = !advanced },
                modifier = Modifier.fillMaxWidth(),
            )
            if (advanced) {
                Spacer(Modifier.height(16.dp))
                Text(
                    "Only change these if you know why. " +
                        "Leave the address empty for the usual server.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = server,
                    onValueChange = { server = it },
                    label = { Text("Server address") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it },
                    label = { Text("Device token") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    visualTransformation = PasswordVisualTransformation(),
                )
                Text(
                    "A token replaces the ID and password for this device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

// ---------------------------------------------------------------- search

@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Search title, actor, genre",
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder) },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(Icons.Filled.Close, contentDescription = "Clear search")
                }
            }
        },
        singleLine = true,
        modifier = modifier,
        shape = RoundedCornerShape(House.Radius),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
    )
}

// ---------------------------------------------------------------- home

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    store: AppStore,
    onOpenFilm: (FilmCard) -> Unit,
    onPlayFilm: (FilmCard) -> Unit,
    onSearch: (String) -> Unit,
) {
    val settings by store.settingsStore.settings.collectAsState()
    var search by remember { mutableStateOf("") }
    var randomSeed by remember { mutableIntStateOf(0) }
    val home = store.home
    // All Films below the rows: A-Z, page by page, without end.
    var allFilms by remember { mutableStateOf<List<FilmCard>>(emptyList()) }
    var allPage by remember { mutableIntStateOf(0) }
    var allPages by remember { mutableIntStateOf(1) }
    var allLoading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()

    fun loadAll(nextPage: Int) {
        if (allLoading) return
        allLoading = true
        scope.launch {
            try {
                val result = store.api.films(page = nextPage)
                allFilms = if (nextPage == 1) result.items else allFilms + result.items
                allPage = result.page
                allPages = result.pages
            } catch (e: ApiException) {
                if (e.signedOut) store.onSignedOut()
            } catch (e: Exception) {
                // Rows still show. The grid retries on the next scroll.
            } finally {
                allLoading = false
            }
        }
    }

    LaunchedEffect(Unit) {
        store.refreshHome()
        store.loadFilters()
        loadAll(1)
    }
    val nearEnd by remember {
        derivedStateOf {
            val last = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val totalItems = gridState.layoutInfo.totalItemsCount
            totalItems > 0 && last >= totalItems - 15
        }
    }
    LaunchedEffect(gridState) {
        snapshotFlow { nearEnd }.distinctUntilChanged().collect { near ->
            if (near && allPage in 1 until allPages && !allLoading) loadAll(allPage + 1)
        }
    }

    PullToRefreshBox(
        isRefreshing = store.homeLoading && home != null,
        onRefresh = { store.refreshHome(); loadAll(1) },
        modifier = Modifier.fillMaxSize(),
    ) {
        when {
            home == null && store.homeError != null -> ErrorState(
                store.homeError.orEmpty()
            ) { store.refreshHome() }
            home == null -> LoadingState("Loading films")
            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(settings.coverSize.widthDp.dp),
                    state = gridState,
                    contentPadding = PaddingValues(bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                        Column(Modifier.padding(16.dp)) {
                            Text("Films", style = MaterialTheme.typography.headlineMedium)
                            Text(
                                "${home.total} films",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Spacer(Modifier.height(12.dp))
                            SearchField(
                                value = search,
                                onValueChange = { search = it },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            if (search.isNotBlank()) {
                                Spacer(Modifier.height(10.dp))
                                PrimaryButton(
                                    "Search for \"$search\"",
                                    onClick = { onSearch(search) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                    item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                        FilmRow(
                            title = "Continue Watching",
                            note = "Pick up where you left off",
                            films = home.continueRow,
                            store = store,
                            emptyText = "No films in progress. " +
                                "Start a film and it will show here.",
                            onClick = onPlayFilm,
                            onLongClick = onOpenFilm,
                        )
                    }
                    item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                        FilmRow(
                            title = "Recommended",
                            note = "From the genres you watch lately",
                            films = home.recommended,
                            store = store,
                            onClick = onOpenFilm,
                            onLongClick = onOpenFilm,
                        )
                    }
                    item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                        val random = remember(home.random, randomSeed) {
                            if (randomSeed == 0) home.random
                            else home.random.shuffled()
                        }
                        FilmRow(
                            title = "Random Picks",
                            note = "Shuffled from your library",
                            films = random,
                            store = store,
                            onClick = onOpenFilm,
                            onLongClick = onOpenFilm,
                            action = {
                                BorderedButton(
                                    "Shuffle",
                                    onClick = { randomSeed++ },
                                    icon = Icons.Filled.Shuffle,
                                )
                            },
                        )
                    }
                    item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                        FilmRow(
                            title = "Recently Added",
                            note = "Newest first",
                            films = home.recent,
                            store = store,
                            onClick = onOpenFilm,
                            onLongClick = onOpenFilm,
                        )
                    }
                    item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                        Column {
                            Spacer(Modifier.height(8.dp))
                            SectionTitle("All Films", "A to Z. Scroll down, more load.")
                            Spacer(Modifier.height(4.dp))
                        }
                    }
                    items(allFilms, key = { "all-" + it.id }) { film ->
                        Box(Modifier.padding(horizontal = 6.dp)) {
                            FilmCardView(
                                film = film,
                                coverUrl = store.api.coverUrl(film.id),
                                authHeader = store.api.authHeader(),
                                settings = settings,
                                onClick = { onOpenFilm(film) },
                            )
                        }
                    }
                    if (allLoading) {
                        item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                            Box(
                                Modifier.fillMaxWidth().padding(16.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                    if (allPage >= allPages && allFilms.isNotEmpty()) {
                        item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                            Text(
                                "End of list.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FilmRow(
    title: String,
    note: String,
    films: List<FilmCard>,
    store: AppStore,
    emptyText: String = "Nothing here yet.",
    onClick: (FilmCard) -> Unit,
    onLongClick: (FilmCard) -> Unit,
    action: (@Composable () -> Unit)? = null,
) {
    val settings by store.settingsStore.settings.collectAsState()
    Column(Modifier.padding(vertical = 10.dp)) {
        SectionTitle(title, note, action)
        Spacer(Modifier.height(10.dp))
        if (films.isEmpty()) {
            Text(
                emptyText,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(films, key = { it.id }) { film ->
                    FilmCardView(
                        film = film,
                        coverUrl = store.api.coverUrl(film.id),
                        authHeader = store.api.authHeader(),
                        settings = settings,
                        modifier = Modifier.width(settings.coverSize.widthDp.dp),
                        onClick = { onClick(film) },
                        onLongClick = { onLongClick(film) },
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------- all films

data class FilmFilters(
    val query: String = "",
    val letter: String = "",
    val sort: String = "az",
    val year: String = "",
    val actor: String = "",
    val genre: String = "",
    val country: String = "",
    val studio: String = "",
) {
    val activeCount: Int
        get() = listOf(letter, year, actor, genre, country, studio)
            .count { it.isNotBlank() }
}

val SORT_OPTIONS = listOf(
    "az" to "A to Z",
    "za" to "Z to A",
    "recent" to "Recently added",
    "oldest" to "Oldest added",
    "year-desc" to "Year, newest",
    "year-asc" to "Year, oldest",
    "duration-asc" to "Shortest first",
    "duration-desc" to "Longest first",
)

@Composable
fun AllFilmsScreen(
    store: AppStore,
    initialQuery: String,
    onOpenFilm: (FilmCard) -> Unit,
) {
    var filters by remember(initialQuery) {
        mutableStateOf(FilmFilters(query = initialQuery))
    }
    var picker by remember { mutableStateOf<String?>(null) }
    val filterData = store.filters
    LaunchedEffect(Unit) { store.loadFilters() }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(16.dp)) {
            Text("All Films", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(12.dp))
            SearchField(
                value = filters.query,
                onValueChange = { filters = filters.copy(query = it) },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    ActionChip(
                        "Sort: ${SORT_OPTIONS.firstOrNull { it.first == filters.sort }?.second ?: "A to Z"}",
                        onClick = { picker = "sort" },
                        selected = filters.sort != "az",
                    )
                }
                item {
                    ActionChip(
                        if (filters.actor.isBlank()) "Actor" else "Actor: ${filters.actor}",
                        onClick = { picker = "actor" },
                        selected = filters.actor.isNotBlank(),
                    )
                }
                item {
                    ActionChip(
                        if (filters.genre.isBlank()) "Genre" else "Genre: ${filters.genre}",
                        onClick = { picker = "genre" },
                        selected = filters.genre.isNotBlank(),
                    )
                }
                item {
                    ActionChip(
                        if (filters.country.isBlank()) "Country" else "Country: ${filters.country}",
                        onClick = { picker = "country" },
                        selected = filters.country.isNotBlank(),
                    )
                }
                item {
                    ActionChip(
                        if (filters.studio.isBlank()) "Studio" else "Studio: ${filters.studio}",
                        onClick = { picker = "studio" },
                        selected = filters.studio.isNotBlank(),
                    )
                }
                item {
                    ActionChip(
                        if (filters.year.isBlank()) "Year" else "Year: ${filters.year}",
                        onClick = { picker = "year" },
                        selected = filters.year.isNotBlank(),
                    )
                }
                if (filters.activeCount > 0 || filters.query.isNotBlank()) {
                    item {
                        ActionChip("Clear all", onClick = { filters = FilmFilters() })
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    ActionChip(
                        "All",
                        onClick = { filters = filters.copy(letter = "") },
                        selected = filters.letter.isBlank(),
                    )
                }
                items(('A'..'Z').toList()) { letter ->
                    ActionChip(
                        letter.toString(),
                        onClick = {
                            filters = filters.copy(
                                letter = if (filters.letter == letter.toString()) {
                                    ""
                                } else {
                                    letter.toString()
                                }
                            )
                        },
                        selected = filters.letter == letter.toString(),
                    )
                }
            }
        }
        AllFilmsGrid(
            store = store,
            query = filters.query,
            filters = filters,
            onOpenFilm = onOpenFilm,
            modifier = Modifier.weight(1f),
        )
    }

    when (picker) {
        "sort" -> OptionPicker(
            title = "Sort",
            options = SORT_OPTIONS.map { FilterOption(it.second, 0) },
            selected = SORT_OPTIONS.firstOrNull { it.first == filters.sort }?.second ?: "",
            onPick = { label ->
                val value = SORT_OPTIONS.firstOrNull { it.second == label }?.first ?: "az"
                filters = filters.copy(sort = value)
                picker = null
            },
            onDismiss = { picker = null },
        )
        "actor" -> OptionPicker(
            "Actor", filterData?.actors.orEmpty(), filters.actor,
            onPick = { filters = filters.copy(actor = it); picker = null },
            onDismiss = { picker = null },
        )
        "genre" -> OptionPicker(
            "Genre", filterData?.genres.orEmpty(), filters.genre,
            onPick = { filters = filters.copy(genre = it); picker = null },
            onDismiss = { picker = null },
        )
        "country" -> OptionPicker(
            "Country", filterData?.countries.orEmpty(), filters.country,
            onPick = { filters = filters.copy(country = it); picker = null },
            onDismiss = { picker = null },
        )
        "studio" -> OptionPicker(
            "Studio", filterData?.studios.orEmpty(), filters.studio,
            onPick = { filters = filters.copy(studio = it); picker = null },
            onDismiss = { picker = null },
        )
        "year" -> OptionPicker(
            "Year",
            filterData?.years.orEmpty().map { FilterOption(it.toString(), 0) },
            filters.year,
            onPick = { filters = filters.copy(year = it); picker = null },
            onDismiss = { picker = null },
        )
    }
}

@Composable
fun OptionPicker(
    title: String,
    options: List<FilterOption>,
    selected: String,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var search by remember { mutableStateOf("") }
    val shown = remember(options, search) {
        if (search.isBlank()) options
        else options.filter { it.name.contains(search, ignoreCase = true) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                if (options.size > 12) {
                    SearchField(
                        value = search,
                        onValueChange = { search = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "Search $title",
                    )
                    Spacer(Modifier.height(10.dp))
                }
                LazyColumn(Modifier.height(420.dp)) {
                    item {
                        PickerRow("All", selected.isBlank()) { onPick("") }
                    }
                    items(shown, key = { it.name }) { option ->
                        PickerRow(
                            if (option.count > 0) "${option.name} (${option.count})"
                            else option.name,
                            selected == option.name,
                        ) { onPick(option.name) }
                    }
                    if (shown.isEmpty()) {
                        item {
                            Text(
                                "Nothing matches.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
private fun PickerRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(House.Radius))
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surface
            )
            .border(
                1.dp,
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(House.Radius),
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(
                Icons.Filled.Refresh,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(0.dp),
            )
        }
    }
    Spacer(Modifier.height(8.dp))
}

/**
 * The A-Z grid on the All Films tab. Loads page by page
 * as the viewer scrolls, without end until the list ends.
 */
@Composable
fun AllFilmsGrid(
    store: AppStore,
    query: String,
    filters: FilmFilters = FilmFilters(query = query),
    onOpenFilm: (FilmCard) -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings by store.settingsStore.settings.collectAsState()
    var films by remember { mutableStateOf<List<FilmCard>>(emptyList()) }
    var page by remember { mutableIntStateOf(0) }
    var pages by remember { mutableIntStateOf(1) }
    var total by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()
    var generation by remember { mutableIntStateOf(0) }

    fun load(nextPage: Int, replace: Boolean) {
        if (loading && !replace) return
        val gen = if (replace) ++generation else generation
        loading = true
        scope.launch {
            try {
                val result = store.api.films(
                    query = filters.query,
                    letter = filters.letter,
                    sort = filters.sort,
                    year = filters.year,
                    actor = filters.actor,
                    genre = filters.genre,
                    country = filters.country,
                    studio = filters.studio,
                    page = nextPage,
                )
                if (gen != generation) return@launch
                films = if (replace) result.items else films + result.items
                page = result.page
                pages = result.pages
                total = result.total
                error = null
            } catch (e: ApiException) {
                if (gen == generation) {
                    if (e.signedOut) store.onSignedOut() else error = e.message
                }
            } catch (e: Exception) {
                if (gen == generation) error = "Films did not load. Try again."
            } finally {
                if (gen == generation) loading = false
            }
        }
    }

    LaunchedEffect(filters) {
        delay(350)
        films = emptyList()
        page = 0
        load(1, replace = true)
    }

    val nearEnd by remember {
        derivedStateOf {
            val last = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            films.isNotEmpty() && last >= films.size - 12
        }
    }
    LaunchedEffect(gridState) {
        snapshotFlow { nearEnd }.distinctUntilChanged().collect { near ->
            if (near && page in 1 until pages && !loading) load(page + 1, replace = false)
        }
    }

    Column(modifier) {
        Text(
            when {
                loading && films.isEmpty() -> "Loading films"
                total == 1 -> "1 film"
                else -> "$total films"
            },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        when {
            error != null && films.isEmpty() -> ErrorState(error.orEmpty()) {
                load(1, replace = true)
            }
            films.isEmpty() && !loading -> EmptyState(
                "No films found. Clear the search or filters and try again."
            )
            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(settings.coverSize.widthDp.dp),
                    state = gridState,
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(films, key = { it.id }) { film ->
                        FilmCardView(
                            film = film,
                            coverUrl = store.api.coverUrl(film.id),
                            authHeader = store.api.authHeader(),
                            settings = settings,
                            onClick = { onOpenFilm(film) },
                        )
                    }
                    if (loading && films.isNotEmpty()) {
                        item {
                            Box(
                                Modifier.fillMaxWidth().padding(16.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                    if (page >= pages && films.isNotEmpty()) {
                        item {
                            Text(
                                "End of list.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
