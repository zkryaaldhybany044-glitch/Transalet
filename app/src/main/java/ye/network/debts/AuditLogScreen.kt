package ye.network.debts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal data class PendingVoid(val type:String,val id:Long,val label:String)

@Composable
internal fun AuditLogScreen(logs:List<AuditLog>,onExport:()->Unit) {
 val panel=MaterialTheme.colorScheme.surface;val muted=MaterialTheme.colorScheme.onSurfaceVariant;val teal=MaterialTheme.colorScheme.primary
 LazyColumn(verticalArrangement=Arrangement.spacedBy(9.dp)) {
  item {
   Column(verticalArrangement=Arrangement.spacedBy(5.dp)) {
    Text("سجل التدقيق",fontSize=21.sp,fontWeight=FontWeight.Bold)
    Text("يسجل التطبيق إنشاء العمليات وتعديلها وإلغاءها وحركات استيراد وإرسال الكروت.",color=muted,fontSize=12.sp)
   }
  }
  item { Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) { Text("عدد الأحداث: "+logs.size,color=muted);OutlinedButton(onClick=onExport){Text("تصدير CSV")} } }
  if(logs.isEmpty())item{Text("لا توجد أحداث مسجلة بعد.",color=muted)}
  items(logs,key={it.id}) { entry ->
   var expanded by remember(entry.id){mutableStateOf(false)}
   Card(colors=CardDefaults.cardColors(containerColor=panel),modifier=Modifier.fillMaxWidth()) {
    Column(Modifier.fillMaxWidth().padding(13.dp),verticalArrangement=Arrangement.spacedBy(5.dp)) {
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
      Text(entry.entityType,fontWeight=FontWeight.Bold)
      Text(when(entry.action){"VOID"->"إلغاء";"CREATE"->"إنشاء";"UPDATE"->"تعديل";"IMPORT"->"إضافة كروت";"SEND"->"إرسال كروت";else->entry.action},color=if(entry.action=="VOID")Color(0xFFFF8585)else teal,fontSize=12.sp)
     }
     Text(entry.summary,fontSize=13.sp)
     Text(SimpleDateFormat("yyyy/MM/dd HH:mm:ss",Locale.US).format(Date(entry.createdAt)),color=muted,fontSize=11.sp)
     TextButton(onClick={expanded=!expanded}){Text(if(expanded)"إخفاء التفاصيل" else "عرض تفاصيل التغيير")}
     if(expanded){
      Text("القيمة السابقة: "+entry.oldValue.ifBlank{"—"},color=muted,fontSize=10.sp,maxLines=5)
      Text("القيمة اللاحقة: "+entry.newValue.ifBlank{"—"},color=muted,fontSize=10.sp,maxLines=5)
     }
    }
   }
  }
 }
}
internal object AuditLogCsv {
 fun encode(logs:List<AuditLog>):String=buildString {
  append('\uFEFF')
  appendLine(row(listOf("رقم الحدث","التاريخ","نوع السجل","رقم العملية","الإجراء","الوصف","القيمة السابقة","القيمة اللاحقة")))
  logs.sortedBy{it.createdAt}.forEach{entry->appendLine(row(listOf(entry.id,SimpleDateFormat("yyyy-MM-dd HH:mm:ss",Locale.US).format(Date(entry.createdAt)),entry.entityType,entry.entityId,entry.action,entry.summary,entry.oldValue,entry.newValue)))}
 }
 private fun row(values:List<Any?>)=values.joinToString(","){raw->
  val value=raw?.toString().orEmpty()
  val safe=if(value.toDoubleOrNull()==null&&(value.startsWith("=")||value.startsWith("+")||value.startsWith("-")||value.startsWith("@"))) "'"+value else value
  "\"" + safe.replace("\"","\"\"") + "\""
 }
}
