package foodflow.domain;

/**
 * Lifecycle states of an order (BR-14).
 *
 * <p>Allowed transitions:
 * {@code PLACED -> ACCEPTED -> READY -> PICKED_UP -> DELIVERED},
 * {@code PLACED -> REJECTED}, and {@code PLACED -> CANCELLED}.
 * Terminal states are {@link #REJECTED}, {@link #CANCELLED}, and {@link #DELIVERED}.
 */
public enum OrderStatus {
    PLACED,
    ACCEPTED,
    REJECTED,
    CANCELLED,
    READY,
    PICKED_UP,
    DELIVERED;

    /**
     * Returns {@code true} if no further lifecycle transitions are allowed from this state (BR-14).
     */
    public boolean isTerminal() {
        return this == REJECTED || this == CANCELLED || this == DELIVERED;
    }
}

