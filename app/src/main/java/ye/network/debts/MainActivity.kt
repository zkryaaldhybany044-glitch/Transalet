package ye.network.debts

import android.app.Activity
import android.app.DatePickerDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.ContactsContract
import android.widget.Toast
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

private val LocalAppInk=staticCompositionLocalOf{Color(0xFF0B1420)}
private val LocalAppPanel=staticCompositionLocalOf{Color(0xFF172534)}
private val LocalAppMuted=staticCompositionLocalOf{Color(0xFF9AAEBD)}
private val Ink:Color @Composable get()=LocalAppInk.current
private val Panel:Color @Composable get()=LocalAppPanel.current
private val Teal=Color(0xFF20B9B0)
private val Muted:Color @Composable get()=LocalAppMuted.current
private val ArabicFontFamily=FontFamily(Font(R.font.noto_kufi_arabic,FontWeight.Normal))

class MainActivity:FragmentActivity(){
 private var externalActivityPending=false
 fun setExternalActivityPending(pending:Boolean){externalActivityPending=pending}
 override fun onCreate(savedInstanceState:Bundle?){
  super.onCreate(savedInstanceState)
  val db=NetworkDb.get(this)
  val dao=db.dao()
  lifecycleScope.launch(Dispatchers.IO) {
   val existing=dao.allCategories()
   if(existing.isEmpty()) listOf(100,200,500,1000).forEach{dao.addCategoryWithAudit(CardCategory(name="كرت $it",price=it.toDouble()))}
   else {
    existing.filter{(it.name=="كرت 300"&&it.price==300.0)||(it.name=="كرت 600"&&it.price==600.0)||(it.name=="كرت 900"&&it.price==900.0)}.forEach{dao.updateCategoryEntity(it.copy(active=false))}
    listOf(100,200,500,1000).forEach{price->if(existing.none{it.active&&it.price==price.toDouble()})dao.addCategoryWithAudit(CardCategory(name="كرت $price",price=price.toDouble()))}
   }
  }
  setContent {
   var darkTheme by rememberSaveable { mutableStateOf(getSharedPreferences("network_app_settings",Context.MODE_PRIVATE).getBoolean("dark_theme",true)) }
   val appColors=if(darkTheme) darkColorScheme(primary=Teal,background=Color(0xFF0B1420),surface=Color(0xFF172534),onBackground=Color.White,onSurface=Color.White) else lightColorScheme(primary=Color(0xFF087E79),background=Color(0xFFF4F7F8),surface=Color.White,onBackground=Color(0xFF15232D),onSurface=Color(0xFF15232D))
   CompositionLocalProvider(
    LocalAppInk provides if(darkTheme) Color(0xFF0B1420) else Color(0xFFF4F7F8),
    LocalAppPanel provides if(darkTheme) Color(0xFF172534) else Color.White,
    LocalAppMuted provides if(darkTheme) Color(0xFF9AAEBD) else Color(0xFF657680)
   ) {
   MaterialTheme(colorScheme=appColors, typography=Typography()) {
    CompositionLocalProvider(LocalTextStyle provides LocalTextStyle.current.copy(fontFamily=ArabicFontFamily)) {
    var unlocked by rememberSaveable { mutableStateOf(false) }
    var hasPin by remember { mutableStateOf(PinSecurity.hasPin(this@MainActivity)) }
    var lockError by remember { mutableStateOf("") }
    val biometricAvailable=BiometricManager.from(this@MainActivity).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK)==BiometricManager.BIOMETRIC_SUCCESS
    if(unlocked) NetworkApp(db,dao,isDarkTheme=darkTheme,onThemeChange={value->darkTheme=value;getSharedPreferences("network_app_settings",Context.MODE_PRIVATE).edit().putBoolean("dark_theme",value).apply()},onLock={unlocked=false})
    else LockScreen(
     hasPin=hasPin,
     biometricAvailable=biometricAvailable,
     error=lockError,
     onCreatePin={pin->PinSecurity.setPin(this@MainActivity,pin);hasPin=true;lockError="";unlocked=true},
     onVerifyPin={pin->if(PinSecurity.verify(this@MainActivity,pin)){lockError="";unlocked=true}else lockError="رمز PIN غير صحيح"},
     onBiometric={
      val prompt=BiometricPrompt(this@MainActivity,ContextCompat.getMainExecutor(this@MainActivity),object:BiometricPrompt.AuthenticationCallback(){
       override fun onAuthenticationSucceeded(result:BiometricPrompt.AuthenticationResult){unlocked=true;lockError=""}
       override fun onAuthenticationError(errorCode:Int,errString:CharSequence){lockError=errString.toString()}
       override fun onAuthenticationFailed(){lockError="لم يتم التعرف على البصمة، حاول مجدداً"}
      })
      val info=BiometricPrompt.PromptInfo.Builder().setTitle("فتح حساب الشبكة").setSubtitle("تحقق من هويتك للمتابعة").setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK).build()
      prompt.authenticate(info)
     }
    )
    }
   }
   }
  }
 }
}

private fun readPickedPhone(context:Context,uri:Uri):Pair<String,String>?{
 val cursor=context.contentResolver.query(uri,arrayOf(ContactsContract.Contacts.DISPLAY_NAME,ContactsContract.CommonDataKinds.Phone.NUMBER),null,null,null)?:return null
 return cursor.use{
  if(!it.moveToFirst()) null else {
   val ni=it.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME)
   val pi=it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
   val name=if(ni>=0)it.getString(ni).orEmpty() else ""
   val phone=if(pi>=0)it.getString(pi).orEmpty() else ""
   if(name.isBlank())null else name to phone
  }
 }
}

@Composable private fun LockScreen(hasPin:Boolean,biometricAvailable:Boolean,error:String,onCreatePin:(String)->Unit,onVerifyPin:(String)->Unit,onBiometric:()->Unit){
 var pin by remember{mutableStateOf("")};var confirm by remember{mutableStateOf("")}
 Column(Modifier.fillMaxSize().padding(26.dp),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){
  Icon(Icons.Default.AccountBalanceWallet,null,tint=Teal,modifier=Modifier.size(54.dp))
  Spacer(Modifier.height(16.dp))
  Text("حساب الشبكة",fontSize=27.sp,fontWeight=FontWeight.ExtraBold)
  Text(if(hasPin)"أدخل رمز الحماية للمتابعة" else "أنشئ رمز PIN لحماية بياناتك",color=Muted)
  Spacer(Modifier.height(22.dp))
  OutlinedTextField(pin,{pin=it.filter(Char::isDigit).take(8)},modifier=Modifier.fillMaxWidth(),label={Text(if(hasPin)"رمز PIN" else "رمز PIN جديد")},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.NumberPassword))
  if(!hasPin) OutlinedTextField(confirm,{confirm=it.filter(Char::isDigit).take(8)},modifier=Modifier.fillMaxWidth().padding(top=10.dp),label={Text("تأكيد رمز PIN")},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.NumberPassword))
  if(error.isNotBlank()) Text(error,color=Color(0xFFFF8585),modifier=Modifier.padding(10.dp))
  Button(onClick={if(hasPin)onVerifyPin(pin) else if(pin.length in 4..8 && pin==confirm)onCreatePin(pin)},enabled=if(hasPin)pin.length>=4 else pin.length in 4..8&&pin==confirm,modifier=Modifier.fillMaxWidth().padding(top=12.dp)){Text(if(hasPin)"فتح التطبيق" else "حفظ رمز الحماية")}
  if(hasPin&&biometricAvailable) OutlinedButton(onClick=onBiometric,modifier=Modifier.fillMaxWidth().padding(top=8.dp)){Icon(Icons.Default.Fingerprint,null);Spacer(Modifier.width(8.dp));Text("فتح بالبصمة")}
  Text("يتم حفظ رمز PIN بصيغة مشتقة ومملّحة، وليس كنص صريح.",color=Muted,fontSize=11.sp,modifier=Modifier.padding(top=18.dp))
 }
}

@Composable private fun NetworkApp(db:NetworkDb,dao:NetworkDao,isDarkTheme:Boolean,onThemeChange:(Boolean)->Unit,onLock:()->Unit){
 val context= LocalContext.current
 val scope= androidx.compose.runtime.rememberCoroutineScope()
 val customers by dao.customers().collectAsStateWithLifecycle(emptyList())
 val categories by dao.categories().collectAsStateWithLifecycle(emptyList())
 val sales by dao.sales().collectAsStateWithLifecycle(emptyList())
 val payments by dao.payments().collectAsStateWithLifecycle(emptyList())
 val stockEntries by dao.stockEntries().collectAsStateWithLifecycle(emptyList())
 val auditLogs by dao.auditLogs().collectAsStateWithLifecycle(emptyList())
 val storedCards by dao.storedCards().collectAsStateWithLifecycle(emptyList())
 var editingCustomer by remember{mutableStateOf<Customer?>(null)}
 var editingCategory by remember{mutableStateOf<CardCategory?>(null)}
 var editingSale by remember{mutableStateOf<Sale?>(null)}
 var editingPayment by remember{mutableStateOf<Payment?>(null)}
 var tab by rememberSaveable{mutableStateOf("الرئيسية")}
 var dialog by remember{mutableStateOf("")}
 var selected by remember{mutableLongStateOf(0)}
 var query by remember{mutableStateOf("")}
 var pendingBackup by remember{mutableStateOf<String?>(null)}
 var pendingPdf by remember{mutableStateOf<ByteArray?>(null)}
 var pendingCsv by remember{mutableStateOf<String?>(null)}
 var voidTarget by remember{mutableStateOf<Pair<String,Long>?>(null)}
 var voidReason by remember{mutableStateOf("")}
 var pickedContact by remember{mutableStateOf<Pair<String,String>?>(null)}
 var reportStart by remember{mutableLongStateOf(startOfMonthMillis(System.currentTimeMillis()))}
 var reportEnd by remember{mutableLongStateOf(endOfDayMillis(System.currentTimeMillis()))}
 val contactPicker=rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()){result->
  (context as? MainActivity)?.setExternalActivityPending(false)
  val uri=if(result.resultCode==Activity.RESULT_OK)result.data?.data else null
  if(uri!=null){
   val picked=runCatching{readPickedPhone(context,uri)}.getOrNull()
   if(picked!=null)pickedContact=picked else Toast.makeText(context,"تعذر قراءة جهة الاتصال المختارة",Toast.LENGTH_LONG).show()
  }
 }
 val shareLauncher=rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()){
  (context as? MainActivity)?.setExternalActivityPending(false)
 }
 val pdfLauncher=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")){uri->
  (context as? MainActivity)?.setExternalActivityPending(false)
  val bytes=pendingPdf
  pendingPdf=null
  if(uri!=null&&bytes!=null)scope.launch(Dispatchers.IO){
   runCatching{context.contentResolver.openOutputStream(uri)?.use{it.write(bytes)}?:error("تعذر فتح ملف PDF")}
    .onSuccess{withContext(Dispatchers.Main){Toast.makeText(context,"تم حفظ ملف PDF",Toast.LENGTH_LONG).show()}}
    .onFailure{e->withContext(Dispatchers.Main){Toast.makeText(context,"فشل حفظ PDF: ${e.message}",Toast.LENGTH_LONG).show()}}
  }
 }
 val savePdf:(String,String,List<String>)->Unit={title,fileName,lines->
  scope.launch{
   runCatching{withContext(Dispatchers.Default){
    val reference=lines.firstOrNull().orEmpty()
    FinancialDocuments.createPdf(title,reference,lines.drop(1),context.resources.getFont(R.font.noto_kufi_arabic))
   }}.onSuccess{bytes->
    pendingPdf=bytes
    (context as? MainActivity)?.setExternalActivityPending(true)
    pdfLauncher.launch(fileName)
   }.onFailure{e->Toast.makeText(context,"تعذر إنشاء PDF: ${e.message}",Toast.LENGTH_LONG).show()}
  }
 }
 val csvLauncher=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")){uri->
  (context as? MainActivity)?.setExternalActivityPending(false)
  val csv=pendingCsv
  pendingCsv=null
  if(uri!=null&&csv!=null)scope.launch(Dispatchers.IO){
   runCatching{context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use{it.write(csv)}?:error("تعذر فتح ملف CSV")}
    .onSuccess{withContext(Dispatchers.Main){Toast.makeText(context,"تم حفظ ملف CSV المتوافق مع Excel",Toast.LENGTH_LONG).show()}}
    .onFailure{e->withContext(Dispatchers.Main){Toast.makeText(context,"فشل حفظ CSV: ${e.message}",Toast.LENGTH_LONG).show()}}
  }
 }
 val saveCsv:(String,String)->Unit={fileName,csv->
  pendingCsv=csv
  (context as? MainActivity)?.setExternalActivityPending(true)
  csvLauncher.launch(fileName)
 }
 val chooseStartDate={
  val current=Calendar.getInstance().apply{timeInMillis=reportStart}
  DatePickerDialog(context,{_,year,month,day->
   reportStart=startOfDayMillis(year,month,day)
   if(reportEnd<reportStart)reportEnd=endOfDayMillis(reportStart)
  },current.get(Calendar.YEAR),current.get(Calendar.MONTH),current.get(Calendar.DAY_OF_MONTH)).show()
 }
 val chooseEndDate={
  val current=Calendar.getInstance().apply{timeInMillis=reportEnd}
  DatePickerDialog(context,{_,year,month,day->
   val selectedStart=startOfDayMillis(year,month,day)
   val selectedDate=endOfDayMillis(selectedStart)
   reportEnd=selectedDate
   if(reportStart>reportEnd)reportStart=selectedStart
  },current.get(Calendar.YEAR),current.get(Calendar.MONTH),current.get(Calendar.DAY_OF_MONTH)).show()
 }
 val backupLauncher=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){uri->
  val json=pendingBackup
  if(uri!=null&&json!=null) scope.launch(Dispatchers.IO){
   runCatching { context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use{it.write(json)} ?: error("تعذر فتح الملف للحفظ") }
    .onSuccess{withContext(Dispatchers.Main){Toast.makeText(context,"تم حفظ النسخة الاحتياطية",Toast.LENGTH_LONG).show()}}
    .onFailure{e->withContext(Dispatchers.Main){Toast.makeText(context,"فشل الحفظ: ${e.message}",Toast.LENGTH_LONG).show()}}
  }
 }
 val restoreLauncher=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
  if(uri!=null) scope.launch(Dispatchers.IO){
   runCatching {
    val json=context.contentResolver.openInputStream(uri)?.bufferedReader()?.use{it.readText()} ?: error("تعذر قراءة الملف")
    val backup=BackupCodec.decode(json)
    db.withTransaction { dao.restoreAll(backup.customers,backup.categories,backup.sales,backup.payments,backup.stockEntries,backup.auditLogs,backup.storedCards) }
   }.onSuccess{withContext(Dispatchers.Main){Toast.makeText(context,"تمت استعادة البيانات بنجاح",Toast.LENGTH_LONG).show()}}
    .onFailure{e->withContext(Dispatchers.Main){Toast.makeText(context,"تعذرت الاستعادة: ${e.message}",Toast.LENGTH_LONG).show()}}
  }
 }
 val debts=customers.associate{c->c.id to (sales.filter{it.customerId==c.id}.sumOf{it.total-it.paid}-payments.filter{it.customerId==c.id}.sumOf{it.amount})}
  val totalDebt=debts.values.filter{it>0.0}.sum()
  val totalCredit=debts.values.filter{it<0.0}.sumOf{kotlin.math.abs(it)}
  val today=SimpleDateFormat("yyyyMMdd",Locale.US).format(Date())
  val todaySales=sales.filter{SimpleDateFormat("yyyyMMdd",Locale.US).format(Date(it.createdAt))==today}
  val todayPayments=payments.filter{SimpleDateFormat("yyyyMMdd",Locale.US).format(Date(it.createdAt))==today}
  val daySales=todaySales.sumOf{it.total}
  val dayCollection=todaySales.sumOf{it.paid}+todayPayments.sumOf{it.amount}
  val totalCollected=sales.sumOf{it.paid}+payments.sumOf{it.amount}
  val inventorySummaries=remember(categories,stockEntries,sales){InventoryAccounting.summarize(categories,stockEntries,sales)}
  val inventoryByCategory=remember(inventorySummaries){inventorySummaries.associate{it.categoryId to it.availableUnits}}
  val trackedSales=remember(sales){sales.filter{it.inventoryTracked}}
  val historicalSalesCount=sales.count{!it.inventoryTracked}
  val totalInventoryValue=inventorySummaries.sumOf{it.inventoryValue}
  val totalGrossProfit=InventoryAccounting.grossProfit(trackedSales)

 Scaffold(containerColor=Ink,bottomBar={
  NavigationBar(containerColor=Panel){listOf("الرئيسية","العملاء","المخزون","العمليات","المزيد").forEach{label->
   NavigationBarItem(selected=tab==label,onClick={tab=label},icon={Icon(when(label){"الرئيسية"->Icons.Default.Dashboard;"العملاء"->Icons.Default.People;"المخزون"->Icons.Default.Inventory2;"العمليات"->Icons.Default.ReceiptLong;"التقارير"->Icons.Default.Assessment;"السجل"->Icons.Default.History;"الكروت"->Icons.Default.SimCard;"المزيد"->Icons.Default.Menu;else->Icons.Default.SimCard},null)},label={Text(label)})
  }}
 },floatingActionButton={if(tab=="العملاء"||tab=="الفئات"||tab=="العمليات"||tab=="المخزون")FloatingActionButton(onClick={dialog=when(tab){"العملاء"->"عميل";"الفئات"->"فئة";"المخزون"->"مخزون";else->"بيع"}},containerColor=Teal,contentColor=Ink){Icon(Icons.Default.Add,null)}}){pad->
  Column(Modifier.fillMaxSize().padding(pad).padding(horizontal=16.dp)){
   Row(Modifier.fillMaxWidth().padding(vertical=18.dp),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
    Column{Text("حساب الشبكة",fontSize=23.sp,fontWeight=FontWeight.ExtraBold);Text("إدارة الديون والكروت اليومية",color=Muted,fontSize=12.sp)}
    Row(verticalAlignment=Alignment.CenterVertically){
     IconButton(onClick={scope.launch{
      runCatching{
       val data=BackupPayload(dao.allCustomers(),dao.allCategories(),dao.allSales(),dao.allPayments(),dao.allStockEntries(),dao.allAuditLogs(),dao.allStoredCards())
       pendingBackup=BackupCodec.encode(data)
       withContext(Dispatchers.Main){backupLauncher.launch("hisab-network-backup-${SimpleDateFormat("yyyyMMdd-HHmm",Locale.US).format(Date())}.json")}
      }.onFailure{e->Toast.makeText(context,"تعذر إعداد النسخة: ${e.message}",Toast.LENGTH_LONG).show()}
     }}){Icon(Icons.Default.CloudUpload,null,tint=Teal)}
     IconButton(onClick={restoreLauncher.launch(arrayOf("application/json","text/json"))}){Icon(Icons.Default.CloudDownload,null,tint=Teal)}
     IconButton(onClick=onLock){Icon(Icons.Default.Lock,null,tint=Muted)}
    }
   }
   when(tab){
    "الرئيسية"->LazyColumn(verticalArrangement=Arrangement.spacedBy(12.dp)){
     item{Text("ملخص الشبكة",color=Muted)}
     item{Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){Metric("إجمالي الديون",money(totalDebt),Modifier.weight(1f),Color(0xFFFF8585));Metric("مبيعات اليوم",money(daySales),Modifier.weight(1f),Teal)}}
     item{Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){Metric("تحصيل اليوم",money(dayCollection),Modifier.weight(1f),Teal);Metric("رصيد دائن",money(totalCredit),Modifier.weight(1f),Teal)}}
      item{Metric("عدد العملاء",customers.size.toString(),Modifier.fillMaxWidth())}
     item{Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){Metric("إجمالي المبيعات",money(sales.sumOf{it.total}),Modifier.weight(1f));Metric("إجمالي التحصيل",money(totalCollected),Modifier.weight(1f),Teal)}}
     item{Button(onClick={dialog="بيع"},modifier=Modifier.fillMaxWidth()){Text("＋ تسجيل بيع كروت")}}
     item{Button(onClick={dialog="تسديد"},modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=Panel)){Text("＋ تسجيل تسديد")}}
     item{Text("أعلى العملاء مديونية",fontWeight=FontWeight.Bold,fontSize=18.sp)}
     items(customers.filter{(debts[it.id]?:0.0)>0.0}.sortedByDescending{debts[it.id]?:0.0}.take(8)){c->CustomerRow(c,debts[c.id]?:0.0){selected=c.id;dialog="كشف"}}
     item{Text("النسخ الاحتياطي: اضغط رمز السحابة للحفظ أو الاستعادة. اختر Google Drive من نافذة الملفات لحفظ النسخة سحابياً.",color=Muted,fontSize=11.sp)}
    }
    "العملاء"->Column{
     OutlinedTextField(query,{query=it},modifier=Modifier.fillMaxWidth(),placeholder={Text("ابحث عن عميل")},singleLine=true)
     LazyColumn{
      val filtered=customers.filter{it.name.contains(query,true)||it.phone.contains(query)}
      if(filtered.isEmpty())item{Text(if(query.isBlank())"لا يوجد عملاء بعد. اضغط + لإضافة أول عميل." else "لا توجد نتائج مطابقة.",color=Muted,modifier=Modifier.padding(18.dp))}
      items(filtered){c->CustomerRow(c,debts[c.id]?:0.0){selected=c.id;dialog="كشف"}}
     }
    }
    "المخزون"->InventoryScreen(
     categories=categories,
     summaries=inventorySummaries,
     stockEntries=stockEntries,
     trackedSales=trackedSales,
     historicalSalesCount=historicalSalesCount,
     onAddStock={dialog="مخزون"},
     onVoidStockEntry={id->voidTarget="STOCK" to id},
     onExportInventory={saveCsv("inventory-${dateKey(System.currentTimeMillis())}.csv",InventoryAccounting.inventoryCsv(inventorySummaries))},
     onExportStockEntries={saveCsv("stock-entries-${dateKey(System.currentTimeMillis())}.csv",InventoryAccounting.stockEntriesCsv(stockEntries))},
     onExportProfit={saveCsv("sales-profit-${dateKey(System.currentTimeMillis())}.csv",InventoryAccounting.salesProfitCsv(sales))}
    )
    "السجل"->AuditLogScreen(auditLogs,onExport={saveCsv("audit-log-${dateKey(System.currentTimeMillis())}.csv",AuditLogCsv.encode(auditLogs))})
   "الكروت"->StoredCardsScreen(cards=storedCards,categories=categories,customers=customers,onImport={category,raw->scope.launch{runCatching{dao.importStoredCards(category,raw.lineSequence().toList())}.onSuccess{count->Toast.makeText(context,"تمت إضافة $count كرت جديد",Toast.LENGTH_LONG).show()}.onFailure{e->Toast.makeText(context,"تعذرت إضافة الكروت: ${e.message}",Toast.LENGTH_LONG).show()}}},onShare={text->val send=Intent(Intent.ACTION_SEND).apply{type="text/plain";putExtra(Intent.EXTRA_TEXT,text)};(context as? MainActivity)?.setExternalActivityPending(true);shareLauncher.launch(Intent.createChooser(send,"إرسال أرقام الكروت"))},onSend={customerId,ids,paid,note,date->scope.launch{runCatching{dao.sendStoredCardsWithSale(customerId,ids,paid,note,date)}.onSuccess{result->Toast.makeText(context,if(result is InventorySaleResult.Saved)"تم إرسال الكروت وتسجيل البيع" else "تعذر إرسال الكروت؛ تحقق من أنها متاحة وتنتمي إلى فئة واحدة",Toast.LENGTH_LONG).show()}.onFailure{e->Toast.makeText(context,"تعذر إرسال الكروت: ${e.message}",Toast.LENGTH_LONG).show()}}})
   "المزيد"->LazyColumn(verticalArrangement=Arrangement.spacedBy(10.dp)){
    item{Text("المزيد من الأقسام",fontSize=21.sp,fontWeight=FontWeight.Bold)}
    item{OutlinedButton(onClick={tab="الكروت"},modifier=Modifier.fillMaxWidth()){Icon(Icons.Default.SimCard,null);Spacer(Modifier.width(8.dp));Text("إدارة الكروت المحفوظة")}}
    item{OutlinedButton(onClick={tab="الفئات"},modifier=Modifier.fillMaxWidth()){Icon(Icons.Default.SimCard,null);Spacer(Modifier.width(8.dp));Text("إدارة فئات الكروت")}}
    item{OutlinedButton(onClick={tab="التقارير"},modifier=Modifier.fillMaxWidth()){Icon(Icons.Default.Assessment,null);Spacer(Modifier.width(8.dp));Text("التقارير المالية")}}
    item{OutlinedButton(onClick={tab="السجل"},modifier=Modifier.fillMaxWidth()){Icon(Icons.Default.History,null);Spacer(Modifier.width(8.dp));Text("سجل التدقيق")}}
    item{OutlinedButton(onClick={tab="الإعدادات"},modifier=Modifier.fillMaxWidth()){Icon(Icons.Default.Settings,null);Spacer(Modifier.width(8.dp));Text("إعدادات التطبيق")}}
   }
   "الإعدادات"->LazyColumn(verticalArrangement=Arrangement.spacedBy(12.dp)){
    item{Text("إعدادات التطبيق",fontSize=21.sp,fontWeight=FontWeight.Bold)}
    item{Card(colors=CardDefaults.cardColors(containerColor=Panel)){Row(Modifier.fillMaxWidth().padding(16.dp),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("مظهر التطبيق",fontWeight=FontWeight.Bold);Text(if(isDarkTheme)"الوضع الداكن" else "الوضع الفاتح",color=Muted,fontSize=12.sp)};Switch(checked=isDarkTheme,onCheckedChange=onThemeChange)}}}
    item{Text("يمكن تغيير المظهر في أي وقت، وسيتم حفظ اختيارك على هذا الجهاز.",color=Muted,fontSize=12.sp)}
    item{OutlinedButton(onClick=onLock,modifier=Modifier.fillMaxWidth()){Icon(Icons.Default.Lock,null);Spacer(Modifier.width(7.dp));Text("قفل التطبيق الآن")}}
    item{Text("الإصدار 1.5.0",color=Muted,fontSize=11.sp)}
   }
    "الفئات"->LazyColumn{items(categories){c->Card(colors=CardDefaults.cardColors(containerColor=Panel),modifier=Modifier.fillMaxWidth().padding(vertical=5.dp)){Row(Modifier.padding(12.dp).fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){Column(Modifier.weight(1f)){Text(c.name,fontWeight=FontWeight.Bold);Text("الصلاحية: "+c.validity.ifBlank{"غير محددة"},color=Muted,fontSize=12.sp);Text(if(c.active)"نشطة" else "موقوفة",color=Muted,fontSize=11.sp)};Text(money(c.price),color=Teal,fontWeight=FontWeight.Bold);IconButton(onClick={editingCategory=c}){Icon(Icons.Default.Edit,null,tint=Teal)}}}}}
    "العمليات"->LazyColumn(verticalArrangement=Arrangement.spacedBy(7.dp)){
     item{Text("فواتير البيع",fontWeight=FontWeight.Bold,fontSize=18.sp)}
     if(sales.isEmpty())item{Text("لا توجد مبيعات مسجلة بعد.",color=Muted)}
     items(sales){sale->
      val customer=customers.find{it.id==sale.customerId}
      Card(colors=CardDefaults.cardColors(containerColor=Panel),modifier=Modifier.fillMaxWidth()){
       Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
        Text(customer?.name?:"عميل",fontWeight=FontWeight.Bold)
        Text("${sale.categoryName} × ${sale.quantity} • ${money(sale.total)}",color=Teal)
        Text("المدفوع عند البيع ${money(sale.paid)} • المتبقي عند البيع ${money(sale.total-sale.paid)}",color=Muted,fontSize=12.sp)
        Text("فاتورة: ${FinancialDocuments.invoiceNumber(sale)} • ${stamp(sale.createdAt)}",color=Muted,fontSize=11.sp)
        OutlinedButton(onClick={editingSale=sale},modifier=Modifier.fillMaxWidth()){Icon(Icons.Default.Edit,null);Spacer(Modifier.width(6.dp));Text("تعديل العملية")}
        OutlinedButton(onClick={savePdf("فاتورة بيع","invoice-${FinancialDocuments.invoiceNumber(sale)}.pdf",FinancialDocuments.invoiceLines(sale,customer))},modifier=Modifier.fillMaxWidth()){
         Icon(Icons.Default.PictureAsPdf,null);Spacer(Modifier.width(6.dp));Text("حفظ الفاتورة PDF للطباعة")
        }
        OutlinedButton(onClick={voidTarget="SALE" to sale.id},modifier=Modifier.fillMaxWidth()){Text("إلغاء الفاتورة مع الاحتفاظ بالسجل") }
       }
      }
     }
     item{Text("إيصالات التسديد",fontWeight=FontWeight.Bold,fontSize=18.sp,modifier=Modifier.padding(top=10.dp))}
     if(payments.isEmpty())item{Text("لا توجد تسديدات مسجلة بعد.",color=Muted)}
     items(payments){payment->
      val customer=customers.find{it.id==payment.customerId}
      Card(colors=CardDefaults.cardColors(containerColor=Panel),modifier=Modifier.fillMaxWidth()){
       Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
        Text(customer?.name?.let{"تسديد • $it"}?:"تسديد • عميل",fontWeight=FontWeight.Bold)
        Text(money(payment.amount),color=Teal,fontWeight=FontWeight.Bold)
        Text("${payment.method} • ${stamp(payment.createdAt)}",color=Muted,fontSize=12.sp)
        Text("إيصال: ${FinancialDocuments.receiptNumber(payment)}",color=Muted,fontSize=11.sp)
        if(payment.note.isNotBlank())Text(payment.note,color=Muted)
        OutlinedButton(onClick={editingPayment=payment},modifier=Modifier.fillMaxWidth()){Icon(Icons.Default.Edit,null);Spacer(Modifier.width(6.dp));Text("تعديل العملية")}
        OutlinedButton(onClick={savePdf("إيصال تسديد","receipt-${FinancialDocuments.receiptNumber(payment)}.pdf",FinancialDocuments.receiptLines(payment,customer))},modifier=Modifier.fillMaxWidth()){
         Icon(Icons.Default.PictureAsPdf,null);Spacer(Modifier.width(6.dp));Text("حفظ الإيصال PDF للطباعة")
        }
        OutlinedButton(onClick={voidTarget="PAYMENT" to payment.id},modifier=Modifier.fillMaxWidth()){Text("إلغاء الإيصال مع الاحتفاظ بالسجل") }
       }
      }
     }
    }
    "التقارير"->FinancialReportsScreen(
     allSales=sales,
     allPayments=payments,
     startDate=reportStart,
     endDate=reportEnd,
     startLabel=dateLabel(reportStart),
     endLabel=dateLabel(reportEnd),
     currentDebt=totalDebt,
     currentInventoryValue=totalInventoryValue,
     onChooseStart=chooseStartDate,
     onChooseEnd=chooseEndDate,
     onExport={
      val periodSales=sales.filter{it.createdAt>=reportStart&&it.createdAt<=reportEnd}
      val periodPayments=payments.filter{it.createdAt>=reportStart&&it.createdAt<=reportEnd}
      val report=FinancialDocuments.reportLines(reportStart,reportEnd,periodSales,periodPayments,totalDebt,totalInventoryValue)
      savePdf("التقرير المالي","financial-report-${dateKey(reportStart)}-${dateKey(reportEnd)}.pdf",report)
     }
    )
   }
  }
 }
 when(dialog){
  "عميل"->CustomerDialog(
   importedContact=pickedContact,
   onPickContact={
    runCatching{
     (context as? MainActivity)?.setExternalActivityPending(true)
     contactPicker.launch(Intent(Intent.ACTION_PICK,ContactsContract.CommonDataKinds.Phone.CONTENT_URI))
    }.onFailure{
     (context as? MainActivity)?.setExternalActivityPending(false)
     Toast.makeText(context,"تعذر فتح جهات الاتصال على هذا الجهاز",Toast.LENGTH_LONG).show()
    }
   },
   onDismiss={dialog="";pickedContact=null},
   onSave={n,p,a,note->scope.launch{runCatching{dao.addCustomerWithAudit(Customer(name=n,phone=p,area=a,note=note))}.onFailure{e->Toast.makeText(context,"تعذر حفظ العميل: ${e.message}",Toast.LENGTH_LONG).show()}};dialog="";pickedContact=null}
  )
  "فئة"->CategoryDialog(onDismiss={dialog=""},onSave={n,p,v->scope.launch{runCatching{dao.addCategoryWithAudit(CardCategory(name=n,price=p,validity=v))}.onFailure{e->Toast.makeText(context,"تعذر حفظ الفئة: ${e.message}",Toast.LENGTH_LONG).show()}};dialog=""})
  "مخزون"->StockEntryDialog(
   categories=categories.filter{it.active},
   onDismiss={dialog=""},
   onSave={cat,quantity,unitCost,entryType,supplier,note->
    scope.launch{
     runCatching{
      dao.addStockEntryWithAudit(StockEntry(categoryId=cat.id,categoryName=cat.name,quantity=quantity,unitCost=unitCost,totalCost=quantity*unitCost,entryType=entryType,supplier=supplier,note=note))
     }.onSuccess{Toast.makeText(context,"تم تحديث المخزون بنجاح",Toast.LENGTH_SHORT).show()}
      .onFailure{e->Toast.makeText(context,"تعذر حفظ المخزون: ${e.message}",Toast.LENGTH_LONG).show()}
    }
    dialog=""
   }
  )
  "بيع"->SaleDialog(customers,categories.filter{it.active},inventoryByCategory,onDismiss={dialog=""},onSave={cid,cat,qty,price,paid,note,createdAt->
   scope.launch{
    runCatching{dao.addSaleWithInventory(Sale(customerId=cid,categoryId=cat.id,categoryName=cat.name,unitPrice=price,quantity=qty,total=qty*price,paid=paid,note=note,createdAt=createdAt))}
     .onSuccess{result->when(result){
      is InventorySaleResult.Saved->Toast.makeText(context,"تم تسجيل البيع • المتبقي في المخزون: ${result.remainingStock}",Toast.LENGTH_SHORT).show()
      is InventorySaleResult.InsufficientStock->Toast.makeText(context,"الكمية المطلوبة أكبر من المخزون المتاح (${result.available} كرت)",Toast.LENGTH_LONG).show()
     }}
     .onFailure{e->Toast.makeText(context,"تعذر تسجيل البيع: ${e.message}",Toast.LENGTH_LONG).show()}
   }
   dialog=""
  })
  "تسديد"->PaymentDialog(customers,onDismiss={dialog=""},onSave={cid,amount,method,note,createdAt->scope.launch{
   runCatching{dao.addPaymentWithAudit(Payment(customerId=cid,amount=amount,method=method,note=note,createdAt=createdAt))}
    .onSuccess{saved->Toast.makeText(context,if(saved)"تم تسجيل التسديد" else "مبلغ التسديد يتجاوز الدين المتبقي",Toast.LENGTH_LONG).show()}
    .onFailure{e->Toast.makeText(context,"تعذر تسجيل التسديد: ${e.message}",Toast.LENGTH_LONG).show()}
  };dialog=""})
  "كشف"->{
   val c=customers.find{it.id==selected}
   if(c!=null){
    val customerSales=sales.filter{it.customerId==c.id}
    val customerPayments=payments.filter{it.customerId==c.id}
    val balance=debts[c.id]?:0.0
    val history=(customerSales.map{it.createdAt to ("بيع "+it.categoryName+" × "+it.quantity+" • "+money(it.total)+" • مدفوع "+money(it.paid))}+customerPayments.map{it.createdAt to ("تسديد "+money(it.amount)+" • "+it.method)}).sortedByDescending{it.first}
    Dialog(onDismissRequest={dialog=""}){
     Card(modifier=Modifier.fillMaxWidth().heightIn(max=680.dp),colors=CardDefaults.cardColors(containerColor=Panel),shape=RoundedCornerShape(22.dp)){
      Column(Modifier.fillMaxWidth().padding(18.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
       Text("كشف حساب العميل",fontSize=20.sp,fontWeight=FontWeight.Bold)
       Text(c.name,fontSize=18.sp,color=Teal,fontWeight=FontWeight.Bold)
       Text("الهاتف: "+c.phone.ifBlank{"—"}+" • المنطقة: "+c.area.ifBlank{"—"},color=Muted,fontSize=12.sp)
       Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
        Metric(if(balance<0)"رصيد دائن" else "الرصيد",money(kotlin.math.abs(balance)),Modifier.weight(1f),if(balance>0)Color(0xFFFF8585) else Teal)
        Metric("إجمالي المبيعات",money(customerSales.sumOf{it.total}),Modifier.weight(1f))
       }
       Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
        Metric("المدفوع مقدماً",money(customerSales.sumOf{it.paid}),Modifier.weight(1f),Teal)
        Metric("التسديدات",money(customerPayments.sumOf{it.amount}),Modifier.weight(1f),Teal)
       }
       HorizontalDivider(color=Muted.copy(alpha=.25f))
       Text("سجل الحركات • "+history.size,fontWeight=FontWeight.Bold)
       if(history.isEmpty())Text("لا توجد حركات مسجلة لهذا العميل.",color=Muted)
       else LazyColumn(Modifier.heightIn(max=230.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
        items(history){entry->
         Column(Modifier.fillMaxWidth().padding(vertical=4.dp)){
          Text(entry.second,fontSize=13.sp)
          Text(stamp(entry.first),fontSize=11.sp,color=Muted)
         }
         HorizontalDivider(color=Muted.copy(alpha=.15f))
        }
       }
       OutlinedButton(modifier=Modifier.fillMaxWidth(),onClick={dialog="";editingCustomer=c}){Icon(Icons.Default.Edit,null);Spacer(Modifier.width(6.dp));Text("تعديل بيانات العميل")}
       Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
        OutlinedButton(modifier=Modifier.weight(1f),onClick={
         val body=buildCustomerStatement(c,customerSales,customerPayments,balance)
         val send=Intent(Intent.ACTION_SEND).apply{
          type="text/plain"
          putExtra(Intent.EXTRA_SUBJECT,"كشف حساب "+c.name)
          putExtra(Intent.EXTRA_TEXT,body)
         }
         (context as? MainActivity)?.setExternalActivityPending(true)
         shareLauncher.launch(Intent.createChooser(send,"مشاركة كشف الحساب"))
        }){Text("مشاركة الكشف")}
        Button(modifier=Modifier.weight(1f),onClick={dialog="تسديد"}){Text("تسجيل تسديد")}
       }
       OutlinedButton(modifier=Modifier.fillMaxWidth(),onClick={
         val lines=buildCustomerStatement(c,customerSales,customerPayments,balance).lines()
         savePdf("كشف حساب العميل","statement-customer-${c.id}.pdf",lines)
        }){Icon(Icons.Default.PictureAsPdf,null);Spacer(Modifier.width(6.dp));Text("حفظ كشف الحساب PDF")}
        TextButton(modifier=Modifier.align(Alignment.End),onClick={dialog=""}){Text("إغلاق")}
      }
     }
    }
   }
  }
 }
 if(editingCustomer!=null){
  val target=editingCustomer!!
  CustomerEditDialog(customer=target,onDismiss={editingCustomer=null},onSave={updated->
   editingCustomer=null
   scope.launch{runCatching{dao.editCustomerWithAudit(updated)}.onSuccess{ok->Toast.makeText(context,if(ok)"تم تعديل بيانات العميل" else "تعذر تعديل العميل",Toast.LENGTH_LONG).show()}.onFailure{e->Toast.makeText(context,"تعذر تعديل العميل: "+e.message,Toast.LENGTH_LONG).show()}}
  })
 }
 if(editingCategory!=null){
  val target=editingCategory!!
  CategoryEditDialog(category=target,onDismiss={editingCategory=null},onSave={updated->
   editingCategory=null
   scope.launch{runCatching{dao.editCategoryWithAudit(updated)}.onSuccess{ok->Toast.makeText(context,if(ok)"تم تعديل الفئة" else "تعذر تعديل الفئة",Toast.LENGTH_LONG).show()}.onFailure{e->Toast.makeText(context,"تعذر تعديل الفئة: "+e.message,Toast.LENGTH_LONG).show()}}
  })
 }
 if(editingSale!=null){
  val target=editingSale!!
  SaleDialog(customers,categories.filter{it.active||it.id==target.categoryId},inventoryByCategory,onDismiss={editingSale=null},initial=target,onSave={cid,cat,qty,price,paid,note,date->
   editingSale=null
   val updated=target.copy(customerId=cid,categoryId=cat.id,categoryName=cat.name,quantity=qty,unitPrice=price,total=qty*price,paid=paid,note=note,createdAt=date)
   scope.launch{runCatching{dao.editSaleWithAudit(updated)}.onSuccess{ok->Toast.makeText(context,if(ok)"تم تعديل العملية" else "تعذر التعديل؛ تحقق من المخزون والمبالغ",Toast.LENGTH_LONG).show()}.onFailure{e->Toast.makeText(context,"تعذر تعديل العملية: "+e.message,Toast.LENGTH_LONG).show()}}
  })
 }
 if(editingPayment!=null){
  val target=editingPayment!!
  PaymentDialog(customers,onDismiss={editingPayment=null},initial=target,onSave={cid,amount,method,note,date->
   editingPayment=null
   val updated=target.copy(customerId=cid,amount=amount,method=method,note=note,createdAt=date)
   scope.launch{runCatching{dao.editPaymentWithAudit(updated)}.onSuccess{ok->Toast.makeText(context,if(ok)"تم تعديل التسديد" else "تعذر التعديل؛ تحقق من رصيد العميل",Toast.LENGTH_LONG).show()}.onFailure{e->Toast.makeText(context,"تعذر تعديل التسديد: "+e.message,Toast.LENGTH_LONG).show()}}
  })
 }
 if(voidTarget!=null){
  val target=voidTarget!!
  AlertDialog(
   onDismissRequest={voidTarget=null;voidReason=""},
   title={Text("تأكيد إلغاء العملية")},
   text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
    Text("لن تُحذف العملية من قاعدة البيانات. سيُستبعد أثرها من الحسابات والمخزون، وسيُحفظ سبب الإلغاء في سجل التعديلات.")
    OutlinedTextField(value=voidReason,onValueChange={voidReason=it},label={Text("سبب الإلغاء *")},modifier=Modifier.fillMaxWidth())
   }},
   confirmButton={TextButton(enabled=voidReason.isNotBlank(),onClick={
    val reason=voidReason.trim()
    voidTarget=null;voidReason=""
    scope.launch{
     runCatching{
      when(target.first){
       "SALE"->dao.voidSale(target.second,reason)
       "PAYMENT"->dao.voidPayment(target.second,reason)
       "STOCK"->dao.voidStockEntry(target.second,reason)
       else->false
      }
     }.onSuccess{success->
      Toast.makeText(context,when{
       success->"تم الإلغاء وحفظ الأثر في السجل"
       target.first=="STOCK"->"لا يمكن إلغاء القيد: الكمية مرتبطة بمبيعات قائمة"
       else->"العملية ملغاة مسبقاً أو غير موجودة"
      },Toast.LENGTH_LONG).show()
     }.onFailure{e->Toast.makeText(context,"تعذر الإلغاء: ${e.message}",Toast.LENGTH_LONG).show()}
    }
   }){Text("تأكيد الإلغاء")}},
   dismissButton={TextButton(onClick={voidTarget=null;voidReason=""}){Text("تراجع")}}
  )
 }
}

@Composable private fun CustomerDialog(importedContact:Pair<String,String>?,onPickContact:()->Unit,onDismiss:()->Unit,onSave:(String,String,String,String)->Unit){
 var name by remember{mutableStateOf("")};var phone by remember{mutableStateOf("")};var area by remember{mutableStateOf("")};var note by remember{mutableStateOf("")}
 LaunchedEffect(importedContact){importedContact?.let{name=it.first;phone=it.second}}
 AlertDialog(onDismissRequest=onDismiss,title={Text("إضافة عميل")},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
  OutlinedButton(onClick=onPickContact,modifier=Modifier.fillMaxWidth()){Icon(Icons.Default.PersonSearch,null);Spacer(Modifier.width(8.dp));Text("اختيار من جهات الاتصال")}
  OutlinedTextField(name,{name=it},label={Text("اسم العميل *")},singleLine=true,modifier=Modifier.fillMaxWidth())
  OutlinedTextField(phone,{phone=it},label={Text("رقم الهاتف")},singleLine=true,modifier=Modifier.fillMaxWidth(),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Phone))
  OutlinedTextField(area,{area=it},label={Text("المنطقة")},singleLine=true,modifier=Modifier.fillMaxWidth())
  OutlinedTextField(note,{note=it},label={Text("ملاحظات")},modifier=Modifier.fillMaxWidth())
 }},confirmButton={TextButton(enabled=name.isNotBlank(),onClick={onSave(name.trim(),phone.trim(),area.trim(),note.trim())}){Text("حفظ العميل")}},dismissButton={TextButton(onClick=onDismiss){Text("إلغاء")}})
}
@Composable private fun CategoryDialog(onDismiss:()->Unit,onSave:(String,Double,String)->Unit){
 var name by remember{mutableStateOf("")};var price by remember{mutableStateOf("")};var validity by remember{mutableStateOf("")}
 AlertDialog(onDismissRequest=onDismiss,title={Text("إضافة فئة كرت")},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){OutlinedTextField(name,{name=it},label={Text("اسم الفئة")});OutlinedTextField(price,{price=it},label={Text("السعر بالريال اليمني")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal));OutlinedTextField(validity,{validity=it},label={Text("مدة الصلاحية")})}},confirmButton={TextButton(enabled=name.isNotBlank()&&(price.toDoubleOrNull()?:0.0)>0,onClick={onSave(name,price.toDouble(),validity)}){Text("حفظ")}},dismissButton={TextButton(onClick=onDismiss){Text("إلغاء")}})
}
@Composable private fun SaleDialog(customers:List<Customer>,categories:List<CardCategory>,stockByCategory:Map<Long,Int>,onDismiss:()->Unit,onSave:(Long,CardCategory,Int,Double,Double,String,Long)->Unit,initial:Sale?=null){
 val context=LocalContext.current
 var cid by remember(initial?.id){mutableLongStateOf(initial?.customerId?:customers.firstOrNull()?.id?:0)};var catId by remember(initial?.id){mutableLongStateOf(initial?.categoryId?:categories.firstOrNull()?.id?:0)};var qty by remember(initial?.id){mutableStateOf(initial?.quantity?.toString()?: "1")};var price by remember(initial?.id){mutableStateOf(initial?.unitPrice?.toString()?:categories.firstOrNull()?.price?.toString()?: "")};var paid by remember(initial?.id){mutableStateOf(initial?.paid?.toString()?: "0")};var note by remember(initial?.id){mutableStateOf(initial?.note?: "")};var createdAt by remember(initial?.id){mutableLongStateOf(initial?.createdAt?:System.currentTimeMillis())}
 val cat=categories.find{it.id==catId};val q=qty.toIntOrNull()?:0;val p=price.toDoubleOrNull()?:0.0;val paidValue=paid.toDoubleOrNull()?:-1.0
 val baseAvailable=cat?.let{stockByCategory[it.id]?:0}?:0
 val available=if(initial!=null&&!initial.inventoryTracked)Int.MAX_VALUE else baseAvailable+if(initial?.inventoryTracked==true&&initial.categoryId==cat?.id)initial.quantity else 0
 val valid=customers.isNotEmpty()&&cat!=null&&q>0&&q<=available&&p>0&&paidValue>=0&&paidValue<=q*p
 AlertDialog(onDismissRequest=onDismiss,title={Text(if(initial==null)"تسجيل بيع كروت" else "تعديل فاتورة بيع")},text={Column(verticalArrangement=Arrangement.spacedBy(7.dp)){
  Text("العميل");var customerMenu by remember{mutableStateOf(false)};Box{OutlinedButton(onClick={customerMenu=true},modifier=Modifier.fillMaxWidth()){Text(customers.find{it.id==cid}?.name?:"اختر العميل")};DropdownMenu(customerMenu,{customerMenu=false}){customers.forEach{DropdownMenuItem(text={Text(it.name)},onClick={cid=it.id;customerMenu=false})}}}
  Text("فئة الكرت");var categoryMenu by remember{mutableStateOf(false)};Box{OutlinedButton(onClick={categoryMenu=true},modifier=Modifier.fillMaxWidth()){Text(cat?.name?:"اختر الفئة")};DropdownMenu(categoryMenu,{categoryMenu=false}){categories.forEach{DropdownMenuItem(text={Text("${it.name} • ${money(it.price)}")},onClick={catId=it.id;price=it.price.toString();categoryMenu=false})}}}
  Text(if(initial!=null&&!initial.inventoryTracked)"عملية قديمة غير مرتبطة بمخزون الكروت" else "المخزون المتاح: ${available} كرت",color=if(available>0)Teal else Color(0xFFFF8585),fontWeight=FontWeight.Bold)
  OutlinedTextField(qty,{qty=it},label={Text("الكمية")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number))
  if(q>available&&q>0)Text("الكمية المطلوبة تتجاوز المخزون المتاح.",color=Color(0xFFFF8585),fontSize=12.sp)
  OutlinedTextField(price,{price=it},label={Text("سعر الوحدة")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal))
  OutlinedTextField(paid,{paid=it},label={Text("المدفوع الآن")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal))
  OutlinedTextField(note,{note=it},label={Text("ملاحظات / رقم الكرت")})
  OutlinedButton(onClick={val cal=Calendar.getInstance().apply{timeInMillis=createdAt};DatePickerDialog(context,{_,year,month,day->createdAt=Calendar.getInstance().apply{set(Calendar.YEAR,year);set(Calendar.MONTH,month);set(Calendar.DAY_OF_MONTH,day);set(Calendar.HOUR_OF_DAY,12);set(Calendar.MINUTE,0);set(Calendar.SECOND,0);set(Calendar.MILLISECOND,0)}.timeInMillis},cal.get(Calendar.YEAR),cal.get(Calendar.MONTH),cal.get(Calendar.DAY_OF_MONTH)).show()},modifier=Modifier.fillMaxWidth()){Text("تاريخ العملية: "+dateLabel(createdAt))}
  Text("الإجمالي: ${money(q*p)}    المتبقي: ${money((q*p-paidValue.coerceAtLeast(0.0)).coerceAtLeast(0.0))}",color=Teal,fontWeight=FontWeight.Bold)
 }},confirmButton={TextButton(enabled=valid,onClick={onSave(cid,cat!!,q,p,paidValue,note,createdAt)}){Text(if(initial==null)"حفظ البيع" else "حفظ التعديلات")}},dismissButton={TextButton(onClick=onDismiss){Text("إلغاء")}})
}
@Composable private fun PaymentDialog(customers:List<Customer>,onDismiss:()->Unit,onSave:(Long,Double,String,String,Long)->Unit,initial:Payment?=null){
 val context=LocalContext.current
 var cid by remember(initial?.id){mutableLongStateOf(initial?.customerId?:customers.firstOrNull()?.id?:0)};var amount by remember(initial?.id){mutableStateOf(initial?.amount?.toString()?: "")};var method by remember(initial?.id){mutableStateOf(initial?.method?: "نقداً")};var note by remember(initial?.id){mutableStateOf(initial?.note?: "")};var createdAt by remember(initial?.id){mutableLongStateOf(initial?.createdAt?:System.currentTimeMillis())};var menu by remember{mutableStateOf(false)}
 AlertDialog(onDismissRequest=onDismiss,title={Text(if(initial==null)"تسجيل تسديد" else "تعديل إيصال تسديد")},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){Box{OutlinedButton(onClick={menu=true},modifier=Modifier.fillMaxWidth()){Text(customers.find{it.id==cid}?.name?:"اختر العميل")};DropdownMenu(menu,{menu=false}){customers.forEach{DropdownMenuItem(text={Text(it.name)},onClick={cid=it.id;menu=false})}}};OutlinedTextField(amount,{amount=it},label={Text("مبلغ التسديد")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal));OutlinedTextField(method,{method=it},label={Text("طريقة الدفع")});OutlinedTextField(note,{note=it},label={Text("ملاحظات / رقم إيصال")});OutlinedButton(onClick={val cal=Calendar.getInstance().apply{timeInMillis=createdAt};DatePickerDialog(context,{_,year,month,day->createdAt=Calendar.getInstance().apply{set(Calendar.YEAR,year);set(Calendar.MONTH,month);set(Calendar.DAY_OF_MONTH,day);set(Calendar.HOUR_OF_DAY,12);set(Calendar.MINUTE,0);set(Calendar.SECOND,0);set(Calendar.MILLISECOND,0)}.timeInMillis},cal.get(Calendar.YEAR),cal.get(Calendar.MONTH),cal.get(Calendar.DAY_OF_MONTH)).show()},modifier=Modifier.fillMaxWidth()){Text("تاريخ العملية: "+dateLabel(createdAt))}}},confirmButton={TextButton(enabled=cid>0&&(amount.toDoubleOrNull()?:0.0)>0,onClick={onSave(cid,amount.toDouble(),method,note,createdAt)}){Text(if(initial==null)"حفظ التسديد" else "حفظ التعديلات")}},dismissButton={TextButton(onClick=onDismiss){Text("إلغاء")}})
}
@Composable private fun Metric(label:String,value:String,modifier:Modifier=Modifier,color:Color=MaterialTheme.colorScheme.onSurface){Card(modifier,colors=CardDefaults.cardColors(containerColor=Panel),shape=RoundedCornerShape(18.dp)){Column(Modifier.padding(16.dp)){Text(label,color=Muted,fontSize=12.sp);Spacer(Modifier.height(10.dp));Text(value,color=color,fontSize=20.sp,fontWeight=FontWeight.Bold)}}}
@Composable private fun CustomerRow(c:Customer,debt:Double,onClick:()->Unit){Card(onClick=onClick,modifier=Modifier.fillMaxWidth().padding(vertical=5.dp),colors=CardDefaults.cardColors(containerColor=Panel)){Row(Modifier.padding(14.dp).fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){Column{Text(c.name,fontWeight=FontWeight.Bold);Text(c.phone.ifBlank{c.area},color=Muted,fontSize=12.sp)};Text(if(debt<0)"له رصيد: "+money(kotlin.math.abs(debt)) else money(debt),color=if(debt>0)Color(0xFFFF8585)else Teal,fontWeight=FontWeight.Bold)}}}
private fun buildCustomerStatement(customer:Customer,sales:List<Sale>,payments:List<Payment>,balance:Double):String{
 val history=(sales.map{it.createdAt to ("بيع: "+it.categoryName+" × "+it.quantity+" | الإجمالي "+money(it.total)+" | المدفوع "+money(it.paid)+" | المتبقي "+money(it.total-it.paid))}+payments.map{it.createdAt to ("تسديد: "+money(it.amount)+" | الطريقة "+it.method)}).sortedBy{it.first}
 return buildString{
  appendLine("كشف حساب العميل")
  appendLine("الاسم: "+customer.name)
  appendLine("الهاتف: "+customer.phone.ifBlank{"—"})
  appendLine("المنطقة: "+customer.area.ifBlank{"—"})
  appendLine("إجمالي المبيعات: "+money(sales.sumOf{it.total}))
  appendLine("المدفوع مقدماً: "+money(sales.sumOf{it.paid}))
  appendLine("إجمالي التسديدات: "+money(payments.sumOf{it.amount}))
  appendLine("الرصيد المتبقي: "+money(balance))
  appendLine("")
  appendLine("تفاصيل الحركات:")
  history.forEach{appendLine(stamp(it.first)+" — "+it.second)}
 }
}
private fun startOfMonthMillis(time:Long):Long=Calendar.getInstance().apply{
 timeInMillis=time
 set(Calendar.DAY_OF_MONTH,1)
 set(Calendar.HOUR_OF_DAY,0);set(Calendar.MINUTE,0);set(Calendar.SECOND,0);set(Calendar.MILLISECOND,0)
}.timeInMillis
private fun startOfDayMillis(year:Int,month:Int,day:Int):Long=Calendar.getInstance().apply{
 set(Calendar.YEAR,year);set(Calendar.MONTH,month);set(Calendar.DAY_OF_MONTH,day)
 set(Calendar.HOUR_OF_DAY,0);set(Calendar.MINUTE,0);set(Calendar.SECOND,0);set(Calendar.MILLISECOND,0)
}.timeInMillis
private fun endOfDayMillis(time:Long):Long=Calendar.getInstance().apply{
 timeInMillis=time
 set(Calendar.HOUR_OF_DAY,23);set(Calendar.MINUTE,59);set(Calendar.SECOND,59);set(Calendar.MILLISECOND,999)
}.timeInMillis
private fun dateLabel(time:Long)=SimpleDateFormat("yyyy/MM/dd",Locale.US).format(Date(time))
private fun dateKey(time:Long)=SimpleDateFormat("yyyyMMdd",Locale.US).format(Date(time))
private fun money(v:Double)=String.format(Locale.US,"%,.0f ر.ي",v)
private fun stamp(t:Long)=SimpleDateFormat("yyyy/MM/dd  HH:mm",Locale("ar")).format(Date(t))
