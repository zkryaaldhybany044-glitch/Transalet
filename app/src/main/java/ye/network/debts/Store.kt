package ye.network.debts

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName="customers")
data class Customer(@PrimaryKey(autoGenerate=true) val id:Long=0,val name:String,val phone:String="",val area:String="",val note:String="",val createdAt:Long=System.currentTimeMillis())

@Entity(tableName="card_categories")
data class CardCategory(@PrimaryKey(autoGenerate=true) val id:Long=0,val name:String,val price:Double,val validity:String="",val active:Boolean=true)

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
 @ColumnInfo(defaultValue="0") val inventoryTracked:Boolean=false
)

@Entity(tableName="payments")
data class Payment(@PrimaryKey(autoGenerate=true) val id:Long=0,val customerId:Long,val amount:Double,val method:String="نقداً",val note:String="",val createdAt:Long=System.currentTimeMillis())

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
 val createdAt:Long=System.currentTimeMillis()
)

sealed class InventorySaleResult {
 data class Saved(val saleId:Long,val unitCost:Double,val remainingStock:Int):InventorySaleResult()
 data class InsufficientStock(val available:Int):InventorySaleResult()
}

@Dao interface NetworkDao {
 @Query("SELECT * FROM customers ORDER BY name") fun customers():Flow<List<Customer>>
 @Query("SELECT * FROM card_categories ORDER BY price") fun categories():Flow<List<CardCategory>>
 @Query("SELECT * FROM sales ORDER BY createdAt DESC") fun sales():Flow<List<Sale>>
 @Query("SELECT * FROM payments ORDER BY createdAt DESC") fun payments():Flow<List<Payment>>
 @Query("SELECT * FROM stock_entries ORDER BY createdAt DESC") fun stockEntries():Flow<List<StockEntry>>
 @Query("SELECT COALESCE(SUM(total - paid), 0) FROM sales WHERE customerId = :customerId") suspend fun saleDebt(customerId:Long):Double
 @Query("SELECT COALESCE(SUM(amount), 0) FROM payments WHERE customerId = :customerId") suspend fun paidTotal(customerId:Long):Double
 @Query("SELECT COALESCE(SUM(quantity), 0) FROM stock_entries WHERE categoryId = :categoryId") suspend fun inboundStock(categoryId:Long):Int
 @Query("SELECT COALESCE(SUM(quantity), 0) FROM sales WHERE categoryId = :categoryId AND inventoryTracked = 1") suspend fun trackedSalesQuantity(categoryId:Long):Int
 @Query("SELECT CASE WHEN ((SELECT COALESCE(SUM(quantity),0) FROM stock_entries WHERE categoryId = :categoryId) - (SELECT COALESCE(SUM(quantity),0) FROM sales WHERE categoryId = :categoryId AND inventoryTracked = 1)) > 0 THEN ((SELECT COALESCE(SUM(totalCost),0) FROM stock_entries WHERE categoryId = :categoryId) - (SELECT COALESCE(SUM(quantity * unitCostAtSale),0) FROM sales WHERE categoryId = :categoryId AND inventoryTracked = 1)) / ((SELECT COALESCE(SUM(quantity),0) FROM stock_entries WHERE categoryId = :categoryId) - (SELECT COALESCE(SUM(quantity),0) FROM sales WHERE categoryId = :categoryId AND inventoryTracked = 1)) ELSE 0 END") suspend fun weightedAverageCost(categoryId:Long):Double
 @Insert suspend fun addCustomer(x:Customer)
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun insertCustomers(items:List<Customer>)
 @Insert suspend fun addCategory(x:CardCategory)
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun insertCategories(items:List<CardCategory>)
 @Insert suspend fun addSale(x:Sale):Long
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun insertSales(items:List<Sale>)
 @Insert suspend fun addPayment(x:Payment)
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun insertPayments(items:List<Payment>)
 @Insert suspend fun addStockEntry(x:StockEntry)
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun insertStockEntries(items:List<StockEntry>)
 @Query("DELETE FROM customers") suspend fun clearCustomers()
 @Query("DELETE FROM card_categories") suspend fun clearCategories()
 @Query("DELETE FROM sales") suspend fun clearSales()
 @Query("DELETE FROM payments") suspend fun clearPayments()
 @Query("DELETE FROM stock_entries") suspend fun clearStockEntries()

 @Transaction suspend fun addSaleWithInventory(sale:Sale):InventorySaleResult {
  val available=(inboundStock(sale.categoryId)-trackedSalesQuantity(sale.categoryId)).coerceAtLeast(0)
  if(sale.quantity>available)return InventorySaleResult.InsufficientStock(available)
  val unitCost=weightedAverageCost(sale.categoryId)
  val id=addSale(sale.copy(unitCostAtSale=unitCost,inventoryTracked=true))
  return InventorySaleResult.Saved(id,unitCost,available-sale.quantity)
 }

 @Transaction suspend fun restoreAll(c:List<Customer>,k:List<CardCategory>,s:List<Sale>,p:List<Payment>,stock:List<StockEntry> = emptyList()) {
  clearPayments(); clearSales(); clearStockEntries(); clearCustomers(); clearCategories()
  insertCustomers(c); insertCategories(k); insertSales(s); insertPayments(p); insertStockEntries(stock)
 }
}

@Database(entities=[Customer::class,CardCategory::class,Sale::class,Payment::class,StockEntry::class],version=2,exportSchema=false)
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
  @Volatile private var INSTANCE:NetworkDb?=null
  fun get(context:Context)=INSTANCE?:synchronized(this){
   INSTANCE?:Room.databaseBuilder(context.applicationContext,NetworkDb::class.java,"network-debts.db")
    .addMigrations(MIGRATION_1_2).build().also{INSTANCE=it}
  }
 }
}
