package ye.network.debts

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val ReportPanel = Color(0xFF172534)
private val ReportTeal = Color(0xFF20B9B0)
private val ReportMuted = Color(0xFF9AAEBD)
private val ReportRed = Color(0xFFFF8585)

@Composable
internal fun ReportsScreen(
    sales: List<Sale>,
    payments: List<Payment>,
    customers: List<Customer>,
    debts: Map<Long, Double>
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var period by remember { mutableStateOf("today") }
    var pendingCsv by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val csv = pendingCsv
        if (uri != null && csv != null) {
            scope.launch(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { output ->
                        // UTF-8 BOM helps Excel detect Arabic text correctly.
                        output.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
                        output.write(csv.toByteArray(Charsets.UTF_8))
                    } ?: error("تعذر فتح الملف للحفظ")
                }.onSuccess {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, "تم تصدير التقرير بنجاح", Toast.LENGTH_LONG).show()
                    }
                }.onFailure { error ->
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, "فشل التصدير: ${error.message}", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    val startAt = remember(period) { reportPeriodStart(period) }
    val now = remember(period) { System.currentTimeMillis() }
    val periodSales = remember(sales, startAt, now) {
        sales.filter { it.createdAt >= startAt && it.createdAt <= now }
    }
    val periodPayments = remember(payments, startAt, now) {
        payments.filter { it.createdAt >= startAt && it.createdAt <= now }
    }
    val salesTotal = periodSales.sumOf { it.total }
    val paidAtSale = periodSales.sumOf { it.paid }
    val collected = periodPayments.sumOf { it.amount }
    val currentDebt = debts.values.sum().coerceAtLeast(0.0)
    val periodName = when (period) {
        "today" -> "اليوم"
        "month" -> "هذا الشهر"
        else -> "كل الفترات"
    }
    val customerNames = remember(customers) { customers.associate { it.id to it.name } }

    val customerRows = remember(customers, periodSales, periodPayments, debts) {
        customers.map { customer ->
            val customerSales = periodSales.filter { it.customerId == customer.id }
            val customerPayments = periodPayments.filter { it.customerId == customer.id }
            CustomerReportRow(
                customer = customer,
                salesCount = customerSales.size,
                salesTotal = customerSales.sumOf { it.total },
                collected = customerPayments.sumOf { it.amount },
                balance = debts[customer.id] ?: 0.0
            )
        }.filter { it.salesCount > 0 || it.collected > 0.0 || it.balance > 0.0 }
            .sortedByDescending { it.balance }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 20.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("التقارير المالية", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("اختر الفترة لعرض المبيعات والتحصيلات المسجلة خلالها.", color = ReportMuted, fontSize = 12.sp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = period == "today",
                        onClick = { period = "today" },
                        label = { Text("اليوم") }
                    )
                    FilterChip(
                        selected = period == "month",
                        onClick = { period = "month" },
                        label = { Text("هذا الشهر") }
                    )
                    FilterChip(
                        selected = period == "all",
                        onClick = { period = "all" },
                        label = { Text("الكل") }
                    )
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ReportMetric("إجمالي المبيعات", reportMoney(salesTotal), Modifier.weight(1f), ReportTeal)
                ReportMetric("المدفوع عند البيع", reportMoney(paidAtSale), Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ReportMetric("التحصيلات", reportMoney(collected), Modifier.weight(1f), ReportTeal)
                ReportMetric("ديون العملاء الآن", reportMoney(currentDebt), Modifier.weight(1f), ReportRed)
            }
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = ReportPanel),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("ملخص $periodName", fontWeight = FontWeight.Bold)
                    Text("عدد عمليات البيع: ${periodSales.size}", color = ReportMuted, fontSize = 13.sp)
                    Text("عدد عمليات التسديد: ${periodPayments.size}", color = ReportMuted, fontSize = 13.sp)
                    Text(
                        "المتبقي على مبيعات الفترة: ${reportMoney((salesTotal - paidAtSale).coerceAtLeast(0.0))}",
                        color = ReportTeal,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "ملاحظة: التحصيلات مستقلة عن مبيعات الفترة؛ فقد تكون تسديداً لديون سابقة.",
                        color = ReportMuted,
                        fontSize = 11.sp
                    )
                }
            }
        }
        item {
            Text("أرصدة العملاء ونشاط الفترة", fontWeight = FontWeight.Bold, fontSize = 17.sp)
        }
        if (customerRows.isEmpty()) {
            item {
                Text("لا توجد عمليات أو أرصدة لعرضها في هذه الفترة.", color = ReportMuted)
            }
        } else {
            items(customerRows, key = { it.customer.id }) { row ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = ReportPanel),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(row.customer.name, fontWeight = FontWeight.Bold)
                            Text(
                                "مبيعات: ${row.salesCount} • ${reportMoney(row.salesTotal)}",
                                color = ReportMuted,
                                fontSize = 11.sp
                            )
                            Text("تحصيلات الفترة: ${reportMoney(row.collected)}", color = ReportMuted, fontSize = 11.sp)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("الرصيد الحالي", color = ReportMuted, fontSize = 10.sp)
                            Text(
                                reportMoney(row.balance),
                                color = if (row.balance > 0.0) ReportRed else ReportTeal,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
        item {
            Button(
                onClick = {
                    pendingCsv = buildFinancialCsv(
                        periodName = periodName,
                        periodSales = periodSales,
                        periodPayments = periodPayments,
                        customerNames = customerNames,
                        salesTotal = salesTotal,
                        paidAtSale = paidAtSale,
                        collected = collected,
                        currentDebt = currentDebt
                    )
                    exportLauncher.launch(
                        "hisab-alshabaka-report-${SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())}.csv"
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.FileDownload, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("تصدير تقرير $periodName إلى Excel")
            }
        }
    }
}

private data class CustomerReportRow(
    val customer: Customer,
    val salesCount: Int,
    val salesTotal: Double,
    val collected: Double,
    val balance: Double
)

private fun reportPeriodStart(period: String): Long {
    if (period == "all") return 0L
    return Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        if (period == "month") set(Calendar.DAY_OF_MONTH, 1)
    }.timeInMillis
}

private fun buildFinancialCsv(
    periodName: String,
    periodSales: List<Sale>,
    periodPayments: List<Payment>,
    customerNames: Map<Long, String>,
    salesTotal: Double,
    paidAtSale: Double,
    collected: Double,
    currentDebt: Double
): String {
    val rows = mutableListOf<List<String>>()
    rows += listOf("تقرير حساب الشبكة", periodName)
    rows += listOf("تاريخ التصدير", SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date()))
    rows.add(emptyList())
    rows += listOf(
        "نوع العملية", "التاريخ والوقت", "العميل", "التفاصيل", "الكمية",
        "المبلغ", "المدفوع عند البيع", "المتبقي من البيع", "طريقة الدفع", "ملاحظات"
    )

    periodSales.sortedBy { it.createdAt }.forEach { sale ->
        rows += listOf(
            "بيع",
            csvDate(sale.createdAt),
            customerNames[sale.customerId] ?: "عميل غير معروف",
            sale.categoryName,
            sale.quantity.toString(),
            csvNumber(sale.total),
            csvNumber(sale.paid),
            csvNumber((sale.total - sale.paid).coerceAtLeast(0.0)),
            "",
            sale.note
        )
    }
    periodPayments.sortedBy { it.createdAt }.forEach { payment ->
        rows += listOf(
            "تسديد",
            csvDate(payment.createdAt),
            customerNames[payment.customerId] ?: "عميل غير معروف",
            "تحصيل دفعة",
            "",
            csvNumber(payment.amount),
            "",
            "",
            payment.method,
            payment.note
        )
    }

    rows.add(emptyList())
    rows += listOf("ملخص الفترة", periodName)
    rows += listOf("إجمالي المبيعات", csvNumber(salesTotal))
    rows += listOf("المدفوع عند البيع", csvNumber(paidAtSale))
    rows += listOf("التحصيلات خلال الفترة", csvNumber(collected))
    rows += listOf("إجمالي ديون العملاء الحالية", csvNumber(currentDebt))

    return rows.joinToString("\r\n") { row ->
        row.joinToString(",") { csvCell(it) }
    } + "\r\n"
}

private fun csvCell(value: String): String {
    // Prevent spreadsheet formula injection in customer names and free-form notes.
    val first = value.trimStart().firstOrNull()
    val safe = if (first == '=' || first == '+' || first == '-' || first == '@') "'$value" else value
    return "\"${safe.replace("\"", "\"\"")}\""
}

private fun csvDate(timestamp: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(timestamp))

private fun csvNumber(value: Double): String = String.format(Locale.US, "%.2f", value)

private fun reportMoney(value: Double): String =
    String.format(Locale.US, "%,.0f ر.ي", value)

@Composable
private fun ReportMetric(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = Color.White
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = ReportPanel),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(label, color = ReportMuted, fontSize = 11.sp)
            Text(value, color = valueColor, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
    }
}
