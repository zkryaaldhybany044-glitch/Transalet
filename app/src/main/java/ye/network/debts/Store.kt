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
@Entity(tableName="stored_cards",indices=[Index(value=["categoryId","code"],unique=true)])
data class StoredCard(
 @PrimaryKey(autoGenerate=true) val id:Long=0,val categoryId:Long,val categoryName:String,val code:String,
 @ColumnInfo(defaultValue="\'AVAILABLE\'") val status:String="AVAILABLE",val customerId:Long?=null,val saleId:Long?=null,
 val createdAt:Long=System.currentTimeMillis(),@ColumnInfo(defaultValue="0") val sentAt:Long=0L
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
 @Query("SELECT * FROM stored_cards ORDER BY createdAt DESC,id DESC") fun storedCards():Flow<List<StoredCard>>
 @Query("SELECT * FROM customers ORDER BY id") suspend fun allCustomers():List<Customer>
 @Query("SELECT * FROM card_categories ORDER BY id") suspend fun allCategories():List<CardCategory>
 @Query("SELECT * FROM sales ORDER BY id") suspend fun allSales():List<Sale>
 @Query("SELECT * FROM payments ORDER BY id") suspend fun allPayments():List<Payment>
 @Query("SELECT * FROM stock_entries ORDER BY id") suspend fun allStockEntries():List<StockEntry>
 @Query("SELECT * FROM audit_logs ORDER BY id") suspend fun allAuditLogs():List<AuditLog>
 @Query("SELECT * FROM stored_cards ORDER BY id") suspend fun allStoredCards():List<StoredCard>
 @Query("SELECT * FROM stored_cards WHERE id IN (:ids)") suspend fun storedCardsByIds(ids:List<Long>):List<StoredCard>
 @Query("SELECT * FROM customers WHERE id=:id LIMIT 1") suspend fun customerById(id:Long):Customer?
 @Query("SELECT * FROM card_categories WHERE id=:id LIMIT 1") suspend fun categoryById(id:Long):CardCategory?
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
 @Insert(onConflict=OnConflictStrategy.IGNORE) suspend fun insertStoredCards(items:List<StoredCard>):List<Long>
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun insertStoredCard(x:StoredCard):Long
 @Update suspend fun updateCustomerEntity(x:Customer):Int
 @Update suspend fun updateCategoryEntity(x:CardCategory):Int
 @Update suspend fun updateSaleEntity(x:Sale):Int
 @Update suspend fun updatePaymentEntity(x:Payment):Int
 @Query("UPDATE stored_cards SET status='SENT',customerId=:customerId,saleId=:saleId,sentAt=:sentAt WHERE id IN (:ids) AND status='AVAILABLE'") suspend fun markStoredCardsSent(ids:List<Long>,customerId:Long,saleId:Long,sentAt:Long):Int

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
 @Transaction suspend fun editCustomerWithAudit(updated:Customer):Boolean {
  val old=customerById(updated.id)?:return false
  if(updateCustomerEntity(updated)!=1)return false
  addAuditLog(AuditLog(entityType="عميل",entityId=updated.id,action="UPDATE",summary="تعديل بيانات العميل: "+updated.name,oldValue=JSONObject().put("name",old.name).put("phone",old.phone).put("area",old.area).put("note",old.note).toString(),newValue=JSONObject().put("name",updated.name).put("phone",updated.phone).put("area",updated.area).put("note",updated.note).toString()))
  return true
 }
 @Transaction suspend fun editCategoryWithAudit(updated:CardCategory):Boolean {
  val old=categoryById(updated.id)?:return false
  if(updateCategoryEntity(updated)!=1)return false
  addAuditLog(AuditLog(entityType="فئة",entityId=updated.id,action="UPDATE",summary="تعديل فئة الكروت: "+updated.name,oldValue=JSONObject().put("name",old.name).put("price",old.price).put("validity",old.validity).put("active",old.active).toString(),newValue=JSONObject().put("name",updated.name).put("price",updated.price).put("validity",updated.validity).put("active",updated.active).toString()))
  return true
 }
 @Transaction suspend fun editSaleWithAudit(updated:Sale):Boolean {
  val old=saleById(updated.id)?:return false
  if(old.voided||updated.quantity<=0||updated.total<=0.0||updated.paid<0.0||updated.paid>updated.total)return false
  if(old.inventoryTracked){
   val usedInTarget=trackedSalesQuantity(updated.categoryId) - if(old.categoryId==updated.categoryId) old.quantity else 0
   val available=(inboundStock(updated.categoryId)-usedInTarget).coerceAtLeast(0)
   if(updated.quantity>available)return false
  }
  val keepTracked=old.inventoryTracked
  val cost=if(keepTracked&&old.categoryId==updated.categoryId)old.unitCostAtSale else if(keepTracked)weightedAverageCost(updated.categoryId) else 0.0
  val saved=updated.copy(inventoryTracked=keepTracked,unitCostAtSale=cost)
  if(updateSaleEntity(saved)!=1)return false
  addAuditLog(AuditLog(entityType="بيع",entityId=saved.id,action="UPDATE",summary="تعديل فاتورة البيع #"+saved.id,oldValue=saleAuditJson(old),newValue=saleAuditJson(saved)))
  return true
 }
 @Transaction suspend fun editPaymentWithAudit(updated:Payment):Boolean {
  val old=paymentById(updated.id)?:return false
  if(old.voided||updated.amount<=0.0)return false
  val allowed=(saleDebt(updated.customerId)-paidTotal(updated.customerId)+if(old.customerId==updated.customerId)old.amount else 0.0).coerceAtLeast(0.0)
  if(updated.amount>allowed)return false
  if(updatePaymentEntity(updated)!=1)return false
  addAuditLog(AuditLog(entityType="تسديد",entityId=updated.id,action="UPDATE",summary="تعديل إيصال التسديد #"+updated.id,oldValue=paymentAuditJson(old),newValue=paymentAuditJson(updated)))
  return true
 }
 @Transaction suspend fun importStoredCards(category:CardCategory,codes:List<String>):Int {
  val normalized=codes.map{it.trim()}.filter{it.isNotBlank()}.distinct()
  if(normalized.isEmpty())return 0
  val ids=insertStoredCards(normalized.map{StoredCard(categoryId=category.id,categoryName=category.name,code=it)})
  val added=ids.count{it!=-1L}
  if(added>0)addAuditLog(AuditLog(entityType="كروت",entityId=category.id,action="IMPORT",summary="إضافة $added كرت إلى فئة "+category.name,newValue=JSONObject().put("count",added).put("categoryId",category.id).toString()))
  return added
 }
 @Transaction suspend fun sendStoredCardsWithSale(customerId:Long,cardIds:List<Long>,paid:Double,note:String,createdAt:Long):InventorySaleResult {
  val ids=cardIds.distinct()
  if(ids.isEmpty())return InventorySaleResult.InsufficientStock(0)
  val selected=storedCardsByIds(ids)
  if(selected.size!=ids.size||selected.any{it.status!="AVAILABLE"}||selected.map{it.categoryId}.distinct().size!=1)return InventorySaleResult.InsufficientStock(selected.count{it.status=="AVAILABLE"})
  val customer=customerById(customerId)?:return InventorySaleResult.InsufficientStock(0)
  val category=categoryById(selected.first().categoryId)?:return InventorySaleResult.InsufficientStock(0)
  val total=category.price*selected.size
  if(paid<0.0||paid>total)return InventorySaleResult.InsufficientStock(selected.size)
  val sale=Sale(customerId=customer.id,categoryId=category.id,categoryName=category.name,unitPrice=category.price,quantity=selected.size,total=total,paid=paid,note=note.ifBlank{"إرسال كروت محفوظة"},createdAt=createdAt,inventoryTracked=false)
  val saleId=addSale(sale)
  val saved=sale.copy(id=saleId)
  addAuditLog(AuditLog(entityType="بيع",entityId=saleId,action="CREATE",summary="بيع كروت محفوظة للعميل "+customer.name+" • "+category.name+" × "+selected.size,newValue=saleAuditJson(saved),createdAt=createdAt))
  val marked=markStoredCardsSent(ids,customer.id,saleId,createdAt)
  check(marked==ids.size){"تعذر تحديث حالة بعض الكروت"}
  addAuditLog(AuditLog(entityType="كروت",entityId=saleId,action="SEND",summary="إرسال "+ids.size+" كرت إلى "+customer.name,newValue=JSONObject().put("cardIds",ids.joinToString(",")).put("customerId",customer.id).put("saleId",saleId).toString(),createdAt=createdAt))
  return InventorySaleResult.Saved(saleId,0.0,0)
 }
 @Query("DELETE FROM stored_cards") suspend fun clearStoredCards()
 @Transaction suspend fun restoreAll(c:List<Customer>,k:List<CardCategory>,s:List<Sale>,p:List<Payment>,stock:List<StockEntry> = emptyList(),audit:List<AuditLog> = emptyList(),cards:List<StoredCard> = emptyList()) {
  clearPayments();clearSales();clearStockEntries();clearStoredCards();clearCustomers();clearCategories();clearAuditLogs()
  insertCustomers(c);insertCategories(k);insertSales(s);insertPayments(p);insertStockEntries(stock);insertAuditLogs(audit)
  cards.forEach{insertStoredCard(it)}
 }
}

private fun saleAuditJson(x:Sale)=JSONObject().put("id",x.id).put("customerId",x.customerId).put("categoryId",x.categoryId).put("categoryName",x.categoryName).put("unitPrice",x.unitPrice).put("quantity",x.quantity).put("total",x.total).put("paid",x.paid).put("note",x.note).put("createdAt",x.createdAt).put("unitCostAtSale",x.unitCostAtSale).put("inventoryTracked",x.inventoryTracked).put("voided",x.voided).put("voidedAt",x.voidedAt).put("voidReason",x.voidReason).toString()
private fun paymentAuditJson(x:Payment)=JSONObject().put("id",x.id).put("customerId",x.customerId).put("amount",x.amount).put("method",x.method).put("note",x.note).put("createdAt",x.createdAt).put("voided",x.voided).put("voidedAt",x.voidedAt).put("voidReason",x.voidReason).toString()
private fun stockAuditJson(x:StockEntry)=JSONObject().put("id",x.id).put("categoryId",x.categoryId).put("categoryName",x.categoryName).put("quantity",x.quantity).put("unitCost",x.unitCost).put("totalCost",x.totalCost).put("entryType",x.entryType).put("supplier",x.supplier).put("note",x.note).put("createdAt",x.createdAt).put("voided",x.voided).put("voidedAt",x.voidedAt).put("voidReason",x.voidReason).toString()

@Database(entities=[Customer::class,CardCategory::class,Sale::class,Payment::class,StockEntry::class,AuditLog::class,StoredCard::class],version=4,exportSchema=false)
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
  private val MIGRATION_3_4=object:Migration(3,4){
   override fun migrate(database:SupportSQLiteDatabase){
    database.execSQL("CREATE TABLE IF NOT EXISTS stored_cards (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, categoryId INTEGER NOT NULL, categoryName TEXT NOT NULL, code TEXT NOT NULL, status TEXT NOT NULL DEFAULT 'AVAILABLE', customerId INTEGER, saleId INTEGER, createdAt INTEGER NOT NULL, sentAt INTEGER NOT NULL DEFAULT 0)")
    database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_stored_cards_categoryId_code ON stored_cards(categoryId,code)")
   }
  }
  @Volatile private var INSTANCE:NetworkDb?=null
  fun get(context:Context)=INSTANCE?:synchronized(this){
   INSTANCE?:Room.databaseBuilder(context.applicationContext,NetworkDb::class.java,"network-debts.db")
    .addMigrations(MIGRATION_1_2,MIGRATION_2_3,MIGRATION_3_4).build().also{INSTANCE=it}
  }
 }
}
