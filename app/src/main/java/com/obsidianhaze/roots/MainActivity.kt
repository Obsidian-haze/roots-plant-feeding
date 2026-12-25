package com.obsidianhaze.roots

import android.content.Context
import android.content.pm.ActivityInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.Color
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
import kotlinx.coroutines.flow.map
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
    val fertilizers: List<UserFertilizer>,
    val plans: List<FeedingPlan>,
    val events: List<FeedEvent>,
    val calculations: List<String>
)

private data class NavigationItem(val title: String, val symbol: String)
private val navigationItems = listOf(
    NavigationItem("Сегодня", "⌂"),
    NavigationItem("Растения", "❧"),
    NavigationItem("Карточки", "▤"),
    NavigationItem("Расчёт", "÷"),
    NavigationItem("Ещё", "···")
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
            fertilizers = decodeFertilizers(prefs[KEY_FERTILIZERS].orEmpty()),
            plans = decodePlans(prefs[KEY_PLANS].orEmpty()),
            events = decodeEvents(prefs[KEY_EVENTS].orEmpty()),
            calculations = decodeStrings(prefs[KEY_CALCULATIONS].orEmpty())
        )
    }.collectAsState(initial = UserSettings("", false, true, ThemeChoice.SYSTEM, emptyList(), emptyList(), emptyList(), emptyList(), emptyList()))
    var page by remember { mutableStateOf("Сегодня") }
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
        Surface(Modifier.fillMaxSize(), color = colors.background) {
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
                    AppHeader(page, onOpenSettings = { page = "Ещё"; morePage = "Настройки" })
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        when (page) {
                            "Сегодня" -> TodayScreen(
                                settings, onOpenPlants = { page = "Растения" }, onOpenPlans = { page = "Карточки" },
                                onRecordWater = { plant ->
                                    saveEvents(settings.events + FeedEvent(
                                        System.currentTimeMillis().toString(), plant.id, "", LocalDate.now().toString(),
                                        "Полив чистой водой", "", "Отмечено пользователем"
                                    ))
                                },
                                onCompletePlan = { plan -> completePlan(plan, settings, ::savePlans, ::saveEvents) },
                                onCalculatePlan = { plan ->
                                    calculationPrefill = plan.doseValue to plan.doseUnit
                                    page = "Расчёт"
                                }
                            )
                            "Растения" -> PlantsScreen(
                                settings.plants,
                                onAdd = { showPlantEditor = true },
                                onDelete = { savePlants(settings.plants.filterNot { p -> p.id == it.id }) },
                                onRecordWater = { plant ->
                                    saveEvents(settings.events + FeedEvent(
                                        System.currentTimeMillis().toString(), plant.id, "", LocalDate.now().toString(),
                                        "Полив чистой водой", "", "Отмечено пользователем"
                                    ))
                                }
                            )
                            "Карточки" -> PlansScreen(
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
                                    page = "Расчёт"
                                },
                                onAddPlant = { page = "Растения"; showPlantEditor = true },
                                onOpenProducts = { page = "Ещё"; morePage = "Удобрения" }
                            )
                            "Расчёт" -> CalculatorScreen(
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
                                }
                            )
                        }
                    }
                    NavigationBar(containerColor = colors.surface, tonalElevation = 2.dp) {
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
            if (showPlantEditor) {
                PlantEditorDialog(
                    onDismiss = { showPlantEditor = false },
                    onSave = { plant -> savePlants(settings.plants + plant); showPlantEditor = false }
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
                    onAddPlant = { showPlanEditor = false; page = "Растения"; showPlantEditor = true },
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
                Modifier.size(42.dp).border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = .15f), CircleShape),
                contentAlignment = Alignment.Center
            ) { Text("❧", fontSize = 25.sp, color = MaterialTheme.colorScheme.primary) }
            Column {
                Text("ROOTS", fontSize = 21.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Text("уход без догадок", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (page != "Ещё") {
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
                        Text("Мой сад", fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                        Text("${settings.plants.size} ${plantWord(settings.plants.size)} · ${duePlans.size} активных ${cardWord(duePlans.size)}")
                    }
                    Text("🌱", fontSize = 34.sp)
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Карточки подкормок", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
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
                Text("Мои растения", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                TextButton(onClick = onOpenPlants) { Text("Открыть") }
            }
        }
        if (settings.plants.isEmpty()) {
            item { Text("Сначала добавьте растение — карточки будут привязаны к нему.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            items(settings.plants.take(4), key = { it.id }) { plant ->
                PlantCard(plant, onWater = { onRecordWater(plant) })
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun PlantsScreen(
    plants: List<PlantProfile>,
    onAdd: () -> Unit,
    onDelete: (PlantProfile) -> Unit,
    onRecordWater: (PlantProfile) -> Unit
) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Мои растения", fontSize = 25.sp, fontWeight = FontWeight.Bold)
                    Text("Локальный список вашего сада", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Button(onClick = onAdd, shape = RoundedCornerShape(16.dp)) { Text("+ Добавить") }
            }
        }
        if (plants.isEmpty()) {
            item { EmptyCard("С чего начнём?", "Добавьте растение, чтобы создавать для него планы и вести историю.", "Добавить растение", onAdd) }
        } else {
            items(plants, key = { it.id }) { plant ->
                PlantCard(plant, onWater = { onRecordWater(plant) }, onDelete = { onDelete(plant) })
            }
        }
    }
}

@Composable
private fun PlantCard(plant: PlantProfile, onWater: () -> Unit, onDelete: (() -> Unit)? = null) {
    Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("❧", fontSize = 25.sp, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(end = 12.dp))
                Column(Modifier.weight(1f)) {
                    Text(plant.nickname.ifBlank { plant.species }, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Text(plant.species, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                onDelete?.let { TextButton(onClick = it) { Text("Удалить") } }
            }
            Text("${plant.substrate} · ${plant.stage}", modifier = Modifier.padding(top = 10.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = onWater) { Text("Отметить полив водой") }
        }
    }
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
    onOpenProducts: () -> Unit
) {
    val active = settings.plans.filter { it.active }.sortedBy { it.nextDue }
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
    onDeleteProduct: (UserFertilizer) -> String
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
            SettingsContent(settings, onSound, onTheme, onName, onReset)
        }
    }
}

@Composable
private fun SettingsContent(
    settings: UserSettings,
    onSound: (Boolean) -> Unit,
    onTheme: (ThemeChoice) -> Unit,
    onName: (String) -> Unit,
    onReset: () -> Unit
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
private fun PlantEditorDialog(onDismiss: () -> Unit, onSave: (PlantProfile) -> Unit) {
    var species by remember { mutableStateOf(Plants.all.first().name) }
    var nickname by remember { mutableStateOf("") }
    var substrate by remember { mutableStateOf("Почва") }
    var stage by remember { mutableStateOf("Вегетация") }
    var error by remember { mutableStateOf("") }
    val plant = Plants.all.first { it.name == species }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Новое растение") },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SelectMenu(species, Plants.all.map { it.name }, Modifier.fillMaxWidth(), "Вид растения") {
                    species = it
                    val selected = Plants.all.first { p -> p.name == it }
                    if (stage !in selected.stages) stage = selected.stages.first()
                }
                OutlinedTextField(nickname, { nickname = it }, label = { Text("Имя растения (необязательно)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Субстрат")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Почва", "Кокос").forEach { ChoiceChip(it, substrate == it) { substrate = it } }
                }
                Text("Стадия")
                plant.stages.forEach { ChoiceChip(it, stage == it) { stage = it } }
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (species.isBlank()) error = "Выберите растение."
                else onSave(PlantProfile(System.currentTimeMillis().toString(), species, nickname.trim(), substrate, stage))
            }) { Text("Добавить") }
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
    PlantProfile(item.getString("id"), item.getString("species"), item.optString("nickname"), item.optString("substrate", "Почва"), item.optString("stage", "Вегетация"))
}

private fun encodePlants(items: List<PlantProfile>): String = JSONArray().apply {
    items.forEach { put(JSONObject().put("id", it.id).put("species", it.species).put("nickname", it.nickname).put("substrate", it.substrate).put("stage", it.stage)) }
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
        item.optString("date"), item.optString("action"), item.optString("dose"), item.optString("note")
    )
}

private fun encodeEvents(items: List<FeedEvent>): String = JSONArray().apply {
    items.forEach {
        put(JSONObject().put("id", it.id).put("plantId", it.plantId).put("fertilizerId", it.fertilizerId)
            .put("date", it.date).put("action", it.action).put("dose", it.dose).put("note", it.note))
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
