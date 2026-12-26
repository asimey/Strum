package com.asim.strum

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel

class PlayerViewModel(app: Application) : AndroidViewModel(app) {
    val engine = Engine(app.assets)
    var chord by mutableStateOf(engine.chord); private set
    var quality by mutableStateOf(Quality.MAJOR)
    var recent by mutableStateOf(listOf(engine.chord)); private set
    var pattern by mutableStateOf("Folk"); private set
    var playing by mutableStateOf(false); private set
    var bpm by mutableStateOf(90); private set
    var capo by mutableStateOf(0); private set

    fun select(c: Chord) {
        chord = c; engine.chord = c; engine.tap.set(true)
        if (c !in recent) recent = (recent + c).takeLast(4) // keeps buttons from jumping around
    }
    fun choosePattern(name: String) { pattern = name; engine.pattern = PATTERNS.getValue(name) }
    fun play(on: Boolean) { playing = on; engine.playing = on }
    fun tempo(v: Int) { bpm = v.coerceIn(40, 240); engine.bpm = bpm }
    fun moveCapo(v: Int) { capo = v.coerceIn(0, 12); engine.capo = capo }
    override fun onCleared() = engine.release()
}

class MainActivity : ComponentActivity() {
    private val vm: PlayerViewModel by viewModels()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val colors = darkColorScheme(primary = Color(0xFFD9B26F), background = Color(0xFF17201D),
            surface = Color(0xFF17201D), onBackground = Color(0xFFEDEBE3))
        setContent { MaterialTheme(colorScheme = colors) { Surface(Modifier.fillMaxSize()) { Screen(vm) } } }
    }
    override fun onStop() { super.onStop(); if (!isChangingConfigurations) vm.play(false) }
}

@Composable
private fun Chips(content: @Composable RowScope.() -> Unit) =
    Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp), content = content)

@Composable
private fun Stepper(label: String, minus: () -> Unit, plus: () -> Unit) =
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        OutlinedButton(minus) { Text("−") }
        Text(label)
        OutlinedButton(plus) { Text("+") }
    }

@Composable
private fun Screen(vm: PlayerViewModel) = Column(
    Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
    Arrangement.spacedBy(12.dp),
) {
    Text(vm.chord.name, fontSize = 96.sp)
    if (vm.capo > 0) Text("Sounds as ${vm.chord.concert(vm.capo)}")
    if (!vm.engine.usingSamples) Text("Test tone only. Add guitar samples to assets.", fontSize = 12.sp)
    Chips { vm.recent.forEach { c -> Button({ vm.select(c) }) { Text(c.name) } } }
    Chips { Quality.entries.forEach { q -> FilterChip(vm.quality == q, { vm.quality = q }, { Text(q.suffix.ifEmpty { "major" }) }) } }
    NOTES.indices.chunked(4).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { n ->
                val c = Chord(n, vm.quality)
                FilledTonalButton({ vm.select(c) }, Modifier.weight(1f).height(56.dp), contentPadding = PaddingValues(0.dp)) { Text(c.name) }
            }
        }
    }
    Chips { PATTERNS.keys.forEach { p -> FilterChip(vm.pattern == p, { vm.choosePattern(p) }, { Text(p) }) } }
    Button({ vm.play(!vm.playing) }, Modifier.fillMaxWidth().height(64.dp)) { Text(if (vm.playing) "Stop" else "Play") }
    Stepper("${vm.bpm} BPM", { vm.tempo(vm.bpm - 1) }, { vm.tempo(vm.bpm + 1) })
    Slider(vm.bpm.toFloat(), { vm.tempo(it.toInt()) }, valueRange = 40f..240f)
    Stepper("Capo ${vm.capo}", { vm.moveCapo(vm.capo - 1) }, { vm.moveCapo(vm.capo + 1) })
}
