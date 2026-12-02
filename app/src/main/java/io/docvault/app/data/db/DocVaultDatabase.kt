package io.docvault.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        CategoryEntity::class,
        SubcategoryEntity::class,
        DocumentEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class DocVaultDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun documentDao(): DocumentDao

    companion object {
        @Volatile
        private var INSTANCE: DocVaultDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS index_documents_updatedAt ON documents(updatedAt)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_documents_title ON documents(title)")
            }
        }

        fun getInstance(context: Context): DocVaultDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): DocVaultDatabase {
            return Room.databaseBuilder(
                context,
                DocVaultDatabase::class.java,
                "docvault.db"
            )
                .addMigrations(MIGRATION_1_2)
                .fallbackToDestructiveMigration()
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        CoroutineScope(Dispatchers.IO).launch {
                            seedDefaultCategories(getInstance(context).categoryDao())
                        }
                    }
                })
                .build()
        }

        suspend fun seedDefaultCategories(categoryDao: CategoryDao) {
            val now = System.currentTimeMillis()
            val categories = listOf(
                CategoryEntity("identity", "Identity", "badge", true, 1, now, now),
                CategoryEntity("financial", "Financial", "account_balance", true, 2, now, now),
                CategoryEntity("education", "Education", "school", true, 3, now, now),
                CategoryEntity("medical", "Medical", "medical_services", true, 4, now, now),
                CategoryEntity("bills_receipts", "Bills & Receipts", "receipt_long", true, 5, now, now),
                CategoryEntity("insurance", "Insurance", "verified_user", true, 6, now, now),
                CategoryEntity("property", "Property", "home_work", true, 7, now, now),
                CategoryEntity("travel", "Travel", "flight", true, 8, now, now),
                CategoryEntity("personal", "Personal", "person", true, 9, now, now),
                CategoryEntity("others", "Others", "folder", true, 10, now, now)
            )
            categoryDao.insertCategories(categories)

            val subcategories = listOf(
                SubcategoryEntity("sub_gov_id", "identity", "Government ID", true, now),
                SubcategoryEntity("sub_passport", "identity", "Passport & Visas", true, now),
                SubcategoryEntity("sub_tax", "financial", "Tax Documents", true, now),
                SubcategoryEntity("sub_bank", "financial", "Banking & Statements", true, now),
                SubcategoryEntity("sub_edu_cert", "education", "Certificates & Degrees", true, now),
                SubcategoryEntity("sub_edu_mark", "education", "Marksheets & Transcripts", true, now),
                SubcategoryEntity("sub_med_rx", "medical", "Prescriptions", true, now),
                SubcategoryEntity("sub_med_lab", "medical", "Lab Reports & Records", true, now),
                SubcategoryEntity("sub_bill_util", "bills_receipts", "Utility Bills", true, now),
                SubcategoryEntity("sub_bill_shop", "bills_receipts", "Shopping", true, now),
                SubcategoryEntity("sub_ins_health", "insurance", "Health & Life", true, now),
                SubcategoryEntity("sub_ins_motor", "insurance", "Vehicle & Asset", true, now),
                SubcategoryEntity("sub_prop_deed", "property", "Deeds & Agreements", true, now),
                SubcategoryEntity("sub_prop_tax", "property", "Property Tax", true, now),
                SubcategoryEntity("sub_trav_ticket", "travel", "Tickets & Boarding", true, now),
                SubcategoryEntity("sub_pers_general", "personal", "Personal Records", true, now),
                SubcategoryEntity("sub_other_misc", "others", "Uncategorized", true, now)
            )
            categoryDao.insertSubcategories(subcategories)
        }
    }
}
