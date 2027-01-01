package ye.network.debts

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import org.json.JSONObject

@Entity(tableName="customers")
data class Customer(@PrimaryKey(autoGenerate=true) val id:Long=0,val name:String,val phone:String="",val area:String="",val note:String="",val createdAt:Long=System.currentTimeMillis())
@Entity(tableName="card_categories")
data class CardCategory(@PrimaryKey(autoGenerate=true) val id:Long=0,val name:String,val price:Double,val validity:String="",val active:Boolean=true)
@Entity(tableName="sales")
data class Sale(
 @PrimaryKey(autoGenerate=true) val id:Long=0,val customerId:Long,val categoryId:Long,val categoryName:String,
 val unitPrice:Double,val quantity:Int,val total:Double,val paid:Double,val note:String="",
 val createdAt:Long=System.currentTimeMillis(),
 @ColumnInfo(defaultValue="0.0") val unitCostAtSale:Double=0.0,
 @ColumnInfo(defaultValue="0") val inventoryTracked:Boolean=false,
 @ColumnInfo(defaultValue="0") val voided:Boolean=false,
 @ColumnInfo(defaultValue="0") val voidedAt:Long=0L,
 @ColumnInfo(defaultValue="''") val voidReason:String=""
)
@Entity(tableName="payments")
data class Payment(
 @PrimaryKey(autoGenerate=true) val id:Long=0,val customerId:Long,val amount:Double,
 val method:String="نقداً",val note:String="",val createdAt:Long=System.currentTimeMillis(),
 @ColumnInfo(defaultValue="0") val voided:Boolean=false,
 @ColumnInfo(defaultValue="0") val voidedAt:Long=0L,
 @ColumnInfo(defaultValue="''") val voidReason:String=""
)
@Entity(tableName="stock_entries")
data class StockEntry(
 @PrimaryKey(autoGenerate=true) val id:Long=0,val categoryId:Long,val categoryName:String,
 val quantity:Int,val unitCost:Double,val totalCost:Double,val entryType:String,
 val supplier:String="",val note:String="",val createdAt:Long=System.currentTimeMillis(),
 @ColumnInfo(defaultValue="0") val voided:Boolean=false,
 @ColumnInfo(defaultValue="0") val voidedAt:Long=0L,
 @ColumnInfo(defaultValue="''") val voidReason:String=""
)
@Entity(tableName="audit_logs")
data class AuditLog(
 @PrimaryKey(autoGenerate=true) val id:Long=0,val entityType:String,val entityId:Long,
 val action:String,val summary:String,val oldValue:String="",val newValue:String="",
 val createdAt:Long=System.currentTimeMillis()
)
sealed class InventorySaleResult {
 data class Saved(val saleId:Long,val unitCost:Double,val remainingStock:Int):InventorySaleResult()
 data class InsufficientStock(val available:Int):InventorySaleResult()
}

@Dao interface NetworkDao {
 @Query("SELECT * FROM customers ORDER BY name") fun customers():Flow<List<Customer>>
 @Query("SELECT * FROM card_categories ORDER BY price") fun categories():Flow<List<CardCategory>>
 @Query("SELECT * FROM sales WHERE voided = 0 ORDER BY createdAt DESC") fun sales():Flow<List<Sale>>
 @Query("SELECT * FROM payments WHERE voided = 0 ORDER BY createdAt DESC") fun payments():Flow<List<Payment>>
 @Query("SELECT * FROM stock_entries WHERE voided = 0 ORDER BY createdAt DESC") fun stockEntries():Flow<List<StockEntry>>
 @Query("SELECT * FROM audit_logs ORDER BY createdAt DESC, id DESC") fun auditLogs():Flow<List<AuditLog>>
 @Query("SELECT * FROM customers ORDER BY id") suspend fun allCustomers():List<Customer>
 @Query("SELECT * FROM card_categories ORDER BY id") suspend fun allCategories():List<CardCategory>
 @Query("SELECT * FROM sales ORDER BY id") suspend fun allSales():List<Sale>
 @Query("SELECT * FROM payments ORDER BY id") suspend fun allPayments():List<Payment>
 @Query("SELECT * FROM stock_entries ORDER BY id") suspend fun allStockEntries():List<StockEntry>
 @Query("SELECT * FROM audit_logs ORDER BY id") suspend fun allAuditLogs():List<AuditLog>
 @Query("SELECT COALESCE(SUM(total - paid), 0) FROM sales WHERE customerId=:customerId AND voided=0") suspend fun saleDebt(customerId:Long):Double
 @Query("SELECT COALESCE(SUM(amount), 0) FROM payments WHERE customerId=:customerId AND voided=0") suspend fun paidTotal(customerId:Long):Double
 @Query("SELECT COALESCE(SUM(quantity), 0) FROM stock_entries WHERE categoryId=:categoryId AND voided=0") suspend fun inboundStock(categoryId:Long):Int
 @Query("SELECT COALESCE(SUM(quantity), 0) FROM sales WHERE categoryId=:categoryId AND inventoryTracked=1 AND voided=0") suspend fun trackedSalesQuantity(categoryId:Long):Int
 @Query("SELECT CASE WHEN ((SELECT COALESCE(SUM(quantity),0) FROM stock_entries WHERE categoryId=:categoryId AND voided=0) - (SELECT COALESCE(SUM(quantity),0) FROM sales WHERE categoryId=:categoryId AND inventoryTracked=1 AND voided=0)) > 0 THEN ((SELECT COALESCE(SUM(totalCost),0) FROM stock_entries WHERE categoryId=:categoryId AND voided=0) - (SELECT COALESCE(SUM(quantity * unitCostAtSale),0) FROM sales WHERE categoryId=:categoryId AND inventoryTracked=1 AND voided=0)) / ((SELECT COALESCE(SUM(quantity),0) FROM stock_entries WHERE categoryId=:categoryId AND voided=0) - (SELECT COALESCE(SUM(quantity),0) FROM sales WHERE categoryId=:categoryId AND inventoryTracked=1 AND voided=0)) ELSE 0 END") suspend fun weightedAverageCost(categoryId:Long):Double

 @Insert suspend fun insertCustomer(x:Customer):Long
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun insertCustomers(items:List<Customer>)
 @Insert suspend fun insertCategory(x:CardCategory):Long
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun insertCategories(items:List<CardCategory>)
 @Insert suspend fun addSale(x:Sale):Long
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun insertSales(items:List<Sale>)
 @Insert suspend fun addPayment(x:Payment):Long
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun insertPayments(items:List<Payment>)
 @Insert suspend fun addStockEntry(x:StockEntry):Long
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun insertStockEntries(items:List<StockEntry>)
 @Insert suspend fun addAuditLog(x:AuditLog):Long
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun insertAuditLogs(items:List<AuditLog>)

 @Query("SELECT * FROM sales WHERE id=:id LIMIT 1") suspend fun saleById(id:Long):Sale?
 @Query("SELECT * FROM payments WHERE id=:id LIMIT 1") suspend fun paymentById(id:Long):Payment?
 @Query("SELECT * FROM stock_entries WHERE id=:id LIMIT 1") suspend fun stockEntryById(id:Long):StockEntry?
 @Query("UPDATE sales SET voided=1,voidedAt=:at,voidReason=:reason WHERE id=:id AND voided=0") suspend fun markSaleVoided(id:Long,at:Long,reason:String):Int
 @Query("UPDATE payments SET voided=1,voidedAt=:at,voidReason=:reason WHERE id=:id AND voided=0") suspend fun markPaymentVoided(id:Long,at:Long,reason:String):Int
 @Query("UPDATE stock_entries SET voided=1,voidedAt=:at,voidReason=:reason WHERE id=:id AND voided=0") suspend fun markStockEntryVoided(id:Long,at:Long,reason:String):Int
 @Query("DELETE FROM customers") suspend fun clearCustomers()
 @Query("DELETE FROM card_categories") suspend fun clearCategories()
 @Query("DELETE FROM sales") suspend fun clearSales()
 @Query("DELETE FROM payments") suspend fun clearPayments()
 @Query("DELETE FROM stock_entries") suspend fun clearStockEntries()
 @Query("DELETE FROM audit_logs") suspend fun clearAuditLogs()

 @Transaction suspend fun addCustomerWithAudit(x:Customer):Long {
  val id=insertCustomer(x); val saved=x.copy(id=id)
  addAuditLog(AuditLog(entityType="عميل",entityId=id,action="CREATE",summary="إضافة عميل: "+saved.name,newValue=JSONObject().put("name",saved.name).put("phone",saved.phone).put("area",saved.area).put("note",saved.note).toString()))
  return id
 }
 @Transaction suspend fun addCategoryWithAudit(x:CardCategory):Long {
  val id=insertCategory(x); val saved=x.copy(id=id)
  addAuditLog(AuditLog(entityType="فئة",entityId=id,action="CREATE",summary="إضافة فئة كرت: "+saved.name,newValue=JSONObject().put("name",saved.name).put("price",saved.price).put("validity",saved.validity).toString()))
  return id
 }
 @Transaction suspend fun addSaleWithInventory(sale:Sale):InventorySaleResult {
  val available=(inboundStock(sale.categoryId)-trackedSalesQuantity(sale.categoryId)).coerceAtLeast(0)
  if(sale.quantity>available)return InventorySaleResult.InsufficientStock(available)
  val unitCost=weightedAverageCost(sale.categoryId); val saved=sale.copy(unitCostAtSale=unitCost,inventoryTracked=true)
  val id=addSale(saved); val withId=saved.copy(id=id)
  addAuditLog(AuditLog(entityType="بيع",entityId=id,action="CREATE",summary="تسجيل فاتورة بيع #"+id+" • "+withId.categoryName+" × "+withId.quantity,newValue=saleAuditJson(withId)))
  return InventorySaleResult.Saved(id,unitCost,available-sale.quantity)
 }
 @Transaction suspend fun addPaymentWithAudit(payment:Payment):Boolean {
  val outstanding=(saleDebt(payment.customerId)-paidTotal(payment.customerId)).coerceAtLeast(0.0)
  if(payment.amount<=0.0||payment.amount>outstanding)return false
  val id=addPayment(payment); val saved=payment.copy(id=id)
  addAuditLog(AuditLog(entityType="تسديد",entityId=id,action="CREATE",summary="تسجيل تسديد #"+id+" • "+saved.amount,newValue=paymentAuditJson(saved)))
  return true
 }
 @Transaction suspend fun addStockEntryWithAudit(entry:StockEntry):Long {
  val id=addStockEntry(entry); val saved=entry.copy(id=id)
  addAuditLog(AuditLog(entityType="مخزون",entityId=id,action="CREATE",summary="إضافة قيد مخزون #"+id+" • "+saved.categoryName+" • "+saved.quantity+" كرت",newValue=stockAuditJson(saved)))
  return id
 }
 @Transaction suspend fun voidSale(id:Long,reason:String):Boolean {
  val old=saleById(id)?:return false; if(old.voided)return false
  val at=System.currentTimeMillis(); if(markSaleVoided(id,at,reason)!=1)return false
  val updated=old.copy(voided=true,voidedAt=at,voidReason=reason)
  addAuditLog(AuditLog(entityType="بيع",entityId=id,action="VOID",summary="إلغاء فاتورة البيع #"+id+" • "+reason,oldValue=saleAuditJson(old),newValue=saleAuditJson(updated),createdAt=at))
  return true
 }
 @Transaction suspend fun voidPayment(id:Long,reason:String):Boolean {
  val old=paymentById(id)?:return false; if(old.voided)return false
  val at=System.currentTimeMillis(); if(markPaymentVoided(id,at,reason)!=1)return false
  val updated=old.copy(voided=true,voidedAt=at,voidReason=reason)
  addAuditLog(AuditLog(entityType="تسديد",entityId=id,action="VOID",summary="إلغاء إيصال التسديد #"+id+" • "+reason,oldValue=paymentAuditJson(old),newValue=paymentAuditJson(updated),createdAt=at))
  return true
 }
 @Transaction suspend fun voidStockEntry(id:Long,reason:String):Boolean {
  val old=stockEntryById(id)?:return false; if(old.voided)return false
  // A weighted-average sale consumes value across the category inventory pool.
  // Once a sale exists, voiding an individual receipt could distort historical COGS.
  if(trackedSalesQuantity(old.categoryId)>0)return false
  val at=System.currentTimeMillis(); if(markStockEntryVoided(id,at,reason)!=1)return false
  val updated=old.copy(voided=true,voidedAt=at,voidReason=reason)
  addAuditLog(AuditLog(entityType="مخزون",entityId=id,action="VOID",summary="إلغاء قيد المخزون #"+id+" • "+reason,oldValue=stockAuditJson(old),newValue=stockAuditJson(updated),createdAt=at))
  return true
 }
 @Transaction suspend fun restoreAll(c:List<Customer>,k:List<CardCategory>,s:List<Sale>,p:List<Payment>,stock:List<StockEntry> = emptyList(),audit:List<AuditLog> = emptyList()) {
  clearPayments();clearSales();clearStockEntries();clearCustomers();clearCategories();clearAuditLogs()
  insertCustomers(c);insertCategories(k);insertSales(s);insertPayments(p);insertStockEntries(stock);insertAuditLogs(audit)
 }
}

private fun saleAuditJson(x:Sale)=JSONObject().put("id",x.id).put("customerId",x.customerId).put("categoryId",x.categoryId).put("categoryName",x.categoryName).put("unitPrice",x.unitPrice).put("quantity",x.quantity).put("total",x.total).put("paid",x.paid).put("note",x.note).put("createdAt",x.createdAt).put("unitCostAtSale",x.unitCostAtSale).put("inventoryTracked",x.inventoryTracked).put("voided",x.voided).put("voidedAt",x.voidedAt).put("voidReason",x.voidReason).toString()
private fun paymentAuditJson(x:Payment)=JSONObject().put("id",x.id).put("customerId",x.customerId).put("amount",x.amount).put("method",x.method).put("note",x.note).put("createdAt",x.createdAt).put("voided",x.voided).put("voidedAt",x.voidedAt).put("voidReason",x.voidReason).toString()
private fun stockAuditJson(x:StockEntry)=JSONObject().put("id",x.id).put("categoryId",x.categoryId).put("categoryName",x.categoryName).put("quantity",x.quantity).put("unitCost",x.unitCost).put("totalCost",x.totalCost).put("entryType",x.entryType).put("supplier",x.supplier).put("note",x.note).put("createdAt",x.createdAt).put("voided",x.voided).put("voidedAt",x.voidedAt).put("voidReason",x.voidReason).toString()

@Database(entities=[Customer::class,CardCategory::class,Sale::class,Payment::class,StockEntry::class,AuditLog::class],version=3,exportSchema=false)
abstract class NetworkDb:RoomDatabase(){
 abstract fun dao():NetworkDao
 companion object {
  private val MIGRATION_1_2=object:Migration(1,2){
   override fun migrate(database:SupportSQLiteDatabase){
    database.execSQL("ALTER TABLE sales ADD COLUMN unitCostAtSale REAL NOT NULL DEFAULT 0.0")
    database.execSQL("ALTER TABLE sales ADD COLUMN inventoryTracked INTEGER NOT NULL DEFAULT 0")
    database.execSQL("CREATE TABLE IF NOT EXISTS stock_entries (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, categoryId INTEGER NOT NULL, categoryName TEXT NOT NULL, quantity INTEGER NOT NULL, unitCost REAL NOT NULL, totalCost REAL NOT NULL, entryType TEXT NOT NULL, supplier TEXT NOT NULL, note TEXT NOT NULL, createdAt INTEGER NOT NULL)")
   }
  }
  private val MIGRATION_2_3=object:Migration(2,3){
   override fun migrate(database:SupportSQLiteDatabase){
    database.execSQL("ALTER TABLE sales ADD COLUMN voided INTEGER NOT NULL DEFAULT 0")
    database.execSQL("ALTER TABLE sales ADD COLUMN voidedAt INTEGER NOT NULL DEFAULT 0")
    database.execSQL("ALTER TABLE sales ADD COLUMN voidReason TEXT NOT NULL DEFAULT ''")
    database.execSQL("ALTER TABLE payments ADD COLUMN voided INTEGER NOT NULL DEFAULT 0")
    database.execSQL("ALTER TABLE payments ADD COLUMN voidedAt INTEGER NOT NULL DEFAULT 0")
    database.execSQL("ALTER TABLE payments ADD COLUMN voidReason TEXT NOT NULL DEFAULT ''")
    database.execSQL("ALTER TABLE stock_entries ADD COLUMN voided INTEGER NOT NULL DEFAULT 0")
    database.execSQL("ALTER TABLE stock_entries ADD COLUMN voidedAt INTEGER NOT NULL DEFAULT 0")
    database.execSQL("ALTER TABLE stock_entries ADD COLUMN voidReason TEXT NOT NULL DEFAULT ''")
    database.execSQL("CREATE TABLE IF NOT EXISTS audit_logs (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, entityType TEXT NOT NULL, entityId INTEGER NOT NULL, action TEXT NOT NULL, summary TEXT NOT NULL, oldValue TEXT NOT NULL, newValue TEXT NOT NULL, createdAt INTEGER NOT NULL)")
   }
  }
  @Volatile private var INSTANCE:NetworkDb?=null
  fun get(context:Context)=INSTANCE?:synchronized(this){
   INSTANCE?:Room.databaseBuilder(context.applicationContext,NetworkDb::class.java,"network-debts.db")
    .addMigrations(MIGRATION_1_2,MIGRATION_2_3).build().also{INSTANCE=it}
  }
 }
}
