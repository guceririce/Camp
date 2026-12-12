package de.pr.camp

import android.content.Context
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.UUID

data class ShopItem(
    val id: String,
    val title: String,
    val qty: String,
    val price: Double,
    val bought: Boolean
)

data class SiteProject(
    val id: String,
    val title: String,
    val area: String,
    val status: String, // "Geplant", "In Arbeit", "Erledigt"
    val note: String,
    val items: List<ShopItem>
)

object SiteProjectStore {
    private const val PREFS = "camp_site_projects"
    private const val KEY = "projects_json"

    fun load(context: Context): List<SiteProject> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return defaultProjects()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val iArr = o.optJSONArray("items") ?: JSONArray()
                val items = (0 until iArr.length()).map { j ->
                    val io = iArr.getJSONObject(j)
                    ShopItem(io.getString("id"), io.getString("title"), io.optString("qty", "1x"), io.optDouble("price", 0.0), io.optBoolean("bought", false))
                }
                SiteProject(o.getString("id"), o.getString("title"), o.optString("area", "Allgemein"), o.optString("status", "Geplant"), o.optString("note", ""), items)
            }
        }.getOrElse { defaultProjects() }
    }

    fun save(context: Context, list: List<SiteProject>) {
        val arr = JSONArray()
        list.forEach { p ->
            val iArr = JSONArray()
            p.items.forEach { it ->
                iArr.put(JSONObject().put("id", it.id).put("title", it.title).put("qty", it.qty).put("price", it.price).put("bought", it.bought))
            }
            arr.put(JSONObject().put("id", p.id).put("title", p.title).put("area", p.area).put("status", p.status).put("note", p.note).put("items", iArr))
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit(commit = true) { putString(KEY, arr.toString()) }
    }

    private fun defaultProjects() = listOf(
        SiteProject(
            id = "p1",
            title = "Waschbecken-Platte (1,50 × 0,60 m) fertigstellen",
            area = "Waschbecken",
            status = "In Arbeit",
            note = "Siphon, Zulauf & Wetterschutz prüfen",
            items = listOf(
                ShopItem("s1", "Siphon & Flexschlauch", "1x", 18.50, false),
                ShopItem("s2", "Holzschutzlasur / Silikon", "1x", 14.90, false)
            )
        )
    )
}
@Composable
fun SiteProjectsFullScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var projects by remember { mutableStateOf(SiteProjectStore.load(context)) }
    var showNewDialog by remember { mutableStateOf(false) }
    var addItemForProjectId by remember { mutableStateOf<String?>(null) }

    val blueAccent = Color(0xFF38BDF8)
    val cardBg = Color(0xFF131C2E)
    val borderCol = Color(0xFF1E293B)

    val openSum = projects.sumOf { p -> p.items.filterNot { it.bought }.sumOf { it.price } }
    val openCount = projects.sumOf { p -> p.items.count { !it.bought } }

    fun update(next: List<SiteProject>) {
        projects = next
        SiteProjectStore.save(context, next)
    }

    Column(
        modifier = Modifier.fillMaxSize().background(Color(0xFF0B1220)).safeDrawingPadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = CircleShape, color = Color(0xFF162032), modifier = Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onBack)) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Zurück", tint = Color.White, modifier = Modifier.size(20.dp)) }
                }
                Column {
                    Text("Platz-Projekte & Einkauf", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Color.White)
                    Text(String.format(Locale.GERMANY, "Offen: %d Artikel • %.2f €", openCount, openSum), fontSize = 12.sp, color = blueAccent)
                }
            }
            Button(
                onClick = { showNewDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = blueAccent, contentColor = Color(0xFF0F172A)),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) { Icon(Icons.Rounded.Add, contentDescription = "Neu", modifier = Modifier.size(20.dp)) }
        }

        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            projects.forEach { proj ->
                val statusColor = when (proj.status) { "Erledigt" -> Color(0xFF10B981); "In Arbeit" -> Color(0xFFF59E0B); else -> blueAccent }
                Surface(shape = RoundedCornerShape(18.dp), color = cardBg, border = BorderStroke(1.dp, borderCol), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(proj.area.uppercase(), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = blueAccent)
                                Text(proj.title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Surface(shape = RoundedCornerShape(8.dp), color = statusColor.copy(alpha = 0.20f), modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable {
                                    val nextSt = when (proj.status) { "Geplant" -> "In Arbeit"; "In Arbeit" -> "Erledigt"; else -> "Geplant" }
                                    update(projects.map { if (it.id == proj.id) it.copy(status = nextSt) else it })
                                }) { Text(proj.status, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = statusColor, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) }
                                IconButton(onClick = { update(projects.filterNot { it.id == proj.id }) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Löschen", tint = Color(0xFFFCA5A5), modifier = Modifier.size(17.dp))
                                }
                            }
                        }
                        if (proj.note.isNotBlank()) Text(proj.note, fontSize = 12.sp, color = Color(0xFF94A3B8))
                        proj.items.forEach { item ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFF0F172A)).clickable {
                                    val newItems = proj.items.map { if (it.id == item.id) it.copy(bought = !it.bought) else it }
                                    update(projects.map { if (it.id == proj.id) it.copy(items = newItems) else it })
                                }.padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(if (item.bought) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, contentDescription = null, tint = if (item.bought) Color(0xFF10B981) else Color(0xFF64748B), modifier = Modifier.size(18.dp))
                                    Text("${item.qty} ${item.title}", fontSize = 12.5.sp, color = if (item.bought) Color(0xFF64748B) else Color.White, textDecoration = if (item.bought) TextDecoration.LineThrough else null)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    if (item.price > 0.0) Text(String.format(Locale.GERMANY, "%.2f €", item.price), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = blueAccent)
                                    Icon(Icons.Rounded.Close, contentDescription = "Entfernen", tint = Color(0xFF64748B), modifier = Modifier.size(16.dp).clickable {
                                        val newItems = proj.items.filterNot { it.id == item.id }
                                        update(projects.map { if (it.id == proj.id) it.copy(items = newItems) else it })
                                    })
                                }
                            }
                        }
                        Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFF162032), modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { addItemForProjectId = proj.id }) {
                            Text("+ Material / Einkauf hinzufügen", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = blueAccent, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                        }
                    }
                }
            }
        }

    if (showNewDialog) {
        var title by remember { mutableStateOf("") }; var area by remember { mutableStateOf("Schuppen") }; var note by remember { mutableStateOf("") }
        val areas = listOf("Schuppen", "Wowa", "Vorzelt", "Pavillon", "Waschbecken", "Möbelbox", "Garten / Zaun")
        AlertDialog(
            onDismissRequest = { showNewDialog = false }, containerColor = Color(0xFF0F172A), titleContentColor = Color.White, textContentColor = Color(0xFFCBD5E1),
            title = { Text("Neues Platz-Projekt", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Was muss gemacht werden?") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        areas.forEach { a ->
                            val sel = area == a
                            Surface(shape = RoundedCornerShape(8.dp), color = if (sel) blueAccent.copy(alpha = 0.25f) else Color(0xFF1E293B), modifier = Modifier.clickable { area = a }) {
                                Text(a, fontSize = 11.sp, color = if (sel) blueAccent else Color.White, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                            }
                        }
                    }
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Maße / Notiz (optional)") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = { if (title.isNotBlank()) { update(listOf(SiteProject(UUID.randomUUID().toString(), title.trim(), area, "Geplant", note.trim(), emptyList())) + projects); showNewDialog = false } }, colors = ButtonDefaults.buttonColors(containerColor = blueAccent, contentColor = Color(0xFF0F172A)), shape = RoundedCornerShape(10.dp)) { Icon(Icons.Rounded.Check, contentDescription = "Save", modifier = Modifier.size(20.dp)) }
            },
            dismissButton = { Button(onClick = { showNewDialog = false }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B), contentColor = Color(0xFFCBD5E1)), shape = RoundedCornerShape(10.dp)) { Icon(Icons.Rounded.Close, contentDescription = "Close", modifier = Modifier.size(20.dp)) } }
        )
    }

    addItemForProjectId?.let { pid ->
        var itemTitle by remember { mutableStateOf("") }; var qty by remember { mutableStateOf("1x") }; var priceTxt by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { addItemForProjectId = null }, containerColor = Color(0xFF0F172A), titleContentColor = Color.White, textContentColor = Color(0xFFCBD5E1),
            title = { Text("Material kaufen", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = itemTitle, onValueChange = { itemTitle = it }, label = { Text("Artikel / Material") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = qty, onValueChange = { qty = it }, label = { Text("Menge / Maß") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = priceTxt, onValueChange = { priceTxt = it }, label = { Text("Preis (€)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                }
            },
            confirmButton = {
                Button(onClick = { if (itemTitle.isNotBlank()) { val pr = priceTxt.replace(',', '.').toDoubleOrNull() ?: 0.0; val newItem = ShopItem(UUID.randomUUID().toString(), itemTitle.trim(), qty.ifBlank { "1x" }, pr, false); update(projects.map { if (it.id == pid) it.copy(items = it.items + newItem) else it }); addItemForProjectId = null } }, colors = ButtonDefaults.buttonColors(containerColor = blueAccent, contentColor = Color(0xFF0F172A)), shape = RoundedCornerShape(10.dp)) { Icon(Icons.Rounded.Check, contentDescription = "Save", modifier = Modifier.size(20.dp)) }
            },
            dismissButton = { Button(onClick = { addItemForProjectId = null }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B), contentColor = Color(0xFFCBD5E1)), shape = RoundedCornerShape(10.dp)) { Icon(Icons.Rounded.Close, contentDescription = "Close", modifier = Modifier.size(20.dp)) } }
        )
    }
}
    if (showNewDialog) {
        var title by remember { mutableStateOf("") }; var area by remember { mutableStateOf("Schuppen") }; var note by remember { mutableStateOf("") }; var firstPrice by remember { mutableStateOf("") }
        val areas = listOf("Schuppen", "Wowa", "Vorzelt", "Pavillon", "Waschbecken", "Möbelbox", "Garten / Zaun")
        AlertDialog(
            onDismissRequest = { showNewDialog = false }, containerColor = Color(0xFF0F172A), titleContentColor = Color.White, textContentColor = Color(0xFFCBD5E1),
            title = { Text("Neues Platz-Projekt / Einkauf", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Was wird gebraucht / gemacht?") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        areas.forEach { a ->
                            val sel = area == a
                            Surface(shape = RoundedCornerShape(8.dp), color = if (sel) blueAccent.copy(alpha = 0.25f) else Color(0xFF1E293B), modifier = Modifier.clickable { area = a }) {
                                Text(a, fontSize = 11.sp, color = if (sel) blueAccent else Color.White, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                            }
                        }
                    }
                    OutlinedTextField(value = firstPrice, onValueChange = { firstPrice = it }, label = { Text("Geschätzter Preis in € (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Maße / Notiz (optional)") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank()) {
                        val pr = firstPrice.replace(',', '.').toDoubleOrNull() ?: 0.0
                        val initItems = if (pr > 0.0) listOf(ShopItem(UUID.randomUUID().toString(), title.trim(), "1x", pr, false)) else emptyList()
                        update(listOf(SiteProject(UUID.randomUUID().toString(), title.trim(), area, "Geplant", note.trim(), initItems)) + projects)
                        showNewDialog = false
                    }
                }, colors = ButtonDefaults.buttonColors(containerColor = blueAccent, contentColor = Color(0xFF0F172A)), shape = RoundedCornerShape(10.dp)) { Icon(Icons.Rounded.Check, contentDescription = "Save", modifier = Modifier.size(20.dp)) }
            },
            dismissButton = { Button(onClick = { showNewDialog = false }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B), contentColor = Color(0xFFCBD5E1)), shape = RoundedCornerShape(10.dp)) { Icon(Icons.Rounded.Close, contentDescription = "Close", modifier = Modifier.size(20.dp)) } }
        )
    }

    addItemForProjectId?.let { pid ->
        var itemTitle by remember { mutableStateOf("") }; var qty by remember { mutableStateOf("1x") }; var priceTxt by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { addItemForProjectId = null }, containerColor = Color(0xFF0F172A), titleContentColor = Color.White, textContentColor = Color(0xFFCBD5E1),
            title = { Text("Material & Preis hinzufügen", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = itemTitle, onValueChange = { itemTitle = it }, label = { Text("Artikel / Material") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = qty, onValueChange = { qty = it }, label = { Text("Menge / Maß") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = priceTxt, onValueChange = { priceTxt = it }, label = { Text("Preis (€)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (itemTitle.isNotBlank()) {
                        val pr = priceTxt.replace(',', '.').toDoubleOrNull() ?: 0.0
                        val newItem = ShopItem(UUID.randomUUID().toString(), itemTitle.trim(), qty.ifBlank { "1x" }, pr, false)
                        update(projects.map { if (it.id == pid) it.copy(items = it.items + newItem) else it })
                        addItemForProjectId = null
                    }
                }, colors = ButtonDefaults.buttonColors(containerColor = blueAccent, contentColor = Color(0xFF0F172A)), shape = RoundedCornerShape(10.dp)) { Icon(Icons.Rounded.Check, contentDescription = "Save", modifier = Modifier.size(20.dp)) }
            },
            dismissButton = { Button(onClick = { addItemForProjectId = null }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B), contentColor = Color(0xFFCBD5E1)), shape = RoundedCornerShape(10.dp)) { Icon(Icons.Rounded.Close, contentDescription = "Close", modifier = Modifier.size(20.dp)) } }
        )
    }
}