package ye.network.debts

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

private val Ink=Color(0xFF0B1420); private val Panel=Color(0xFF172534); private val Teal=Color(0xFF20B9B0); private val Muted=Color(0xFF9AAEBD)
class MainActivity:ComponentActivity(){
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);val dao=NetworkDb.get(this).dao()
 lifecycleScope.launch { if(dao.categories().let { flow -> kotlinx.coroutines.flow.first(flow) }.isEmpty()) listOf(CardCategory(name="كرت 200",price=200.0),CardCategory(name="كرت 300",price=300.0),CardCategory(name="كرت 500",price=500.0),CardCategory(name="كرت 600",price=600.0),CardCategory(name="كرت 900",price=900.0)).forEach{dao.addCategory(it)} }
 setContent { MaterialTheme(colorScheme=darkColorScheme(primary=Teal,background=Ink,surface=Panel)) { NetworkApp(dao) } }
 }
}
@Composable private fun NetworkApp(dao:NetworkDao){
 val customers by dao.customers().collectAsStateWithLifecycle(emptyList());val categories by dao.categories().collectAsStateWithLifecycle(emptyList());val sales by dao.sales().collectAsStateWithLifecycle(emptyList());val payments by dao.payments().collectAsStateWithLifecycle(emptyList())
 var tab by remember{mutableStateOf("الرئيسية")};var dialog by remember{mutableStateOf("")};var selected by remember{mutableLongStateOf(0)};var query by remember{mutableStateOf("")}
 val debts=customers.associate{c->c.id to ((sales.filter{it.customerId==c.id}.sumOf{it.total-it.paid})-payments.filter{it.customerId==c.id}.sumOf{it.amount})}
 val totalDebt=debts.values.sum();val today=SimpleDateFormat("yyyyMMdd",Locale.US).format(Date());val daySales=sales.filter{SimpleDateFormat("yyyyMMdd",Locale.US).format(Date(it.createdAt))==today}.sumOf{it.total}
 Scaffold(containerColor=Ink,bottomBar={NavigationBar(containerColor=Panel){listOf("الرئيسية","العملاء","العمليات","الفئات").forEach{label->NavigationBarItem(selected=tab==label,onClick={tab=label},icon={Icon(when(label){"الرئيسية"->Icons.Default.Dashboard;"العملاء"->Icons.Default.People;"العمليات"->Icons.Default.ReceiptLong;else->Icons.Default.SimCard},null)},label={Text(label)})}}},floatingActionButton={if(tab!="الرئيسية")FloatingActionButton(onClick={dialog=when(tab){"العملاء"->"عميل";"الفئات"->"فئة";else->"بيع"}},containerColor=Teal,contentColor=Ink){Icon(Icons.Default.Add,null)}}){pad->
 Column(Modifier.fillMaxSize().padding(pad).padding(horizontal=16.dp)){
 Row(Modifier.fillMaxWidth().padding(vertical=18.dp),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){Column{Text("حساب الشبكة",fontSize=23.sp,fontWeight=FontWeight.ExtraBold);Text("إدارة الديون والكروت اليومية",color=Muted,fontSize=12.sp)};Icon(Icons.Default.AccountBalanceWallet,null,tint=Teal,modifier=Modifier.size(30.dp))}
 when(tab){
 "الرئيسية"->LazyColumn(verticalArrangement=Arrangement.spacedBy(12.dp)){item{Text("ملخص الشبكة",color=Muted)};item{Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){Metric("إجمالي الديون",money(totalDebt),Modifier.weight(1f),Color(0xFFFF8585));Metric("مبيعات اليوم",money(daySales),Modifier.weight(1f),Teal)}};item{Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){Metric("العملاء",customers.size.toString(),Modifier.weight(1f));Metric("عمليات البيع",sales.size.toString(),Modifier.weight(1f))}};item{Button(onClick={dialog="بيع"},modifier=Modifier.fillMaxWidth()){Text("＋ تسجيل بيع كروت")}};item{Button(onClick={dialog="تسديد"},modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=Panel)){Text("＋ تسجيل تسديد")}};item{Text("أعلى العملاء مديونية",fontWeight=FontWeight.Bold,fontSize=18.sp)};items(customers.sortedByDescending{debts[it.id]?:0.0}.take(8)){c->CustomerRow(c,debts[c.id]?:0.0){selected=c.id;dialog="كشف"}}}
 "العملاء"->{OutlinedTextField(query,{query=it},modifier=Modifier.fillMaxWidth(),placeholder={Text("ابحث عن عميل")},singleLine=true);LazyColumn{items(customers.filter{it.name.contains(query,true)||it.phone.contains(query)}){c->CustomerRow(c,debts[c.id]?:0.0){selected=c.id;dialog="كشف"}}}}
 "الفئات"->LazyColumn{items(categories){c->Card(colors=CardDefaults.cardColors(containerColor=Panel),modifier=Modifier.fillMaxWidth().padding(vertical=5.dp)){Row(Modifier.padding(16.dp).fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Column{Text(c.name,fontWeight=FontWeight.Bold);Text("الصلاحية: "+(c.validity.ifBlank{"غير محددة"}),color=Muted,fontSize=12.sp)};Text(money(c.price),color=Teal,fontWeight=FontWeight.Bold)}}}} 
 else->LazyColumn{items(sales){s->Card(colors=CardDefaults.cardColors(containerColor=Panel),modifier=Modifier.fillMaxWidth().padding(vertical=5.dp)){Column(Modifier.padding(14.dp)){Text(customers.find{it.id==s.customerId}?.name?:"عميل",fontWeight=FontWeight.Bold);Text("${s.categoryName} × ${s.quantity}  •  ${money(s.total)}",color=Teal);Text(stamp(s.createdAt),color=Muted,fontSize=11.sp);if(s.note.isNotBlank())Text(s.note,color=Muted)}}};items(payments){p->Card(colors=CardDefaults.cardColors(containerColor=Panel),modifier=Modifier.fillMaxWidth().padding(vertical=5.dp)){Column(Modifier.padding(14.dp)){Text("تسديد • "+(customers.find{it.id==p.customerId}?.name?:"عميل"));Text(money(p.amount),color=Teal);Text(stamp(p.createdAt),color=Muted,fontSize=11.sp)}}}}
 }
 }
 }
 if(dialog.isNotBlank()) when(dialog){
 "عميل"->CustomerDialog({name,phone,area,note->(this@NetworkAppScope).let{};}) // replaced below
 else->{}
 }
}
@Composable private fun Metric(label:String,value:String,modifier:Modifier=Modifier,color:Color=Color.White){Card(modifier,colors=CardDefaults.cardColors(containerColor=Panel),shape=RoundedCornerShape(18.dp)){Column(Modifier.padding(16.dp)){Text(label,color=Muted,fontSize=12.sp);Spacer(Modifier.height(10.dp));Text(value,color=color,fontSize=20.sp,fontWeight=FontWeight.Bold)}}}
@Composable private fun CustomerRow(c:Customer,debt:Double,onClick:()->Unit){Card(onClick=onClick,modifier=Modifier.fillMaxWidth().padding(vertical=5.dp),colors=CardDefaults.cardColors(containerColor=Panel)){Row(Modifier.padding(14.dp).fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){Column{Text(c.name,fontWeight=FontWeight.Bold);Text(c.phone.ifBlank{c.area},color=Muted,fontSize=12.sp)};Text(money(debt),color=if(debt>0)Color(0xFFFF8585)else Teal,fontWeight=FontWeight.Bold)}}}}
private fun money(v:Double)=String.format(Locale.US,"%,.0f ر.ي",v)
private fun stamp(t:Long)=SimpleDateFormat("yyyy/MM/dd  HH:mm",Locale("ar")).format(Date(t))
