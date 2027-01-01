package ye.network.debts

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName="customers")
data class Customer(
 @PrimaryKey(autoGenerate=true) val id:Long=0,
 val name:String,
 val phone:String="",
 val area:String="",
 val note:String="",
 val createdAt:Long=System.currentTimeMillis()
)

@Entity(tableName="card_categories")
data class CardCategory(
 @PrimaryKey(autoGenerate=true) val id:Long=0,
 val name:String,
 val price:Double,
 val validity:String="",
 val active:Boolean=true
)

@Entity(tableName="sales")
data class Sale(
 @PrimaryKey(autoGenerate=true) val id:Long=0,
 val customerId:Long,
 val categoryId:Long,
 val categoryName:String,
 val unitPrice:Double,
 val quantity:Int,
 val total:Double,
 val paid:Double,
 val note:String="",
 val createdAt:Long=System.currentTimeMillis(),
 @ColumnInfo(defaultValue="0.0") val unitCostAtSale:Double=0.0,
 @ColumnInfo(defaultValue="0") val inventoryTracked:Boolean=false,
 @ColumnInfo(defaultValue="0") val isVoided:Boolean=false
)

@Entity(tableName="payments")
data class Payment(
 @PrimaryKey(autoGenerate=true) val id:Long=0,
 val customerId:Long,
 val amount:Double,
 val method:String="نقداً",
 val note:String="",
 val createdAt:Long=System.currentTimeMillis(),
 @ColumnInfo(defaultValue="0") val isVoided:Boolean=false
)

@Entity(tableName="stock_entries")
data class StockEntry(
 @PrimaryKey(autoGenerate=true) val id:Long=0,
 val categoryId:Long,
 val categoryName:String,
 val quantity:Int,
 val unitCost:Double,
 val totalCost:Double,
 val entryType:String,
 val supplier:String="",
 val note:String="",
 val createdAt:Long=System.currentTimeMillis(),
 @ColumnInfo(defaultValue="0") val isVoided:Boolean=false
)

@Entity(tableName="audit_logs")
data class AuditLog(
 @PrimaryKey(autoGenerate=true) val id:Long=0,
 val entityType:String,
 val entityId:Long,
 val action:String,
 val summary:String,
 val oldValue:String="",
 val newValue:String="",
 val createdAt:Long=System.currentTimeMillis()
)

sealed class InventorySaleResult {
 data class Saved(val saleId:Long,val unitCost:Double,val remainingStock:Int):InventorySaleResult()
 data class InsufficientStock(val available:Int):InventorySaleResult()
}

@Dao interface NetworkDao {
 @Query("SELECT * FROM customers ORDER BY name") fun customers():Flow<List<Customer>>
 @Query("SELECT * FROM card_categories ORDER BY price") fun categories():Flow<List<CardCategory>>
 @Query("SELECT * FROM sales WHERE isVoided = 0 ORDER BY createdAt DESC") fun sales():Flow<List<Sale>>
 @Query("SELECT * FROM payments WHERE isVoided = 0 ORDER BY createdAt DESC") fun payments():Flow<List<Payment>>
 @Query("SELECT * FROM stock_entries WHERE isVoided = 0 ORDER BY createdAt DESC") fun stockEntries():Flow<List<StockEntry>>
 @Query("SELECT * FROM audit_logs ORDER BY createdAt DESC") fun auditLogs():Flow<List<AuditLog>>

 @Query("SELECT * FROM sales ORDER BY createdAt DESC") suspend fun allSales():List<Sale>
 @Query("SELECT * FROM payments ORDER BY createdAt DESC") suspend fun allPayments():List<Payment>
 @Query("SELECT * FROM stock_entries ORDER BY createdAt DESC") suspend fun allStockEntries():List<StockEntry>
 @Query("SELECT * FROM audit_logs ORDER BY createdAt DESC") suspend fun allAuditLogs():List<AuditLog>

 @Query("SELECT COALESCE(SUM(total - paid), 0) FROM sales WHERE customerId = :customerId AND isVoided = 0") suspend fun saleDebt(customerId:Long):Double
 @Query("SELECT COALESCE(SUM(amount), 0) FROM payments WHERE customerId = :customerId AND isVoided = 0") suspend fun paidTotal(customerId:Long):Double
 @Query("SELECT COALESCE(SUM(quantity), 0) FROM stock_entries WHERE categoryId = :categoryId AND isVoided = 0") suspend fun inboundStock(categoryId:Long):Int
 @Query("SELECT COALESCE(SUM(quantity), 0) FROM sales WHERE categoryId = :categoryId AND inventoryTracked = 1 AND isVoided = 0") suspend fun trackedSalesQuantity(categoryId:Long):Int
 @Query("SELECT CASE WHEN ((SELECT COALESCE(SUM(quantity),0) FROM stock_entries WHERE categoryId = :categoryId AND isVoided = 0) - (SELECT COALESCE(SUM(quantity),0) FROM sales WHERE categoryId = :categoryId AND inventoryTracked = 1 AND isVoided = 0)) > 0 THEN ((SELECT COALESCE(SUM(totalCost),0) FROM stock_entries WHERE categoryId = :categoryId AND isVoided = 0) - (SELECT COALESCE(SUM(quantity * unitCostAtSale),0) FROM sales WHERE categoryId = :categoryId AND inventoryTracked = 1 AND isVoided = 0)) / ((SELECT COALESCE(SUM(quantity),0) FROM stock_entries WHERE categoryId = :categoryId AND isVoided = 0) - (SELECT COALESCE(SUM(quantity),0) FROM sales WHERE categoryId = :categoryId AND inventoryTracked = 1 AND isVoided = 0)) ELSE 0 END") suspend fun weightedAverageCost(categoryId:Long):Double

 @Insert suspend fun addCustomer(x:Customer):Long
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun insertCustomers(items:List<Customer>)
 @Insert suspend fun addCategory(x:CardCategory):Long
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun insertCategories(items:List<CardCategory>)
 @Insert suspend fun addSale(x:Sale):Long
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun insertSales(items:List<Sale>)
 @Insert suspend fun addPayment(x:Payment):Long
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun insertPayments(items:List<Payment>)
 @Insert suspend fun addStockEntry(x:StockEntry):Long
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun insertStockEntries(items:List<StockEntry>)
 @Insert suspend fun addAudit(x:AuditLog):Long
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun insertAuditLogs(items:List<AuditLog>)

 @Query("SELECT * FROM sales WHERE id = :id LIMIT 1") suspend fun saleById(id:Long):Sale?
 @Query("SELECT * FROM payments WHERE id = :id LIMIT 1") suspend fun paymentById(id:Long):Payment?
 @Query("SELECT * FROM stock_entries WHERE id = :id LIMIT 1") suspend fun stockEntryById(id:Long):StockEntry?
 @Query("UPDATE sales SET isVoided = 1 WHERE id = :id AND isVoided = 0") suspend fun markSaleVoided(id:Long):Int
 @Query("UPDATE payments SET isVoided = 1 WHERE id = :id AND isVoided = 0") suspend fun markPaymentVoided(id:Long):Int
 @Query("UPDATE stock_entries SET isVoided = 1 WHERE id = :id AND isVoided = 0") suspend fun markStockEntryVoided(id:Long):Int

 @Query("DELETE FROM customers") suspend fun clearCustomers()
 @Query("DELETE FROM card_categories") suspend fun clearCategories()
 @Query("DELETE FROM sales") suspend fun clearSales()
 @Query("DELETE FROM payments") suspend fun clearPayments()
 @Query("DELETE FROM stock_entries") suspend fun clearStockEntries()
 @Query("DELETE FROM audit_logs") suspend fun clearAuditLogs()

 @Transaction suspend fun addCustomerWithAudit(x:Customer):Long {
  val id=addCustomer(x)
  addAudit(AuditLog(entityType="CUSTOMER",entityId=id,action="CREATE",summary="تمت إضافة العميل: ${x.name}",newValue="الاسم=${x.name}؛ الهاتف=${x.phone}؛ المنطقة=${x.area}"))
  return id
 }

 @Transaction suspend fun addCategoryWithAudit(x:CardCategory):Long {
  val id=addCategory(x)
  addAudit(AuditLog(entityType="CATEGORY",entityId=id,action="CREATE",summary="تمت إضافة فئة: ${x.name}",newValue="السعر=${x.price}؛ الصلاحية=${x.validity}"))
  return id
 }

 @Transaction suspend fun addStockEntryWithAudit(x:StockEntry):Long {
  val id=addStockEntry(x)
  val type=if(x.entryType=="OPENING")"رصيد افتتاحي" else "توريد"
  addAudit(AuditLog(entityType="STOCK",entityId=id,action="CREATE",summary="تم تسجيل $type لفئة ${x.categoryName} • ${x.quantity} كرت • الإجمالي ${x.totalCost}",newValue="الكمية=${x.quantity}؛ تكلفة الوحدة=${x.unitCost}؛ المورد=${x.supplier}"))
  return id
 }

 @Transaction suspend fun addSaleWithInventory(sale:Sale):InventorySaleResult {
  val available=(inboundStock(sale.categoryId)-trackedSalesQuantity(sale.categoryId)).coerceAtLeast(0)
  if(sale.quantity>available)return InventorySaleResult.InsufficientStock(available)
  val unitCost=weightedAverageCost(sale.categoryId)
  val saved=sale.copy(unitCostAtSale=unitCost,inventoryTracked=true)
  val id=addSale(saved)
  addAudit(AuditLog(entityType="SALE",entityId=id,action="CREATE",summary="تم تسجيل فاتورة بيع #$id • ${sale.categoryName} × ${sale.quantity} • الإجمالي ${sale.total}",newValue="العميل=${sale.customerId}؛ المدفوع=${sale.paid}؛ تكلفة الوحدة=$unitCost"))
  return InventorySaleResult.Saved(id,unitCost,available-sale.quantity)
 }

 @Transaction suspend fun addPaymentWithAudit(payment:Payment):Boolean {
  val outstanding=(saleDebt(payment.customerId)-paidTotal(payment.customerId)).coerceAtLeast(0.0)
  if(payment.amount<=0.0||payment.amount>outstanding+0.0001)return false
  val id=addPayment(payment)
  addAudit(AuditLog(entityType="PAYMENT",entityId=id,action="CREATE",summary="تم تسجيل تسديد #$id بقيمة ${payment.amount}",newValue="العميل=${payment.customerId}؛ الطريقة=${payment.method}؛ الملاحظة=${payment.note}"))
  return true
 }

 @Transaction suspend fun voidSale(id:Long,reason:String=""):Boolean {
  val sale=saleById(id)?:return false
  if(sale.isVoided||markSaleVoided(id)==0)return false
  val old="فاتورة #$id؛ العميل=${sale.customerId}؛ الفئة=${sale.categoryName}؛ الكمية=${sale.quantity}؛ الإجمالي=${sale.total}؛ المدفوع=${sale.paid}"
  addAudit(AuditLog(entityType="SALE",entityId=id,action="VOID",summary="تم إلغاء فاتورة البيع #$id",oldValue=old,newValue="سبب الإلغاء=${reason.ifBlank{"غير محدد"}}؛ isVoided=true"))
  return true
 }

 @Transaction suspend fun voidPayment(id:Long,reason:String=""):Boolean {
  val payment=paymentById(id)?:return false
  if(payment.isVoided||markPaymentVoided(id)==0)return false
  val old="إيصال #$id؛ العميل=${payment.customerId}؛ المبلغ=${payment.amount}؛ الطريقة=${payment.method}"
  addAudit(AuditLog(entityType="PAYMENT",entityId=id,action="VOID",summary="تم إلغاء إيصال التسديد #$id",oldValue=old,newValue="سبب الإلغاء=${reason.ifBlank{"غير محدد"}}؛ isVoided=true"))
  return true
 }

 @Transaction suspend fun voidStockEntry(id:Long,reason:String=""):Boolean {
  val entry=stockEntryById(id)?:return false
  if(entry.isVoided)return false
  val remainingAfterCancel=inboundStock(entry.categoryId)-entry.quantity-trackedSalesQuantity(entry.categoryId)
  if(remainingAfterCancel<0)return false
  if(markStockEntryVoided(id)==0)return false
  val old="قيد مخزون #$id؛ الفئة=${entry.categoryName}؛ الكمية=${entry.quantity}؛ التكلفة=${entry.totalCost}"
  addAudit(AuditLog(entityType="STOCK",entityId=id,action="VOID",summary="تم إلغاء قيد المخزون #$id",oldValue=old,newValue="سبب الإلغاء=${reason.ifBlank{"غير محدد"}}؛ isVoided=true"))
  return true
 }

 @Transaction suspend fun restoreAll(c:List<Customer>,k:List<CardCategory>,s:List<Sale>,p:List<Payment>,stock:List<StockEntry> = emptyList(),logs:List<AuditLog> = emptyList()) {
  clearPayments(); clearSales(); clearStockEntries(); clearCustomers(); clearCategories(); clearAuditLogs()
  if(c.isNotEmpty())insertCustomers(c)
  if(k.isNotEmpty())insertCategories(k)
  if(s.isNotEmpty())insertSales(s)
  if(p.isNotEmpty())insertPayments(p)
  if(stock.isNotEmpty())insertStockEntries(stock)
  if(logs.isNotEmpty())insertAuditLogs(logs)
  addAudit(AuditLog(entityType="BACKUP",entityId=0,action="RESTORE",summary="تمت استعادة نسخة احتياطية • ${c.size} عميل • ${s.size} فاتورة • ${p.size} تسديد"))
 }
}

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
    database.execSQL("ALTER TABLE sales ADD COLUMN isVoided INTEGER NOT NULL DEFAULT 0")
    database.execSQL("ALTER TABLE payments ADD COLUMN isVoided INTEGER NOT NULL DEFAULT 0")
    database.execSQL("ALTER TABLE stock_entries ADD COLUMN isVoided INTEGER NOT NULL DEFAULT 0")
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
