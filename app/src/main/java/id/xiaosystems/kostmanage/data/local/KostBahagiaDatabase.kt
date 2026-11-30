package id.xiaosystems.kostmanage.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import id.xiaosystems.kostmanage.data.local.dao.AppMetaDao
import id.xiaosystems.kostmanage.data.local.dao.AuditDao
import id.xiaosystems.kostmanage.data.local.dao.CashOutflowDao
import id.xiaosystems.kostmanage.data.local.dao.InvoiceDao
import id.xiaosystems.kostmanage.data.local.dao.LeaseDao
import id.xiaosystems.kostmanage.data.local.dao.PaymentDao
import id.xiaosystems.kostmanage.data.local.dao.RoomDao
import id.xiaosystems.kostmanage.data.local.dao.TenantDao
import id.xiaosystems.kostmanage.data.local.entity.AppMetaEntity
import id.xiaosystems.kostmanage.data.local.entity.AuditEventEntity
import id.xiaosystems.kostmanage.data.local.entity.CashOutflowEntity
import id.xiaosystems.kostmanage.data.local.entity.InvoiceEntity
import id.xiaosystems.kostmanage.data.local.entity.LeaseEntity
import id.xiaosystems.kostmanage.data.local.entity.LeaseMemberEntity
import id.xiaosystems.kostmanage.data.local.entity.PaymentEntity
import id.xiaosystems.kostmanage.data.local.entity.PaymentReversalEntity
import id.xiaosystems.kostmanage.data.local.entity.RoomEntity
import id.xiaosystems.kostmanage.data.local.entity.TenantEntity
import id.xiaosystems.kostmanage.data.local.view.InvoiceBalanceView
import id.xiaosystems.kostmanage.data.local.view.ReceiptEventView

@Database(
    entities = [
        AppMetaEntity::class,
        RoomEntity::class,
        TenantEntity::class,
        LeaseEntity::class,
        LeaseMemberEntity::class,
        InvoiceEntity::class,
        PaymentEntity::class,
        PaymentReversalEntity::class,
        CashOutflowEntity::class,
        AuditEventEntity::class
    ],
    views = [
        InvoiceBalanceView::class,
        ReceiptEventView::class
    ],
    version = 3,
    exportSchema = true
)
abstract class KostBahagiaDatabase : RoomDatabase() {
    abstract fun appMetaDao(): AppMetaDao
    abstract fun roomDao(): RoomDao
    abstract fun tenantDao(): TenantDao
    abstract fun leaseDao(): LeaseDao
    abstract fun invoiceDao(): InvoiceDao
    abstract fun paymentDao(): PaymentDao
    abstract fun cashOutflowDao(): CashOutflowDao
    abstract fun auditDao(): AuditDao

    companion object {
        const val DB_NAME = "kost_bahagia.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE rooms ADD COLUMN facilities TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE leases ADD COLUMN planned_months INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE leases ADD COLUMN planned_end_date TEXT")
                db.execSQL("ALTER TABLE leases ADD COLUMN booking_dp_amount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE leases ADD COLUMN booking_date TEXT")
                db.execSQL("ALTER TABLE invoices ADD COLUMN period_months INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE invoices ADD COLUMN base_amount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE invoices ADD COLUMN discount_amount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE invoices ADD COLUMN discount_note TEXT NOT NULL DEFAULT ''")
                db.execSQL("UPDATE invoices SET base_amount = total_amount WHERE base_amount = 0")

                db.execSQL("DROP VIEW IF EXISTS v_invoice_balances")
                db.execSQL(
                    "CREATE VIEW `v_invoice_balances` AS SELECT i.id,\n" +
                        "               i.lease_id,\n" +
                        "               i.period_start,\n" +
                        "               i.period_end,\n" +
                        "               i.due_date,\n" +
                        "               i.total_amount,\n" +
                        "               i.lifecycle,\n" +
                        "               i.cancel_reason,\n" +
                        "               i.room_code_snapshot,\n" +
                        "               i.tenant_name_snapshot,\n" +
                        "               i.period_months,\n" +
                        "               i.base_amount,\n" +
                        "               i.discount_amount,\n" +
                        "               i.discount_note,\n" +
                        "               COALESCE(p.paid_amount, 0) AS paid_amount,\n" +
                        "               i.total_amount - COALESCE(p.paid_amount, 0) AS outstanding\n" +
                        "        FROM invoices i\n" +
                        "        LEFT JOIN (\n" +
                        "            SELECT p.invoice_id, SUM(p.amount) AS paid_amount\n" +
                        "            FROM payments p\n" +
                        "            LEFT JOIN payment_reversals r ON r.payment_id = p.id\n" +
                        "            WHERE r.id IS NULL\n" +
                        "            GROUP BY p.invoice_id\n" +
                        "        ) p ON p.invoice_id = i.id"
                )
                DatabaseGuards.reinstallAllTriggers(db)
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_meta ADD COLUMN owner_name TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE app_meta ADD COLUMN phone TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE app_meta ADD COLUMN address TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE app_meta ADD COLUMN bank_name TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE app_meta ADD COLUMN bank_account_number TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE app_meta ADD COLUMN bank_account_holder TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE app_meta ADD COLUMN invoice_footer_note TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE rooms ADD COLUMN gender_policy TEXT NOT NULL DEFAULT 'MIXED'")
                db.execSQL("ALTER TABLE tenants ADD COLUMN photo_path TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE leases ADD COLUMN checkout_type TEXT")
                db.execSQL("ALTER TABLE leases ADD COLUMN checkout_reason TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE payments ADD COLUMN proof_image_path TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cash_outflows` (
                        `id` TEXT NOT NULL,
                        `request_id` TEXT NOT NULL,
                        `outflow_date` TEXT NOT NULL,
                        `recorded_at` TEXT NOT NULL,
                        `amount` INTEGER NOT NULL,
                        `category` TEXT NOT NULL,
                        `recipient` TEXT NOT NULL,
                        `method` TEXT NOT NULL,
                        `reference` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `proof_image_path` TEXT NOT NULL DEFAULT '',
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_cash_outflows_request_id` ON `cash_outflows` (`request_id`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `cash_outflows_date` ON `cash_outflows` (`outflow_date`, `id`)"
                )
                DatabaseGuards.reinstallAllTriggers(db)
            }
        }

        fun create(context: Context): KostBahagiaDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                KostBahagiaDatabase::class.java,
                DB_NAME
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .addCallback(GuardCallback())
                .build()
        }

        fun createInMemory(context: Context): KostBahagiaDatabase {
            return Room.inMemoryDatabaseBuilder(
                context.applicationContext,
                KostBahagiaDatabase::class.java
            )
                .allowMainThreadQueries()
                .addCallback(GuardCallback())
                .build()
        }

        fun guardCallback(): Callback = GuardCallback()
    }

    private class GuardCallback : Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            DatabaseGuards.installAllTriggers(db)
        }

        override fun onOpen(db: SupportSQLiteDatabase) {
            super.onOpen(db)
            if (!db.inTransaction()) {
                db.setForeignKeyConstraintsEnabled(true)
            }
            DatabaseGuards.installAllTriggers(db)
        }
    }
}
