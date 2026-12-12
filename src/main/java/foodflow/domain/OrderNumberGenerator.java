package foodflow.domain;

/**
 * Hands out unique, increasing order numbers (GRASP Pure Fabrication, BR-6).
 * One instance per application, no static mutable state.
 */
public final class OrderNumberGenerator {

    public static final int FIRST_NUMBER = 1001;

    private int next;

    /** Creates a generator starting at {@link #FIRST_NUMBER}. */
    public OrderNumberGenerator() {
        this(FIRST_NUMBER);
    }

    /** Creates a generator starting at the given first order number (used on restart, BR-18). */
    public OrderNumberGenerator(int firstNumber) {
        this.next = firstNumber;
    }

    /** Returns the next unique order number and advances the sequence (BR-6). */
    public int next() {
        return next++;
    }
}

