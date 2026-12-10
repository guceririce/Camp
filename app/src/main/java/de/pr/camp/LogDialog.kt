package de.pr.camp

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LogDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var eintraege by remember { mutableStateOf(AppLog.all(context)) }
    val format = remember { SimpleDateFormat("dd.MM. HH:mm:ss", Locale.GERMANY) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Protokoll") },
        text = {
            if (eintraege.isEmpty()) {
                Text("Noch keine Einträge.")
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                    items(eintraege) { e ->
                        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                            Text(
                                text = "${format.format(Date(e.timeMillis))} • ${e.source}",
                                fontSize = 11.sp,
                                color = Color(0xFF94A3B8)
                            )
                            Text(
                                text = e.message,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (e.ok) Color.Unspecified else Color(0xFFF87171)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Schließen") }
        },
        dismissButton = {
            TextButton(onClick = {
                AppLog.clear(context)
                eintraege = emptyList()
            }) { Text("Leeren") }
        }
    )
}
