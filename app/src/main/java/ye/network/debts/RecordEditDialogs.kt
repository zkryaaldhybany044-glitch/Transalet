package ye.network.debts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun CustomerEditDialog(
    customer: Customer,
    onDismiss: () -> Unit,
    onSave: (Customer) -> Unit
) {
    var name by remember(customer.id) { mutableStateOf(customer.name) }
    var phone by remember(customer.id) { mutableStateOf(customer.phone) }
    var area by remember(customer.id) { mutableStateOf(customer.area) }
    var note by remember(customer.id) { mutableStateOf(customer.note) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تعديل بيانات العميل") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("اسم العميل *") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(phone, { phone = it }, label = { Text("رقم الهاتف") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(area, { area = it }, label = { Text("المنطقة") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(note, { note = it }, label = { Text("ملاحظات") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { onSave(customer.copy(name = name.trim(), phone = phone.trim(), area = area.trim(), note = note.trim())) }) { Text("حفظ التعديلات") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
internal fun CategoryEditDialog(
    category: CardCategory,
    onDismiss: () -> Unit,
    onSave: (CardCategory) -> Unit
) {
    var name by remember(category.id) { mutableStateOf(category.name) }
    var price by remember(category.id) { mutableStateOf(category.price.toString()) }
    var validity by remember(category.id) { mutableStateOf(category.validity) }
    var active by remember(category.id) { mutableStateOf(category.active) }
    val parsedPrice = price.toDoubleOrNull() ?: 0.0
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تعديل فئة الكرت") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("اسم الفئة") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(price, { price = it }, label = { Text("السعر بالريال اليمني") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(validity, { validity = it }, label = { Text("مدة الصلاحية") }, modifier = Modifier.fillMaxWidth())
                androidx.compose.foundation.layout.Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("الفئة نشطة")
                    Switch(checked = active, onCheckedChange = { active = it })
                }
            }
        },
        confirmButton = { TextButton(enabled = name.isNotBlank() && parsedPrice > 0.0, onClick = { onSave(category.copy(name = name.trim(), price = parsedPrice, validity = validity.trim(), active = active)) }) { Text("حفظ التعديلات") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}
