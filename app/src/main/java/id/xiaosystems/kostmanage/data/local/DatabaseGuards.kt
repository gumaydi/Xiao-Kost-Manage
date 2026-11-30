package id.xiaosystems.kostmanage.data.local

import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Installs SQLite triggers matching database/schema.sql plus constraint guards
 * (e.g., one active lease per room, positive money bounds, reversal date >= received date).
 * Partial unique index is modeled via triggers so Room schema verification remains clean.
 */
object DatabaseGuards {

    private val TRIGGER_NAMES = listOf(
        "leases_one_active_per_room_insert",
        "leases_one_active_per_room_update",
        "rooms_check_insert",
        "rooms_check_update",
        "tenants_check_insert",
        "tenants_check_update",
        "leases_check_insert",
        "leases_check_update",
        "invoices_check_insert",
        "invoices_check_update",
        "payments_check_insert",
        "reversals_check_insert",
        "payment_guard",
        "invoice_cancel_guard",
        "invoice_snapshot_immutable",
        "invoice_no_reopen",
        "payment_no_update",
        "payment_no_delete",
        "reversal_no_update",
        "reversal_no_delete",
        "cash_outflows_check_insert",
        "audit_no_update",
        "audit_no_delete"
    )

    private val TRIGGER_SQL = listOf(
        """
        CREATE TRIGGER IF NOT EXISTS leases_one_active_per_room_insert
        BEFORE INSERT ON leases
        WHEN NEW.status IN ('ACTIVE', 'BOOKED')
        BEGIN
            SELECT CASE
                WHEN EXISTS(SELECT 1 FROM leases WHERE room_id = NEW.room_id AND status IN ('ACTIVE', 'BOOKED'))
                THEN RAISE(ABORT, 'room already has an active or booked lease')
            END;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS leases_one_active_per_room_update
        BEFORE UPDATE OF room_id, status ON leases
        WHEN NEW.status IN ('ACTIVE', 'BOOKED')
        BEGIN
            SELECT CASE
                WHEN EXISTS(SELECT 1 FROM leases WHERE room_id = NEW.room_id AND status IN ('ACTIVE', 'BOOKED') AND id != OLD.id)
                THEN RAISE(ABORT, 'room already has an active or booked lease')
            END;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS rooms_check_insert
        BEFORE INSERT ON rooms
        BEGIN
            SELECT CASE
                WHEN length(NEW.code) NOT BETWEEN 1 AND 20 OR NEW.code != upper(trim(NEW.code))
                THEN RAISE(ABORT, 'invalid room code')
                WHEN length(NEW.name) > 80 OR length(NEW.floor) > 40 OR length(NEW.notes) > 500 OR length(NEW.facilities) > 300
                THEN RAISE(ABORT, 'room field length exceeded')
                WHEN NEW.capacity NOT BETWEEN 1 AND 10
                THEN RAISE(ABORT, 'invalid room capacity')
                WHEN typeof(NEW.default_rate) != 'integer' OR NEW.default_rate NOT BETWEEN 1 AND 9000000000000
                THEN RAISE(ABORT, 'invalid room default_rate')
                WHEN NEW.condition NOT IN ('READY', 'MAINTENANCE') OR NEW.archived NOT IN (0, 1)
                THEN RAISE(ABORT, 'invalid room condition/archived')
                WHEN NEW.gender_policy NOT IN ('MIXED', 'FEMALE_ONLY', 'MALE_ONLY')
                THEN RAISE(ABORT, 'invalid room gender_policy')
            END;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS rooms_check_update
        BEFORE UPDATE ON rooms
        BEGIN
            SELECT CASE
                WHEN length(NEW.code) NOT BETWEEN 1 AND 20 OR NEW.code != upper(trim(NEW.code))
                THEN RAISE(ABORT, 'invalid room code')
                WHEN length(NEW.name) > 80 OR length(NEW.floor) > 40 OR length(NEW.notes) > 500 OR length(NEW.facilities) > 300
                THEN RAISE(ABORT, 'room field length exceeded')
                WHEN NEW.capacity NOT BETWEEN 1 AND 10
                THEN RAISE(ABORT, 'invalid room capacity')
                WHEN typeof(NEW.default_rate) != 'integer' OR NEW.default_rate NOT BETWEEN 1 AND 9000000000000
                THEN RAISE(ABORT, 'invalid room default_rate')
                WHEN NEW.condition NOT IN ('READY', 'MAINTENANCE') OR NEW.archived NOT IN (0, 1)
                THEN RAISE(ABORT, 'invalid room condition/archived')
                WHEN NEW.gender_policy NOT IN ('MIXED', 'FEMALE_ONLY', 'MALE_ONLY')
                THEN RAISE(ABORT, 'invalid room gender_policy')
            END;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS tenants_check_insert
        BEFORE INSERT ON tenants
        BEGIN
            SELECT CASE
                WHEN length(trim(NEW.name)) NOT BETWEEN 1 AND 100
                THEN RAISE(ABORT, 'invalid tenant name')
                WHEN length(NEW.phone) > 30 OR length(NEW.address) > 300 OR length(NEW.emergency_name) > 100 OR length(NEW.emergency_phone) > 30 OR length(NEW.notes) > 1000 OR length(NEW.photo_path) > 300
                THEN RAISE(ABORT, 'tenant field length exceeded')
                WHEN NEW.archived NOT IN (0, 1)
                THEN RAISE(ABORT, 'invalid tenant archived flag')
            END;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS tenants_check_update
        BEFORE UPDATE ON tenants
        BEGIN
            SELECT CASE
                WHEN length(trim(NEW.name)) NOT BETWEEN 1 AND 100
                THEN RAISE(ABORT, 'invalid tenant name')
                WHEN length(NEW.phone) > 30 OR length(NEW.address) > 300 OR length(NEW.emergency_name) > 100 OR length(NEW.emergency_phone) > 30 OR length(NEW.notes) > 1000 OR length(NEW.photo_path) > 300
                THEN RAISE(ABORT, 'tenant field length exceeded')
                WHEN NEW.archived NOT IN (0, 1)
                THEN RAISE(ABORT, 'invalid tenant archived flag')
            END;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS leases_check_insert
        BEFORE INSERT ON leases
        BEGIN
            SELECT CASE
                WHEN NEW.start_date NOT GLOB '[0-9][0-9][0-9][0-9]-[0-9][0-9]-[0-9][0-9]'
                THEN RAISE(ABORT, 'invalid lease start_date')
                WHEN NEW.end_date IS NOT NULL AND NEW.end_date < NEW.start_date
                THEN RAISE(ABORT, 'invalid lease end_date')
                WHEN NEW.anchor_day NOT BETWEEN 1 AND 31
                THEN RAISE(ABORT, 'invalid anchor_day')
                WHEN typeof(NEW.monthly_rate) != 'integer' OR NEW.monthly_rate NOT BETWEEN 1 AND 9000000000000
                THEN RAISE(ABORT, 'invalid monthly_rate')
                WHEN NEW.status NOT IN ('ACTIVE', 'BOOKED', 'ENDED', 'CANCELLED')
                THEN RAISE(ABORT, 'invalid lease status')
                WHEN NOT ((NEW.status IN ('ACTIVE', 'BOOKED', 'CANCELLED') AND NEW.end_date IS NULL) OR (NEW.status = 'ENDED' AND NEW.end_date IS NOT NULL))
                THEN RAISE(ABORT, 'lease status and end_date mismatch')
                WHEN NEW.planned_months NOT BETWEEN 0 AND 120 OR NEW.booking_dp_amount NOT BETWEEN 0 AND 9000000000000
                THEN RAISE(ABORT, 'invalid planned_months or booking_dp_amount')
                WHEN NEW.checkout_type IS NOT NULL AND NEW.checkout_type NOT IN ('NORMAL', 'SUDDEN')
                THEN RAISE(ABORT, 'invalid checkout_type')
                WHEN length(NEW.notes) > 1000 OR length(NEW.checkout_reason) > 500
                THEN RAISE(ABORT, 'lease notes too long')
            END;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS leases_check_update
        BEFORE UPDATE ON leases
        BEGIN
            SELECT CASE
                WHEN NEW.start_date NOT GLOB '[0-9][0-9][0-9][0-9]-[0-9][0-9]-[0-9][0-9]'
                THEN RAISE(ABORT, 'invalid lease start_date')
                WHEN NEW.end_date IS NOT NULL AND NEW.end_date < NEW.start_date
                THEN RAISE(ABORT, 'invalid lease end_date')
                WHEN NEW.anchor_day NOT BETWEEN 1 AND 31
                THEN RAISE(ABORT, 'invalid anchor_day')
                WHEN typeof(NEW.monthly_rate) != 'integer' OR NEW.monthly_rate NOT BETWEEN 1 AND 9000000000000
                THEN RAISE(ABORT, 'invalid monthly_rate')
                WHEN NEW.status NOT IN ('ACTIVE', 'BOOKED', 'ENDED', 'CANCELLED')
                THEN RAISE(ABORT, 'invalid lease status')
                WHEN NOT ((NEW.status IN ('ACTIVE', 'BOOKED', 'CANCELLED') AND NEW.end_date IS NULL) OR (NEW.status = 'ENDED' AND NEW.end_date IS NOT NULL))
                THEN RAISE(ABORT, 'lease status and end_date mismatch')
                WHEN NEW.planned_months NOT BETWEEN 0 AND 120 OR NEW.booking_dp_amount NOT BETWEEN 0 AND 9000000000000
                THEN RAISE(ABORT, 'invalid planned_months or booking_dp_amount')
                WHEN NEW.checkout_type IS NOT NULL AND NEW.checkout_type NOT IN ('NORMAL', 'SUDDEN')
                THEN RAISE(ABORT, 'invalid checkout_type')
                WHEN length(NEW.notes) > 1000 OR length(NEW.checkout_reason) > 500
                THEN RAISE(ABORT, 'lease notes too long')
            END;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS invoices_check_insert
        BEFORE INSERT ON invoices
        BEGIN
            SELECT CASE
                WHEN NEW.period_end <= NEW.period_start
                THEN RAISE(ABORT, 'invalid invoice period')
                WHEN NEW.due_date != NEW.period_start
                THEN RAISE(ABORT, 'due_date must equal period_start')
                WHEN typeof(NEW.total_amount) != 'integer' OR NEW.total_amount NOT BETWEEN 1 AND 9000000000000
                THEN RAISE(ABORT, 'invalid invoice total_amount')
                WHEN NEW.period_months NOT BETWEEN 1 AND 36 OR NEW.base_amount NOT BETWEEN 0 AND 9000000000000 OR NEW.discount_amount NOT BETWEEN 0 AND 9000000000000
                THEN RAISE(ABORT, 'invalid invoice period_months/base_amount/discount_amount')
                WHEN NEW.lifecycle NOT IN ('ISSUED', 'CANCELLED')
                THEN RAISE(ABORT, 'invalid invoice lifecycle')
                WHEN NEW.lifecycle = 'CANCELLED' AND length(trim(NEW.cancel_reason)) = 0
                THEN RAISE(ABORT, 'cancel_reason required')
                WHEN length(NEW.cancel_reason) > 500 OR length(NEW.discount_note) > 200 OR length(NEW.room_code_snapshot) NOT BETWEEN 1 AND 20 OR length(NEW.tenant_name_snapshot) NOT BETWEEN 1 AND 100
                THEN RAISE(ABORT, 'invalid invoice snapshot/reason length')
            END;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS invoices_check_update
        BEFORE UPDATE ON invoices
        BEGIN
            SELECT CASE
                WHEN NEW.lifecycle NOT IN ('ISSUED', 'CANCELLED')
                THEN RAISE(ABORT, 'invalid invoice lifecycle')
                WHEN NEW.lifecycle = 'CANCELLED' AND length(trim(NEW.cancel_reason)) = 0
                THEN RAISE(ABORT, 'cancel_reason required')
                WHEN length(NEW.cancel_reason) > 500
                THEN RAISE(ABORT, 'cancel_reason too long')
            END;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS payments_check_insert
        BEFORE INSERT ON payments
        BEGIN
            SELECT CASE
                WHEN typeof(NEW.amount) != 'integer' OR NEW.amount NOT BETWEEN 1 AND 9000000000000
                THEN RAISE(ABORT, 'invalid payment amount')
                WHEN NEW.method NOT IN ('CASH', 'BANK_TRANSFER', 'OTHER')
                THEN RAISE(ABORT, 'invalid payment method')
                WHEN length(NEW.reference) > 100 OR length(NEW.notes) > 500 OR length(NEW.receipt_no) NOT BETWEEN 1 AND 80 OR length(NEW.proof_image_path) > 300
                THEN RAISE(ABORT, 'invalid payment field length')
            END;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS reversals_check_insert
        BEFORE INSERT ON payment_reversals
        BEGIN
            SELECT CASE
                WHEN length(trim(NEW.reason)) NOT BETWEEN 1 AND 500
                THEN RAISE(ABORT, 'reversal reason required')
                WHEN NEW.reversal_date < (SELECT received_date FROM payments WHERE id = NEW.payment_id)
                THEN RAISE(ABORT, 'reversal_date before payment received_date')
            END;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS payment_guard
        BEFORE INSERT ON payments
        BEGIN
            SELECT CASE
                WHEN NOT EXISTS(SELECT 1 FROM invoices WHERE id = NEW.invoice_id AND lifecycle = 'ISSUED')
                THEN RAISE(ABORT, 'invoice not payable')
            END;
            SELECT CASE
                WHEN NEW.amount > (SELECT outstanding FROM v_invoice_balances WHERE id = NEW.invoice_id)
                THEN RAISE(ABORT, 'payment exceeds outstanding')
            END;
            SELECT CASE
                WHEN NEW.replaces_payment_id IS NOT NULL AND NOT EXISTS(
                    SELECT 1 FROM payments old
                    JOIN payment_reversals r ON r.payment_id = old.id
                    WHERE old.id = NEW.replaces_payment_id AND old.invoice_id = NEW.invoice_id
                )
                THEN RAISE(ABORT, 'invalid correction reference')
            END;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS invoice_cancel_guard
        BEFORE UPDATE OF lifecycle ON invoices
        WHEN NEW.lifecycle = 'CANCELLED'
        BEGIN
            SELECT CASE
                WHEN (SELECT paid_amount FROM v_invoice_balances WHERE id = OLD.id) != 0
                THEN RAISE(ABORT, 'paid invoice cannot be cancelled')
            END;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS invoice_snapshot_immutable
        BEFORE UPDATE OF lease_id, period_start, period_end, due_date, total_amount, period_months, base_amount, discount_amount, discount_note, room_code_snapshot, tenant_name_snapshot ON invoices
        BEGIN
            SELECT RAISE(ABORT, 'invoice snapshot immutable');
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS invoice_no_reopen
        BEFORE UPDATE OF lifecycle ON invoices
        WHEN OLD.lifecycle = 'CANCELLED' AND NEW.lifecycle != 'CANCELLED'
        BEGIN
            SELECT RAISE(ABORT, 'cancelled invoice immutable');
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS payment_no_update
        BEFORE UPDATE ON payments
        BEGIN
            SELECT RAISE(ABORT, 'payment immutable');
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS payment_no_delete
        BEFORE DELETE ON payments
        BEGIN
            SELECT RAISE(ABORT, 'payment immutable');
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS reversal_no_update
        BEFORE UPDATE ON payment_reversals
        BEGIN
            SELECT RAISE(ABORT, 'reversal immutable');
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS reversal_no_delete
        BEFORE DELETE ON payment_reversals
        BEGIN
            SELECT RAISE(ABORT, 'reversal immutable');
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS cash_outflows_check_insert
        BEFORE INSERT ON cash_outflows
        BEGIN
            SELECT CASE
                WHEN typeof(NEW.amount) != 'integer' OR NEW.amount NOT BETWEEN 1 AND 9000000000000
                THEN RAISE(ABORT, 'invalid outflow amount')
                WHEN NEW.category NOT IN ('OWNER_REMITTANCE', 'OPERATIONAL', 'MAINTENANCE', 'OTHER')
                THEN RAISE(ABORT, 'invalid outflow category')
                WHEN NEW.method NOT IN ('CASH', 'BANK_TRANSFER', 'OTHER')
                THEN RAISE(ABORT, 'invalid outflow method')
                WHEN NEW.outflow_date NOT GLOB '[0-9][0-9][0-9][0-9]-[0-9][0-9]-[0-9][0-9]'
                THEN RAISE(ABORT, 'invalid outflow_date')
                WHEN length(NEW.recipient) > 100 OR length(NEW.reference) > 100 OR length(NEW.notes) > 500 OR length(NEW.proof_image_path) > 300
                THEN RAISE(ABORT, 'invalid outflow field length')
            END;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS audit_no_update
        BEFORE UPDATE ON audit_events
        BEGIN
            SELECT RAISE(ABORT, 'audit immutable');
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS audit_no_delete
        BEFORE DELETE ON audit_events
        BEGIN
            SELECT RAISE(ABORT, 'audit immutable');
        END
        """.trimIndent()
    )

    fun installAllTriggers(db: SupportSQLiteDatabase) {
        val hasCashOutflows = db.query(
            "SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = 'cash_outflows' LIMIT 1"
        ).use { cursor -> cursor.moveToFirst() }
        TRIGGER_SQL.forEach { sql ->
            if (!hasCashOutflows && sql.contains("ON cash_outflows")) {
                return@forEach
            }
            db.execSQL(sql)
        }
    }

    fun reinstallAllTriggers(db: SupportSQLiteDatabase) {
        dropAllTriggersForRestore(db)
        installAllTriggers(db)
    }

    /**
     * Restore-only helper. Must only be invoked inside a single restore transaction
     * and followed by installAllTriggers(db) before commit.
     */
    internal fun dropAllTriggersForRestore(db: SupportSQLiteDatabase) {
        TRIGGER_NAMES.forEach { name ->
            db.execSQL("DROP TRIGGER IF EXISTS $name")
        }
    }

    fun installedTriggerCount(db: SupportSQLiteDatabase): Int {
        db.query("SELECT COUNT(*) FROM sqlite_master WHERE type = 'trigger'").use { cursor ->
            return if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }
    }

    val expectedTriggerCount: Int = TRIGGER_NAMES.size
}
