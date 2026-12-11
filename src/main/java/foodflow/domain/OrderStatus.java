package foodflow.domain;

/** Lifecycle of an order. Only PLACED exists in Iteration 1; later states arrive in Iteration 2+. */
/**
 * Lifecycle states of an order (BR-14).Iteration2
 * Terminal states: REJECTED, CANCELLED, DELIVERED.
 */
public enum OrderStatus {
    PLACED,
    ACCEPTED,
    REJECTED,
    CANCELLED,
    READY,
    PICKED_UP,
    DELIVERED
}

