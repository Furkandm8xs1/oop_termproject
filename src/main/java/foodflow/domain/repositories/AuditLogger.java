package foodflow.domain.repositories;

/**
 * Domain-owned contract for recording every system operation and refusal (F18).
 *
 * <p>SOLID — DIP &amp; GRASP — Indirection: controllers call this interface without
 * knowing anything about the underlying log file ({@code logs/foodflow.log}).
 */
public interface AuditLogger {

    /** Records a successful system operation. */
    void logOperation(String actor, String op, String detail);

    /** Records a refused system operation and why it was refused. */
    void logRefusal(String actor, String op, String reason);
}
