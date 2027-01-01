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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun AuditLogScreen(
    entries: List<AuditLog>,
    onExport: () -> Unit
) {
    val panel = Color(0xFF172534)
    val teal = Color(0xFF20B9B0)
    val muted = Color(0xFF9AAEBD)

    LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("سجل العمليات والتعديلات", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Text("يسجل التطبيق عمليات الإضافة والإلغاء والاستعادة مع الوقت وتفاصيل الحركة.", color = muted, fontSize = 12.sp)
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(15.dp)) {
                Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("إجمالي أحداث السجل", color = muted, fontSize = 12.sp)
                        Text(entries.size.toString(), color = teal, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    }
                    Icon(Icons.Default.History, null, tint = teal, modifier = Modifier.padding(5.dp))
                }
            }
        }
        if (entries.isEmpty()) {
            item { Text("لا توجد أحداث مسجلة بعد. ستظهر هنا عمليات البيع والتسديد والمخزون والإضافات.", color = muted, modifier = Modifier.padding(8.dp)) }
        } else {
            items(entries, key = { it.id }) { entry ->
                Card(colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(actionLabel(entry.action), color = if (entry.action == "VOID") Color(0xFFFF8585) else teal, fontWeight = FontWeight.Bold)
                            Text("${entityLabel(entry.entityType)} #${entry.entityId}", color = muted, fontSize = 11.sp)
                        }
                        Text(entry.summary, fontSize = 14.sp)
                        if (entry.oldValue.isNotBlank()) Text("قبل الإلغاء: ${entry.oldValue}", color = muted, fontSize = 11.sp)
                        if (entry.newValue.isNotBlank()) Text("التغيير: ${entry.newValue}", color = muted, fontSize = 11.sp)
                        Text(SimpleDateFormat("yyyy/MM/dd  HH:mm", Locale.US).format(Date(entry.createdAt)), color = muted, fontSize = 10.sp)
                    }
                }
            }
        }
        item {
            Spacer(Modifier.height(3.dp))
            Button(onClick = onExport, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = teal, contentColor = Color(0xFF0B1420))) {
                Icon(Icons.Default.FileDownload, null)
                Text("تصدير سجل التعديلات CSV")
            }
            Text("ملف CSV متوافق مع Excel. يحتوي على وصف الحركة والقيم السابقة والجديدة المسجلة.", color = muted, fontSize = 11.sp)
        }
    }
}

private fun actionLabel(action: String): String = when (action) {
    "CREATE" -> "إضافة / تسجيل"
    "VOID" -> "إلغاء محفوظ"
    "RESTORE" -> "استعادة نسخة"
    else -> action
}

private fun entityLabel(type: String): String = when (type) {
    "CUSTOMER" -> "عميل"
    "CATEGORY" -> "فئة"
    "SALE" -> "بيع"
    "PAYMENT" -> "تسديد"
    "STOCK" -> "مخزون"
    "BACKUP" -> "نسخة احتياطية"
    else -> type
}

internal object AuditLogCsv {
    fun encode(entries: List<AuditLog>): String {
        fun cell(value: String): String {
            val safe = if (value.trimStart().startsWith("=", true) ||
                value.trimStart().startsWith("+") ||
                value.trimStart().startsWith("-") ||
                value.trimStart().startsWith("@")) "'$value" else value
            return "\"" + safe.replace("\"", "\"\"") + "\""
        }
        val rows = mutableListOf(
            listOf("رقم الحدث", "التاريخ", "النوع", "رقم السجل", "الإجراء", "الوصف", "القيمة السابقة", "القيمة الجديدة")
        )
        entries.forEach { item ->
            rows += listOf(
                item.id.toString(),
                SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(item.createdAt)),
                entityLabel(item.entityType),
                item.entityId.toString(),
                actionLabel(item.action),
                item.summary,
                item.oldValue,
                item.newValue
            )
        }
        return "\uFEFF" + rows.joinToString("\r\n") { row -> row.joinToString(",") { cell(it) } }
    }
}
