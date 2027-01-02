package ye.network.debts

import android.app.DatePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
internal fun StoredCardsScreen(
    cards: List<StoredCard>,
    categories: List<CardCategory>,
    customers: List<Customer>,
    onImport: (CardCategory, String) -> Unit,
    onShare: (String) -> Unit,
    onSend: (Long, List<Long>, Double, String, Long) -> Unit
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val panel = MaterialTheme.colorScheme.surface
    var categoryId by remember(categories) { mutableLongStateOf(categories.firstOrNull()?.id ?: 0L) }
    var categoryMenu by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf("AVAILABLE") }
    var selectedIds by remember { mutableStateOf(setOf<Long>()) }
    var showImport by remember { mutableStateOf(false) }
    var showSend by remember { mutableStateOf(false) }
    val category = categories.find { it.id == categoryId }
    val categoryCards = cards.filter { it.categoryId == categoryId }
    val available = categoryCards.count { it.status == "AVAILABLE" }
    val sent = categoryCards.count { it.status == "SENT" }
    val shown = categoryCards.filter {
        filter == "ALL" || (filter == "AVAILABLE" && it.status == "AVAILABLE") || (filter == "SENT" && it.status == "SENT")
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("إدارة الكروت المحفوظة", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text("أضف أرقام الكروت مرة واحدة، ثم اختر الكروت المتاحة لإرسالها إلى العميل. يتغير وضع كل كرت تلقائياً بعد الإرسال.", color = muted, fontSize = 12.sp)
        Box {
            OutlinedButton(onClick = { categoryMenu = true }, modifier = Modifier.fillMaxWidth()) {
                Text(category?.name ?: "اختر فئة الكرت")
            }
            DropdownMenu(expanded = categoryMenu, onDismissRequest = { categoryMenu = false }) {
                categories.forEach { item ->
                    DropdownMenuItem(text = { Text(item.name + " • " + storedCardMoney(item.price)) }, onClick = {
                        categoryId = item.id
                        selectedIds = emptySet()
                        categoryMenu = false
                    })
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Card(Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = panel)) {
                Column(Modifier.padding(12.dp)) {
                    Text("متاح", color = muted, fontSize = 12.sp)
                    Text(available.toString(), color = Color(0xFF20B9B0), fontSize = 21.sp, fontWeight = FontWeight.Bold)
                }
            }
            Card(Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = panel)) {
                Column(Modifier.padding(12.dp)) {
                    Text("تم إرساله", color = muted, fontSize = 12.sp)
                    Text(sent.toString(), fontSize = 21.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            OutlinedButton(onClick = { showImport = true }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.Add, null)
                Spacer(Modifier.width(5.dp))
                Text("إضافة كروت")
            }
            Button(onClick = { showSend = true }, enabled = selectedIds.isNotEmpty(), modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.Send, null)
                Spacer(Modifier.width(5.dp))
                Text("إرسال المحدد (${selectedIds.size})")
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("AVAILABLE" to "المتاحة", "SENT" to "المرسلة", "ALL" to "الكل").forEach { (key, label) ->
                val active = filter == key
                if (active) Button(onClick = { filter = key }, modifier = Modifier.weight(1f), contentPadding = ButtonDefaults.ContentPadding) {
                    Text(label, fontSize = 11.sp)
                } else OutlinedButton(onClick = { filter = key }, modifier = Modifier.weight(1f), contentPadding = ButtonDefaults.ContentPadding) {
                    Text(label, fontSize = 11.sp)
                }
            }
        }
        if (category == null) {
            Text("أضف فئة كرت أولاً من شاشة الفئات.", color = muted)
        } else if (shown.isEmpty()) {
            Text(if (filter == "AVAILABLE") "لا توجد كروت متاحة في هذه الفئة. أضف أرقام الكروت من زر إضافة كروت." else "لا توجد كروت في هذا العرض.", color = muted)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(shown, key = { it.id }) { card ->
                    Card(colors = CardDefaults.cardColors(containerColor = panel), modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (card.status == "AVAILABLE") {
                                Checkbox(checked = card.id in selectedIds, onCheckedChange = { checked ->
                                    selectedIds = if (checked) selectedIds + card.id else selectedIds - card.id
                                })
                            } else {
                                Spacer(Modifier.width(48.dp))
                            }
                            Column(Modifier.weight(1f)) {
                                Text(card.code, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text(if (card.status == "AVAILABLE") "متاح للإرسال" else "أُرسل إلى ${customers.find { it.id == card.customerId }?.name ?: "عميل"}", color = muted, fontSize = 11.sp)
                            }
                            Text(if (card.status == "AVAILABLE") "متاح" else "مُرسل", color = if (card.status == "AVAILABLE") Color(0xFF20B9B0) else muted, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }

    if (showImport && category != null) {
        ImportStoredCardsDialog(category = category, onDismiss = { showImport = false }, onSave = { codes ->
            showImport = false
            onImport(category, codes)
        })
    }
    if (showSend && selectedIds.isNotEmpty() && category != null) {
        SendStoredCardsDialog(
            customers = customers,
            count = selectedIds.size,
            total = category.price * selectedIds.size,
            categoryName = category.name,
            codes = selectedIds.mapNotNull { id -> cards.find { it.id == id }?.code },
            onShare = onShare,
            onDismiss = { showSend = false },
            onConfirm = { customerId, paid, note, date ->
                val ids = selectedIds.toList()
                showSend = false
                selectedIds = emptySet()
                onSend(customerId, ids, paid, note, date)
            }
        )
    }
}

@Composable
private fun ImportStoredCardsDialog(category: CardCategory, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var codes by remember { mutableStateOf("") }
    val normalizedCount = codes.lineSequence().map { it.trim() }.filter { it.isNotBlank() }.distinct().count()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة كروت • ${category.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("ألصق رقم كل كرت في سطر مستقل. الأرقام المكررة ضمن الفئة نفسها لن تُضاف مرتين.", fontSize = 12.sp)
                OutlinedTextField(
                    value = codes,
                    onValueChange = { codes = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 5,
                    maxLines = 9,
                    label = { Text("أرقام الكروت") }
                )
                Text("عدد الأرقام الجديدة في النص: $normalizedCount", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
            }
        },
        confirmButton = { TextButton(enabled = normalizedCount > 0, onClick = { onSave(codes) }) { Text("حفظ الكروت") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun SendStoredCardsDialog(
    customers: List<Customer>,
    count: Int,
    total: Double,
    categoryName: String,
    codes: List<String>,
    onShare: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (Long, Double, String, Long) -> Unit
) {
    val context = LocalContext.current
    var customerId by remember { mutableLongStateOf(customers.firstOrNull()?.id ?: 0L) }
    var customerMenu by remember { mutableStateOf(false) }
    var paidText by remember { mutableStateOf("0") }
    var note by remember { mutableStateOf("") }
    var createdAt by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val paid = paidText.toDoubleOrNull() ?: -1.0
    val valid = customerId > 0 && paid >= 0.0 && paid <= total
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إرسال $count كرت") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box {
                    OutlinedButton(onClick = { customerMenu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(customers.find { it.id == customerId }?.name ?: "اختر العميل")
                    }
                    DropdownMenu(expanded = customerMenu, onDismissRequest = { customerMenu = false }) {
                        customers.forEach { customer ->
                            DropdownMenuItem(text = { Text(customer.name) }, onClick = {
                                customerId = customer.id
                                customerMenu = false
                            })
                        }
                    }
                }
                Text("قيمة الكروت: ${storedCardMoney(total)}", color = Color(0xFF20B9B0), fontWeight = FontWeight.Bold)
                OutlinedButton(onClick = { onShare(buildString { appendLine("كروت ${categoryName}"); codes.forEachIndexed { index, code -> appendLine("${index + 1}. $code") } }) }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.Send, null); Spacer(Modifier.width(6.dp)); Text("مشاركة أرقام الكروت") }
                OutlinedTextField(paidText, { paidText = it }, label = { Text("المبلغ المدفوع الآن") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(note, { note = it }, label = { Text("ملاحظات") }, modifier = Modifier.fillMaxWidth())
                OutlinedButton(onClick = {
                    val cal = Calendar.getInstance().apply { timeInMillis = createdAt }
                    DatePickerDialog(context, { _, year, month, day ->
                        createdAt = Calendar.getInstance().apply {
                            set(Calendar.YEAR, year); set(Calendar.MONTH, month); set(Calendar.DAY_OF_MONTH, day)
                            set(Calendar.HOUR_OF_DAY, 12); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                        }.timeInMillis
                    }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
                }, modifier = Modifier.fillMaxWidth()) {
                    Text("تاريخ الإرسال: ${SimpleDateFormat("yyyy/MM/dd", Locale.US).format(Date(createdAt))}")
                }
            }
        },
        confirmButton = { TextButton(enabled = valid, onClick = { onConfirm(customerId, paid, note.trim(), createdAt) }) { Text("تأكيد الإرسال وتسجيل البيع") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

private fun storedCardMoney(value: Double) = String.format(Locale.US, "%,.0f ر.ي", value)
