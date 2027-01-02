package ye.network.debts
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class BackupPayload(
 val customers:List<Customer>,val categories:List<CardCategory>,val sales:List<Sale>,val payments:List<Payment>,
 val stockEntries:List<StockEntry> = emptyList(),val auditLogs:List<AuditLog> = emptyList(),val storedCards:List<StoredCard> = emptyList()
)
object BackupCodec {
 fun encode(payload:BackupPayload):String {
  val root=JSONObject().put("app","HisabAlShabaka").put("schemaVersion",4)
  root.put("customers",JSONArray().apply{payload.customers.forEach{put(JSONObject().put("id",it.id).put("name",it.name).put("phone",it.phone).put("area",it.area).put("note",it.note).put("createdAt",it.createdAt))}})
  root.put("categories",JSONArray().apply{payload.categories.forEach{put(JSONObject().put("id",it.id).put("name",it.name).put("price",it.price).put("validity",it.validity).put("active",it.active))}})
  root.put("sales",JSONArray().apply{payload.sales.forEach{put(JSONObject().put("id",it.id).put("customerId",it.customerId).put("categoryId",it.categoryId).put("categoryName",it.categoryName).put("unitPrice",it.unitPrice).put("quantity",it.quantity).put("total",it.total).put("paid",it.paid).put("note",it.note).put("createdAt",it.createdAt).put("unitCostAtSale",it.unitCostAtSale).put("inventoryTracked",it.inventoryTracked).put("voided",it.voided).put("voidedAt",it.voidedAt).put("voidReason",it.voidReason))}})
  root.put("payments",JSONArray().apply{payload.payments.forEach{put(JSONObject().put("id",it.id).put("customerId",it.customerId).put("amount",it.amount).put("method",it.method).put("note",it.note).put("createdAt",it.createdAt).put("voided",it.voided).put("voidedAt",it.voidedAt).put("voidReason",it.voidReason))}})
  root.put("stockEntries",JSONArray().apply{payload.stockEntries.forEach{put(JSONObject().put("id",it.id).put("categoryId",it.categoryId).put("categoryName",it.categoryName).put("quantity",it.quantity).put("unitCost",it.unitCost).put("totalCost",it.totalCost).put("entryType",it.entryType).put("supplier",it.supplier).put("note",it.note).put("createdAt",it.createdAt).put("voided",it.voided).put("voidedAt",it.voidedAt).put("voidReason",it.voidReason))}})
  root.put("auditLogs",JSONArray().apply{payload.auditLogs.forEach{put(JSONObject().put("id",it.id).put("entityType",it.entityType).put("entityId",it.entityId).put("action",it.action).put("summary",it.summary).put("oldValue",it.oldValue).put("newValue",it.newValue).put("createdAt",it.createdAt))}})
  root.put("storedCards",JSONArray().apply{payload.storedCards.forEach{put(JSONObject().put("id",it.id).put("categoryId",it.categoryId).put("categoryName",it.categoryName).put("code",it.code).put("status",it.status).put("customerId",it.customerId).put("saleId",it.saleId).put("createdAt",it.createdAt).put("sentAt",it.sentAt))}})
  return root.toString(2)
 }
 fun decode(json:String):BackupPayload {
  val root=JSONObject(json)
  require(root.optString("app")=="HisabAlShabaka"){"ملف النسخة ليس لحساب الشبكة"}
  val schema=root.optInt("schemaVersion",1)
  require(schema in 1..4){"إصدار النسخة الاحتياطية غير مدعوم"}
  fun JSONArray.each(block:(JSONObject)->Unit){for(i in 0 until length())block(getJSONObject(i))}
  val customers=mutableListOf<Customer>()
  root.getJSONArray("customers").each{o->customers+=Customer(o.getLong("id"),o.getString("name"),o.optString("phone"),o.optString("area"),o.optString("note"),o.optLong("createdAt"))}
  val categories=mutableListOf<CardCategory>()
  root.getJSONArray("categories").each{o->categories+=CardCategory(o.getLong("id"),o.getString("name"),o.getDouble("price"),o.optString("validity"),o.optBoolean("active",true))}
  val sales=mutableListOf<Sale>()
  root.getJSONArray("sales").each{o->sales+=Sale(o.getLong("id"),o.getLong("customerId"),o.getLong("categoryId"),o.getString("categoryName"),o.getDouble("unitPrice"),o.getInt("quantity"),o.getDouble("total"),o.getDouble("paid"),o.optString("note"),o.optLong("createdAt"),if(schema>=2)o.optDouble("unitCostAtSale",0.0)else 0.0,if(schema>=2)o.optBoolean("inventoryTracked",false)else false,if(schema>=3)o.optBoolean("voided",false)else false,if(schema>=3)o.optLong("voidedAt",0L)else 0L,if(schema>=3)o.optString("voidReason","")else "")}
  val payments=mutableListOf<Payment>()
  root.getJSONArray("payments").each{o->payments+=Payment(o.getLong("id"),o.getLong("customerId"),o.getDouble("amount"),o.optString("method","نقداً"),o.optString("note"),o.optLong("createdAt"),if(schema>=3)o.optBoolean("voided",false)else false,if(schema>=3)o.optLong("voidedAt",0L)else 0L,if(schema>=3)o.optString("voidReason","")else "")}
  val stocks=mutableListOf<StockEntry>()
  if(schema>=2)root.optJSONArray("stockEntries")?.each{o->stocks+=StockEntry(o.getLong("id"),o.getLong("categoryId"),o.getString("categoryName"),o.getInt("quantity"),o.getDouble("unitCost"),o.getDouble("totalCost"),o.getString("entryType"),o.optString("supplier"),o.optString("note"),o.optLong("createdAt"),if(schema>=3)o.optBoolean("voided",false)else false,if(schema>=3)o.optLong("voidedAt",0L)else 0L,if(schema>=3)o.optString("voidReason","")else "")}
  val audit=mutableListOf<AuditLog>()
  if(schema>=3)root.optJSONArray("auditLogs")?.each{o->audit+=AuditLog(o.getLong("id"),o.getString("entityType"),o.getLong("entityId"),o.getString("action"),o.getString("summary"),o.optString("oldValue"),o.optString("newValue"),o.optLong("createdAt"))}
  require(customers.map{it.id}.toSet().size==customers.size){"توجد معرفات عملاء مكررة"}
  require(stocks.all{it.quantity>0&&it.unitCost>=0.0&&it.totalCost>=0.0}){"توجد بيانات مخزون غير صالحة"}
  require(sales.all{it.quantity>0&&it.total>=0.0&&it.paid>=0.0}){"توجد بيانات مبيعات غير صالحة"}
  val cards=mutableListOf<StoredCard>()
  if(schema>=4)root.optJSONArray("storedCards")?.each{o->cards+=StoredCard(o.getLong("id"),o.getLong("categoryId"),o.getString("categoryName"),o.getString("code"),o.optString("status","AVAILABLE"),if(o.isNull("customerId"))null else o.optLong("customerId"),if(o.isNull("saleId"))null else o.optLong("saleId"),o.optLong("createdAt"),o.optLong("sentAt"))}
  require(cards.map{it.id}.toSet().size==cards.size){"توجد معرفات كروت مكررة"}
  return BackupPayload(customers,categories,sales,payments,stocks,audit,cards)
 }
}
object PinSecurity {
 private const val PREFS="network_app_security"
 private const val SALT="pin_salt"
 private const val HASH="pin_hash"
 private const val ITERATIONS=120_000
 private const val KEY_BITS=256
 fun hasPin(context:Context):Boolean=context.getSharedPreferences(PREFS,Context.MODE_PRIVATE).contains(HASH)
 fun setPin(context:Context,pin:String){
  require(pin.length in 4..8&&pin.all(Char::isDigit))
  val salt=ByteArray(16).also{SecureRandom().nextBytes(it)}
  val hash=derive(pin,salt)
  context.getSharedPreferences(PREFS,Context.MODE_PRIVATE).edit().putString(SALT,salt.joinToString(""){"%02x".format(it)}).putString(HASH,hash.joinToString(""){"%02x".format(it)}).apply()
 }
 fun verify(context:Context,pin:String):Boolean {
  val prefs=context.getSharedPreferences(PREFS,Context.MODE_PRIVATE)
  val salt=decodeHex(prefs.getString(SALT,"")?:"")
  val expected=decodeHex(prefs.getString(HASH,"")?:"")
  if(salt.isEmpty()||expected.isEmpty())return false
  return java.security.MessageDigest.isEqual(expected,derive(pin,salt))
 }
 private fun derive(pin:String,salt:ByteArray):ByteArray {
  val spec=PBEKeySpec(pin.toCharArray(),salt,ITERATIONS,KEY_BITS)
  return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
 }
 private fun decodeHex(value:String):ByteArray=try {
  if(value.isEmpty()||value.length%2!=0)byteArrayOf() else ByteArray(value.length/2){i->value.substring(i*2,i*2+2).toInt(16).toByte()}
 }catch(_:Exception){byteArrayOf()}
}
