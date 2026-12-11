package foodflow.domain.repositories;

/**
 * Domain-owned interface for recording system operations and business-rule refusals (F18).
 * SOLID (DIP) & GRASP (Indirection): Decouples domain controllers from file I/O.
 */
public interface AuditLogger {
    void logOperation(String actor, String op, String detail);
    void logRefusal(String actor, String op, String reason);
}
