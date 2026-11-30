package id.xiaosystems.kostmanage.integration

import android.content.Context
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import id.xiaosystems.kostmanage.data.local.DatabaseGuards
import id.xiaosystems.kostmanage.data.local.KostBahagiaDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class RoomSchemaMigrationTest {

    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        KostBahagiaDatabase::class.java
    )

    @Test
    fun `A32 exported v1 schema migrates cleanly to v3 preserving data and triggers`() {
        val dbName = "migration_test_${System.nanoTime()}.db"
        val context: Context = ApplicationProvider.getApplicationContext()
        try {
            val dbV1 = helper.createDatabase(dbName, 1)

            dbV1.execSQL(
                "INSERT INTO app_meta (id, database_id, property_name, timezone, logical_schema_version) " +
                    "VALUES (1, '00000000-0000-0000-0000-000000000001', 'Kost Migrasi', 'Asia/Jakarta', 1)"
            )
            dbV1.execSQL(
                "INSERT INTO rooms (id, code, name, floor, capacity, default_rate, condition, archived, notes) " +
                    "VALUES ('00000000-0000-0000-0000-00000000000a', 'M01', '', '1', 1, 700000, 'READY', 0, '')"
            )
            dbV1.close()

            val validated = helper.runMigrationsAndValidate(
                dbName,
                3,
                true,
                KostBahagiaDatabase.MIGRATION_1_2,
                KostBahagiaDatabase.MIGRATION_2_3
            )
            validated.query("SELECT property_name, bank_name FROM app_meta WHERE id = 1").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Kost Migrasi", c.getString(0))
                assertEquals("", c.getString(1))
            }
            validated.query("SELECT default_rate, facilities, gender_policy FROM rooms WHERE code = 'M01'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(700_000L, c.getLong(0))
                assertEquals("", c.getString(1))
                assertEquals("MIXED", c.getString(2))
            }
            validated.query("SELECT COUNT(*) FROM cash_outflows").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(0, c.getInt(0))
            }
            assertEquals(
                DatabaseGuards.expectedTriggerCount,
                DatabaseGuards.installedTriggerCount(validated)
            )
            validated.close()

            val reopened = Room.databaseBuilder(context, KostBahagiaDatabase::class.java, dbName)
                .allowMainThreadQueries()
                .addMigrations(KostBahagiaDatabase.MIGRATION_1_2, KostBahagiaDatabase.MIGRATION_2_3)
                .addCallback(KostBahagiaDatabase.guardCallback())
                .build()
            assertEquals(
                DatabaseGuards.expectedTriggerCount,
                DatabaseGuards.installedTriggerCount(reopened.openHelper.writableDatabase)
            )
            reopened.close()
        } finally {
            File(context.getDatabasePath(dbName).absolutePath).delete()
        }
    }
}
