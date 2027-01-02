package ye.network.debts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun FinancialReportsScreen(
    allSales: List<Sale>,
    allPayments: List<Payment>,
    startDate: Long,
    endDate: Long,
    startLabel: String,
    endLabel: String,
    currentDebt: Double,
    currentInventoryValue: Double,
    onChooseStart: () -> Unit,
    onChooseEnd: () -> Unit,
    onExport: () -> Unit
) {
    val periodSales = remember(allSales, startDate, endDate) {
        allSales.filter { it.createdAt >= startDate && it.createdAt <= endDate }
    }
    val periodPayments = remember(allPayments, startDate, endDate) {
        allPayments.filter { it.createdAt >= startDate && it.createdAt <= endDate }
    }
    val grossSales = periodSales.sumOf { it.total }
    val paidAtSale = periodSales.sumOf { it.paid }
    val receipts = periodPayments.sumOf { it.amount }
    val collection = paidAtSale + receipts
    val trackedSales = periodSales.filter { it.inventoryTracked }
    val costOfGoods = InventoryAccounting.trackedCostOfGoods(trackedSales)
    val grossProfit = InventoryAccounting.grossProfit(trackedSales)
    val categories = remember(periodSales) {
        periodSales.groupBy { it.categoryName }
            .mapValues { item -> item.value.sumOf { sale -> sale.total } }
            .toList()
            .sortedByDescending { it.second }
    }
    val teal = MaterialTheme.colorScheme.primary
    val panel = MaterialTheme.colorScheme.surface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    LazyColumn(verticalArrangement = Arrangement.spacedBy(11.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("التقارير المالية", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Text("حدد الفترة لمعرفة المبيعات والتحصيل المسجل خلالها.", color = muted, fontSize = 12.sp)
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text("الفترة الزمنية", fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onChooseStart, modifier = Modifier.weight(1f)) {
                            Text("من: $startLabel", fontSize = 12.sp)
                        }
                        OutlinedButton(onClick = onChooseEnd, modifier = Modifier.weight(1f)) {
                            Text("إلى: $endLabel", fontSize = 12.sp)
                        }
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                ReportMetric("المبيعات", money(grossSales), Modifier.weight(1f), MaterialTheme.colorScheme.onSurface, panel)
                ReportMetric("التحصيل", money(collection), Modifier.weight(1f), teal, panel)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                ReportMetric("عمليات البيع", periodSales.size.toString(), Modifier.weight(1f), MaterialTheme.colorScheme.onSurface, panel)
                ReportMetric("إيصالات التسديد", periodPayments.size.toString(), Modifier.weight(1f), MaterialTheme.colorScheme.onSurface, panel)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                ReportMetric("تكلفة المباع", money(costOfGoods), Modifier.weight(1f), MaterialTheme.colorScheme.onSurface, panel)
                ReportMetric("الربح الإجمالي", money(grossProfit), Modifier.weight(1f), if (grossProfit >= 0) teal else Color(0xFFFF8585), panel)
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("تفاصيل التحصيل", fontWeight = FontWeight.Bold)
                    ReportLine("المدفوع عند البيع", money(paidAtSale), teal)
                    ReportLine("التسديدات المستلمة", money(receipts), teal)
                    ReportLine("إجمالي التحصيل في الفترة", money(collection), teal)
                    ReportLine("الديون الحالية على العملاء", money(currentDebt), Color(0xFFFF8585))
                    ReportLine("قيمة المخزون الحالي", money(currentInventoryValue), teal)
                    ReportLine("مبيعات قديمة غير محسوبة التكلفة", periodSales.count { !it.inventoryTracked }.toString(), muted)
                    Text("الربح الإجمالي محسوب فقط للمبيعات التي سُجلت بعد تفعيل المخزون. الديون الحالية تشمل كل الفترات.", color = muted, fontSize = 11.sp)
                }
            }
        }
        item { Text("المبيعات حسب فئة الكرت", fontWeight = FontWeight.Bold, fontSize = 17.sp) }
        if (categories.isEmpty()) {
            item { Text("لا توجد مبيعات في الفترة المحددة.", color = muted, modifier = Modifier.padding(8.dp)) }
        } else {
            items(categories) { (name, amount) ->
                Card(colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(13.dp)) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(name, fontWeight = FontWeight.Medium)
                        Text(money(amount), color = teal, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        item {
            Button(onClick = onExport, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = teal, contentColor = MaterialTheme.colorScheme.onPrimary)) {
                Text("تصدير التقرير PDF")
            }
            Spacer(Modifier.height(8.dp))
            Text("لا يعرض التطبيق الأرباح بعد؛ يجب تسجيل تكلفة شراء كل فئة أولاً حتى لا تظهر أرباح غير دقيقة.", color = muted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun ReportMetric(label: String, value: String, modifier: Modifier, valueColor: Color, panel: Color) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            Text(value, color = valueColor, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        }
    }
}

@Composable
private fun ReportLine(label: String, value: String, valueColor: Color) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = 13.sp)
        Text(value, color = valueColor, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

private fun money(value: Double) = String.format(java.util.Locale.US, "%,.0f ر.ي", value)
