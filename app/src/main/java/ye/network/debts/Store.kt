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
 @Insert suspend fun addCustomer(x:Customer)
 @Update suspend fun updateCustomer(x:Customer)
 @Insert suspend fun addCategory(x:CardCategory)
 @Update suspend fun updateCategory(x:CardCategory)
 @Insert suspend fun addSale(x:Sale)
 @Insert suspend fun addPayment(x:Payment)
 @Query("SELECT COALESCE(SUM(total-paid),0) FROM sales WHERE customerId=:id") suspend fun saleDebt(id:Long):Double
 @Query("SELECT COALESCE(SUM(amount),0) FROM payments WHERE customerId=:id") suspend fun paidTotal(id:Long):Double
}
@Database(entities=[Customer::class,CardCategory::class,Sale::class,Payment::class],version=1,exportSchema=true)
abstract class NetworkDb:RoomDatabase(){abstract fun dao():NetworkDao
 companion object { @Volatile private var INSTANCE:NetworkDb?=null
 fun get(context:Context)=INSTANCE?:synchronized(this){INSTANCE?:Room.databaseBuilder(context.applicationContext,NetworkDb::class.java,"network-debts.db").build().also{INSTANCE=it}}
 }
}
