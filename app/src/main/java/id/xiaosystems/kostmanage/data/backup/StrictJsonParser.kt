package id.xiaosystems.kostmanage.data.backup

import id.xiaosystems.kostmanage.core.money.RupiahMoney
import id.xiaosystems.kostmanage.core.time.BillingCycle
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
import id.xiaosystems.kostmanage.domain.BackupInvalidException
import java.time.OffsetDateTime
import java.util.UUID

/**
 * Strict JSON parser & contract validator for manifest.schema.json and backup.schema.json.
 * Rejects duplicate keys, unknown keys, type mismatches (e.g. boolean for int), out-of-range ints,
 * non-canonical UUIDs, invalid calendar dates, missing timezones, and >200,000 rows per table.
 */
object StrictJsonParser {
    private const val MAX_ROWS = 200_000
    private val SHA256_REGEX = Regex("^[0-9a-f]{64}$")

    fun parseManifest(raw: String): BackupManifest {
        val root = expectObject(parseStrictJson(raw), "$")
        assertExactKeys(
            root,
            setOf(
                "format", "format_version", "schema_version", "exported_at",
                "app_version", "database_id", "data_file", "sha256", "counts"
            ),
            "$"
        )
        val format = expectString(root["format"], "$.format", 100)
        if (format != "kost-bahagia-backup") {
            throw BackupInvalidException("Format file cadangan tidak dikenal.")
        }
        val formatVersion = expectIntInRange(root["format_version"], "$.format_version", 1, Int.MAX_VALUE)
        if (formatVersion != 1) {
            throw BackupInvalidException("Versi format cadangan ($formatVersion) tidak didukung aplikasi ini.")
        }
        val schemaVersion = expectIntInRange(root["schema_version"], "$.schema_version", 1, Int.MAX_VALUE)
        if (schemaVersion !in 1..3) {
            throw BackupInvalidException("Versi skema cadangan ($schemaVersion) tidak didukung aplikasi ini.")
        }
        val exportedAt = expectDateTime(root["exported_at"], "$.exported_at")
        val appVersion = expectString(root["app_version"], "$.app_version", 100)
        val databaseId = expectUuid(root["database_id"], "$.database_id")
        val dataFile = expectString(root["data_file"], "$.data_file", 100)
        if (dataFile != "data.json") {
            throw BackupInvalidException("Nama berkas data di manifest tidak valid.")
        }
        val sha256 = expectString(root["sha256"], "$.sha256", 64)
        if (!SHA256_REGEX.matches(sha256)) {
            throw BackupInvalidException("Format checksum SHA-256 tidak valid.")
        }

        val countsObj = expectObject(root["counts"], "$.counts")
        val baseCountKeys = setOf(
            "app_meta", "rooms", "tenants", "leases", "lease_members",
            "invoices", "payments", "payment_reversals", "audit_events"
        )
        val expectedCountKeys = if (schemaVersion >= 3) baseCountKeys + "cash_outflows" else baseCountKeys
        assertExactKeys(countsObj, expectedCountKeys, "$.counts")
        val counts = BackupCounts(
            appMeta = expectIntInRange(countsObj["app_meta"], "$.counts.app_meta", 0, MAX_ROWS),
            rooms = expectIntInRange(countsObj["rooms"], "$.counts.rooms", 0, MAX_ROWS),
            tenants = expectIntInRange(countsObj["tenants"], "$.counts.tenants", 0, MAX_ROWS),
            leases = expectIntInRange(countsObj["leases"], "$.counts.leases", 0, MAX_ROWS),
            leaseMembers = expectIntInRange(countsObj["lease_members"], "$.counts.lease_members", 0, MAX_ROWS),
            invoices = expectIntInRange(countsObj["invoices"], "$.counts.invoices", 0, MAX_ROWS),
            payments = expectIntInRange(countsObj["payments"], "$.counts.payments", 0, MAX_ROWS),
            paymentReversals = expectIntInRange(countsObj["payment_reversals"], "$.counts.payment_reversals", 0, MAX_ROWS),
            cashOutflows = if (schemaVersion >= 3) expectIntInRange(countsObj["cash_outflows"], "$.counts.cash_outflows", 0, MAX_ROWS) else 0,
            auditEvents = expectIntInRange(countsObj["audit_events"], "$.counts.audit_events", 0, MAX_ROWS)
        )

        return BackupManifest(
            format = format,
            formatVersion = formatVersion,
            schemaVersion = schemaVersion,
            exportedAt = exportedAt,
            appVersion = appVersion,
            databaseId = databaseId,
            dataFile = dataFile,
            sha256 = sha256,
            counts = counts
        )
    }

    fun parseBackupData(raw: String): BackupData {
        val root = expectObject(parseStrictJson(raw), "$")
        assertExactKeys(root, setOf("schema_version", "tables"), "$")
        val schemaVersion = expectIntInRange(root["schema_version"], "$.schema_version", 1, Int.MAX_VALUE)
        if (schemaVersion !in 1..3) {
            throw BackupInvalidException("Versi skema data ($schemaVersion) tidak didukung aplikasi ini.")
        }
        val tablesObj = expectObject(root["tables"], "$.tables")
        val baseTableKeys = setOf(
            "app_meta", "rooms", "tenants", "leases", "lease_members",
            "invoices", "payments", "payment_reversals", "audit_events"
        )
        val tableKeys = if (schemaVersion >= 3) baseTableKeys + "cash_outflows" else baseTableKeys
        assertExactKeys(tablesObj, tableKeys, "$.tables")

        val appMetaRequiredKeys = if (schemaVersion >= 3) {
            setOf(
                "id", "database_id", "property_name", "timezone", "logical_schema_version",
                "owner_name", "phone", "address", "bank_name", "bank_account_number",
                "bank_account_holder", "invoice_footer_note"
            )
        } else {
            setOf("id", "database_id", "property_name", "timezone", "logical_schema_version")
        }
        val appMetaArr = expectArray(tablesObj["app_meta"], "$.tables.app_meta", 1, 1)
        val appMeta = appMetaArr.mapIndexed { idx, elem ->
            val o = expectObject(elem, "$.tables.app_meta[$idx]")
            assertExactKeys(o, appMetaRequiredKeys, "$.tables.app_meta[$idx]")
            val id = expectIntInRange(o["id"], "$.tables.app_meta[$idx].id", 1, 1)
            val lsv = expectIntInRange(o["logical_schema_version"], "$.tables.app_meta[$idx].logical_schema_version", 1, 3)
            AppMetaEntity(
                id = id,
                databaseId = expectUuid(o["database_id"], "$.tables.app_meta[$idx].database_id"),
                propertyName = expectString(o["property_name"], "$.tables.app_meta[$idx].property_name", 100),
                timezone = expectString(o["timezone"], "$.tables.app_meta[$idx].timezone", 100),
                logicalSchemaVersion = lsv,
                ownerName = if (schemaVersion >= 3) expectString(o["owner_name"], "$.tables.app_meta[$idx].owner_name", 100) else "",
                phone = if (schemaVersion >= 3) expectString(o["phone"], "$.tables.app_meta[$idx].phone", 30) else "",
                address = if (schemaVersion >= 3) expectString(o["address"], "$.tables.app_meta[$idx].address", 300) else "",
                bankName = if (schemaVersion >= 3) expectString(o["bank_name"], "$.tables.app_meta[$idx].bank_name", 80) else "",
                bankAccountNumber = if (schemaVersion >= 3) expectString(o["bank_account_number"], "$.tables.app_meta[$idx].bank_account_number", 60) else "",
                bankAccountHolder = if (schemaVersion >= 3) expectString(o["bank_account_holder"], "$.tables.app_meta[$idx].bank_account_holder", 100) else "",
                invoiceFooterNote = if (schemaVersion >= 3) expectString(o["invoice_footer_note"], "$.tables.app_meta[$idx].invoice_footer_note", 300) else ""
            )
        }

        val roomRequiredKeys = when (schemaVersion) {
            1 -> setOf("id", "code", "name", "floor", "capacity", "default_rate", "condition", "archived", "notes")
            2 -> setOf("id", "code", "name", "floor", "capacity", "default_rate", "condition", "archived", "notes", "facilities")
            else -> setOf("id", "code", "name", "floor", "capacity", "default_rate", "condition", "archived", "notes", "facilities", "gender_policy")
        }
        val rooms = expectArray(tablesObj["rooms"], "$.tables.rooms", 0, MAX_ROWS).mapIndexed { idx, elem ->
            val p = "$.tables.rooms[$idx]"
            val o = expectObject(elem, p)
            assertExactKeys(o, roomRequiredKeys, p)
            RoomEntity(
                id = expectUuid(o["id"], "$p.id"),
                code = expectString(o["code"], "$p.code", 20),
                name = expectString(o["name"], "$p.name", 80),
                floor = expectString(o["floor"], "$p.floor", 40),
                capacity = expectIntInRange(o["capacity"], "$p.capacity", 1, 10),
                defaultRate = expectLongInRange(o["default_rate"], "$p.default_rate", 1L, RupiahMoney.MAX_RUPIAH),
                condition = expectEnum(o["condition"], "$p.condition", setOf("READY", "MAINTENANCE")),
                archived = expectIntEnum(o["archived"], "$p.archived", setOf(0, 1)),
                notes = expectString(o["notes"], "$p.notes", 500),
                facilities = if (schemaVersion >= 2) expectString(o["facilities"], "$p.facilities", 300) else "",
                genderPolicy = if (schemaVersion >= 3) expectEnum(o["gender_policy"], "$p.gender_policy", setOf("MIXED", "FEMALE_ONLY", "MALE_ONLY")) else "MIXED"
            )
        }

        val tenantRequiredKeys = if (schemaVersion >= 3) {
            setOf("id", "name", "phone", "address", "emergency_name", "emergency_phone", "notes", "archived", "photo_path")
        } else {
            setOf("id", "name", "phone", "address", "emergency_name", "emergency_phone", "notes", "archived")
        }
        val tenants = expectArray(tablesObj["tenants"], "$.tables.tenants", 0, MAX_ROWS).mapIndexed { idx, elem ->
            val p = "$.tables.tenants[$idx]"
            val o = expectObject(elem, p)
            assertExactKeys(o, tenantRequiredKeys, p)
            TenantEntity(
                id = expectUuid(o["id"], "$p.id"),
                name = expectString(o["name"], "$p.name", 100),
                phone = expectString(o["phone"], "$p.phone", 30),
                address = expectString(o["address"], "$p.address", 300),
                emergencyName = expectString(o["emergency_name"], "$p.emergency_name", 100),
                emergencyPhone = expectString(o["emergency_phone"], "$p.emergency_phone", 30),
                notes = expectString(o["notes"], "$p.notes", 1000),
                archived = expectIntEnum(o["archived"], "$p.archived", setOf(0, 1)),
                photoPath = if (schemaVersion >= 3) expectString(o["photo_path"], "$p.photo_path", 300) else ""
            )
        }

        val leaseRequiredKeys = when (schemaVersion) {
            1 -> setOf("id", "request_id", "room_id", "primary_tenant_id", "start_date", "end_date", "anchor_day", "monthly_rate", "status", "notes")
            2 -> setOf("id", "request_id", "room_id", "primary_tenant_id", "start_date", "end_date", "anchor_day", "monthly_rate", "status", "notes", "planned_months", "planned_end_date", "booking_dp_amount", "booking_date")
            else -> setOf("id", "request_id", "room_id", "primary_tenant_id", "start_date", "end_date", "anchor_day", "monthly_rate", "status", "notes", "planned_months", "planned_end_date", "booking_dp_amount", "booking_date", "checkout_type", "checkout_reason")
        }
        val leases = expectArray(tablesObj["leases"], "$.tables.leases", 0, MAX_ROWS).mapIndexed { idx, elem ->
            val p = "$.tables.leases[$idx]"
            val o = expectObject(elem, p)
            assertExactKeys(o, leaseRequiredKeys, p)
            val statusAllowed = if (schemaVersion == 1) setOf("ACTIVE", "ENDED") else setOf("ACTIVE", "BOOKED", "ENDED", "CANCELLED")
            val checkoutTypeVal = if (schemaVersion >= 3 && o["checkout_type"] !is JsonVal.Null) {
                expectEnum(o["checkout_type"], "$p.checkout_type", setOf("NORMAL", "SUDDEN"))
            } else {
                null
            }
            LeaseEntity(
                id = expectUuid(o["id"], "$p.id"),
                requestId = expectUuid(o["request_id"], "$p.request_id"),
                roomId = expectUuid(o["room_id"], "$p.room_id"),
                primaryTenantId = expectUuid(o["primary_tenant_id"], "$p.primary_tenant_id"),
                startDate = expectDate(o["start_date"], "$p.start_date"),
                endDate = expectNullableDate(o["end_date"], "$p.end_date"),
                anchorDay = expectIntInRange(o["anchor_day"], "$p.anchor_day", 1, 31),
                monthlyRate = expectLongInRange(o["monthly_rate"], "$p.monthly_rate", 1L, RupiahMoney.MAX_RUPIAH),
                status = expectEnum(o["status"], "$p.status", statusAllowed),
                notes = expectString(o["notes"], "$p.notes", 1000),
                plannedMonths = if (schemaVersion >= 2) expectIntInRange(o["planned_months"], "$p.planned_months", 0, 120) else 0,
                plannedEndDate = if (schemaVersion >= 2) expectNullableDate(o["planned_end_date"], "$p.planned_end_date") else null,
                bookingDpAmount = if (schemaVersion >= 2) expectLongInRange(o["booking_dp_amount"], "$p.booking_dp_amount", 0L, RupiahMoney.MAX_RUPIAH) else 0L,
                bookingDate = if (schemaVersion >= 2) expectNullableDate(o["booking_date"], "$p.booking_date") else null,
                checkoutType = checkoutTypeVal,
                checkoutReason = if (schemaVersion >= 3) expectString(o["checkout_reason"], "$p.checkout_reason", 500) else ""
            )
        }

        val leaseMembers = expectArray(tablesObj["lease_members"], "$.tables.lease_members", 0, MAX_ROWS).mapIndexed { idx, elem ->
            val p = "$.tables.lease_members[$idx]"
            val o = expectObject(elem, p)
            assertExactKeys(o, setOf("lease_id", "tenant_id"), p)
            LeaseMemberEntity(
                leaseId = expectUuid(o["lease_id"], "$p.lease_id"),
                tenantId = expectUuid(o["tenant_id"], "$p.tenant_id")
            )
        }

        val invoiceRequiredKeys = if (schemaVersion == 1) {
            setOf("id", "lease_id", "period_start", "period_end", "due_date", "total_amount", "lifecycle", "cancel_reason", "room_code_snapshot", "tenant_name_snapshot")
        } else {
            setOf("id", "lease_id", "period_start", "period_end", "due_date", "total_amount", "lifecycle", "cancel_reason", "room_code_snapshot", "tenant_name_snapshot", "period_months", "base_amount", "discount_amount", "discount_note")
        }
        val invoices = expectArray(tablesObj["invoices"], "$.tables.invoices", 0, MAX_ROWS).mapIndexed { idx, elem ->
            val p = "$.tables.invoices[$idx]"
            val o = expectObject(elem, p)
            assertExactKeys(o, invoiceRequiredKeys, p)
            val totalAmt = expectLongInRange(o["total_amount"], "$p.total_amount", 1L, RupiahMoney.MAX_RUPIAH)
            InvoiceEntity(
                id = expectUuid(o["id"], "$p.id"),
                leaseId = expectUuid(o["lease_id"], "$p.lease_id"),
                periodStart = expectDate(o["period_start"], "$p.period_start"),
                periodEnd = expectDate(o["period_end"], "$p.period_end"),
                dueDate = expectDate(o["due_date"], "$p.due_date"),
                totalAmount = totalAmt,
                lifecycle = expectEnum(o["lifecycle"], "$p.lifecycle", setOf("ISSUED", "CANCELLED")),
                cancelReason = expectString(o["cancel_reason"], "$p.cancel_reason", 500),
                roomCodeSnapshot = expectString(o["room_code_snapshot"], "$p.room_code_snapshot", 20),
                tenantNameSnapshot = expectString(o["tenant_name_snapshot"], "$p.tenant_name_snapshot", 100),
                periodMonths = if (schemaVersion >= 2) expectIntInRange(o["period_months"], "$p.period_months", 1, 36) else 1,
                baseAmount = if (schemaVersion >= 2) expectLongInRange(o["base_amount"], "$p.base_amount", 0L, RupiahMoney.MAX_RUPIAH) else totalAmt,
                discountAmount = if (schemaVersion >= 2) expectLongInRange(o["discount_amount"], "$p.discount_amount", 0L, RupiahMoney.MAX_RUPIAH) else 0L,
                discountNote = if (schemaVersion >= 2) expectString(o["discount_note"], "$p.discount_note", 200) else ""
            )
        }

        val paymentRequiredKeys = if (schemaVersion >= 3) {
            setOf("id", "request_id", "batch_id", "invoice_id", "amount", "received_date", "recorded_at", "method", "reference", "notes", "receipt_no", "replaces_payment_id", "proof_image_path")
        } else {
            setOf("id", "request_id", "batch_id", "invoice_id", "amount", "received_date", "recorded_at", "method", "reference", "notes", "receipt_no", "replaces_payment_id")
        }
        val payments = expectArray(tablesObj["payments"], "$.tables.payments", 0, MAX_ROWS).mapIndexed { idx, elem ->
            val p = "$.tables.payments[$idx]"
            val o = expectObject(elem, p)
            assertExactKeys(o, paymentRequiredKeys, p)
            PaymentEntity(
                id = expectUuid(o["id"], "$p.id"),
                requestId = expectUuid(o["request_id"], "$p.request_id"),
                batchId = expectUuid(o["batch_id"], "$p.batch_id"),
                invoiceId = expectUuid(o["invoice_id"], "$p.invoice_id"),
                amount = expectLongInRange(o["amount"], "$p.amount", 1L, RupiahMoney.MAX_RUPIAH),
                receivedDate = expectDate(o["received_date"], "$p.received_date"),
                recordedAt = expectDateTime(o["recorded_at"], "$p.recorded_at"),
                method = expectEnum(o["method"], "$p.method", setOf("CASH", "BANK_TRANSFER", "OTHER")),
                reference = expectString(o["reference"], "$p.reference", 100),
                notes = expectString(o["notes"], "$p.notes", 500),
                receiptNo = expectString(o["receipt_no"], "$p.receipt_no", 80),
                replacesPaymentId = expectNullableUuid(o["replaces_payment_id"], "$p.replaces_payment_id"),
                proofImagePath = if (schemaVersion >= 3) expectString(o["proof_image_path"], "$p.proof_image_path", 300) else ""
            )
        }

        val reversals = expectArray(tablesObj["payment_reversals"], "$.tables.payment_reversals", 0, MAX_ROWS).mapIndexed { idx, elem ->
            val p = "$.tables.payment_reversals[$idx]"
            val o = expectObject(elem, p)
            assertExactKeys(o, setOf("id", "payment_id", "reversal_date", "recorded_at", "reason"), p)
            PaymentReversalEntity(
                id = expectUuid(o["id"], "$p.id"),
                paymentId = expectUuid(o["payment_id"], "$p.payment_id"),
                reversalDate = expectDate(o["reversal_date"], "$p.reversal_date"),
                recordedAt = expectDateTime(o["recorded_at"], "$p.recorded_at"),
                reason = expectString(o["reason"], "$p.reason", 500)
            )
        }

        val cashOutflows = if (schemaVersion >= 3) {
            expectArray(tablesObj["cash_outflows"], "$.tables.cash_outflows", 0, MAX_ROWS).mapIndexed { idx, elem ->
                val p = "$.tables.cash_outflows[$idx]"
                val o = expectObject(elem, p)
                assertExactKeys(
                    o,
                    setOf("id", "request_id", "outflow_date", "recorded_at", "amount", "category", "recipient", "method", "reference", "notes", "proof_image_path"),
                    p
                )
                CashOutflowEntity(
                    id = expectUuid(o["id"], "$p.id"),
                    requestId = expectUuid(o["request_id"], "$p.request_id"),
                    outflowDate = expectDate(o["outflow_date"], "$p.outflow_date"),
                    recordedAt = expectDateTime(o["recorded_at"], "$p.recorded_at"),
                    amount = expectLongInRange(o["amount"], "$p.amount", 1L, RupiahMoney.MAX_RUPIAH),
                    category = expectEnum(o["category"], "$p.category", setOf("OWNER_REMITTANCE", "OPERATIONAL", "MAINTENANCE", "OTHER")),
                    recipient = expectString(o["recipient"], "$p.recipient", 100),
                    method = expectEnum(o["method"], "$p.method", setOf("CASH", "BANK_TRANSFER", "OTHER")),
                    reference = expectString(o["reference"], "$p.reference", 100),
                    notes = expectString(o["notes"], "$p.notes", 500),
                    proofImagePath = expectString(o["proof_image_path"], "$p.proof_image_path", 300)
                )
            }
        } else {
            emptyList()
        }

        val auditEvents = expectArray(tablesObj["audit_events"], "$.tables.audit_events", 0, MAX_ROWS).mapIndexed { idx, elem ->
            val p = "$.tables.audit_events[$idx]"
            val o = expectObject(elem, p)
            assertExactKeys(o, setOf("id", "event_type", "entity_id", "occurred_at", "summary"), p)
            AuditEventEntity(
                id = expectUuid(o["id"], "$p.id"),
                eventType = expectString(o["event_type"], "$p.event_type", 80),
                entityId = expectUuid(o["entity_id"], "$p.entity_id"),
                occurredAt = expectDateTime(o["occurred_at"], "$p.occurred_at"),
                summary = expectString(o["summary"], "$p.summary", 1000)
            )
        }

        return BackupData(
            schemaVersion = schemaVersion,
            tables = BackupTables(
                appMeta = appMeta,
                rooms = rooms,
                tenants = tenants,
                leases = leases,
                leaseMembers = leaseMembers,
                invoices = invoices,
                payments = payments,
                paymentReversals = reversals,
                cashOutflows = cashOutflows,
                auditEvents = auditEvents
            )
        )
    }

    private sealed interface JsonVal {
        data object Null : JsonVal
        data class Bool(val value: Boolean) : JsonVal
        data class IntNum(val value: Long) : JsonVal
        data class DecimalNum(val raw: String) : JsonVal
        data class Str(val value: String) : JsonVal
        data class Arr(val items: List<JsonVal>) : JsonVal
        data class Obj(val entries: LinkedHashMap<String, JsonVal>) : JsonVal
    }

    private fun parseStrictJson(input: String): JsonVal {
        val reader = StrictReader(input)
        val value = reader.readValue()
        reader.skipWhitespace()
        if (!reader.isEof()) {
            throw BackupInvalidException("Format JSON tidak valid (karakter sisa di akhir).")
        }
        return value
    }

    private class StrictReader(private val s: String) {
        private var pos = 0

        fun isEof(): Boolean = pos >= s.length

        fun skipWhitespace() {
            while (pos < s.length) {
                when (s[pos]) {
                    ' ', '\t', '\r', '\n' -> pos++
                    else -> return
                }
            }
        }

        fun readValue(): JsonVal {
            skipWhitespace()
            if (pos >= s.length) throw BackupInvalidException("JSON terpotong.")
            return when (val ch = s[pos]) {
                '{' -> readObject()
                '[' -> readArray()
                '"' -> JsonVal.Str(readString())
                't' -> {
                    expectLiteral("true")
                    JsonVal.Bool(true)
                }
                'f' -> {
                    expectLiteral("false")
                    JsonVal.Bool(false)
                }
                'n' -> {
                    expectLiteral("null")
                    JsonVal.Null
                }
                '-', in '0'..'9' -> readNumber()
                else -> throw BackupInvalidException("Token JSON tidak valid pada posisi $pos: '$ch'.")
            }
        }

        private fun expectLiteral(lit: String) {
            if (!s.startsWith(lit, pos)) {
                throw BackupInvalidException("Literal JSON tidak valid pada posisi $pos.")
            }
            pos += lit.length
        }

        private fun readObject(): JsonVal.Obj {
            pos++ // '{'
            val map = LinkedHashMap<String, JsonVal>()
            skipWhitespace()
            if (pos < s.length && s[pos] == '}') {
                pos++
                return JsonVal.Obj(map)
            }
            while (true) {
                skipWhitespace()
                if (pos >= s.length || s[pos] != '"') {
                    throw BackupInvalidException("Kunci objek JSON harus berupa string.")
                }
                val key = readString()
                if (map.containsKey(key)) {
                    throw BackupInvalidException("Kunci JSON duplikat ditemukan: $key.")
                }
                skipWhitespace()
                if (pos >= s.length || s[pos] != ':') {
                    throw BackupInvalidException("Diharapkan ':' setelah kunci $key.")
                }
                pos++
                val value = readValue()
                map[key] = value
                skipWhitespace()
                if (pos >= s.length) throw BackupInvalidException("Objek JSON tidak ditutup.")
                when (s[pos]) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return JsonVal.Obj(map)
                    }
                    else -> throw BackupInvalidException("Karakter pemisah objek JSON tidak valid.")
                }
            }
        }

        private fun readArray(): JsonVal.Arr {
            pos++ // '['
            val list = mutableListOf<JsonVal>()
            skipWhitespace()
            if (pos < s.length && s[pos] == ']') {
                pos++
                return JsonVal.Arr(list)
            }
            while (true) {
                list += readValue()
                skipWhitespace()
                if (pos >= s.length) throw BackupInvalidException("Array JSON tidak ditutup.")
                when (s[pos]) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return JsonVal.Arr(list)
                    }
                    else -> throw BackupInvalidException("Karakter pemisah array JSON tidak valid.")
                }
            }
        }

        private fun readString(): String {
            pos++ // '"'
            val sb = StringBuilder()
            while (pos < s.length) {
                val ch = s[pos++]
                when {
                    ch == '"' -> return sb.toString()
                    ch == '\\' -> {
                        if (pos >= s.length) throw BackupInvalidException("Escape string JSON tidak lengkap.")
                        when (val esc = s[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > s.length) throw BackupInvalidException("Escape unicode JSON tidak lengkap.")
                                val hex = s.substring(pos, pos + 4)
                                val code = hex.toIntOrNull(16)
                                    ?: throw BackupInvalidException("Escape unicode JSON tidak valid.")
                                sb.append(code.toChar())
                                pos += 4
                            }
                            else -> throw BackupInvalidException("Karakter escape JSON tidak dikenal: \\$esc")
                        }
                    }
                    ch.code < 0x20 -> throw BackupInvalidException("Karakter kontrol tidak diizinkan dalam string JSON.")
                    else -> sb.append(ch)
                }
            }
            throw BackupInvalidException("String JSON tidak ditutup.")
        }

        private fun readNumber(): JsonVal {
            val start = pos
            if (s[pos] == '-') pos++
            if (pos >= s.length || s[pos] !in '0'..'9') {
                throw BackupInvalidException("Angka JSON tidak valid.")
            }
            if (s[pos] == '0') {
                pos++
                if (pos < s.length && s[pos] in '0'..'9') {
                    throw BackupInvalidException("Angka JSON tidak boleh memiliki nol di depan.")
                }
            } else {
                while (pos < s.length && s[pos] in '0'..'9') pos++
            }
            var isDecimal = false
            if (pos < s.length && s[pos] == '.') {
                isDecimal = true
                pos++
                if (pos >= s.length || s[pos] !in '0'..'9') {
                    throw BackupInvalidException("Angka desimal JSON tidak valid.")
                }
                while (pos < s.length && s[pos] in '0'..'9') pos++
            }
            if (pos < s.length && (s[pos] == 'e' || s[pos] == 'E')) {
                isDecimal = true
                pos++
                if (pos < s.length && (s[pos] == '+' || s[pos] == '-')) pos++
                if (pos >= s.length || s[pos] !in '0'..'9') {
                    throw BackupInvalidException("Eksponen angka JSON tidak valid.")
                }
                while (pos < s.length && s[pos] in '0'..'9') pos++
            }
            val raw = s.substring(start, pos)
            if (isDecimal) return JsonVal.DecimalNum(raw)
            val parsed = raw.toLongOrNull()
                ?: throw BackupInvalidException("Angka melebihi rentang Long: $raw")
            return JsonVal.IntNum(parsed)
        }
    }

    private fun expectObject(v: JsonVal?, path: String): LinkedHashMap<String, JsonVal> {
        return (v as? JsonVal.Obj)?.entries
            ?: throw BackupInvalidException("Struktur $path harus berupa objek.")
    }

    private fun expectArray(v: JsonVal?, path: String, minItems: Int, maxItems: Int): List<JsonVal> {
        val list = (v as? JsonVal.Arr)?.items
            ?: throw BackupInvalidException("Struktur $path harus berupa array.")
        if (list.size < minItems || list.size > maxItems) {
            throw BackupInvalidException("Jumlah item pada $path di luar batas ($minItems..$maxItems).")
        }
        return list
    }

    private fun assertExactKeys(obj: Map<String, JsonVal>, required: Set<String>, path: String) {
        val missing = required - obj.keys
        if (missing.isNotEmpty()) {
            throw BackupInvalidException("Kolom wajib tidak ditemukan pada $path: ${missing.joinToString()}")
        }
        val unknown = obj.keys - required
        if (unknown.isNotEmpty()) {
            throw BackupInvalidException("Kolom tidak dikenal pada $path: ${unknown.joinToString()}")
        }
    }

    private fun expectString(v: JsonVal?, path: String, maxLength: Int): String {
        val str = (v as? JsonVal.Str)?.value
            ?: throw BackupInvalidException("Field $path harus berupa teks.")
        if (str.length > maxLength) {
            throw BackupInvalidException("Panjang field $path melebihi batas ($maxLength).")
        }
        return str
    }

    private fun expectEnum(v: JsonVal?, path: String, allowed: Set<String>): String {
        val str = expectString(v, path, 100)
        if (str !in allowed) {
            throw BackupInvalidException("Nilai field $path tidak valid: $str.")
        }
        return str
    }

    private fun expectIntEnum(v: JsonVal?, path: String, allowed: Set<Int>): Int {
        val num = (v as? JsonVal.IntNum)?.value
            ?: throw BackupInvalidException("Field $path harus berupa bilangan bulat.")
        if (num !in Int.MIN_VALUE..Int.MAX_VALUE || num.toInt() !in allowed) {
            throw BackupInvalidException("Nilai field $path tidak valid.")
        }
        return num.toInt()
    }

    private fun expectIntInRange(v: JsonVal?, path: String, min: Int, max: Int): Int {
        val num = (v as? JsonVal.IntNum)?.value
            ?: throw BackupInvalidException("Field $path harus berupa bilangan bulat.")
        if (num < min || num > max) {
            throw BackupInvalidException("Nilai $path ($num) di luar rentang $min..$max.")
        }
        return num.toInt()
    }

    private fun expectLongInRange(v: JsonVal?, path: String, min: Long, max: Long): Long {
        val num = (v as? JsonVal.IntNum)?.value
            ?: throw BackupInvalidException("Field $path harus berupa bilangan bulat.")
        if (num < min || num > max) {
            throw BackupInvalidException("Nilai $path ($num) di luar rentang $min..$max.")
        }
        return num
    }

    private fun expectUuid(v: JsonVal?, path: String): String {
        val str = expectString(v, path, 64)
        val parsed = runCatching { UUID.fromString(str) }.getOrNull()
        if (parsed == null || parsed.toString() != str) {
            throw BackupInvalidException("Format UUID tidak valid pada $path.")
        }
        return str
    }

    private fun expectNullableUuid(v: JsonVal?, path: String): String? {
        if (v is JsonVal.Null) return null
        return expectUuid(v, path)
    }

    private fun expectDate(v: JsonVal?, path: String): String {
        val str = expectString(v, path, 20)
        val parsed = BillingCycle.parseStrictLocalDate(str)
            ?: throw BackupInvalidException("Tanggal kalender tidak valid pada $path: $str.")
        return parsed.toString()
    }

    private fun expectNullableDate(v: JsonVal?, path: String): String? {
        if (v is JsonVal.Null) return null
        return expectDate(v, path)
    }

    private fun expectDateTime(v: JsonVal?, path: String): String {
        val str = expectString(v, path, 64)
        val parsed = runCatching { OffsetDateTime.parse(str) }.getOrNull()
            ?: throw BackupInvalidException("Timestamp UTC/timezone tidak valid pada $path.")
        if (parsed.offset == null) {
            throw BackupInvalidException("Timestamp pada $path wajib menyertakan zona waktu.")
        }
        return str
    }
}
