package foodflow.ui;

/**
 * Which actor is using the console right now. One console serves three roles; the
 * {@code login customer|owner|courier} commands switch between them and {@code logout}
 * goes back to {@link #NONE} (design decision L in docs/design/customer-ui-design.md).
 */
public enum ActiveRole {
    /** Nobody is logged in; only browsing, register, login, help and exit are allowed. */
    NONE,
    /** A customer is logged in; cart and order commands go to CustomerController. */
    CUSTOMER,
    /** A restaurant owner is logged in; menu and order-processing commands go to OwnerController. */
    OWNER,
    /** A courier is logged in; availability and delivery commands go to CourierController. */
    COURIER
}
