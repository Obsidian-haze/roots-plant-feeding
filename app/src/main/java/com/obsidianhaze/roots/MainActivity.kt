package com.obsidianhaze.roots

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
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
import org.json.JSONObject
import java.util.Locale

private val Context.rootsStore by preferencesDataStore(name = "roots_settings")
private val KEY_NAME = stringPreferencesKey("name")
private val KEY_SETUP_DONE = booleanPreferencesKey("setup_done")
private val KEY_SOUND = booleanPreferencesKey("greeting_sound")
private val KEY_FERTILIZERS = stringPreferencesKey("fertilizers")
private val KEY_LAST_CALCULATION = stringPreferencesKey("last_calculation")

private data class UserFertilizer(val id: String, val name: String, val producer: String, val dose: String)
private data class UserSettings(val name: String, val setupDone: Boolean, val sound: Boolean, val fertilizers: List<UserFertilizer>, val lastCalculation: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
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
            fertilizers = decodeFertilizers(prefs[KEY_FERTILIZERS].orEmpty()),
            lastCalculation = prefs[KEY_LAST_CALCULATION].orEmpty()
        )
    }.collectAsState(initial = UserSettings("", false, true, emptyList(), ""))
    var page by remember { mutableStateOf("Подбор") }
    var selectedPlant by remember { mutableStateOf(Plants.all.first()) }
    var substrate by remember { mutableStateOf("Почва") }
    var stage by remember { mutableStateOf("Вегетация") }
    var greeting by remember { mutableStateOf(false) }
    var onboardingName by remember { mutableStateOf("") }
    var showOnboarding by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(settings.name, settings.setupDone, playGreeting) {
        if (!settings.setupDone) showOnboarding = true
        else if (playGreeting && settings.name.isNotBlank()) {
            showOnboarding = false
            greeting = true
            delay(2600)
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

    val dark = androidx.compose.foundation.isSystemInDarkTheme()
    val background = if (dark) Color(0xFF17211B) else Color(0xFFF3F0E7)
    val surface = if (dark) Color(0xFF243229) else Color(0xFFE5E9DD)
    val ink = if (dark) Color(0xFFE8EEE5) else Color(0xFF26382C)
    val accent = if (dark) Color(0xFF9AAA79) else Color(0xFF788B60)
    MaterialTheme(
        colorScheme = if (dark) androidx.compose.material3.darkColorScheme(
            primary = accent, background = background, surface = surface, onSurface = ink, onBackground = ink
        ) else androidx.compose.material3.lightColorScheme(
            primary = accent, background = background, surface = surface, onSurface = ink, onBackground = ink
        )
    ) {
        Surface(Modifier.fillMaxSize(), color = background) {
            Box(Modifier.fillMaxSize().padding(18.dp)) {
                when {
                    showOnboarding -> WelcomeSetup(
                        name = onboardingName,
                        onName = { onboardingName = it },
                        onContinue = {
                            scope.launch { context.rootsStore.edit { it[KEY_NAME] = onboardingName.trim(); it[KEY_SETUP_DONE] = true } }
                            showOnboarding = false
                        },
                        onSkip = {
                            scope.launch { context.rootsStore.edit { it[KEY_NAME] = ""; it[KEY_SETUP_DONE] = true } }
                            showOnboarding = false
                        }
                    )
                    greeting -> Greeting(settings.name, onDismiss = { greeting = false }, modifier = Modifier.align(Alignment.Center))
                    else -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Column(Modifier.width(190.dp).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("ROOTS", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = ink)
                                Text("Plant Feeding", color = ink.copy(alpha = .65f))
                                Spacer(Modifier.height(22.dp))
                                listOf("Подбор", "Калькулятор", "Мои удобрения", "Настройки").forEach { item ->
                                    GlassTab(item, selected = page == item, accent = accent, ink = ink, onClick = { page = item })
                                }
                            }
                            Text("Локально на устройстве", color = ink.copy(alpha = .55f), fontSize = 12.sp)
                        }
                        Column(Modifier.weight(1f).fillMaxHeight()) {
                            when (page) {
                                "Подбор" -> PlantPicker(
                                    selectedPlant, { selectedPlant = it }, substrate, { substrate = it }, stage, { stage = it },
                                    surface, accent, ink
                                )
                                "Калькулятор" -> Calculator(settings.lastCalculation) { summary ->
                                    scope.launch { context.rootsStore.edit { it[KEY_LAST_CALCULATION] = summary } }
                                }
                                "Мои удобрения" -> FertilizerLibrary(settings.fertilizers, surface, ink, accent,
                                    onAdd = { item ->
                                        scope.launch {
                                            context.rootsStore.edit { prefs ->
                                                prefs[KEY_FERTILIZERS] = encodeFertilizers(settings.fertilizers + item)
                                            }
                                        }
                                    },
                                    onDelete = { item ->
                                        scope.launch {
                                            context.rootsStore.edit { prefs ->
                                                prefs[KEY_FERTILIZERS] = encodeFertilizers(settings.fertilizers.filterNot { it.id == item.id })
                                            }
                                        }
                                    }
                                )
                                "Настройки" -> SettingsPage(
                                    settings, surface, ink,
                                    onSound = { enabled -> scope.launch { context.rootsStore.edit { it[KEY_SOUND] = enabled } } },
                                    onName = { name -> scope.launch { context.rootsStore.edit { it[KEY_NAME] = name } } },
                                    onReset = { showResetConfirm = true }
                                )
                            }
                        }
                    }
                }
                if (showResetConfirm) {
                    ResetDialog(
                        onCancel = { showResetConfirm = false },
                        onConfirm = {
                            scope.launch { context.rootsStore.edit { it.clear() } }
                            showResetConfirm = false
                            showOnboarding = true
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun WelcomeSetup(name: String, onName: (String) -> Unit, onContinue: () -> Unit, onSkip: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(Modifier.width(500.dp), verticalArrangement = Arrangement.Center) {
            Text("Добро пожаловать в ROOTS", fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text("Локальный помощник по уходу за растениями.", modifier = Modifier.padding(top = 8.dp, bottom = 18.dp))
            OutlinedTextField(name, onName, label = { Text("Как к вам обращаться?") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 12.dp)) {
                Button(onClick = onContinue) { Text("Продолжить") }
                TextButton(onClick = onSkip) { Text("Пропустить") }
            }
        }
    }
}

@Composable
private fun Greeting(name: String, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    val alpha by animateFloatAsState(if (visible) 1f else 0f, label = "greeting")
    Column(modifier.alpha(alpha), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("ROOTS", fontSize = 48.sp, fontWeight = FontWeight.Bold)
        Text("❧", fontSize = 42.sp, color = MaterialTheme.colorScheme.primary)
        Text(if (name.isBlank()) "Рады видеть тебя" else "С возвращением, $name", fontSize = 22.sp)
        TextButton(onClick = onDismiss) { Text("Открыть приложение") }
    }
}

@Composable
private fun GlassTab(label: String, selected: Boolean, accent: Color, ink: Color, onClick: () -> Unit) {
    val color = if (selected) accent.copy(alpha = .28f) else ink.copy(alpha = .05f)
    Surface(
        onClick = onClick,
        color = color,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).border(1.dp, ink.copy(alpha = .12f), RoundedCornerShape(18.dp))
    ) {
        Text(label, Modifier.padding(horizontal = 14.dp, vertical = 11.dp), color = ink, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
private fun PlantPicker(
    plant: Plant, onPlant: (Plant) -> Unit, substrate: String, onSubstrate: (String) -> Unit,
    stage: String, onStage: (String) -> Unit, surface: Color, accent: Color, ink: Color
) {
    var query by remember { mutableStateOf("") }
    var selectedTab by remember { mutableStateOf("Что делать сейчас?") }
    var selectedAction by remember { mutableStateOf("Проверить влажность") }
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1.05f).fillMaxHeight()) {
            Text("Подбор питания", fontSize = 24.sp, fontWeight = FontWeight.Bold)
            OutlinedTextField(query, { query = it }, label = { Text("Найти растение") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                items(Plants.all.filter { it.name.contains(query, ignoreCase = true) }) { item ->
                    TextButton(onClick = {
                        onPlant(item)
                        if (stage !in item.stages) onStage(item.stages.first())
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (item == plant) "●  ${item.name}" else item.name, color = if (item == plant) accent else ink)
                    }
                }
            }
        }
        Column(Modifier.weight(1.45f).fillMaxHeight()) {
            Text(plant.name, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text(plant.notes, modifier = Modifier.padding(top = 5.dp, bottom = 12.dp), color = ink.copy(alpha = .72f))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Почва", "Кокос").forEach { ChoiceChip(it, substrate == it, accent, onClick = { onSubstrate(it) }) }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                plant.stages.forEach { ChoiceChip(it, stage == it, accent, onClick = { onStage(it) }) }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Что делать сейчас?", "Почему ROOTS?").forEach { ChoiceChip(it, selectedTab == it, accent, onClick = { selectedTab = it }) }
            }
            Card(Modifier.fillMaxWidth().weight(1f).padding(top = 8.dp), colors = CardDefaults.cardColors(containerColor = surface)) {
                Column(Modifier.padding(16.dp)) {
                    if (selectedTab == "Что делать сейчас?") {
                        Text("Данных недостаточно, чтобы назначить подкормку автоматически.", fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf("Проверить влажность", "Чистая вода", "Подкормка", "Пропустить").forEach {
                                ChoiceChip(it, selectedAction == it, accent, onClick = { selectedAction = it })
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            when (selectedAction) {
                                "Чистая вода" -> "Поливайте водой только если растению действительно нужен полив. Чистая вода не обязательна после каждой подкормки."
                                "Подкормка" -> "Рассматривайте подкормку только если этикетка разрешает её для этого растения, субстрата и стадии, а растение не испытывает стресс. Дозу не увеличивайте."
                                "Пропустить" -> "При сомнениях отложите подкормку и оцените влажность, состояние растения и инструкцию удобрения перед следующим поливом."
                                else -> "Проверьте влажность перед поливом. Не вносите удобрение в сухой субстрат; если он влажный, не поливайте автоматически."
                            }
                        )
                        Text("Для ROOTS нет проверенной рецептуры для этой комбинации. Следуйте маркировке конкретного продукта.", color = accent, fontWeight = FontWeight.SemiBold)
                    } else {
                        Text("Основание рекомендации", fontWeight = FontWeight.Bold)
                        Text("В локальной базе пока нет проверенных рецептур и источников для этой комбинации растения, субстрата и стадии. Приложение не придумывает концентрации. Следуйте этикетке конкретного продукта.")
                    }
                }
            }
        }
    }
}

@Composable
private fun ChoiceChip(label: String, selected: Boolean, accent: Color, onClick: () -> Unit) {
    Surface(
        onClick = onClick, shape = RoundedCornerShape(20.dp),
        color = if (selected) accent.copy(alpha = .28f) else MaterialTheme.colorScheme.surface.copy(alpha = .55f),
        modifier = Modifier.border(1.dp, accent.copy(alpha = .22f), RoundedCornerShape(20.dp))
    ) {
        Text(label, Modifier.padding(horizontal = 12.dp, vertical = 8.dp), fontSize = 13.sp)
    }
}

@Composable
private fun Calculator(lastCalculation: String, onSave: (String) -> Unit) {
    var dose by remember { mutableStateOf("") }
    var liters by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf(DoseUnit.MILLILITER_PER_LITER) }
    var error by remember { mutableStateOf("") }
    var result by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(start = 4.dp)) {
        Text("Калькулятор дозировки", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text("Введите дозу с упаковки. Плотность жидкого продукта не предполагается.", modifier = Modifier.padding(top = 4.dp, bottom = 12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(dose, { dose = it; error = "" }, label = { Text("Дозировка") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.width(170.dp))
            Column {
                DoseUnit.values().toList().chunked(3).forEach { group ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        group.forEach { value -> ChoiceChip(value.label, unit == value, MaterialTheme.colorScheme.primary, onClick = { unit = value }) }
                    }
                }
            }
            OutlinedTextField(liters, { liters = it; error = "" }, label = { Text("Вода, л") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.width(150.dp))
            Button(onClick = {
                val parsedDose = dose.replace(',', '.').toDoubleOrNull()
                val parsedLiters = liters.replace(',', '.').toDoubleOrNull()
                if (parsedDose == null || parsedLiters == null) error = "Введите дозировку и объём воды."
                else try {
                    val calculated = FertilizerMath.calculate(parsedDose, unit, parsedLiters)
                    result = String.format(Locale.getDefault(), "%.4f %s", calculated.amount, calculated.unit)
                    error = ""
                    onSave("Последний расчёт: $dose ${unit.label} · $liters л → $result")
                } catch (exception: IllegalArgumentException) {
                    error = exception.message.orEmpty()
                }
            }) { Text("Рассчитать") }
        }
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 10.dp))
        if (result.isNotBlank()) Text("Результат: $result", fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp))
        if (lastCalculation.isNotBlank()) Text(lastCalculation, modifier = Modifier.padding(top = 12.dp))
        Text("Пересчёт единиц не подтверждает безопасность смеси и не заменяет инструкцию производителя.", modifier = Modifier.padding(top = 12.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = .7f))
    }
}

@Composable
private fun FertilizerLibrary(
    fertilizers: List<UserFertilizer>, surface: Color, ink: Color, accent: Color,
    onAdd: (UserFertilizer) -> Unit, onDelete: (UserFertilizer) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var producer by remember { mutableStateOf("") }
    var dose by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize()) {
        Text("Мои удобрения", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text("Добавляйте данные с этикетки; расчёт не подтверждает пригодность или безопасность продукта.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
            OutlinedTextField(name, { name = it }, label = { Text("Название") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(producer, { producer = it }, label = { Text("Производитель") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(dose, { dose = it }, label = { Text("Доза с упаковки") }, singleLine = true, modifier = Modifier.weight(1f))
            Button(onClick = {
                if (name.isBlank()) message = "Укажите название продукта."
                else {
                    onAdd(UserFertilizer(System.currentTimeMillis().toString(), name.trim(), producer.trim(), dose.trim()))
                    name = ""; producer = ""; dose = ""; message = "Сохранено локально."
                }
            }) { Text("Добавить") }
        }
        if (message.isNotBlank()) Text(message, color = accent)
        if (fertilizers.isEmpty()) Text("Пока нет сохранённых продуктов.", modifier = Modifier.padding(top = 12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(fertilizers, key = { it.id }) { product ->
                Card(colors = CardDefaults.cardColors(containerColor = surface), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(product.name, color = ink, fontWeight = FontWeight.SemiBold)
                            Text(listOf(product.producer, product.dose.takeIf { it.isNotBlank() }?.let { "Доза: $it" }).filterNotNull().filter { it.isNotBlank() }.joinToString(" · "), color = ink.copy(alpha = .7f))
                        }
                        TextButton(onClick = { onDelete(product) }) { Text("Удалить") }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsPage(
    settings: UserSettings, surface: Color, ink: Color, onSound: (Boolean) -> Unit,
    onName: (String) -> Unit, onReset: () -> Unit
) {
    var name by remember(settings.name) { mutableStateOf(settings.name) }
    Column(Modifier.fillMaxSize().padding(4.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Настройки", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Card(colors = CardDefaults.cardColors(containerColor = surface)) {
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Звук приветствия", Modifier.weight(1f), color = ink)
                Switch(checked = settings.sound, onCheckedChange = onSound)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(name, { name = it }, label = { Text("Имя пользователя") }, singleLine = true, modifier = Modifier.width(360.dp))
            Button(onClick = { onName(name.trim()) }) { Text("Сохранить имя") }
        }
        Text("Версия 1.0 · Тема следует настройке Android")
        Text("О приложении: ROOTS — автономный помощник по расчёту дозировок. Рецептуры не подменяются догадками.")
        Text("Создатель: Obsidian.Haze", color = ink.copy(alpha = .62f), fontSize = 13.sp)
        TextButton(onClick = onReset) { Text("Сбросить локальные данные") }
    }
}

@Composable
private fun ResetDialog(onCancel: () -> Unit, onConfirm: () -> Unit) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Сбросить данные?") },
        text = { Text("Будут удалены имя, список удобрений и сохранённый расчёт на этом устройстве.") },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Сбросить") } },
        dismissButton = { TextButton(onClick = onCancel) { Text("Отмена") } }
    )
}

private fun decodeFertilizers(raw: String): List<UserFertilizer> = try {
    val json = JSONArray(raw)
    (0 until json.length()).map { index ->
        val item = json.getJSONObject(index)
        UserFertilizer(item.getString("id"), item.getString("name"), item.optString("producer"), item.optString("dose"))
    }
} catch (_: org.json.JSONException) {
    emptyList()
}

private fun encodeFertilizers(items: List<UserFertilizer>): String = JSONArray().apply {
    items.forEach { item ->
        put(JSONObject().put("id", item.id).put("name", item.name).put("producer", item.producer).put("dose", item.dose))
    }
}.toString()

private object GreetingAudio {
    private var focusRequest: AudioFocusRequest? = null
    private var currentPlayer: MediaPlayer? = null

    fun start(context: Context): MediaPlayer? {
        val audioResource = context.resources.getIdentifier("mastersound", "raw", context.packageName)
        if (audioResource == 0) return null
        val manager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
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
            val player = MediaPlayer.create(context, audioResource)
            if (player == null) {
                manager.abandonAudioFocusRequest(request)
                focusRequest = null
                null
            } else {
                currentPlayer = player
                player.setOnCompletionListener { stop(context, it) }
                player.start()
                player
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
        if (player == null || currentPlayer === player) currentPlayer = null
        val request = focusRequest
        if (request != null) {
            (context.getSystemService(Context.AUDIO_SERVICE) as AudioManager).abandonAudioFocusRequest(request)
            focusRequest = null
        }
    }
}
