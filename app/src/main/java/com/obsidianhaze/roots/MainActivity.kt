package com.obsidianhaze.roots

import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.Locale

private val Context.rootsStore by preferencesDataStore(name = "roots_settings")
private val KEY_NAME = stringPreferencesKey("name")
private val KEY_SETUP_DONE = booleanPreferencesKey("setup_done")
private val KEY_SOUND = booleanPreferencesKey("greeting_sound")
private val KEY_THEME = stringPreferencesKey("theme_choice")
private val KEY_PLANTS = stringPreferencesKey("my_plants")
private val KEY_PLANT_NOTES = stringPreferencesKey("plant_notes")
private val KEY_FERTILIZERS = stringPreferencesKey("fertilizers")
private val KEY_PLANS = stringPreferencesKey("feeding_plans")
private val KEY_EVENTS = stringPreferencesKey("feed_events")
private val KEY_CALCULATIONS = stringPreferencesKey("calculation_history")

private data class UserSettings(
    val name: String,
    val setupDone: Boolean,
    val sound: Boolean,
    val theme: ThemeChoice,
    val plants: List<PlantProfile>,
    val plantNotes: List<FeedEvent>,
    val fertilizers: List<UserFertilizer>,
    val plans: List<FeedingPlan>,
    val events: List<FeedEvent>,
    val calculations: List<String>
)

private data class NavigationItem(val title: String, val symbol: String)
private val navigationItems = listOf(
    NavigationItem("ROOTS", "⌂"),
    NavigationItem("Коллекция", "❧"),
    NavigationItem("План", "▤"),
    NavigationItem("Уход", "✧"),
    NavigationItem("Профиль", "◯")
)

private val stageOptions = listOf("Вегетация", "Цветение", "Плодоношение")

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        volumeControlStream = AudioManager.STREAM_MUSIC
        setContent { RootsApp(playGreeting = savedInstanceState == null) }
    }
}

@Composable
private fun RootsApp(playGreeting: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by context.rootsStore.data.map { prefs ->
        UserSettings(
            name = prefs[KEY_NAME].orEmpty(),
            setupDone = prefs[KEY_SETUP_DONE] ?: false,
            sound = prefs[KEY_SOUND] ?: true,
            theme = ThemeChoice.fromKey(prefs[KEY_THEME].orEmpty()),
            plants = decodePlants(prefs[KEY_PLANTS].orEmpty()),
            plantNotes = decodeEvents(prefs[KEY_PLANT_NOTES].orEmpty()),
            fertilizers = decodeFertilizers(prefs[KEY_FERTILIZERS].orEmpty()),
            plans = decodePlans(prefs[KEY_PLANS].orEmpty()),
            events = decodeEvents(prefs[KEY_EVENTS].orEmpty()),
            calculations = decodeStrings(prefs[KEY_CALCULATIONS].orEmpty())
        )
    }.collectAsState(initial = UserSettings("", false, true, ThemeChoice.SYSTEM, emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList()))
    var page by remember { mutableStateOf("ROOTS") }
    var morePage by remember { mutableStateOf("Настройки") }
    var greeting by remember { mutableStateOf(false) }
    var onboardingName by remember { mutableStateOf("") }
    var showOnboarding by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var showPlantEditor by remember { mutableStateOf(false) }
    var showProductEditor by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<UserFertilizer?>(null) }
    var showPlanEditor by remember { mutableStateOf(false) }
    var calculationPrefill by remember { mutableStateOf<Pair<Double, DoseUnit>?>(null) }
    var selectedPlantId by remember { mutableStateOf<String?>(null) }
    var editingPlant by remember { mutableStateOf<PlantProfile?>(null) }
    var showPlantNote by remember { mutableStateOf(false) }
    var photoCleanupError by remember { mutableStateOf("") }

    fun savePlants(value: List<PlantProfile>) {
        scope.launch { context.rootsStore.edit { it[KEY_PLANTS] = encodePlants(value) } }
    }

    fun saveProducts(value: List<UserFertilizer>) {
        scope.launch { context.rootsStore.edit { it[KEY_FERTILIZERS] = encodeFertilizers(value) } }
    }
    fun savePlans(value: List<FeedingPlan>) {
        scope.launch { context.rootsStore.edit { it[KEY_PLANS] = encodePlans(value) } }
    }
    fun saveEvents(value: List<FeedEvent>) {
        scope.launch { context.rootsStore.edit { it[KEY_EVENTS] = encodeEvents(value.take(250)) } }
    }
    fun savePlantNotes(value: List<FeedEvent>) {
        scope.launch { context.rootsStore.edit { it[KEY_PLANT_NOTES] = encodeEvents(value.take(500)) } }
    }
    fun recordWater(plant: PlantProfile) {
        val today = LocalDate.now().toString()
        savePlants(settings.plants.map { if (it.id == plant.id) it.copy(lastWatered = today) else it })
        saveEvents(settings.events + FeedEvent(
            System.currentTimeMillis().toString(), plant.id, "", today, "Полив водой", "",
            "Записано пользователем"
        ))
    }

    LaunchedEffect(settings.name, settings.setupDone, playGreeting) {
        if (!settings.setupDone) showOnboarding = true
        else if (playGreeting && settings.name.isNotBlank()) {
            showOnboarding = false
            greeting = true
            delay(2400)
            greeting = false
        }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(settings.sound, greeting, lifecycleOwner) {
        val player = if (settings.sound && greeting) GreetingAudio.start(context) else null
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) GreetingAudio.stop(context, player)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            GreetingAudio.stop(context, player)
        }
    }

    val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
    val dark = when (settings.theme) {
        ThemeChoice.SYSTEM -> systemDark
        ThemeChoice.LIGHT -> false
        ThemeChoice.DARK -> true
    }
    val colors = rootsColorScheme(dark)
    MaterialTheme(colorScheme = colors) {
        Surface(Modifier.fillMaxSize(), color = Color.Transparent) {
        Box(Modifier.fillMaxSize().background(colors.background)) {
            Box(
                Modifier.offset(x = (-54).dp, y = 72.dp).size(210.dp)
                    .background(Color(0xFFB9C9F3).copy(alpha = if (dark) .15f else .25f), CircleShape)
                    .blur(72.dp)
            )
            Box(
                Modifier.align(Alignment.BottomEnd).offset(x = 62.dp, y = 36.dp).size(240.dp)
                    .background(Color(0xFF9ADFD3).copy(alpha = if (dark) .12f else .22f), CircleShape)
                    .blur(78.dp)
            )
            when {
                showOnboarding -> WelcomeSetup(
                    name = onboardingName,
                    onName = { onboardingName = it },
                    onContinue = {
                        scope.launch {
                            context.rootsStore.edit {
                                it[KEY_NAME] = onboardingName.trim()
                                it[KEY_SETUP_DONE] = true
                            }
                        }
                        showOnboarding = false
                    },
                    onSkip = {
                        scope.launch {
                            context.rootsStore.edit {
                                it[KEY_NAME] = ""
                                it[KEY_SETUP_DONE] = true
                            }
                        }
                        showOnboarding = false
                    }
                )
                greeting -> Greeting(settings.name, onDismiss = { greeting = false })
                else -> Column(Modifier.fillMaxSize()) {
                    AppHeader(page, onOpenSettings = { page = "Профиль"; morePage = "Настройки" })
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        when (page) {
                            "ROOTS" -> TodayScreen(
                                settings, onOpenPlants = { page = "Коллекция" }, onOpenPlans = { page = "План" },
                                onRecordWater = ::recordWater,
                                onCompletePlan = { plan -> completePlan(plan, settings, ::savePlans, ::saveEvents) },
                                onCalculatePlan = { plan ->
                                    calculationPrefill = plan.doseValue to plan.doseUnit
                                    page = "Калькулятор"
                                }
                            )
                            "Коллекция" -> PlantsScreen(
                                settings.plants,
                                onAdd = { showPlantEditor = true },
                                onOpen = { selectedPlantId = it.id },
                                onEdit = { editingPlant = it; showPlantEditor = true },
                                onToggleFavorite = { plant -> savePlants(settings.plants.map { if (it.id == plant.id) it.copy(favorite = !it.favorite) else it }) },
                                onToggleArchive = { plant -> savePlants(settings.plants.map { if (it.id == plant.id) it.copy(archived = !it.archived) else it }) },
                                onRecordWater = ::recordWater
                            )
                            "План" -> PlansScreen(
                                settings,
                                onAdd = { showPlanEditor = true },
                                onComplete = { plan -> completePlan(plan, settings, ::savePlans, ::saveEvents) },
                                onSnooze = { plan ->
                                    val changed = settings.plans.map {
                                        if (it.id == plan.id) it.copy(nextDue = LocalDate.parse(it.nextDue).plusDays(1).toString()) else it
                                    }
                                    savePlans(changed)
                                },
                                onDelete = { plan -> savePlans(settings.plans.filterNot { it.id == plan.id }) },
                                onCalculate = { plan ->
                                    calculationPrefill = plan.doseValue to plan.doseUnit
                                    page = "Калькулятор"
                                },
                                onAddPlant = { page = "Коллекция"; showPlantEditor = true },
                                onOpenProducts = { page = "Профиль"; morePage = "Удобрения" },
                                onRecordWater = ::recordWater
                            )
                            "Уход" -> CareHistoryScreen(
                                events = settings.events,
                                notes = settings.plantNotes,
                                plants = settings.plants,
                                onOpenPlant = { selectedPlantId = it },
                                onOpenCollection = { page = "Коллекция" }
                            )
                            "Калькулятор" -> CalculatorScreen(
                                prefill = calculationPrefill,
                                history = settings.calculations,
                                onSave = { value ->
                                    scope.launch {
                                        context.rootsStore.edit {
                                            it[KEY_CALCULATIONS] = encodeStrings((listOf(value) + settings.calculations).distinct().take(10))
                                        }
                                    }
                                }
                            )
                            else -> MoreScreen(
                                settings, page = morePage, onPage = { morePage = it },
                                onSound = { value -> scope.launch { context.rootsStore.edit { it[KEY_SOUND] = value } } },
                                onTheme = { value -> scope.launch { context.rootsStore.edit { it[KEY_THEME] = value.key } } },
                                onName = { value -> scope.launch { context.rootsStore.edit { it[KEY_NAME] = value } } },
                                onReset = { showResetConfirm = true },
                                onAddProduct = { editingProduct = null; showProductEditor = true },
                                onEditProduct = { editingProduct = it; showProductEditor = true },
                                onSaveProduct = { product ->
                                    val updated = if (settings.fertilizers.any { it.id == product.id }) {
                                        settings.fertilizers.map { if (it.id == product.id) product else it }
                                    } else settings.fertilizers + product
                                    saveProducts(updated)
                                    showProductEditor = false
                                },
                                onDeleteProduct = { product ->
                                    if (settings.plans.any { it.fertilizerId == product.id }) {
                                        "Сначала удалите карточки с этим удобрением."
                                    } else {
                                        saveProducts(settings.fertilizers.filterNot { it.id == product.id })
                                        ""
                                    }
                                },
                                onOpenCalculator = { page = "Калькулятор" }
                            )
                        }
                    }
                    NavigationBar(containerColor = colors.surface.copy(alpha = .84f), tonalElevation = 4.dp) {
                        navigationItems.forEach { item ->
                            NavigationBarItem(
                                selected = page == item.title,
                                onClick = { page = item.title },
                                icon = { Text(item.symbol, fontSize = 19.sp, color = colors.primary) },
                                label = { Text(item.title, maxLines = 1) }
                            )
                        }
                    }
                }
            }
                val detail = settings.plants.firstOrNull { it.id == selectedPlantId }
                if (detail != null) {
                    PlantDetailDialog(
                        plant = detail,
                        events = settings.events.filter { it.plantId == detail.id },
                        notes = settings.plantNotes.filter { it.plantId == detail.id },
                        onDismiss = { selectedPlantId = null },
                        onEdit = { editingPlant = detail; selectedPlantId = null; showPlantEditor = true },
                        onWater = { recordWater(detail) },
                        onAddNote = { showPlantNote = true },
                        onDelete = {
                            scope.launch {
                                val photoPaths = (listOf(detail.photoPath) + settings.plantNotes
                                    .filter { it.plantId == detail.id }
                                    .map { it.photoPath })
                                    .filter { it.isNotBlank() }
                                    .distinct()
                                val failedPaths = mutableListOf<String>()
                                photoPaths.forEach { path ->
                                    try {
                                        PlantPhotoStore.delete(context, path)
                                    } catch (exception: Exception) {
                                        failedPaths += path
                                    }
                                }
                                savePlants(settings.plants.filterNot { it.id == detail.id })
                                savePlans(settings.plans.filterNot { it.plantId == detail.id })
                                saveEvents(settings.events.filterNot { it.plantId == detail.id })
                                savePlantNotes(settings.plantNotes.filterNot { it.plantId == detail.id })
                                if (failedPaths.isNotEmpty()) {
                                    photoCleanupError = "Растение удалено, но не удалось удалить ${failedPaths.size} фотографий из локального хранилища."
                                }
                            }
                            selectedPlantId = null
                        }
                    )
                }
            if (showPlantEditor) {
                PlantEditorDialog(
                    initial = editingPlant,
                    onDismiss = { showPlantEditor = false },
                    onSave = { plant ->
                        val changed = if (settings.plants.any { it.id == plant.id }) {
                            settings.plants.map { if (it.id == plant.id) plant else it }
                        } else settings.plants + plant
                        savePlants(changed)
                        showPlantEditor = false
                        editingPlant = null
                    }
                )
            }
            if (showPlantNote && selectedPlantId != null) {
                PlantNoteDialog(
                    plantId = selectedPlantId!!,
                    onDismiss = { showPlantNote = false },
                    onSave = { note ->
                        savePlantNotes(settings.plantNotes + note)
                        showPlantNote = false
                    }
                )
            }
            if (showProductEditor) {
                ProductEditorDialog(
                    initial = editingProduct,
                    onDismiss = { showProductEditor = false },
                    onSave = { product ->
                        val updated = if (settings.fertilizers.any { it.id == product.id }) {
                            settings.fertilizers.map { if (it.id == product.id) product else it }
                        } else settings.fertilizers + product
                        saveProducts(updated)
                        showProductEditor = false
                    }
                )
            }
            if (showPlanEditor) {
                PlanEditorDialog(
                    plants = settings.plants,
                    products = settings.fertilizers,
                    onDismiss = { showPlanEditor = false },
                    onAddPlant = { showPlanEditor = false; page = "Коллекция"; showPlantEditor = true },
                    onSave = { plan -> savePlans(settings.plans + plan); showPlanEditor = false }
                )
            }
            if (showResetConfirm) {
                AlertDialog(
                    onDismissRequest = { showResetConfirm = false },
                    title = { Text("Сбросить локальные данные?") },
                    text = { Text("Будут удалены профиль, растения, удобрения, карточки и история на этом устройстве.") },
                    confirmButton = {
                        TextButton(onClick = {
                            scope.launch { context.rootsStore.edit { it.clear() } }
                            showResetConfirm = false
                            showOnboarding = true
                        }) { Text("Сбросить") }
                    },
                    dismissButton = { TextButton(onClick = { showResetConfirm = false }) { Text("Отмена") } }
                )
            }
            if (photoCleanupError.isNotBlank()) {
                AlertDialog(
                    onDismissRequest = { photoCleanupError = "" },
                    title = { Text("Не удалось удалить фото") },
                    text = { Text(photoCleanupError) },
                    confirmButton = { TextButton(onClick = { photoCleanupError = "" }) { Text("Понятно") } }
                )
            }
        }
    }
}
}

@Composable
private fun WateringTaskCard(plant: PlantProfile, onRecord: () -> Unit) {
    val nextDate = PlantCollection.nextWaterDate(plant) ?: return
    val due = !nextDate.isAfter(LocalDate.now())
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = .76f)),
        modifier = Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .72f), RoundedCornerShape(22.dp))
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("◌", fontSize = 23.sp, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(end = 12.dp))
            Column(Modifier.weight(1f)) {
                Text(plant.nickname.ifBlank { plant.species }, fontWeight = FontWeight.SemiBold)
                Text(
                    if (due) "Проверить субстрат · дата по вашему интервалу: $nextDate"
                    else "Следующая проверка по вашему интервалу: $nextDate",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(onClick = onRecord) { Text("Записать полив") }
        }
    }
}

@Composable
private fun CareHistoryScreen(
    events: List<FeedEvent>,
    notes: List<FeedEvent>,
    plants: List<PlantProfile>,
    onOpenPlant: (String) -> Unit,
    onOpenCollection: () -> Unit
) {
    val entries = (events + notes).sortedByDescending { it.date }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Column {
                Text("Дневник ухода", fontSize = 25.sp, fontWeight = FontWeight.Bold)
                Text("Поливы, подкормки, заметки и фотографии, добавленные вами.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (entries.isEmpty()) {
            item { EmptyCard("Дневник пока пуст", "Отметьте полив или добавьте заметку с фотографией в карточке растения.", "К коллекции ROOTS", onOpenCollection) }
        } else {
            items(entries, key = { it.id }) { entry ->
                val plant = plants.firstOrNull { it.id == entry.plantId }
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = .80f)),
                    modifier = Modifier.fillMaxWidth().clickable { plant?.let { onOpenPlant(it.id) } }
                ) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (entry.photoPath.isNotBlank()) PlantPhoto(entry.photoPath, Modifier.size(72.dp))
                        else Text("❧", Modifier.padding(horizontal = 12.dp), color = MaterialTheme.colorScheme.primary, fontSize = 28.sp)
                        Column(Modifier.weight(1f)) {
                            Text(entry.action, fontWeight = FontWeight.SemiBold)
                            Text(plant?.nickname?.ifBlank { plant.species } ?: "Растение удалено", fontSize = 13.sp)
                            Text(entry.date, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (entry.note.isNotBlank()) Text(entry.note, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

private fun completePlan(
    plan: FeedingPlan,
    settings: UserSettings,
    savePlans: (List<FeedingPlan>) -> Unit,
    saveEvents: (List<FeedEvent>) -> Unit
) {
    val plant = settings.plants.firstOrNull { it.id == plan.plantId }
    val product = settings.fertilizers.firstOrNull { it.id == plan.fertilizerId }
    saveEvents(settings.events + FeedEvent(
        System.currentTimeMillis().toString(), plan.plantId, plan.fertilizerId,
        LocalDate.now().toString(), "Подкормка отмечена пользователем",
        "${plan.doseValue} ${plan.doseUnit.label}", "${plant?.nickname?.ifBlank { plant.species }.orEmpty()} · ${product?.name.orEmpty()}"
    ))
    val following = FeedingPlanner.nextDateAfterRecordedFeeding(plan.cycleDays)
    savePlans(settings.plans.map {
        if (it.id == plan.id) it.copy(nextDue = following?.toString() ?: it.nextDue, active = following != null) else it
    })
}

@Composable
private fun AppHeader(page: String, onOpenSettings: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier.size(42.dp)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = .55f), CircleShape)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .72f), CircleShape),
                contentAlignment = Alignment.Center
            ) { Text("❧", fontSize = 25.sp, color = MaterialTheme.colorScheme.primary) }
            Column {
                Text("ROOTS", fontSize = 21.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Text("уход без догадок", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (page != "Профиль") {
            TextButton(onClick = onOpenSettings) { Text("Настройки") }
        }
    }
}

@Composable
private fun TodayScreen(
    settings: UserSettings,
    onOpenPlants: () -> Unit,
    onOpenPlans: () -> Unit,
    onRecordWater: (PlantProfile) -> Unit,
    onCompletePlan: (FeedingPlan) -> Unit,
    onCalculatePlan: (FeedingPlan) -> Unit
) {
    val duePlans = settings.plans.filter { it.active }.sortedBy { it.nextDue }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(if (settings.name.isBlank()) "Ваш сад сегодня" else "С возвращением, ${settings.name}", fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Text("Ваши растения и даты, записанные по этикеткам", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                shape = RoundedCornerShape(26.dp)
            ) {
                Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Коллекция ROOTS", fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                        Text("${settings.plants.size} ${plantWord(settings.plants.size)} · ${duePlans.size} активных ${cardWord(duePlans.size)}")
                    }
                    Text("🌱", fontSize = 34.sp)
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Ближайший уход", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                TextButton(onClick = onOpenPlans) { Text("Все") }
            }
        }
        if (duePlans.isEmpty()) {
            item {
                EmptyCard(
                    title = "Пока нет плана питания",
                    text = "Добавьте растение, удобрение и карточку с дозой, интервалом и датой с упаковки. ROOTS не назначает их автоматически.",
                    button = "Создать план",
                    onClick = onOpenPlants
                )
            }
        } else {
            items(duePlans.take(3), key = { it.id }) { plan ->
                PlanCard(
                    plan, settings, compact = true,
                    onComplete = { onCompletePlan(plan) },
                    onSnooze = {},
                    onDelete = {},
                    onCalculate = { onCalculatePlan(plan) }
                )
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Коллекция", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                TextButton(onClick = onOpenPlants) { Text("Открыть") }
            }
        }
        if (settings.plants.isEmpty()) {
            item { Text("Сначала добавьте растение — карточки будут привязаны к нему.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            items(settings.plants.take(4), key = { it.id }) { plant ->
                PlantCard(
                    plant = plant,
                    onOpen = { onOpenPlants() },
                    onWater = { onRecordWater(plant) },
                    onFavorite = {},
                    onArchive = {}
                )
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun PlantsScreen(
    plants: List<PlantProfile>,
    onAdd: () -> Unit,
    onOpen: (PlantProfile) -> Unit,
    onEdit: (PlantProfile) -> Unit,
    onToggleFavorite: (PlantProfile) -> Unit,
    onToggleArchive: (PlantProfile) -> Unit,
    onRecordWater: (PlantProfile) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var favoritesOnly by remember { mutableStateOf(false) }
    var showArchived by remember { mutableStateOf(false) }
    val visiblePlants = PlantCollection.filter(
        plants,
        PlantCollectionFilter(query, favoritesOnly, showArchived)
    )
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Коллекция ROOTS", fontSize = 25.sp, fontWeight = FontWeight.Bold)
                    Text("${visiblePlants.size} растений · фотографии хранятся на устройстве", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Button(onClick = onAdd, shape = RoundedCornerShape(16.dp)) { Text("+ Добавить") }
            }
        }
        item {
            OutlinedTextField(
                query,
                { query = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Поиск по виду, имени или месту") }
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoiceChip("Все", !favoritesOnly && !showArchived) {
                    favoritesOnly = false
                    showArchived = false
                }
                ChoiceChip("Избранное", favoritesOnly) {
                    favoritesOnly = !favoritesOnly
                    showArchived = false
                }
                ChoiceChip("Архив", showArchived) {
                    showArchived = !showArchived
                    favoritesOnly = false
                }
            }
        }
        if (plants.isEmpty()) {
            item { EmptyCard("С чего начнём?", "Добавьте растение в коллекцию ROOTS, чтобы вести его дневник ухода.", "Добавить растение", onAdd) }
        } else if (visiblePlants.isEmpty()) {
            item { InfoCard("Ничего не найдено", "Измените поиск или выберите другой фильтр коллекции.") }
        } else {
            items(visiblePlants, key = { it.id }) { plant ->
                PlantCard(
                    plant = plant,
                    onOpen = { onOpen(plant) },
                    onEdit = { onEdit(plant) },
                    onWater = { onRecordWater(plant) },
                    onFavorite = { onToggleFavorite(plant) },
                    onArchive = { onToggleArchive(plant) }
                )
            }
        }
    }
}

@Composable
private fun PlantCard(
    plant: PlantProfile,
    onOpen: () -> Unit,
    onWater: () -> Unit,
    onFavorite: () -> Unit,
    onArchive: () -> Unit,
    onEdit: (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(24.dp)
    Card(
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = .78f)),
        modifier = Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .75f), shape)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(
                Modifier.fillMaxWidth().clickable(onClick = onOpen),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PlantPhoto(plant.photoPath, Modifier.size(72.dp), shape = RoundedCornerShape(20.dp))
                Column(Modifier.weight(1f)) {
                    Text(plant.nickname.ifBlank { plant.species }, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 12.dp))
                    Text("${plant.species} · ${plant.location.ifBlank { plant.substrate }}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 12.dp))
                }
                TextButton(onClick = onFavorite) { Text(if (plant.favorite) "♥" else "♡", fontSize = 21.sp) }
            }
            Text("${plant.substrate} · ${plant.stage}", modifier = Modifier.padding(top = 9.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            PlantCollection.nextWaterDate(plant)?.let { next ->
                Text("Полив по вашему интервалу · $next", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = onWater) { Text("Записать полив") }
                onEdit?.let { TextButton(onClick = it) { Text("Изменить") } }
                TextButton(onClick = onArchive) { Text(if (plant.archived) "Вернуть" else "В архив") }
            }
        }
    }
}

@Composable
private fun PlantPhoto(path: String, modifier: Modifier = Modifier, shape: RoundedCornerShape = RoundedCornerShape(18.dp)) {
    val bitmap by androidx.compose.runtime.produceState<Bitmap?>(initialValue = null, path) {
        value = if (path.isBlank()) null else withContext(Dispatchers.IO) { decodePhoto(path) }
    }
    Box(
        modifier.clip(shape).background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = .75f), shape),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap!!.asImageBitmap(),
                contentDescription = "Фотография растения",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text("❧", color = MaterialTheme.colorScheme.primary, fontSize = 34.sp)
        }
    }
}

private fun decodePhoto(path: String): Bitmap? {
    if (path.isBlank()) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val sample = maxOf(1, maxOf(bounds.outWidth / 1200, bounds.outHeight / 1200))
    return BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
}

@Composable
private fun PlantDetailDialog(
    plant: PlantProfile,
    events: List<FeedEvent>,
    notes: List<FeedEvent>,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onWater: () -> Unit,
    onAddNote: () -> Unit,
    onDelete: () -> Unit
) {
    var confirmDelete by remember(plant.id) { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(plant.nickname.ifBlank { plant.species }) },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PlantPhoto(plant.photoPath, Modifier.fillMaxWidth().height(210.dp), RoundedCornerShape(24.dp))
                Text("${plant.species} · ${plant.substrate} · ${plant.stage}", fontWeight = FontWeight.Medium)
                if (plant.location.isNotBlank()) Text("Место: ${plant.location}")
                if (plant.notes.isNotBlank()) Text(plant.notes, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Последний полив: ${plant.lastWatered.ifBlank { "пока не записан" }}")
                PlantCollection.nextWaterDate(plant)?.let { next -> Text("Следующая дата по вашему интервалу: $next") }
                Text("Дата — ваш ориентир. Проверьте влажность и состояние растения перед поливом.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(onClick = onWater, modifier = Modifier.weight(1f)) { Text("Записать полив") }
                    OutlinedButton(onClick = onAddNote, modifier = Modifier.weight(1f)) { Text("Заметка / фото") }
                }
                OutlinedButton(onClick = onEdit, modifier = Modifier.fillMaxWidth()) { Text("Редактировать растение") }
                if (notes.isNotEmpty()) {
                    Text("Фотодневник и рост", fontWeight = FontWeight.SemiBold)
                    notes.sortedByDescending { it.date }.forEach { entry ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = .78f)),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(entry.date, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (entry.photoPath.isNotBlank()) PlantPhoto(entry.photoPath, Modifier.fillMaxWidth().height(150.dp))
                                Text(entry.action, fontWeight = FontWeight.Medium)
                                Text(entry.note)
                            }
                        }
                    }
                }
                if (events.isNotEmpty()) {
                    Text("Уход", fontWeight = FontWeight.SemiBold)
                    events.sortedByDescending { it.date }.forEach { entry ->
                        Text("${entry.date} · ${entry.action}${entry.note.takeIf { it.isNotBlank() }?.let { " — $it" }.orEmpty()}", fontSize = 13.sp)
                    }
                }
                TextButton(onClick = { confirmDelete = true }) {
                    Text("Удалить растение", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Готово") } }
    )
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Удалить растение?") },
            text = { Text("Вместе с ним будут удалены связанные карточки и записи ухода.") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete() }) {
                    Text("Удалить", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Отмена") } }
        )
    }
}

@Composable
private fun PlantNoteDialog(plantId: String, onDismiss: () -> Unit, onSave: (FeedEvent) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by remember(plantId) { mutableStateOf("") }
    var growth by remember(plantId) { mutableStateOf("") }
    var photoPath by remember(plantId) { mutableStateOf("") }
    var error by remember(plantId) { mutableStateOf("") }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            try {
                photoPath = PlantPhotoStore.import(context, uri)
                error = ""
            } catch (exception: Exception) {
                error = exception.message ?: "Не удалось сохранить фотографию."
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Запись в дневник") },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 450.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(text, { text = it }, label = { Text("Заметка о состоянии и уходе") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(growth, { growth = it }, label = { Text("Наблюдение за ростом (необязательно)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedButton(onClick = { photoPicker.launch(arrayOf("image/*")) }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (photoPath.isBlank()) "Добавить фото" else "Выбрать другое фото")
                }
                if (photoPath.isNotBlank()) PlantPhoto(photoPath, Modifier.fillMaxWidth().height(170.dp))
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (text.isBlank() && growth.isBlank() && photoPath.isBlank()) error = "Добавьте заметку или фотографию."
                else onSave(FeedEvent(
                    System.currentTimeMillis().toString(), plantId, "", LocalDate.now().toString(),
                    growth.takeIf { it.isNotBlank() }?.let { "Наблюдение роста · $it" } ?: "Заметка",
                    "", text.ifBlank { "Фотография из дневника" }, photoPath
                ))
            }) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

@Composable
private fun PlansScreen(
    settings: UserSettings,
    onAdd: () -> Unit,
    onComplete: (FeedingPlan) -> Unit,
    onSnooze: (FeedingPlan) -> Unit,
    onDelete: (FeedingPlan) -> Unit,
    onCalculate: (FeedingPlan) -> Unit,
    onAddPlant: () -> Unit,
    onOpenProducts: () -> Unit,
    onRecordWater: (PlantProfile) -> Unit
) {
    val active = settings.plans.filter { it.active }.sortedBy { it.nextDue }
    val wateringTasks = settings.plants
        .filter { !it.archived && PlantCollection.nextWaterDate(it) != null }
        .sortedBy { PlantCollection.nextWaterDate(it) }
    val history = settings.events.sortedByDescending { it.date }.take(30)
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Карточки питания", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text("Планы и даты — из данных, которые вы указали", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Button(onClick = onAdd, enabled = settings.plants.isNotEmpty() && settings.fertilizers.isNotEmpty()) {
                    Text("+ Карточка")
                }
            }
        }
        if (wateringTasks.isNotEmpty()) {
            item { Text("Полив по вашим настройкам", fontSize = 18.sp, fontWeight = FontWeight.SemiBold) }
            items(wateringTasks.take(3), key = { "water-${it.id}" }) { plant ->
                WateringTaskCard(plant, onRecord = { onRecordWater(plant) })
            }
        }
        if (settings.plants.isEmpty() || settings.fertilizers.isEmpty()) {
            item {
                EmptyCard(
                    "Нужны растение и удобрение",
                    "Сохраните растение и данные с упаковки, затем добавьте карточку на выбранную дату.",
                    if (settings.plants.isEmpty()) "Добавить растение" else "Открыть удобрения",
                    if (settings.plants.isEmpty()) onAddPlant else onOpenProducts
                )
            }
        } else if (active.isEmpty()) {
            item { EmptyCard("Активных карточек нет", "Создайте план по инструкции производителя или отметьте разовое применение.", "Создать карточку", onAdd) }
        } else {
            items(active, key = { it.id }) { plan ->
                PlanCard(plan, settings, compact = false, onComplete = { onComplete(plan) }, onSnooze = { onSnooze(plan) }, onDelete = { onDelete(plan) }, onCalculate = { onCalculate(plan) })
            }
        }
        if (history.isNotEmpty()) {
            item { Text("История", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp)) }
            items(history, key = { it.id }) { event ->
                HistoryCard(event, settings.plants, settings.fertilizers)
            }
        }
    }
}

@Composable
private fun PlanCard(
    plan: FeedingPlan,
    settings: UserSettings,
    compact: Boolean,
    onComplete: () -> Unit,
    onSnooze: () -> Unit,
    onDelete: () -> Unit,
    onCalculate: () -> Unit
) {
    val plant = settings.plants.firstOrNull { it.id == plan.plantId }
    val product = settings.fertilizers.firstOrNull { it.id == plan.fertilizerId }
    val nextDate = runCatching { LocalDate.parse(plan.nextDue) }.getOrDefault(LocalDate.now())
    val dateText = FeedingPlanner.dueLabel(nextDate)
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(plant?.nickname?.ifBlank { plant.species } ?: "Растение удалено", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Text(product?.name ?: "Удобрение удалено", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    dateText,
                    color = if (nextDate.isAfter(LocalDate.now())) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text("Доза с этикетки: ${plan.doseValue} ${plan.doseUnit.label}", fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 10.dp))
            Text("Субстрат: ${plant?.substrate ?: "не указан"} · стадия: ${plant?.stage ?: "не указана"}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                if (plan.cycleDays == null) "Разовое применение · дата выбрана вами"
                else "Повтор: каждые ${plan.cycleDays} дн. по указанному вами интервалу",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text("Дата в карточке — напоминание по вашему плану, а не диагноз растения.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = onComplete, modifier = Modifier.weight(1f)) {
                    Text(if (compact) "Отметить" else "Подкормил(а)")
                }
                TextButton(onClick = onCalculate) { Text("Рассчитать") }
            }
            if (!compact) Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                if (plan.cycleDays != null) TextButton(onClick = onSnooze) { Text("Перенести на день") }
                TextButton(onClick = onDelete) { Text("Удалить карточку") }
            }
        }
    }
}

@Composable
private fun HistoryCard(event: FeedEvent, plants: List<PlantProfile>, products: List<UserFertilizer>) {
    val plant = plants.firstOrNull { it.id == event.plantId }
    val product = products.firstOrNull { it.id == event.fertilizerId }
    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Text(event.action, fontWeight = FontWeight.SemiBold)
            Text("${plant?.nickname?.ifBlank { plant.species } ?: "Растение"} · ${event.date}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (event.dose.isNotBlank()) Text("${product?.name.orEmpty()} · ${event.dose}", fontSize = 13.sp)
            if (event.note.isNotBlank()) Text(event.note, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun CalculatorScreen(prefill: Pair<Double, DoseUnit>?, history: List<String>, onSave: (String) -> Unit) {
    var dose by remember(prefill) { mutableStateOf(prefill?.first?.toString().orEmpty()) }
    var unit by remember(prefill) { mutableStateOf(prefill?.second ?: DoseUnit.MILLILITER_PER_LITER) }
    var liters by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var result by remember { mutableStateOf("") }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text("Калькулятор", fontSize = 25.sp, fontWeight = FontWeight.Bold)
                Text("Перенесите дозу с этикетки — ROOTS только пересчитает объём.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        dose, { dose = it; error = "" }, label = { Text("Доза с упаковки") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth()
                    )
                    SelectMenu(unit.label, DoseUnit.values().map { it.label }, Modifier.fillMaxWidth(), "Единица дозировки") { label ->
                        unit = DoseUnit.values().first { it.label == label }
                    }
                    OutlinedTextField(
                        liters, { liters = it; error = "" }, label = { Text("Объём воды, литры") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth()
                    )
                    Text("Формула: доза на литр × объём воды. Например, 2 мл/л × 5 л = 10 мл.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = {
                        val d = dose.asDecimal()
                        val v = liters.asDecimal()
                        if (d == null || v == null) error = "Заполните дозу и объём воды числами."
                        else try {
                            val calculation = FertilizerMath.calculate(d, unit, v)
                            result = "${formatNumber(d)} ${unit.label} × ${formatNumber(v)} л = ${formatNumber(calculation.amount)} ${calculation.unit}"
                            error = ""
                            onSave(result)
                        } catch (exception: IllegalArgumentException) {
                            error = exception.message.orEmpty()
                        }
                    }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                        Text("Рассчитать дозировку")
                    }
                    AnimatedVisibility(error.isNotBlank()) {
                        Text(error, color = MaterialTheme.colorScheme.error)
                    }
                    AnimatedVisibility(result.isNotBlank()) {
                        Text(result, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
        item {
            InfoCard("Важно", "Результат не проверяет, подходит ли продукт растению. Не предполагается плотность жидкости и не увеличивается доза с упаковки.")
        }
        if (history.isNotEmpty()) {
            item { Text("Последние расчёты", fontSize = 18.sp, fontWeight = FontWeight.SemiBold) }
            items(history.take(10)) { Text(it, modifier = Modifier.padding(horizontal = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

@Composable
private fun MoreScreen(
    settings: UserSettings,
    page: String,
    onPage: (String) -> Unit,
    onSound: (Boolean) -> Unit,
    onTheme: (ThemeChoice) -> Unit,
    onName: (String) -> Unit,
    onReset: () -> Unit,
    onAddProduct: () -> Unit,
    onEditProduct: (UserFertilizer) -> Unit,
    onSaveProduct: (UserFertilizer) -> Unit,
    onDeleteProduct: (UserFertilizer) -> String,
    onOpenCalculator: () -> Unit
) {
    var deleteMessage by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Удобрения", "Настройки").forEach { label ->
                ChoiceChip(label, page == label) { onPage(label) }
            }
        }
        if (page == "Удобрения") {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Мои удобрения", fontSize = 23.sp, fontWeight = FontWeight.Bold)
                            Text("Состав и дозу переписывайте с этикетки", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Button(onClick = onAddProduct) { Text("+ Добавить") }
                    }
                }
                item {
                    InfoCard("Без догадок", "ROOTS хранит введённые данные, но не определяет совместимость и не подменяет инструкцию производителя.")
                }
                if (settings.fertilizers.isEmpty()) {
                    item { Text("Сохранённых удобрений пока нет.") }
                } else {
                    items(settings.fertilizers, key = { it.id }) { product ->
                        ProductCard(
                            product,
                            onEdit = { onEditProduct(product) },
                            onDelete = {
                                deleteMessage = onDeleteProduct(product)
                            }
                        )
                    }
                }
                if (deleteMessage.isNotBlank()) item { Text(deleteMessage, color = MaterialTheme.colorScheme.error) }
            }
        } else {
            SettingsContent(settings, onSound, onTheme, onName, onReset, onOpenCalculator)
        }
    }
}

@Composable
private fun SettingsContent(
    settings: UserSettings,
    onSound: (Boolean) -> Unit,
    onTheme: (ThemeChoice) -> Unit,
    onName: (String) -> Unit,
    onReset: () -> Unit,
    onOpenCalculator: () -> Unit
) {
    var name by remember(settings.name) { mutableStateOf(settings.name) }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Настройки", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
        item {
            SectionCard("Профиль") {
                OutlinedTextField(name, { name = it }, label = { Text("Ваше имя") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Button(onClick = { onName(name.trim()) }, modifier = Modifier.fillMaxWidth()) { Text("Сохранить имя") }
            }
        }
        item {
            SectionCard("Оформление") {
                Text("Автоматически следовать системе или выбрать оформление вручную.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                settings.theme.let { current ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ThemeChoice.values().forEach { option ->
                            ChoiceChip(option.title, current == option, onClick = { onTheme(option) })
                        }
                    }
                }
            }
        }
        item {
            SectionCard("Ваша коллекция ROOTS") {
                Text("${settings.plants.count { !it.archived }} растений · ${settings.plants.count { it.favorite }} в избранном")
                Text("${settings.events.size + settings.plantNotes.size} записей в дневнике · ${settings.plans.count { it.active }} карточек ухода")
                Button(onClick = onOpenCalculator, modifier = Modifier.fillMaxWidth()) {
                    Text("Открыть расчёт дозировки")
                }
            }
        }
        item {
            SectionCard("Приветствие") {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text("Звук запуска")
                        Text("Локальный файл, можно отключить", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = settings.sound, onCheckedChange = onSound)
                }
            }
        }
        item {
            SectionCard("О приложении") {
                Text("ROOTS · версия 0.2.0")
                Text("Локальный помощник. Даты карточек и рецептуры не назначаются автоматически.")
                Text("Создатель: Obsidian.Haze", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            }
        }
        item {
            TextButton(onClick = onReset) { Text("Сбросить все локальные данные", color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
private fun ProductCard(product: UserFertilizer, onEdit: () -> Unit, onDelete: () -> Unit) {
    Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(product.name, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Text("${product.producer.ifBlank { "Производитель не указан" }} · ${product.form}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = onEdit) { Text("Изменить") }
            }
            if (product.npk.isNotBlank()) Text("NPK: ${product.npk}")
            if (product.extraElements.isNotBlank()) Text("Другие элементы: ${product.extraElements}")
            if (product.doseValue.isNotBlank()) Text("Доза: ${product.doseValue} ${product.doseUnit.label}")
            if (product.instructions.isNotBlank()) Text(product.instructions, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            TextButton(onClick = onDelete) { Text("Удалить") }
        }
    }
}

@Composable
private fun PlantEditorDialog(
    initial: PlantProfile?,
    onDismiss: () -> Unit,
    onSave: (PlantProfile) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var species by remember(initial) { mutableStateOf(initial?.species ?: Plants.all.first().name) }
    var nickname by remember(initial) { mutableStateOf(initial?.nickname.orEmpty()) }
    var substrate by remember(initial) { mutableStateOf(initial?.substrate ?: "Почва") }
    var stage by remember(initial) { mutableStateOf(initial?.stage ?: "Вегетация") }
    var photoPath by remember(initial) { mutableStateOf(initial?.photoPath.orEmpty()) }
    var location by remember(initial) { mutableStateOf(initial?.location.orEmpty()) }
    var notes by remember(initial) { mutableStateOf(initial?.notes.orEmpty()) }
    var wateringInterval by remember(initial) { mutableStateOf(initial?.wateringIntervalDays?.toString().orEmpty()) }
    var favorite by remember(initial) { mutableStateOf(initial?.favorite ?: false) }
    var error by remember(initial) { mutableStateOf("") }
    val plant = Plants.all.first { it.name == species }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            try {
                photoPath = PlantPhotoStore.import(context, uri)
                error = ""
            } catch (exception: Exception) {
                error = exception.message ?: "Не удалось сохранить фотографию."
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Добавить растение" else "Растение ROOTS") },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PlantPhoto(photoPath, Modifier.fillMaxWidth().height(180.dp), RoundedCornerShape(24.dp))
                OutlinedButton(onClick = { photoPicker.launch(arrayOf("image/*")) }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (photoPath.isBlank()) "Добавить фото из телефона" else "Заменить фото")
                }
                SelectMenu(species, Plants.all.map { it.name }, Modifier.fillMaxWidth(), "Вид растения") {
                    species = it
                    val selected = Plants.all.first { p -> p.name == it }
                    if (stage !in selected.stages) stage = selected.stages.first()
                }
                OutlinedTextField(nickname, { nickname = it }, label = { Text("Имя растения (необязательно)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(location, { location = it }, label = { Text("Место (необязательно)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(notes, { notes = it }, label = { Text("Заметки о растении") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                Text("Субстрат")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Почва", "Кокос").forEach { ChoiceChip(it, substrate == it) { substrate = it } }
                }
                Text("Стадия")
                plant.stages.forEach { ChoiceChip(it, stage == it) { stage = it } }
                OutlinedTextField(
                    wateringInterval,
                    { wateringInterval = it },
                    label = { Text("Интервал полива в днях (если вы его определили)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Избранное")
                    Switch(checked = favorite, onCheckedChange = { favorite = it })
                }
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val interval = wateringInterval.toIntOrNull()
                when {
                    species.isBlank() -> error = "Выберите растение."
                    wateringInterval.isNotBlank() && (interval == null || interval <= 0) -> error = "Интервал должен быть целым числом больше нуля."
                    else -> onSave(PlantProfile(
                        initial?.id ?: System.currentTimeMillis().toString(),
                        species, nickname.trim(), substrate, stage,
                        favorite = favorite,
                        archived = initial?.archived ?: false,
                        photoPath = photoPath,
                        location = location.trim(),
                        notes = notes.trim(),
                        wateringIntervalDays = interval,
                        lastWatered = initial?.lastWatered.orEmpty()
                    ))
                }
            }) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

@Composable
private fun ProductEditorDialog(initial: UserFertilizer?, onDismiss: () -> Unit, onSave: (UserFertilizer) -> Unit) {
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var producer by remember(initial) { mutableStateOf(initial?.producer.orEmpty()) }
    var form by remember(initial) { mutableStateOf(initial?.form ?: "Жидкость") }
    var npk by remember(initial) { mutableStateOf(initial?.npk.orEmpty()) }
    var extras by remember(initial) { mutableStateOf(initial?.extraElements.orEmpty()) }
    var dose by remember(initial) { mutableStateOf(initial?.doseValue.orEmpty()) }
    var unit by remember(initial) { mutableStateOf(initial?.doseUnit ?: DoseUnit.MILLILITER_PER_LITER) }
    var instructions by remember(initial) { mutableStateOf(initial?.instructions.orEmpty()) }
    var error by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Добавить удобрение" else "Изменить удобрение") },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Переписывайте только то, что указано производителем.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(name, { name = it }, label = { Text("Название") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(producer, { producer = it }, label = { Text("Производитель") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Форма")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Жидкость", "Порошок").forEach { ChoiceChip(it, form == it) { form = it } }
                }
                OutlinedTextField(npk, { npk = it }, label = { Text("NPK с упаковки (необязательно)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(extras, { extras = it }, label = { Text("Дополнительные элементы") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(dose, { dose = it }, label = { Text("Рекомендованная доза") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                SelectMenu(unit.label, DoseUnit.values().map { it.label }, Modifier.fillMaxWidth(), "Единицы") {
                    unit = DoseUnit.values().first { candidate -> candidate.label == it }
                }
                OutlinedTextField(instructions, { instructions = it }, label = { Text("Назначение/ограничения с этикетки") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (name.isBlank()) error = "Укажите название продукта."
                else if (dose.isNotBlank() && (dose.asDecimal() == null || dose.asDecimal()!! < 0.0)) error = "Проверьте дозу."
                else onSave(UserFertilizer(
                    initial?.id ?: System.currentTimeMillis().toString(),
                    name.trim(), producer.trim(), form, npk.trim(), extras.trim(), dose.trim(), unit, instructions.trim()
                ))
            }) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

@Composable
private fun PlanEditorDialog(
    plants: List<PlantProfile>,
    products: List<UserFertilizer>,
    onDismiss: () -> Unit,
    onAddPlant: () -> Unit,
    onSave: (FeedingPlan) -> Unit
) {
    var plantId by remember { mutableStateOf(plants.firstOrNull()?.id.orEmpty()) }
    var productId by remember { mutableStateOf(products.firstOrNull()?.id.orEmpty()) }
    val product = products.firstOrNull { it.id == productId }
    var dose by remember(productId) { mutableStateOf(product?.doseValue.orEmpty()) }
    var unit by remember(productId) { mutableStateOf(product?.doseUnit ?: DoseUnit.MILLILITER_PER_LITER) }
    var date by remember { mutableStateOf(LocalDate.now().toString()) }
    var cycle by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Карточка подкормки") },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("ROOTS не назначает дозы и интервалы. Укажите их с этикетки.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (plants.isEmpty()) {
                    Text("Сначала добавьте растение.")
                } else {
                    val selectedPlant = plants.firstOrNull { it.id == plantId } ?: plants.first()
                    SelectMenu(
                        selectedPlant.nickname.ifBlank { selectedPlant.species },
                        plants.map { profile -> profile.nickname.ifBlank { profile.species } },
                        Modifier.fillMaxWidth(),
                        "Растение"
                    ) { label ->
                        plantId = plants.first { profile -> profile.nickname.ifBlank { profile.species } == label }.id
                    }
                    Text("${selectedPlant.substrate} · ${selectedPlant.stage}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (products.isEmpty()) Text("Сначала добавьте удобрение.")
                else SelectMenu(product?.name ?: "Выберите удобрение", products.map { it.name }, Modifier.fillMaxWidth(), "Продукт") { label ->
                    productId = products.first { it.name == label }.id
                }
                OutlinedTextField(dose, { dose = it }, label = { Text("Доза с этикетки") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                SelectMenu(unit.label, DoseUnit.values().map { it.label }, Modifier.fillMaxWidth(), "Единицы дозы") { selectedUnit ->
                    unit = DoseUnit.values().first { it.label == selectedUnit }
                }
                OutlinedTextField(date, { date = it }, label = { Text("Дата следующей подкормки (ГГГГ-ММ-ДД)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(cycle, { cycle = it }, label = { Text("Повтор через N дней с этикетки (необязательно)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val amount = dose.asDecimal()
                val interval = cycle.toIntOrNull()
                val validDate = try { LocalDate.parse(date); true } catch (_: DateTimeParseException) { false }
                when {
                    plants.isEmpty() -> error = "Сначала добавьте растение."
                    products.isEmpty() -> error = "Сначала добавьте удобрение."
                    amount == null || amount <= 0.0 -> error = "Введите положительную дозу из инструкции."
                    !validDate -> error = "Введите дату в формате ГГГГ-ММ-ДД."
                    cycle.isNotBlank() && (interval == null || interval <= 0) -> error = "Интервал должен быть целым числом больше нуля."
                    else -> onSave(FeedingPlan(
                        System.currentTimeMillis().toString(), plantId, productId, amount, unit, interval,
                        LocalDate.parse(date).toString()
                    ))
                }
            }) { Text("Создать карточку") }
        },
        dismissButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (plants.isEmpty()) TextButton(onClick = onAddPlant) { Text("Добавить растение") }
                TextButton(onClick = onDismiss) { Text("Отмена") }
            }
        }
    )
}

@Composable
private fun SelectMenu(value: String, options: List<String>, modifier: Modifier = Modifier, label: String, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
            Column(Modifier.fillMaxWidth()) {
                Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value, color = MaterialTheme.colorScheme.onSurface)
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, modifier = Modifier.heightIn(max = 300.dp)) {
            options.forEach { option ->
                DropdownMenuItem(text = { Text(option) }, onClick = { onSelect(option); expanded = false })
            }
        }
    }
}

@Composable
private fun ChoiceChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        modifier = Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
    ) {
        Text(label, Modifier.padding(horizontal = 14.dp, vertical = 10.dp), color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp)
    }
}

@Composable
private fun EmptyCard(title: String, text: String, button: String, onClick: () -> Unit) {
    Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = onClick) { Text(button) }
        }
    }
}

@Composable
private fun InfoCard(title: String, text: String) {
    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(text, color = MaterialTheme.colorScheme.onSecondaryContainer, fontSize = 13.sp)
        }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
private fun WelcomeSetup(name: String, onName: (String) -> Unit, onContinue: () -> Unit, onSkip: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("❧", fontSize = 50.sp, color = MaterialTheme.colorScheme.primary)
        Text("ROOTS", fontSize = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
        Text("Пусть уход будет понятнее", color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(name, onName, label = { Text("Как к вам обращаться?") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 20.dp))
        Button(onClick = onContinue, modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) { Text("Продолжить") }
        TextButton(onClick = onSkip) { Text("Пропустить") }
    }
}

@Composable
private fun Greeting(name: String, onDismiss: () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    val alpha by animateFloatAsState(if (visible) 1f else 0f, label = "greeting")
    Column(
        Modifier.fillMaxSize().alpha(alpha).padding(26.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("❧", fontSize = 56.sp, color = MaterialTheme.colorScheme.primary)
        Text("С возвращением${if (name.isBlank()) "" else ", $name"}", fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
        TextButton(onClick = onDismiss) { Text("Открыть ROOTS") }
    }
}

private fun rootsColorScheme(dark: Boolean) = if (dark) {
    androidx.compose.material3.darkColorScheme(
        primary = Color(0xFFB6C9A6),
        onPrimary = Color(0xFF203426),
        primaryContainer = Color(0xFF344B3D),
        onPrimaryContainer = Color(0xFFE1ECDD),
        secondary = Color(0xFFD7B8A4),
        secondaryContainer = Color(0xFF493B34),
        onSecondaryContainer = Color(0xFFF2DFD2),
        tertiary = Color(0xFFE4BC9E),
        background = Color(0xFF121A16),
        surface = Color(0xFF1C2822),
        surfaceVariant = Color(0xFF29372F),
        onSurface = Color(0xFFE6ECE4),
        onSurfaceVariant = Color(0xFFBAC8BA),
        onBackground = Color(0xFFE6ECE4),
        outlineVariant = Color(0xFF3D5145)
    )
} else {
    androidx.compose.material3.lightColorScheme(
        primary = Color(0xFF58745D),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFDCE8D4),
        onPrimaryContainer = Color(0xFF1D3222),
        secondary = Color(0xFFAC6D52),
        secondaryContainer = Color(0xFFF1DDD2),
        onSecondaryContainer = Color(0xFF402B21),
        tertiary = Color(0xFF986A4F),
        background = Color(0xFFF7F6F1),
        surface = Color(0xFFFFFEFB),
        surfaceVariant = Color(0xFFEBEEE6),
        onSurface = Color(0xFF26372C),
        onSurfaceVariant = Color(0xFF68766C),
        onBackground = Color(0xFF26372C),
        outlineVariant = Color(0xFFD4DDD2)
    )
}

private fun String.asDecimal(): Double? = replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }

private fun formatNumber(value: Double): String =
    String.format(Locale.getDefault(), "%.4f", value).trimEnd('0').trimEnd(',', '.')

private fun plantWord(count: Int): String = when {
    count % 10 == 1 && count % 100 != 11 -> "растение"
    count % 10 in 2..4 && count % 100 !in 12..14 -> "растения"
    else -> "растений"
}

private fun cardWord(count: Int): String = when {
    count % 10 == 1 && count % 100 != 11 -> "карточка"
    count % 10 in 2..4 && count % 100 !in 12..14 -> "карточки"
    else -> "карточек"
}

private fun decodePlants(raw: String): List<PlantProfile> = decodeArray(raw) { item ->
    PlantProfile(
        item.getString("id"),
        item.getString("species"),
        item.optString("nickname"),
        item.optString("substrate", "Почва"),
        item.optString("stage", "Вегетация"),
        item.optBoolean("favorite", false),
        item.optBoolean("archived", false),
        item.optString("photoPath"),
        item.optString("location"),
        item.optString("notes"),
        if (item.isNull("wateringIntervalDays")) null else item.optInt("wateringIntervalDays"),
        item.optString("lastWatered")
    )
}

private fun encodePlants(items: List<PlantProfile>): String = JSONArray().apply {
    items.forEach {
        put(JSONObject().put("id", it.id).put("species", it.species).put("nickname", it.nickname)
            .put("substrate", it.substrate).put("stage", it.stage).put("favorite", it.favorite)
            .put("archived", it.archived).put("photoPath", it.photoPath).put("location", it.location)
            .put("notes", it.notes).put("wateringIntervalDays", it.wateringIntervalDays)
            .put("lastWatered", it.lastWatered))
    }
}.toString()

private fun decodeFertilizers(raw: String): List<UserFertilizer> = decodeArray(raw) { item ->
    val legacyDose = item.optString("dose")
    val unit = DoseUnit.values().firstOrNull { it.name == item.optString("doseUnit") || it.label == item.optString("unit") }
        ?: DoseUnit.MILLILITER_PER_LITER
    UserFertilizer(
        item.getString("id"), item.getString("name"), item.optString("producer"),
        item.optString("form", "Жидкость"), item.optString("npk"), item.optString("extraElements"),
        item.optString("doseValue").ifBlank { legacyDose }, unit,
        item.optString("instructions")
    )
}

private fun encodeFertilizers(items: List<UserFertilizer>): String = JSONArray().apply {
    items.forEach {
        put(JSONObject().put("id", it.id).put("name", it.name).put("producer", it.producer).put("form", it.form)
            .put("npk", it.npk).put("extraElements", it.extraElements).put("doseValue", it.doseValue)
            .put("doseUnit", it.doseUnit.name).put("instructions", it.instructions))
    }
}.toString()

private fun decodePlans(raw: String): List<FeedingPlan> = decodeArray(raw) { item ->
    FeedingPlan(
        item.getString("id"), item.getString("plantId"), item.getString("fertilizerId"),
        item.getDouble("doseValue"),
        DoseUnit.values().firstOrNull { it.name == item.optString("doseUnit") } ?: DoseUnit.MILLILITER_PER_LITER,
        if (item.isNull("cycleDays")) null else item.optInt("cycleDays"),
        item.getString("nextDue"),
        item.optBoolean("active", true)
    )
}

private fun encodePlans(items: List<FeedingPlan>): String = JSONArray().apply {
    items.forEach {
        put(JSONObject().put("id", it.id).put("plantId", it.plantId).put("fertilizerId", it.fertilizerId)
            .put("doseValue", it.doseValue).put("doseUnit", it.doseUnit.name)
            .put("cycleDays", it.cycleDays).put("nextDue", it.nextDue).put("active", it.active))
    }
}.toString()

private fun decodeEvents(raw: String): List<FeedEvent> = decodeArray(raw) { item ->
    FeedEvent(
        item.getString("id"), item.optString("plantId"), item.optString("fertilizerId"),
        item.optString("date"), item.optString("action"), item.optString("dose"), item.optString("note"),
        item.optString("photoPath")
    )
}

private fun encodeEvents(items: List<FeedEvent>): String = JSONArray().apply {
    items.forEach {
        put(JSONObject().put("id", it.id).put("plantId", it.plantId).put("fertilizerId", it.fertilizerId)
            .put("date", it.date).put("action", it.action).put("dose", it.dose).put("note", it.note)
            .put("photoPath", it.photoPath))
    }
}.toString()

private fun decodeStrings(raw: String): List<String> = try {
    val json = JSONArray(raw)
    (0 until json.length()).map { json.getString(it) }
} catch (_: JSONException) {
    emptyList()
}

private fun encodeStrings(items: List<String>): String = JSONArray(items).toString()

private fun <T> decodeArray(raw: String, transform: (JSONObject) -> T): List<T> = try {
    if (raw.isBlank()) emptyList()
    else {
        val json = JSONArray(raw)
        (0 until json.length()).map { transform(json.getJSONObject(it)) }
    }
} catch (_: JSONException) {
    emptyList()
}

private object GreetingAudio {
    private var focusRequest: AudioFocusRequest? = null
    private var currentPlayer: MediaPlayer? = null

    fun start(context: Context): MediaPlayer? {
        val resource = context.resources.getIdentifier("mastersound", "raw", context.packageName)
        if (resource == 0) return null
        val manager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
            )
            .setOnAudioFocusChangeListener { change ->
                if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                    stop(context, currentPlayer)
                }
            }
            .build()
        focusRequest = request
        if (manager.requestAudioFocus(request) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            focusRequest = null
            return null
        }
        return try {
            MediaPlayer.create(context, resource)?.apply {
                currentPlayer = this
                setOnCompletionListener { stop(context, it) }
                start()
            } ?: run {
                manager.abandonAudioFocusRequest(request)
                focusRequest = null
                null
            }
        } catch (_: IllegalStateException) {
            stop(context, currentPlayer)
            null
        }
    }

    fun stop(context: Context, player: MediaPlayer?) {
        try {
            if (player?.isPlaying == true) player.stop()
            player?.release()
        } catch (_: IllegalStateException) {
        }
        if (player == null || player === currentPlayer) currentPlayer = null
        focusRequest?.let {
            (context.getSystemService(Context.AUDIO_SERVICE) as AudioManager).abandonAudioFocusRequest(it)
            focusRequest = null
        }
    }
}
