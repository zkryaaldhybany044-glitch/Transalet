package ye.network.debts

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

private val Ink=Color(0xFF0B1420)
private val Panel=Color(0xFF172534)
private val Teal=Color(0xFF20B9B0)
private val Muted=Color(0xFF9AAEBD)

class MainActivity:ComponentActivity(){
 override fun onCreate(savedInstanceState:Bundle?){
  super.onCreate(savedInstanceState)
  val dao=NetworkDb.get(this).dao()
  lifecycleScope.launch {
   if(dao.categories().first().isEmpty()) listOf(200,300,500,600,900).forEach{dao.addCategory(CardCategory(name="كرت $it",price=it.toDouble()))}
  }
  setContent { MaterialTheme(colorScheme=darkColorScheme(primary=Teal,background=Ink,surface=Panel)) { NetworkApp(dao) } }
 }
}

@Composable private fun NetworkApp(dao:NetworkDao){
 val customers by dao.customers().collectAsStateWithLifecycle(emptyList())
 val categories by dao.categories().collectAsStateWithLifecycle(emptyList())
 val sales by dao.sales().collectAsStateWithLifecycle(emptyList())
 val payments by dao.payments().collectAsStateWithLifecycle(emptyList())
 var tab by remember{mutableStateOf("الرئيسية")}
 var dialog by remember{mutableStateOf("")}
 var selected by remember{mutableLongStateOf(0)}
 var query by remember{mutableStateOf("")}
 val debts=customers.associate{c->c.id to sales.filter{it.customerId==c.id}.sumOf{it.total-it.paid}-payments.filter{it.customerId==c.id}.sumOf{it.amount}}
 val totalDebt=debts.values.sum()
 val today=SimpleDateFormat("yyyyMMdd",Locale.US).format(Date())
 val daySales=sales.filter{SimpleDateFormat("yyyyMMdd",Locale.US).format(Date(it.createdAt))==today}.sumOf{it.total}
 Scaffold(containerColor=Ink,bottomBar={
  NavigationBar(containerColor=Panel){listOf("الرئيسية","العملاء","العمليات","الفئات").forEach{label->
   NavigationBarItem(selected=tab==label,onClick={tab=label},icon={Icon(when(label){"الرئيسية"->Icons.Default.Dashboard;"العملاء"->Icons.Default.People;"العمليات"->Icons.Default.ReceiptLong;else->Icons.Default.SimCard},null)},label={Text(label)})
  }}
 },floatingActionButton={if(tab!="الرئيسية")FloatingActionButton(onClick={dialog=when(tab){"العملاء"->"عميل";"الفئات"->"فئة";else->"بيع"}},containerColor=Teal,contentColor=Ink){Icon(Icons.Default.Add,null)}}){pad->
  Column(Modifier.fillMaxSize().padding(pad).padding(horizontal=16.dp)){
   Row(Modifier.fillMaxWidth().padding(vertical=18.dp),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
    Column{Text("حساب الشبكة",fontSize=23.sp,fontWeight=FontWeight.ExtraBold);Text("إدارة الديون والكروت اليومية",color=Muted,fontSize=12.sp)}
    Icon(Icons.Default.AccountBalanceWallet,null,tint=Teal,modifier=Modifier.size(30.dp))
   }
   when(tab){
    "الرئيسية"->LazyColumn(verticalArrangement=Arrangement.spacedBy(12.dp)){
     item{Text("ملخص الشبكة",color=Muted)}
     item{Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){Metric("إجمالي الديون",money(totalDebt),Modifier.weight(1f),Color(0xFFFF8585));Metric("مبيعات اليوم",money(daySales),Modifier.weight(1f),Teal)}}
     item{Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){Metric("العملاء",customers.size.toString(),Modifier.weight(1f));Metric("عمليات البيع",sales.size.toString(),Modifier.weight(1f))}}
     item{Button(onClick={dialog="بيع"},modifier=Modifier.fillMaxWidth()){Text("＋ تسجيل بيع كروت")}}
     item{Button(onClick={dialog="تسديد"},modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=Panel)){Text("＋ تسجيل تسديد")}}
     item{Text("أعلى العملاء مديونية",fontWeight=FontWeight.Bold,fontSize=18.sp)}
     items(customers.sortedByDescending{debts[it.id]?:0.0}.take(8)){c->CustomerRow(c,debts[c.id]?:0.0){selected=c.id;dialog="كشف"}}
    }
    "العملاء"->Column{
     OutlinedTextField(query,{query=it},modifier=Modifier.fillMaxWidth(),placeholder={Text("ابحث عن عميل")},singleLine=true)
     LazyColumn{items(customers.filter{it.name.contains(query,true)||it.phone.contains(query)}){c->CustomerRow(c,debts[c.id]?:0.0){selected=c.id;dialog="كشف"}}}
    }
    "الفئات"->LazyColumn{items(categories){c->Card(colors=CardDefaults.cardColors(containerColor=Panel),modifier=Modifier.fillMaxWidth().padding(vertical=5.dp)){Row(Modifier.padding(16.dp).fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Column{Text(c.name,fontWeight=FontWeight.Bold);Text("الصلاحية: "+c.validity.ifBlank{"غير محددة"},color=Muted,fontSize=12.sp)};Text(money(c.price),color=Teal,fontWeight=FontWeight.Bold)}}}}}
    else->LazyColumn{
     items(sales){s->Card(colors=CardDefaults.cardColors(containerColor=Panel),modifier=Modifier.fillMaxWidth().padding(vertical=5.dp)){Column(Modifier.padding(14.dp)){Text(customers.find{it.id==s.customerId}?.name?:"عميل",fontWeight=FontWeight.Bold);Text("${s.categoryName} × ${s.quantity} • ${money(s.total)}",color=Teal);Text("المدفوع ${money(s.paid)} • المتبقي ${money(s.total-s.paid)}",color=Muted,fontSize=12.sp);Text(stamp(s.createdAt),color=Muted,fontSize=11.sp);if(s.note.isNotBlank())Text(s.note,color=Muted)}}}
     items(payments){p->Card(colors=CardDefaults.cardColors(containerColor=Panel),modifier=Modifier.fillMaxWidth().padding(vertical=5.dp)){Column(Modifier.padding(14.dp)){Text("تسديد • "+(customers.find{it.id==p.customerId}?.name?:"عميل"));Text(money(p.amount),color=Teal);Text("${p.method} • ${stamp(p.createdAt)}",color=Muted,fontSize=11.sp);if(p.note.isNotBlank())Text(p.note,color=Muted)}}}
    }
   }
  }
 }
 when(dialog){
  "عميل"->CustomerDialog(onDismiss={dialog=""},onSave={n,p,a,note->lifecycleScope.launch{dao.addCustomer(Customer(name=n,phone=p,area=a,note=note))};dialog=""})
  "فئة"->CategoryDialog(onDismiss={dialog=""},onSave={n,p,v->lifecycleScope.launch{dao.addCategory(CardCategory(name=n,price=p,validity=v))};dialog=""})
  "بيع"->SaleDialog(customers,categories,onDismiss={dialog=""},onSave={cid,cat,qty,price,paid,note->lifecycleScope.launch{dao.addSale(Sale(customerId=cid,categoryId=cat.id,categoryName=cat.name,unitPrice=price,quantity=qty,total=qty*price,paid=paid,note=note))};dialog=""})
  "تسديد"->PaymentDialog(customers,onDismiss={dialog=""},onSave={cid,amount,method,note->lifecycleScope.launch{val outstanding=(sales.filter{it.customerId==cid}.sumOf{it.total-it.paid}-payments.filter{it.customerId==cid}.sumOf{it.amount}).coerceAtLeast(0.0);if(amount<=outstanding)dao.addPayment(Payment(customerId=cid,amount=amount,method=method,note=note))};dialog=""})
  "كشف"->{val c=customers.find{it.id==selected};if(c!=null)AlertDialog(onDismissRequest={dialog=""},title={Text("كشف حساب • ${c.name}")},text={Column{Text("الرصيد الحالي: ${money(debts[c.id]?:0.0)}",color=Teal,fontWeight=FontWeight.Bold);Text("الهاتف: ${c.phone.ifBlank{"—"}}");Text("المنطقة: ${c.area.ifBlank{"—"}}");Text("عدد المبيعات: ${sales.count{it.customerId==c.id}}");Text("عدد التسديدات: ${payments.count{it.customerId==c.id}}")}},confirmButton={TextButton(onClick={dialog="تسديد"}){Text("تسجيل تسديد")}},dismissButton={TextButton(onClick={dialog=""}){Text("إغلاق")}})}
  }
 }
}

@Composable private fun CustomerDialog(onDismiss:()->Unit,onSave:(String,String,String,String)->Unit){
 var name by remember{mutableStateOf("")};var phone by remember{mutableStateOf("")};var area by remember{mutableStateOf("")};var note by remember{mutableStateOf("")}
 AlertDialog(onDismissRequest=onDismiss,title={Text("إضافة عميل")},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){OutlinedTextField(name,{name=it},label={Text("اسم العميل *")},singleLine=true);OutlinedTextField(phone,{phone=it},label={Text("رقم الهاتف")},singleLine=true);OutlinedTextField(area,{area=it},label={Text("المنطقة")},singleLine=true);OutlinedTextField(note,{note=it},label={Text("ملاحظات")})}},confirmButton={TextButton(enabled=name.isNotBlank(),onClick={onSave(name.trim(),phone,area,note)}){Text("حفظ")}},dismissButton={TextButton(onClick=onDismiss){Text("إلغاء")}})
}
@Composable private fun CategoryDialog(onDismiss:()->Unit,onSave:(String,Double,String)->Unit){
 var name by remember{mutableStateOf("")};var price by remember{mutableStateOf("")};var validity by remember{mutableStateOf("")}
 AlertDialog(onDismissRequest=onDismiss,title={Text("إضافة فئة كرت")},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){OutlinedTextField(name,{name=it},label={Text("اسم الفئة")});OutlinedTextField(price,{price=it},label={Text("السعر بالريال اليمني")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal));OutlinedTextField(validity,{validity=it},label={Text("مدة الصلاحية")})}},confirmButton={TextButton(enabled=name.isNotBlank()&&(price.toDoubleOrNull()?:0.0)>0,onClick={onSave(name,price.toDouble(),validity)}){Text("حفظ")}},dismissButton={TextButton(onClick=onDismiss){Text("إلغاء")}})
}
@Composable private fun SaleDialog(customers:List<Customer>,categories:List<CardCategory>,onDismiss:()->Unit,onSave:(Long,CardCategory,Int,Double,Double,String)->Unit){
 var cid by remember{mutableLongStateOf(customers.firstOrNull()?.id?:0)};var catId by remember{mutableLongStateOf(categories.firstOrNull()?.id?:0)};var qty by remember{mutableStateOf("1")};var price by remember{mutableStateOf(categories.firstOrNull()?.price?.toString()?: "")};var paid by remember{mutableStateOf("0")};var note by remember{mutableStateOf("")}
 val cat=categories.find{it.id==catId};val q=qty.toIntOrNull()?:0;val p=price.toDoubleOrNull()?:0.0;val valid=customers.isNotEmpty()&&cat!=null&&q>0&&p>0&&(paid.toDoubleOrNull()?:-1.0)>=0&&(paid.toDoubleOrNull()?:Double.MAX_VALUE)<=q*p
 AlertDialog(onDismissRequest=onDismiss,title={Text("تسجيل بيع كروت")},text={Column(verticalArrangement=Arrangement.spacedBy(7.dp)){
  Text("العميل");var customerMenu by remember{mutableStateOf(false)};Box{OutlinedButton(onClick={customerMenu=true},modifier=Modifier.fillMaxWidth()){Text(customers.find{it.id==cid}?.name?:"اختر العميل")};DropdownMenu(customerMenu,{customerMenu=false}){customers.forEach{DropdownMenuItem(text={Text(it.name)},onClick={cid=it.id;customerMenu=false})}}}
  Text("فئة الكرت");var categoryMenu by remember{mutableStateOf(false)};Box{OutlinedButton(onClick={categoryMenu=true},modifier=Modifier.fillMaxWidth()){Text(cat?.name?:"اختر الفئة")};DropdownMenu(categoryMenu,{categoryMenu=false}){categories.forEach{DropdownMenuItem(text={Text("${it.name} • ${money(it.price)}")},onClick={catId=it.id;price=it.price.toString();categoryMenu=false})}}}
  OutlinedTextField(qty,{qty=it},label={Text("الكمية")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number));OutlinedTextField(price,{price=it},label={Text("سعر الوحدة")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal));OutlinedTextField(paid,{paid=it},label={Text("المدفوع الآن")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal));OutlinedTextField(note,{note=it},label={Text("ملاحظات / رقم الكرت")});Text("الإجمالي: ${money(q*p)}    المتبقي: ${money((q*p-(paid.toDoubleOrNull()?:0.0)).coerceAtLeast(0.0))}",color=Teal,fontWeight=FontWeight.Bold)
 }},confirmButton={TextButton(enabled=valid,onClick={onSave(cid,cat!!,q,p,paid.toDouble(),note)}){Text("حفظ البيع")}},dismissButton={TextButton(onClick=onDismiss){Text("إلغاء")}})
}
@Composable private fun PaymentDialog(customers:List<Customer>,onDismiss:()->Unit,onSave:(Long,Double,String,String)->Unit){
 var cid by remember{mutableLongStateOf(customers.firstOrNull()?.id?:0)};var amount by remember{mutableStateOf("")};var method by remember{mutableStateOf("نقداً")};var note by remember{mutableStateOf("")};var menu by remember{mutableStateOf(false)}
 AlertDialog(onDismissRequest=onDismiss,title={Text("تسجيل تسديد")},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){Box{OutlinedButton(onClick={menu=true},modifier=Modifier.fillMaxWidth()){Text(customers.find{it.id==cid}?.name?:"اختر العميل")};DropdownMenu(menu,{menu=false}){customers.forEach{DropdownMenuItem(text={Text(it.name)},onClick={cid=it.id;menu=false})}}};OutlinedTextField(amount,{amount=it},label={Text("مبلغ التسديد")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal));OutlinedTextField(method,{method=it},label={Text("طريقة الدفع")});OutlinedTextField(note,{note=it},label={Text("ملاحظات / رقم إيصال")})}},confirmButton={TextButton(enabled=cid>0&&(amount.toDoubleOrNull()?:0.0)>0,onClick={onSave(cid,amount.toDouble(),method,note)}){Text("حفظ التسديد")}},dismissButton={TextButton(onClick=onDismiss){Text("إلغاء")}})
}
@Composable private fun Metric(label:String,value:String,modifier:Modifier=Modifier,color:Color=Color.White){Card(modifier,colors=CardDefaults.cardColors(containerColor=Panel),shape=RoundedCornerShape(18.dp)){Column(Modifier.padding(16.dp)){Text(label,color=Muted,fontSize=12.sp);Spacer(Modifier.height(10.dp));Text(value,color=color,fontSize=20.sp,fontWeight=FontWeight.Bold)}}}
@Composable private fun CustomerRow(c:Customer,debt:Double,onClick:()->Unit){Card(onClick=onClick,modifier=Modifier.fillMaxWidth().padding(vertical=5.dp),colors=CardDefaults.cardColors(containerColor=Panel)){Row(Modifier.padding(14.dp).fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){Column{Text(c.name,fontWeight=FontWeight.Bold);Text(c.phone.ifBlank{c.area},color=Muted,fontSize=12.sp)};Text(money(debt),color=if(debt>0)Color(0xFFFF8585)else Teal,fontWeight=FontWeight.Bold)}}}}
private fun money(v:Double)=String.format(Locale.US,"%,.0f ر.ي",v)
private fun stamp(t:Long)=SimpleDateFormat("yyyy/MM/dd  HH:mm",Locale("ar")).format(Date(t))
