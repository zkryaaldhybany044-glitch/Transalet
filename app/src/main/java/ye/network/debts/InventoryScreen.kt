package ye.network.debts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun InventoryScreen(
    categories: List<CardCategory>,
    summaries: List<CategoryInventorySummary>,
    stockEntries: List<StockEntry>,
    trackedSales: List<Sale>,
    historicalSalesCount: Int,
    onAddStock: () -> Unit,
    onVoidStockEntry: (Long) -> Unit,
    onExportInventory: () -> Unit,
    onExportStockEntries: () -> Unit,
    onExportProfit: () -> Unit
) {
    val panel = MaterialTheme.colorScheme.surface
    val teal = MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val totalUnits = summaries.sumOf { it.availableUnits }
    val stockValue = summaries.sumOf { it.inventoryValue }
    val grossProfit = InventoryAccounting.grossProfit(trackedSales)
    val costOfGoods = InventoryAccounting.trackedCostOfGoods(trackedSales)

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("إدارة المخزون والتكلفة", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Text("أدخل الرصيد الافتتاحي أولاً، ثم سجّل كل توريد جديد.", color = muted, fontSize = 12.sp)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InventoryMetric("الكميات المتاحة", totalUnits.toString(), Modifier.weight(1f), MaterialTheme.colorScheme.onSurface, panel)
                InventoryMetric("قيمة المخزون", money(stockValue), Modifier.weight(1f), teal, panel)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InventoryMetric("تكلفة المباع", money(costOfGoods), Modifier.weight(1f), MaterialTheme.colorScheme.onSurface, panel)
                InventoryMetric("الربح الإجمالي", money(grossProfit), Modifier.weight(1f), if (grossProfit >= 0) teal else Color(0xFFFF8585), panel)
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(15.dp)) {
                Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("حركة النظام", fontWeight = FontWeight.Bold)
                    InventoryLine("قيود التوريد والرصيد الافتتاحي", stockEntries.size.toString(), muted)
                    InventoryLine("المبيعات المحتسبة على المخزون", trackedSales.size.toString(), muted)
                    InventoryLine("المبيعات القديمة غير المحتسبة", historicalSalesCount.toString(), muted)
                    Text("المبيعات القديمة محفوظة كما هي ولا تخصم من مخزون هذه المرحلة، ولا تدخل في حساب الربح الجديد.", color = muted, fontSize = 11.sp)
                }
            }
        }
        item {
            Button(onClick = onAddStock, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = teal, contentColor = MaterialTheme.colorScheme.onPrimary)) {
                Icon(Icons.Default.Add, null)
                Spacer(Modifier.height(0.dp))
                Text("تسجيل توريد / رصيد افتتاحي")
            }
        }
        item { Text("المخزون حسب فئة الكرت", fontWeight = FontWeight.Bold, fontSize = 17.sp) }
        if (summaries.isEmpty()) {
            item { Text("أضف فئة كرت أولاً حتى تتمكن من إدخال المخزون.", color = muted) }
        } else {
            items(summaries) { item ->
                Card(colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(item.categoryName, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("المتاح: ${item.availableUnits} كرت", color = if (item.availableUnits > 0) teal else muted)
                            Text("المباع: ${item.unitsSold}", color = muted)
                        }
                        InventoryLine("متوسط تكلفة الكرت", money(item.averageUnitCost), muted)
                        InventoryLine("قيمة المتبقي", money(item.inventoryValue), teal)
                        if (item.availableUnits < 0) Text("تحذير: رصيد المخزون بالسالب، راجع قيود التوريد.", color = Color(0xFFFF8585), fontSize = 11.sp)
                    }
                }
            }
        }
        item { Text("آخر حركات المخزون", fontWeight = FontWeight.Bold, fontSize = 17.sp) }
        if (stockEntries.isEmpty()) {
            item { Text("لم يتم تسجيل توريد أو رصيد افتتاحي بعد.", color = muted, fontSize = 12.sp) }
        } else {
            items(stockEntries.sortedByDescending { it.createdAt }.take(10)) { entry ->
                Card(colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(13.dp)) {
                    Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(entry.categoryName + if (entry.entryType == "OPENING") " • رصيد افتتاحي" else " • توريد", fontWeight = FontWeight.Bold)
                        InventoryLine("الكمية", entry.quantity.toString() + " كرت", teal)
                        InventoryLine("تكلفة الوحدة", money(entry.unitCost), muted)
                        InventoryLine("إجمالي التكلفة", money(entry.totalCost), teal)
                        if (entry.supplier.isNotBlank()) Text("المورد: " + entry.supplier, color = muted, fontSize = 11.sp)
                        if (entry.note.isNotBlank()) Text(entry.note, color = muted, fontSize = 11.sp)
                        Text(SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.US).format(Date(entry.createdAt)), color = muted, fontSize = 10.sp)
                        OutlinedButton(onClick = { onVoidStockEntry(entry.id) }, modifier = Modifier.fillMaxWidth()) { Text("إلغاء قيد المخزون مع حفظ أثره") }
                    }
                }
            }
        }
        item {
            Text("تصدير البيانات لبرنامج Excel", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            OutlinedButton(onClick = onExportInventory, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.FileDownload, null)
                Text("تصدير أرصدة المخزون CSV")
            }
            OutlinedButton(onClick = onExportStockEntries, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.FileDownload, null)
                Text("تصدير سجل التوريدات CSV")
            }
            OutlinedButton(onClick = onExportProfit, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.FileDownload, null)
                Text("تصدير المبيعات والأرباح CSV")
            }
            Text("ملفات CSV تفتح في Excel. المبيعات السابقة لتفعيل المخزون تظهر في ملف الأرباح على أنها غير محسوبة التكلفة.", color = muted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun InventoryMetric(label: String, value: String, modifier: Modifier, valueColor: Color, panel: Color) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(15.dp)) {
        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            Text(value, color = valueColor, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun InventoryLine(label: String, value: String, valueColor: Color) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        Text(value, color = valueColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun StockEntryDialog(
    categories: List<CardCategory>,
    onDismiss: () -> Unit,
    onSave: (CardCategory, Int, Double, String, String, String) -> Unit
) {
    var selectedId by remember { mutableStateOf(categories.firstOrNull()?.id ?: 0L) }
    var quantity by remember { mutableStateOf("1") }
    var unitCost by remember { mutableStateOf("") }
    var entryType by remember { mutableStateOf("PURCHASE") }
    var supplier by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var categoryMenu by remember { mutableStateOf(false) }
    var typeMenu by remember { mutableStateOf(false) }
    val category = categories.find { it.id == selectedId }
    val qty = quantity.toIntOrNull() ?: 0
    val cost = unitCost.toDoubleOrNull() ?: -1.0
    val valid = category != null && qty > 0 && cost > 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إدخال مخزون الكروت") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box {
                    OutlinedButton(onClick = { categoryMenu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(category?.name ?: "اختر فئة الكرت")
                    }
                    DropdownMenu(expanded = categoryMenu, onDismissRequest = { categoryMenu = false }) {
                        categories.forEach { item ->
                            DropdownMenuItem(text = { Text(item.name) }, onClick = { selectedId = item.id; categoryMenu = false })
                        }
                    }
                }
                Box {
                    OutlinedButton(onClick = { typeMenu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (entryType == "OPENING") "رصيد افتتاحي" else "شراء / توريد جديد")
                    }
                    DropdownMenu(expanded = typeMenu, onDismissRequest = { typeMenu = false }) {
                        DropdownMenuItem(text = { Text("رصيد افتتاحي") }, onClick = { entryType = "OPENING"; typeMenu = false })
                        DropdownMenuItem(text = { Text("شراء / توريد جديد") }, onClick = { entryType = "PURCHASE"; typeMenu = false })
                    }
                }
                OutlinedTextField(quantity, { quantity = it.filter(Char::isDigit).take(7) }, label = { Text("عدد الكروت") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(unitCost, { unitCost = it }, label = { Text("تكلفة الكرت الواحد بالريال") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                Text("إجمالي التكلفة: ${if (qty > 0 && cost > 0) money(qty * cost) else "—"}", color = Color(0xFF20B9B0), fontWeight = FontWeight.Bold)
                OutlinedTextField(supplier, { supplier = it }, label = { Text("المورد / مصدر الكروت") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(note, { note = it }, label = { Text("ملاحظات") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = { category?.let { onSave(it, qty, cost, entryType, supplier.trim(), note.trim()) } }) {
                Text("حفظ المخزون")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

private fun money(value: Double) = String.format(java.util.Locale.US, "%,.0f ر.ي", value)
