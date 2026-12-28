package com.example.fitplan

import android.os.Bundle
import com.google.firebase.FirebaseApp
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Ink = Color(0xFF17251F)
private val Muted = Color(0xFF75817A)
private val Green = Color(0xFFB7F36B)
private val GreenDark = Color(0xFF4F762C)
private val Canvas = Color(0xFFF5F7F2)
private val White = Color.White

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val firebaseApp = FirebaseApp.initializeApp(this)
        if (firebaseApp != null && BuildConfig.DEBUG) {
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
        }
        val prefs = getSharedPreferences("fitplan", MODE_PRIVATE)
        setContent { FitPlanApp(prefs) }
    }
}

internal data class Exercise(val name: String, val detail: String, val sets: Int, val reps: String, val rest: Int, val description: String)
internal data class Plan(val title: String, val goal: String, val level: String, val minutes: Int, val prompt: String, val exercises: List<Exercise>)
private enum class Page { HOME, PLAN, WORKOUT, PLANS, STATS }

private fun samplePlan(prompt: String): Plan {
    val lower = prompt.lowercase(Locale.ROOT)
    val legs = lower.contains("nogi") || lower.contains("poślad")
    val cardio = lower.contains("cardio") || lower.contains("kondyc")
    val goal = when { cardio -> "Kondycja"; legs -> "Siła i mięśnie"; else -> "Budowa mięśni" }
    val level = if (lower.contains("średni")) "Średniozaawansowany" else "Początkujący"
    val minutes = Regex("(\\d{2})").find(prompt)?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(15, 60) ?: 30
    val exercises = when {
        cardio -> listOf(
            Exercise("Marsz z wysokim unoszeniem kolan", "Naprzemiennie unoś kolana, pracując ramionami.", 3, "40 s", 30, "Utrzymuj płynny, kontrolowany rytm."),
            Exercise("Przysiad", "Cofnij biodra i zejdź w dół w wygodnym zakresie.", 3, "12", 45, "Kolana prowadź w kierunku palców stóp."),
            Exercise("Pajacyki", "Skacz lekko, rozstawiając nogi i unosząc ręce.", 3, "30 s", 30, "Ląduj miękko i zachowaj swobodne tempo."),
            Exercise("Deska", "Oprzyj się na przedramionach i utrzymaj stabilną pozycję.", 3, "25 s", 45, "Nie opuszczaj bioder i oddychaj spokojnie.")
        )
        legs -> listOf(
            Exercise("Przysiady", "Stopy na szerokość barków. Zejdź biodrami w dół, utrzymując proste plecy.", 3, "12", 60, "Kolana prowadź nad stopami, a ciężar utrzymuj na całej stopie."),
            Exercise("Wykroki naprzemienne", "Zrób krok w przód i obniż biodra.", 3, "10 na stronę", 60, "Tułów utrzymuj wyprostowany."),
            Exercise("Most biodrowy", "Leżąc na plecach, unieś biodra i napnij pośladki.", 3, "15", 45, "Zatrzymaj ruch na chwilę u góry."),
            Exercise("Wspięcia na palce", "Stań stabilnie i unieś pięty.", 3, "15", 45, "Wykonuj ruch spokojnie, bez odbijania.")
        )
        else -> listOf(
            Exercise("Przysiady", "Stopy na szerokość barków. Zejdź biodrami w dół, utrzymując proste plecy.", 3, "12", 60, "Kolana prowadź nad stopami, a ciężar utrzymuj na całej stopie."),
            Exercise("Pompki", "Ustaw dłonie nieco szerzej niż barki i opuszczaj ciało w jednej linii.", 3, "10", 60, "W razie potrzeby oprzyj kolana o podłoże."),
            Exercise("Wiosłowanie hantlami", "Pochyl tułów i przyciągaj łokcie wzdłuż ciała.", 3, "12", 90, "Bez hantli użyj butelek z wodą albo pomiń obciążenie."),
            Exercise("Plank", "Oprzyj się na przedramionach i utrzymaj stabilną pozycję.", 3, "30 s", 45, "Napnij brzuch i oddychaj swobodnie.")
        )
    }
    return Plan(if (cardio) "Szybkie cardio" else if (legs) "Trening nóg i pośladków" else "Trening całego ciała", goal, level, minutes, prompt, exercises)
}

@Composable
private fun FitPlanApp(prefs: android.content.SharedPreferences) {
    val appContext = LocalContext.current.applicationContext
    val coroutineScope = rememberCoroutineScope()
    val planGenerator = remember { GeminiWorkoutPlanGenerator() }
    var page by remember { mutableStateOf(Page.HOME) }
    var prompt by remember { mutableStateOf(prefs.getString("prompt", "30-minutowy trening całego ciała w domu, bez sprzętu") ?: "") }
    var selectedGoal by remember { mutableStateOf("Siła i mięśnie") }
    var selectedLevel by remember { mutableStateOf("Początkujący") }
    var selectedTime by remember { mutableIntStateOf(30) }
    var plan by remember { mutableStateOf(samplePlan(prompt)) }
    var isSaved by remember { mutableStateOf(prefs.getBoolean("saved", true)) }
    var exerciseIndex by remember { mutableIntStateOf(0) }
    var completedSets by remember { mutableStateOf(setOf<Int>()) }
    var timerSeconds by remember { mutableIntStateOf(0) }
    var timerRunning by remember { mutableStateOf(false) }
    var history by remember { mutableStateOf(readHistory(prefs)) }
    var toast by remember { mutableStateOf("") }
    var isGenerating by remember { mutableStateOf(false) }
    var generationError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(timerRunning, timerSeconds) {
        if (timerRunning && timerSeconds > 0) {
            delay(1000)
            timerSeconds -= 1
            if (timerSeconds == 0) { timerRunning = false; toast = "Przerwa zakończona" }
        }
    }

    MaterialTheme(colorScheme = lightColorScheme(primary = GreenDark, onPrimary = Ink, secondary = GreenDark, background = Canvas, surface = White)) {
        Scaffold(containerColor = Canvas, bottomBar = {
            if (page != Page.WORKOUT) BottomNavigationBar(page) { page = it }
        }) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                when (page) {
                    Page.HOME -> HomeScreen(prompt, { prompt = it; generationError = null }, selectedGoal, { selectedGoal = it }, selectedLevel, { selectedLevel = it }, selectedTime, { selectedTime = it }, plan, history, isGenerating, generationError, onPlans = { page = Page.PLANS }, onGenerate = {
                        if (prompt.isNotBlank() && !isGenerating) {
                            isGenerating = true
                            generationError = null
                            coroutineScope.launch {
                                try {
                                    check(FirebaseApp.getApps(appContext).isNotEmpty()) {
                                        "Skonfiguruj Firebase: dodaj app/google-services.json i włącz Firebase AI Logic. Instrukcja jest w README.md."
                                    }
                                    val generated = planGenerator.generate(prompt, selectedGoal, selectedLevel, selectedTime)
                                    plan = generated
                                    isSaved = false
                                    prefs.edit().putString("prompt", prompt).putBoolean("saved", false).apply()
                                    page = Page.PLAN
                                } catch (error: Exception) {
                                    generationError = error.message?.takeIf { it.isNotBlank() }
                                        ?: "Nie udało się połączyć z Gemini. Sprawdź konfigurację Firebase i połączenie z internetem."
                                } finally {
                                    isGenerating = false
                                }
                            }
                        }
                    }, onStartRecent = { page = Page.PLAN })
                    Page.PLAN -> PlanScreen(plan, isSaved, { isSaved = !isSaved; prefs.edit().putBoolean("saved", isSaved).apply(); toast = if (isSaved) "Plan zapisany w Moich planach" else "Plan usunięty z zapisanych" }, onStart = { exerciseIndex = 0; completedSets = emptySet(); page = Page.WORKOUT }, onBack = { page = Page.HOME })
                    Page.WORKOUT -> WorkoutScreen(plan.exercises[exerciseIndex], exerciseIndex, plan.exercises.size, completedSets, onToggleSet = { i -> completedSets = if (i in completedSets) completedSets - i else completedSets + i }, timerSeconds, timerRunning, onTimer = { timerSeconds = plan.exercises[exerciseIndex].rest; timerRunning = true }, onNext = {
                        if (exerciseIndex < plan.exercises.lastIndex) { exerciseIndex++; completedSets = emptySet(); timerRunning = false }
                        else { history = history + System.currentTimeMillis(); saveHistory(prefs, history); timerRunning = false; page = Page.STATS; toast = "Trening ukończony i zapisany" }
                    }, onExit = { timerRunning = false; page = Page.PLAN })
                    Page.PLANS -> PlansScreen(plan, isSaved, history, onOpenPlan = { page = Page.PLAN }, onStart = { exerciseIndex = 0; completedSets = emptySet(); page = Page.WORKOUT })
                    Page.STATS -> StatsScreen(history)
                }
                if (toast.isNotBlank()) {
                    LaunchedEffect(toast) { delay(2200); toast = "" }
                    Surface(Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp), shape = RoundedCornerShape(18.dp), color = Ink, shadowElevation = 6.dp) { Text(toast, Modifier.padding(horizontal = 18.dp, vertical = 12.dp), color = White, fontSize = 13.sp) }
                }
            }
        }
    }
}

@Composable
private fun AppHeader(title: String = "FitPlan", back: (() -> Unit)? = null, right: String = "✦") {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (back != null) Text("‹", Modifier.clickable { back() }.padding(end = 14.dp), fontSize = 32.sp, color = Ink)
        Text("ϟ", color = GreenDark, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text(title, Modifier.padding(start = 7.dp).weight(1f), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Ink)
        Text(right, color = GreenDark, fontSize = 20.sp)
    }
}

@Composable
private fun HomeScreen(prompt: String, onPrompt: (String) -> Unit, goal: String, onGoal: (String) -> Unit, level: String, onLevel: (String) -> Unit, minutes: Int, onMinutes: (Int) -> Unit, plan: Plan, history: List<Long>, isGenerating: Boolean, generationError: String?, onPlans: () -> Unit, onGenerate: () -> Unit, onStartRecent: () -> Unit) {
    LazyColumn(contentPadding = PaddingValues(bottom = 20.dp)) {
        item { AppHeader() }
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Text("ŚRODA, 14 MAJA", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp)
                Text("Cześć! Gotowy na trening?", Modifier.padding(top = 8.dp, bottom = 18.dp), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Ink)
                Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = Ink)) {
                    Column(Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("✦", color = Green, fontSize = 18.sp)
                            Text("  PLANNER AI", color = Green, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                        }
                        Text("Trenuj mądrze z AI", Modifier.padding(top = 8.dp), color = White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        Text("Opisz, jak chcesz trenować, a przygotujemy plan dopasowany do Ciebie.", Modifier.padding(top = 6.dp, bottom = 14.dp), color = Color(0xFFC1CAC4), fontSize = 13.sp, lineHeight = 19.sp)
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(Color(0xFF283630)).padding(12.dp), verticalAlignment = Alignment.Top) {
                            Text("✎", color = Green, modifier = Modifier.padding(end = 8.dp))
                            Box(Modifier.weight(1f)) {
                                if (prompt.isEmpty()) Text("Np. 30-minutowy trening całego ciała w domu, bez sprzętu...", color = Color(0xFF9BA8A0), fontSize = 12.sp, lineHeight = 17.sp)
                                BasicTextField(prompt, { onPrompt(it.take(240)) }, modifier = Modifier.fillMaxWidth().heightIn(min = 70.dp), keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences), textStyle = androidx.compose.ui.text.TextStyle(color = White, fontSize = 13.sp, lineHeight = 18.sp), decorationBox = { inner -> inner() })
                            }
                        }
                        Text("${prompt.length}/240", Modifier.align(Alignment.End).padding(top = 5.dp), color = Color(0xFF9BA8A0), fontSize = 10.sp)
                        Text("CEL TRENINGU", Modifier.padding(top = 13.dp, bottom = 6.dp), color = Color(0xFFB7C1BA), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        ChipRow(listOf("Siła i mięśnie", "Kondycja", "Nogi"), goal, onGoal)
                        Text("POZIOM   ·   CZAS", Modifier.padding(top = 10.dp, bottom = 6.dp), color = Color(0xFFB7C1BA), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        ChipRow(listOf("Początkujący", "Średni"), level, onLevel)
                        ChipRow(listOf(20, 30, 45).map { "$it min" }, "$minutes min", { onMinutes(it.substringBefore(' ').toInt()) })
                        if (generationError != null) {
                            Text(generationError, Modifier.fillMaxWidth().padding(top = 10.dp), color = Color(0xFFFFB4AB), fontSize = 12.sp, lineHeight = 17.sp)
                        }
                        Button(onClick = onGenerate, enabled = prompt.isNotBlank() && !isGenerating, modifier = Modifier.fillMaxWidth().padding(top = 13.dp).height(48.dp), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = Green, contentColor = Ink, disabledContainerColor = Color(0xFF506052))) {
                            if (isGenerating) {
                                CircularProgressIndicator(Modifier.size(18.dp), color = Ink, strokeWidth = 2.dp)
                                Text("  Gemini przygotowuje plan…", fontWeight = FontWeight.Bold)
                            } else {
                                Text("✦   Generuj plan z AI", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 23.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Twoja aktywność", Modifier.weight(1f), color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text("ZOBACZ WIĘCEJ  ›", Modifier.clickable { onPlans() }.padding(4.dp), color = GreenDark, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
        item { RecentCard(plan, history.lastOrNull(), onStartRecent) }
        item {
            Row(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard("${history.size}", "ukończonych treningów", Modifier.weight(1f))
                MetricCard("${history.size * 0.5} h", "czasu treningu", Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ChipRow(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 5.dp)) {
        options.forEach { option ->
            val active = option == selected
            Surface(onClick = { onSelect(option) }, shape = RoundedCornerShape(20.dp), color = if (active) Green else Color(0xFF2A3931)) {
                Text(option, Modifier.padding(horizontal = 10.dp, vertical = 7.dp), color = if (active) Ink else Color(0xFFD4DCD6), fontSize = 11.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
            }
        }
    }
}

@Composable
private fun RecentCard(plan: Plan, date: Long?, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 20.dp).clickable { onClick() }, shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = White)) {
        Column(Modifier.padding(15.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Ostatni trening", Modifier.weight(1f), color = Muted, fontSize = 12.sp)
                Text(date?.let { SimpleDateFormat("dd MMM", Locale("pl")).format(Date(it)).uppercase() } ?: "PLAN DLA CIEBIE", color = GreenDark, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            Text(plan.title, Modifier.padding(top = 6.dp), color = Ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text("${plan.minutes} min  •  ${plan.exercises.size} ćwiczenia", Modifier.padding(top = 4.dp), color = Muted, fontSize = 12.sp)
            Text("Szczegóły  ›", Modifier.align(Alignment.End).padding(top = 7.dp), color = GreenDark, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
        }
    }
}

@Composable
private fun MetricCard(value: String, label: String, modifier: Modifier = Modifier) {
    Card(modifier, shape = RoundedCornerShape(17.dp), colors = CardDefaults.cardColors(containerColor = White)) {
        Column(Modifier.padding(14.dp)) { Text("✓", color = GreenDark); Text(value, Modifier.padding(top = 6.dp), color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold); Text(label, color = Muted, fontSize = 11.sp) }
    }
}

@Composable
private fun PlanScreen(plan: Plan, saved: Boolean, onSave: () -> Unit, onStart: () -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        AppHeader(back = onBack, right = if (saved) "♥" else "♡")
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 14.dp)) {
            item {
                Text("✓  TWÓJ PLAN JEST GOTOWY", Modifier.padding(top = 8.dp), color = GreenDark, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(plan.title, color = Ink, fontSize = 25.sp, fontWeight = FontWeight.Bold); Text("Zaprojektowany specjalnie dla Ciebie", Modifier.padding(top = 4.dp), color = Muted, fontSize = 13.sp) }
                    Surface(onClick = onSave, shape = CircleShape, color = White) { Text(if (saved) "♥" else "♡", Modifier.padding(12.dp), color = GreenDark, fontSize = 20.sp) }
                }
                Card(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 18.dp), shape = RoundedCornerShape(17.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFFEAF1E4))) {
                    Column(Modifier.padding(15.dp)) {
                        Text("PLAN NA PODSTAWIE OPISU", color = GreenDark, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Text(plan.prompt, Modifier.padding(top = 6.dp), color = Ink, fontSize = 13.sp)
                        Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                            Column { Text("CEL", color = Muted, fontSize = 9.sp); Text(plan.goal, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                            Column { Text("POZIOM", color = Muted, fontSize = 9.sp); Text(plan.level, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                            Column { Text("CZAS", color = Muted, fontSize = 9.sp); Text("${plan.minutes} min", color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) { Text("Plan ćwiczeń", Modifier.weight(1f), color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold); Text("${plan.exercises.size} ćwiczenia", color = Muted, fontSize = 12.sp) }
            }
            itemsIndexed(plan.exercises) { index, exercise -> ExercisePlanCard(index, exercise) }
        }
        Button(onClick = onStart, modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp).height(52.dp), shape = RoundedCornerShape(15.dp), colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = White)) { Text("▶   Rozpocznij trening", fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun ExercisePlanCard(index: Int, exercise: Exercise) {
    Card(Modifier.fillMaxWidth().padding(top = 10.dp), shape = RoundedCornerShape(17.dp), colors = CardDefaults.cardColors(containerColor = White)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
            Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFFEAF1E4)) { Text("${index + 1}", Modifier.padding(horizontal = 12.dp, vertical = 10.dp), color = GreenDark, fontWeight = FontWeight.Bold) }
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text(exercise.name, color = Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text("${exercise.sets} serie × ${exercise.reps} powtórzeń", Modifier.padding(top = 4.dp), color = Muted, fontSize = 12.sp)
                Text("◷  Przerwa ${exercise.rest} s", Modifier.padding(top = 7.dp), color = GreenDark, fontSize = 11.sp)
            }
            Text("›", color = Muted, fontSize = 23.sp)
        }
    }
}

@Composable
private fun WorkoutScreen(exercise: Exercise, index: Int, total: Int, checked: Set<Int>, onToggleSet: (Int) -> Unit, timer: Int, running: Boolean, onTimer: () -> Unit, onNext: () -> Unit, onExit: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        AppHeader(back = onExit, right = "⚡")
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Ćwiczenie ${index + 1} z $total", Modifier.weight(1f), color = Muted, fontSize = 13.sp)
            Text("${((index + 1) * 100 / total)}%", color = GreenDark, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
        LinearProgressIndicator(progress = { (index + 1f) / total }, Modifier.fillMaxWidth().padding(top = 8.dp), color = GreenDark, trackColor = Color(0xFFE3E9E1))
        Surface(Modifier.fillMaxWidth().padding(top = 21.dp), shape = RoundedCornerShape(22.dp), color = Color(0xFFE8F0E2)) {
            Column(Modifier.padding(18.dp)) {
                Text("✓  PRAWIDŁOWA POZYCJA", color = GreenDark, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Text("ĆWICZENIE 0${index + 1}", Modifier.padding(top = 17.dp), color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Text(exercise.name, Modifier.padding(top = 5.dp), color = Ink, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                Text(exercise.description, Modifier.padding(top = 9.dp), color = Color(0xFF536057), fontSize = 13.sp, lineHeight = 19.sp)
                Text("${exercise.sets} serie  ·  ${exercise.reps} powtórzeń", Modifier.padding(top = 13.dp), color = GreenDark, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Text("TWOJE SERIE", Modifier.padding(top = 22.dp, bottom = 9.dp), color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        (1..exercise.sets).forEach { setNo ->
            val done = setNo in checked
            Card(Modifier.fillMaxWidth().padding(bottom = 8.dp).clickable { onToggleSet(setNo) }, shape = RoundedCornerShape(15.dp), colors = CardDefaults.cardColors(containerColor = if (done) Color(0xFFE8F0E2) else White)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = CircleShape, color = if (done) Green else Color(0xFFF0F2EF), modifier = Modifier.size(36.dp)) { Box(contentAlignment = Alignment.Center) { Text(if (done) "✓" else "$setNo", color = Ink, fontWeight = FontWeight.Bold) } }
                    Column(Modifier.padding(start = 12.dp).weight(1f)) { Text("Seria $setNo", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 13.sp); Text(if (done) "Wykonana" else "Do wykonania", color = Muted, fontSize = 11.sp) }
                    Text(exercise.reps, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Ink)) {
            Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("CZAS PRZERWY", color = Color(0xFFB7C1BA), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp); Text(if (running || timer > 0) "%02d:%02d".format(timer / 60, timer % 60) else "${exercise.rest} s", Modifier.padding(top = 3.dp), color = White, fontSize = 24.sp, fontWeight = FontWeight.Bold) }
                Button(onClick = onTimer, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Green, contentColor = Ink)) { Text(if (running) "Timer działa" else "◷  Uruchom timer", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
            }
        }
        Button(onClick = onNext, enabled = checked.size == exercise.sets, modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 12.dp).height(50.dp), shape = RoundedCornerShape(15.dp), colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = White, disabledContainerColor = Color(0xFFCBD0CB), disabledContentColor = Color(0xFF6D776F))) { Text(if (checked.size < exercise.sets) "Zaznacz wszystkie serie" else if (index == total - 1) "✓   Zakończ trening" else "Następne ćwiczenie   →", fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun PlansScreen(plan: Plan, saved: Boolean, history: List<Long>, onOpenPlan: () -> Unit, onStart: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        AppHeader()
        LazyColumn(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)) {
            item { Text("Moje plany", color = Ink, fontSize = 26.sp, fontWeight = FontWeight.Bold); Text("Zapisane i ostatnio używane", Modifier.padding(top = 4.dp, bottom = 18.dp), color = Muted, fontSize = 13.sp) }
            if (saved) item {
                Text("ZAPISANY PLAN", color = GreenDark, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Card(Modifier.fillMaxWidth().padding(top = 8.dp), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = White)) {
                    Column(Modifier.padding(16.dp)) { Text("♥  ${plan.title}", color = Ink, fontWeight = FontWeight.Bold, fontSize = 16.sp); Text("${plan.minutes} min  ·  ${plan.exercises.size} ćwiczenia  ·  ${plan.level}", Modifier.padding(top = 5.dp), color = Muted, fontSize = 12.sp); Row(Modifier.fillMaxWidth().padding(top = 13.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) { OutlinedButton(onClick = onOpenPlan, shape = RoundedCornerShape(11.dp)) { Text("Szczegóły") }; Button(onClick = onStart, shape = RoundedCornerShape(11.dp), colors = ButtonDefaults.buttonColors(containerColor = Ink)) { Text("Rozpocznij") } } }
                }
            }
            item { Text("HISTORIA TRENINGÓW", Modifier.padding(top = 23.dp, bottom = 9.dp), color = GreenDark, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp) }
            if (history.isEmpty()) item { EmptyCard("Nie masz jeszcze ukończonych treningów. Zakończ trening, aby zobaczyć go tutaj.") }
            itemsIndexed(history.reversed()) { i, timestamp ->
                Card(Modifier.fillMaxWidth().padding(bottom = 8.dp), shape = RoundedCornerShape(15.dp), colors = CardDefaults.cardColors(containerColor = White)) { Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) { Text("✓", color = GreenDark, fontSize = 20.sp); Column(Modifier.padding(start = 12.dp).weight(1f)) { Text(plan.title, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp); Text(SimpleDateFormat("d MMM yyyy · HH:mm", Locale("pl")).format(Date(timestamp)), color = Muted, fontSize = 11.sp) }; Text("${plan.minutes} min", color = GreenDark, fontSize = 11.sp) } }
            }
        }
    }
}

@Composable
private fun StatsScreen(history: List<Long>) {
    val weekCount = history.count { System.currentTimeMillis() - it < 7L * 24 * 60 * 60 * 1000 }
    Column(Modifier.fillMaxSize()) {
        AppHeader()
        LazyColumn(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)) {
            item { Text("Twoje statystyki", color = Ink, fontSize = 26.sp, fontWeight = FontWeight.Bold); Text("Każdy trening przybliża Cię do celu.", Modifier.padding(top = 4.dp, bottom = 20.dp), color = Muted, fontSize = 13.sp) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricCard("${history.size}", "ukończonych treningów", Modifier.weight(1f))
                    MetricCard("${history.size * 0.5} h", "łączny czas treningów", Modifier.weight(1f))
                }
            }
            item {
                Card(Modifier.fillMaxWidth().padding(top = 12.dp), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Ink)) {
                    Column(Modifier.padding(17.dp)) { Text("TEN TYDZIEŃ", color = Green, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp); Text("$weekCount treningów", Modifier.padding(top = 8.dp), color = White, fontSize = 23.sp, fontWeight = FontWeight.Bold); Text(if (weekCount == 0) "Zacznij od krótkiego treningu." else "Dobra robota, trzymaj regularność!", Modifier.padding(top = 4.dp), color = Color(0xFFC1CAC4), fontSize = 12.sp) }
                }
            }
            item { Text("OSTATNIA AKTYWNOŚĆ", Modifier.padding(top = 23.dp, bottom = 9.dp), color = GreenDark, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp) }
            if (history.isEmpty()) item { EmptyCard("Historia pojawi się po ukończeniu pierwszego treningu.") }
            itemsIndexed(history.reversed().take(10)) { _, timestamp ->
                Card(Modifier.fillMaxWidth().padding(bottom = 8.dp), shape = RoundedCornerShape(15.dp), colors = CardDefaults.cardColors(containerColor = White)) { Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) { Surface(shape = CircleShape, color = Color(0xFFEAF1E4)) { Text("✓", Modifier.padding(9.dp), color = GreenDark) }; Column(Modifier.padding(start = 12.dp)) { Text("Trening ukończony", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 13.sp); Text(SimpleDateFormat("EEEE, d MMMM · HH:mm", Locale("pl")).format(Date(timestamp)), color = Muted, fontSize = 11.sp) } } }
            }
        }
    }
}

@Composable
private fun EmptyCard(text: String) { Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = White)) { Text(text, Modifier.padding(16.dp), color = Muted, fontSize = 13.sp, lineHeight = 19.sp) } }

@Composable
private fun BottomNavigationBar(page: Page, onPage: (Page) -> Unit) {
    NavigationBar(containerColor = White, tonalElevation = 5.dp) {
        val items = listOf(Triple(Page.HOME, "⌂", "Strona główna"), Triple(Page.PLANS, "▤", "Moje plany"), Triple(Page.STATS, "▥", "Statystyki"))
        items.forEach { (target, icon, label) -> NavigationBarItem(selected = page == target, onClick = { onPage(target) }, icon = { Text(icon, fontSize = 20.sp) }, label = { Text(label, fontSize = 10.sp, maxLines = 1) }, colors = NavigationBarItemDefaults.colors(selectedIconColor = GreenDark, selectedTextColor = GreenDark, indicatorColor = Color(0xFFEAF1E4), unselectedIconColor = Muted, unselectedTextColor = Muted)) }
    }
}

private fun readHistory(prefs: android.content.SharedPreferences): List<Long> = try {
    val array = JSONArray(prefs.getString("history", "[]") ?: "[]")
    (0 until array.length()).map { array.getLong(it) }
} catch (_: Exception) { emptyList() }

private fun saveHistory(prefs: android.content.SharedPreferences, history: List<Long>) {
    val array = JSONArray()
    history.forEach(array::put)
    prefs.edit().putString("history", array.toString()).apply()
}
