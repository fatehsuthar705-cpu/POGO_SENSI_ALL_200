package com.pogo.sensiall200

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject

private val Black = Color(0xFF090909)
private val Panel = Color(0xFF1B1B1B)
private val Orange = Color(0xFFFF7900)
private val White = Color(0xFFF5F5F5)
private val Grey = Color(0xFFBDBDBD)

private data class Sensitivity(val label: String, val value: Int, val unit: String = "")
private data class Preset(val name: String, val brand: String, val model: String, val ram: String, val values: List<Sensitivity>)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { PogoApp() }
    }
}

private fun startingValues(ram: String): List<Sensitivity> {
    val tier = ram.substringBefore(" ").toIntOrNull() ?: 4
    val general = when {
        tier <= 3 -> 180
        tier <= 6 -> 190
        else -> 195
    }
    return listOf(
        Sensitivity("हेडशॉट प्रोफाइल", general),
        Sensitivity("वन टैप प्रोफाइल", (general - 5).coerceAtLeast(160)),
        Sensitivity("जनरल", general),
        Sensitivity("रेड डॉट", general - 5),
        Sensitivity("2X स्कोप", general - 10),
        Sensitivity("4X स्कोप", general - 20),
        Sensitivity("स्नाइपर स्कोप", if (tier <= 3) 85 else 95),
        Sensitivity("DPI सुझाव", when { tier <= 3 -> 400; tier <= 6 -> 420; else -> 440 }, "DPI"),
        Sensitivity("फायर बटन साइज", 48, "%")
    )
}

private fun readPresets(context: Context): MutableList<Preset> {
    val raw = context.getSharedPreferences("pogo_store", Context.MODE_PRIVATE)
        .getString("presets", "[]") ?: "[]"
    return try {
        val arr = JSONArray(raw)
        MutableList(arr.length()) { i ->
            val obj = arr.getJSONObject(i)
            val vals = obj.getJSONArray("values")
            val list = MutableList(vals.length()) { j ->
                val v = vals.getJSONObject(j)
                Sensitivity(v.getString("label"), v.getInt("value"), v.optString("unit", ""))
            }
            Preset(obj.getString("name"), obj.getString("brand"), obj.getString("model"), obj.getString("ram"), list)
        }
    } catch (_: Exception) { mutableListOf() }
}

private fun writePresets(context: Context, presets: List<Preset>) {
    val arr = JSONArray()
    presets.forEach { p ->
        val obj = JSONObject()
        obj.put("name", p.name); obj.put("brand", p.brand); obj.put("model", p.model); obj.put("ram", p.ram)
        val vals = JSONArray()
        p.values.forEach { v ->
            vals.put(JSONObject().put("label", v.label).put("value", v.value).put("unit", v.unit))
        }
        obj.put("values", vals); arr.put(obj)
    }
    context.getSharedPreferences("pogo_store", Context.MODE_PRIVATE)
        .edit().putString("presets", arr.toString()).apply()
}

private fun deviceDetails(context: Context): Pair<String, String> {
    val model = "${Build.MANUFACTURER} ${Build.MODEL}".trim()
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val info = ActivityManager.MemoryInfo()
    am.getMemoryInfo(info)
    val ramGb = (info.totalMem / (1024.0 * 1024.0 * 1024.0)).toInt().coerceAtLeast(2)
    return model to "${ramGb} GB (अनुमानित)"
}

@Composable
fun PogoApp() {
    val context = LocalContext.current
    val brands = listOf("OPPO", "Vivo", "Realme", "Redmi", "Xiaomi", "Samsung", "OnePlus", "POCO",
        "Motorola", "Infinix", "Tecno", "iQOO", "Nothing", "ASUS", "Google", "अन्य")
    val rams = listOf("2 GB", "3 GB", "4 GB", "6 GB", "8 GB", "12 GB", "16 GB")
    val detected = remember { deviceDetails(context) }
    var started by remember { mutableStateOf(false) }
    var brand by remember { mutableStateOf(brands.first()) }
    var model by remember { mutableStateOf(detected.first) }
    var ram by remember { mutableStateOf(rams.firstOrNull { it.substringBefore(" ").toIntOrNull() == detected.second.substringBefore(" ").toIntOrNull() } ?: "4 GB") }
    var values by remember { mutableStateOf(startingValues(ram)) }
    var presets by remember { mutableStateOf(readPresets(context)) }
    var showSave by remember { mutableStateOf(false) }
    var presetName by remember { mutableStateOf("मेरा प्रीसेट") }
    var renameIndex by remember { mutableStateOf<Int?>(null) }
    var renameText by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var tab by remember { mutableStateOf("सेटिंग") }

    fun refreshValues() { values = startingValues(ram) }
    fun saveList() { writePresets(context, presets) }
    fun copyText(text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("POGO SENSI", text))
        message = "कॉपी हो गया"
    }
    fun copyAll() {
        copyText(values.joinToString("\n") { "${it.label}: ${it.value}${it.unit}" })
    }

    MaterialTheme(colorScheme = darkColorScheme(primary = Orange, background = Black, surface = Panel,
        onPrimary = Black, onBackground = White, onSurface = White)) {
        Surface(Modifier.fillMaxSize(), color = Black) {
            if (!started) {
                Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("POGO", color = Orange, fontSize = 46.sp, fontWeight = FontWeight.Black)
                    Text("SENSI ALL 200", color = White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    Text("FREE FIRE • HIGH SENSITIVITY", color = Grey, fontSize = 12.sp)
                    Spacer(Modifier.height(30.dp))
                    Button(onClick = { started = true }, colors = ButtonDefaults.buttonColors(containerColor = Orange)) {
                        Text("START", color = Black, fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    Column(Modifier.fillMaxWidth().background(Panel).padding(16.dp)) {
                        Text("POGO SENSI ALL 200", color = Orange, fontSize = 22.sp, fontWeight = FontWeight.Black)
                        Text("आपके फोन के लिए शुरुआती हाई सेटिंग", color = Grey, fontSize = 12.sp)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("सेटिंग", "सेव प्रीसेट", "मदद").forEach { t ->
                                FilterChip(selected = tab == t, onClick = { tab = t }, label = { Text(t) })
                            }
                        }
                    }
                    when (tab) {
                        "सेटिंग" -> LazyColumn(Modifier.weight(1f).padding(horizontal = 16.dp),
                            contentPadding = PaddingValues(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            item {
                                SectionTitle("फोन की जानकारी")
                                Text("पहचाना गया फोन: ${detected.first}", color = Grey, fontSize = 12.sp)
                                Text("RAM जानकारी: ${detected.second}", color = Grey, fontSize = 12.sp)
                            }
                            item {
                                Text("ब्रांड चुनें", color = White, fontWeight = FontWeight.Bold)
                                var expanded by remember { mutableStateOf(false) }
                                Box {
                                    OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) { Text(brand) }
                                    DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
                                        brands.forEach { b -> DropdownMenuItem(text = { Text(b) }, onClick = { brand = b; expanded = false }) }
                                    }
                                }
                            }
                            item {
                                Text("फोन मॉडल", color = White, fontWeight = FontWeight.Bold)
                                OutlinedTextField(value = model, onValueChange = { model = it },
                                    modifier = Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("फोन मॉडल लिखें") })
                            }
                            item {
                                Text("RAM चुनें", color = White, fontWeight = FontWeight.Bold)
                                var expanded by remember { mutableStateOf(false) }
                                Box {
                                    OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) { Text(ram) }
                                    DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
                                        rams.forEach { r -> DropdownMenuItem(text = { Text(r) }, onClick = { ram = r; expanded = false; refreshValues() }) }
                                    }
                                }
                            }
                            item { SectionTitle("हाई सेंसिटिविटी") }
                            items(values) { item ->
                                Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(12.dp)) {
                                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(item.label, color = White, fontWeight = FontWeight.SemiBold)
                                            Text("${item.value}${item.unit}", color = Orange, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                                        }
                                        OutlinedButton(onClick = { copyText("${item.label}: ${item.value}${item.unit}") }) { Text("कॉपी") }
                                    }
                                }
                            }
                            item {
                                Button(onClick = { copyAll() }, modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(containerColor = Orange)) {
                                    Text("सभी सेटिंग कॉपी करें", color = Black, fontWeight = FontWeight.Bold)
                                }
                                Text("ये शुरुआती सुझाव हैं, हर फोन पर एक जैसे परिणाम की गारंटी नहीं। गेम की ट्रेनिंग में जाँचकर थोड़ा बदलाव करें।",
                                    color = Grey, fontSize = 11.sp)
                            }
                        }
                        "सेव प्रीसेट" -> Column(Modifier.weight(1f).padding(16.dp)) {
                            Button(onClick = { presetName = "${brand} ${model}".trim(); showSave = true },
                                modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Orange)) {
                                Text("वर्तमान सेटिंग सेव करें", color = Black)
                            }
                            Spacer(Modifier.height(12.dp))
                            if (presets.isEmpty()) Text("अभी कोई सेव प्रीसेट नहीं है।", color = Grey)
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(presets.size) { index ->
                                    val p = presets[index]
                                    Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
                                        Column(Modifier.fillMaxWidth().padding(12.dp)) {
                                            Text(p.name, color = Orange, fontWeight = FontWeight.Bold)
                                            Text("${p.brand} • ${p.model} • ${p.ram}", color = Grey, fontSize = 11.sp)
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                TextButton(onClick = { brand = p.brand; model = p.model; ram = p.ram; values = p.values; tab = "सेटिंग" }) { Text("खोलें") }
                                                TextButton(onClick = { copyText(p.values.joinToString("\n") { "${it.label}: ${it.value}${it.unit}" }) }) { Text("कॉपी") }
                                                TextButton(onClick = { renameIndex = index; renameText = p.name }) { Text("नाम बदलें") }
                                                TextButton(onClick = { presets = presets.toMutableList().also { it.removeAt(index) }; saveList() }) { Text("डिलीट") }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        else -> Column(Modifier.weight(1f).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SectionTitle("HELP NUMBER")
                            Text("WhatsApp पर सहायता के लिए संपर्क करें।", color = Grey)
                            Button(onClick = {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/917877463915"))
                                context.startActivity(intent)
                            }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Orange)) {
                                Text("WhatsApp खोलें", color = Black, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    if (message.isNotBlank()) {
                        Text(message, color = Orange, modifier = Modifier.padding(8.dp))
                        LaunchedEffect(message) { kotlinx.coroutines.delay(1800); message = "" }
                    }
                }
            }
        }
        if (showSave) {
            AlertDialog(onDismissRequest = { showSave = false }, title = { Text("प्रीसेट का नाम") },
                text = { OutlinedTextField(value = presetName, onValueChange = { presetName = it }, singleLine = true) },
                confirmButton = { TextButton(onClick = {
                    if (presetName.isNotBlank()) {
                        presets = presets.toMutableList().also { it.add(Preset(presetName.trim(), brand, model, ram, values.toList())) }
                        saveList()
                    }
                    showSave = false
                }) { Text("सेव करें") } },
                dismissButton = { TextButton(onClick = { showSave = false }) { Text("रद्द") } })
        }
        renameIndex?.let { idx ->
            AlertDialog(onDismissRequest = { renameIndex = null }, title = { Text("प्रीसेट का नाम बदलें") },
                text = { OutlinedTextField(value = renameText, onValueChange = { renameText = it }, singleLine = true) },
                confirmButton = { TextButton(onClick = {
                    if (renameText.isNotBlank() && idx in presets.indices) {
                        presets = presets.toMutableList().also { it[idx] = it[idx].copy(name = renameText.trim()) }
                        saveList()
                    }
                    renameIndex = null
                }) { Text("सेव") } },
                dismissButton = { TextButton(onClick = { renameIndex = null }) { Text("रद्द") } })
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, color = Orange, fontSize = 18.sp, fontWeight = FontWeight.Bold)
}
