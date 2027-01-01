package ye.network.debts

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName="customers")
data class Customer(@PrimaryKey(autoGenerate=true) val id:Long=0,val name:String,val phone:String="",val area:String="",val note:String="",val createdAt:Long=System.currentTimeMillis())

@Entity(tableName="card_categories")
data class CardCategory(@PrimaryKey(autoGenerate=true) val id:Long=0,val name:String,val price:Double,val validity:String="",val active:Boolean=true)

@Entity(tableName="sales")
data class Sale(@PrimaryKey(autoGenerate=true) val id:Long=0,val customerId:Long,val categoryId:Long,val categoryName:String,val unitPrice:Double,val quantity:Int,val total:Double,val paid:Double,val note:String="",val createdAt:Long=System.currentTimeMillis())

@Entity(tableName="payments")
data class Payment(@PrimaryKey(autoGenerate=true) val id:Long=0,val customerId:Long,val amount:Double,val method:String="نقداً",val note:String="",val createdAt:Long=System.currentTimeMillis())

@Dao interface NetworkDao {
 @Query("SELECT * FROM customers ORDER BY name") fun customers():Flow<List<Customer>>
 @Query("SELECT * FROM card_categories ORDER BY price") fun categories():Flow<List<CardCategory>>
 @Query("SELECT * FROM sales ORDER BY createdAt DESC") fun sales():Flow<List<Sale>>
 @Query("SELECT * FROM payments ORDER BY createdAt DESC") fun payments():Flow<List<Payment>>
 @Query("SELECT COALESCE(SUM(total - paid), 0) FROM sales WHERE customerId = :customerId") suspend fun saleDebt(customerId:Long):Double
 @Query("SELECT COALESCE(SUM(amount), 0) FROM payments WHERE customerId = :customerId") suspend fun paidTotal(customerId:Long):Double
 @Insert suspend fun addCustomer(x:Customer)
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun insertCustomers(items:List<Customer>)
 @Insert suspend fun addCategory(x:CardCategory)
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun insertCategories(items:List<CardCategory>)
 @Insert suspend fun addSale(x:Sale)
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun insertSales(items:List<Sale>)
 @Insert suspend fun addPayment(x:Payment)
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun insertPayments(items:List<Payment>)
 @Query("DELETE FROM customers") suspend fun clearCustomers()
 @Query("DELETE FROM card_categories") suspend fun clearCategories()
 @Query("DELETE FROM sales") suspend fun clearSales()
 @Query("DELETE FROM payments") suspend fun clearPayments()
 @Transaction suspend fun restoreAll(c:List<Customer>,k:List<CardCategory>,s:List<Sale>,p:List<Payment>) {
  clearPayments(); clearSales(); clearCustomers(); clearCategories()
  insertCustomers(c); insertCategories(k); insertSales(s); insertPayments(p)
 }
}
@Database(entities=[Customer::class,CardCategory::class,Sale::class,Payment::class],version=1,exportSchema=false)
abstract class NetworkDb:RoomDatabase(){
 abstract fun dao():NetworkDao
 companion object {
  @Volatile private var INSTANCE:NetworkDb?=null
  fun get(context:Context)=INSTANCE?:synchronized(this){INSTANCE?:Room.databaseBuilder(context.applicationContext,NetworkDb::class.java,"network-debts.db").build().also{INSTANCE=it}}
 }
}
