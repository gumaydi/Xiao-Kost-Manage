package id.xiaosystems.kostmanage.app

import android.content.Context
import id.xiaosystems.kostmanage.BuildConfig
import id.xiaosystems.kostmanage.core.time.AppClock
import id.xiaosystems.kostmanage.core.time.SystemAppClock
import id.xiaosystems.kostmanage.data.backup.ExportBackupUseCase
import id.xiaosystems.kostmanage.data.backup.PreviewRestoreUseCase
import id.xiaosystems.kostmanage.data.backup.RestoreBackupUseCase
import id.xiaosystems.kostmanage.data.local.KostBahagiaDatabase
import id.xiaosystems.kostmanage.data.local.PreferencesStore
import id.xiaosystems.kostmanage.data.local.WriteGate
import id.xiaosystems.kostmanage.domain.usecase.ActivateBookingUseCase
import id.xiaosystems.kostmanage.domain.usecase.ArchiveRoomUseCase
import id.xiaosystems.kostmanage.domain.usecase.ArchiveTenantUseCase
import id.xiaosystems.kostmanage.domain.usecase.CancelBookingUseCase
import id.xiaosystems.kostmanage.domain.usecase.CancelInvoiceUseCase
import id.xiaosystems.kostmanage.domain.usecase.CheckoutLeaseUseCase
import id.xiaosystems.kostmanage.domain.usecase.CreateBookingUseCase
import id.xiaosystems.kostmanage.domain.usecase.CreateLeaseUseCase
import id.xiaosystems.kostmanage.domain.usecase.DemoSeedUseCase
import id.xiaosystems.kostmanage.domain.usecase.GenerateAdvanceInvoicesUseCase
import id.xiaosystems.kostmanage.domain.usecase.GeneratePackageInvoiceUseCase
import id.xiaosystems.kostmanage.domain.usecase.GenerateReportUseCase
import id.xiaosystems.kostmanage.domain.usecase.PreviewCheckoutUseCase
import id.xiaosystems.kostmanage.domain.usecase.ReconcileInvoicesUseCase
import id.xiaosystems.kostmanage.domain.usecase.RecordCashOutflowUseCase
import id.xiaosystems.kostmanage.domain.usecase.RecordPaymentBatchUseCase
import id.xiaosystems.kostmanage.domain.usecase.ResetAllDataUseCase
import id.xiaosystems.kostmanage.domain.usecase.ReversePaymentUseCase
import id.xiaosystems.kostmanage.domain.usecase.SaveRoomUseCase
import id.xiaosystems.kostmanage.domain.usecase.SaveTenantUseCase
import id.xiaosystems.kostmanage.domain.usecase.SetupPropertyUseCase
import id.xiaosystems.kostmanage.domain.usecase.UpdatePropertySettingsUseCase

class AppContainer(
    val context: Context,
    val db: KostBahagiaDatabase = KostBahagiaDatabase.create(context),
    val clock: AppClock = SystemAppClock(),
    val writeGate: WriteGate = WriteGate(),
    val preferencesStore: PreferencesStore = PreferencesStore(context)
) {
    val setupProperty = SetupPropertyUseCase(db, writeGate, clock)
    val updatePropertySettings = UpdatePropertySettingsUseCase(db, writeGate, clock)
    val resetAllData = ResetAllDataUseCase(context, db, writeGate, preferencesStore)
    val saveRoom = SaveRoomUseCase(db, writeGate, clock)
    val archiveRoom = ArchiveRoomUseCase(db, writeGate, clock)
    val saveTenant = SaveTenantUseCase(db, writeGate, clock)
    val archiveTenant = ArchiveTenantUseCase(db, writeGate, clock)
    val createLease = CreateLeaseUseCase(db, writeGate, clock)
    val createBooking = CreateBookingUseCase(db, writeGate, clock)
    val activateBooking = ActivateBookingUseCase(db, writeGate, clock)
    val cancelBooking = CancelBookingUseCase(db, writeGate, clock)
    val previewCheckout = PreviewCheckoutUseCase(db, clock)
    val checkoutLease = CheckoutLeaseUseCase(db, writeGate, clock)
    val reconcileInvoices = ReconcileInvoicesUseCase(db, writeGate, clock)
    val generateAdvanceInvoices = GenerateAdvanceInvoicesUseCase(db, writeGate, clock)
    val generatePackageInvoice = GeneratePackageInvoiceUseCase(db, writeGate, clock)
    val cancelInvoice = CancelInvoiceUseCase(db, writeGate, clock)
    val recordPaymentBatch = RecordPaymentBatchUseCase(db, writeGate, clock)
    val recordCashOutflow = RecordCashOutflowUseCase(db, writeGate, clock)
    val reversePayment = ReversePaymentUseCase(db, writeGate, clock)
    val generateReport = GenerateReportUseCase(db, clock)
    val demoSeed = DemoSeedUseCase(db, writeGate)

    val exportBackup = ExportBackupUseCase(
        context = context,
        db = db,
        writeGate = writeGate,
        preferencesStore = preferencesStore,
        clock = clock,
        appVersion = BuildConfig.VERSION_NAME
    )
    val previewRestore = PreviewRestoreUseCase(context, db, clock)
    val restoreBackup = RestoreBackupUseCase(db, writeGate, clock)
}
