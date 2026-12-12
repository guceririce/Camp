package de.pr.camp
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LogDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var eintraege by remember { mutableStateOf(AppLog.all(context)) }
    val format = remember { SimpleDateFormat("dd.MM. HH:mm:ss", Locale.GERMANY) }

    AlertDialog(
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(0.96f),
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
        dismissButton = { Spacer(Modifier.width(8.dp));
            if (eintraege.isNotEmpty()) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF64748B).copy(alpha = 0.16f),
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .clickable {
                            AppLog.clear(context)
                            eintraege = emptyList()
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Leeren",
                            tint = Color(0xFF94A3B8),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Surface(
                shape = CircleShape,
                color = Color(0xFFF87171).copy(alpha = 0.16f),
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onDismiss)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Schließen",
                        tint = Color(0xFFF87171),
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    )
}
