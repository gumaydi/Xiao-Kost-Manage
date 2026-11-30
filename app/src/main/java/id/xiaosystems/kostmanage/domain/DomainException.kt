package id.xiaosystems.kostmanage.domain

open class DomainException(
    val code: String,
    override val message: String,
    cause: Throwable? = null
) : RuntimeException(message, cause)

class ValidationException(message: String, code: String = "VALIDATION_ERROR") :
    DomainException(code, message)

class ConflictException(message: String, code: String = "CONFLICT") :
    DomainException(code, message)

class IdempotencyConflictException(message: String) :
    DomainException("IDEMPOTENCY_CONFLICT", message)

class NotFoundException(message: String) :
    DomainException("NOT_FOUND", message)

class CheckoutBlockedException(
    message: String,
    val blockingInvoices: List<String>
) : DomainException("CHECKOUT_BLOCKED", message)

class BackupInvalidException(
    message: String,
    code: String = "BACKUP_INVALID",
    cause: Throwable? = null
) : DomainException(code, message, cause)
