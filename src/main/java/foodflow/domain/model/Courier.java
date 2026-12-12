package foodflow.domain.model;

import foodflow.domain.Texts;

/**
 * Delivery courier entity owning availability, PIN verification, current district,
 * and single active job rules (F12–F14, BR-15, BR-16).
 *
 * <p>GRASP Information Expert &amp; SOLID LSP: enforces at most one active order,
 * refuses going offline while delivering, and updates its district upon delivery.
 */
public final class Courier extends PlatformParticipant {

    private String currentDistrict;
    private boolean available;
    private Integer activeOrderNumber;

    /** Creates a courier with its ID, name, PIN/credential, and current district. */
    public Courier(String id, String name, String email, String currentDistrict) {
        super(id, name, email);
        this.currentDistrict = Texts.requireText(currentDistrict, "Current district");
        this.available = true;
        this.activeOrderNumber = null;
    }

    /** Returns the district where this courier is currently located (BR-15). */
    public String currentDistrict() {
        return currentDistrict;
    }

    /** Returns the courier's authentication PIN stored in the participant credential slot. */
    public String pin() {
        return email();
    }

    /** GRASP Information Expert: verifies whether the candidate PIN matches this courier's PIN. */
    public boolean verifyPin(String candidatePin) {
        if (candidatePin == null) {
            return false;
        }
        return email().equals(candidatePin.trim());
    }

    /** Returns {@code true} if the courier is online and currently has no active delivery (BR-15, BR-16). */
    public boolean isAvailable() {
        return available && activeOrderNumber == null;
    }

    /** Returns the active assigned order number, or {@code null} when free. */
    public Integer activeOrderNumber() {
        return activeOrderNumber;
    }

    /** Assigns an accepted order to this courier if available (BR-15, BR-16). */
    public void assignOrder(int orderNumber) {
        if (!isAvailable()) {
            throw new IllegalStateException("Courier " + id() + " is not available for new orders.");
        }
        this.activeOrderNumber = orderNumber;
        this.available = false;
    }

    /** Completes the active delivery, moves the courier to the delivery district, and frees them (BR-15, BR-16). */
    public void completeDelivery(String destinationDistrict) {
        if (activeOrderNumber == null) {
            throw new IllegalStateException("Courier " + id() + " has no active order to complete.");
        }
        this.currentDistrict = Texts.requireText(destinationDistrict, "Destination district");
        this.activeOrderNumber = null;
        this.available = true;
    }

    /** Toggles courier online availability; refused while holding an active job (BR-16). */
    public void setAvailable(boolean available) {
        if (activeOrderNumber != null) {
            throw new IllegalStateException("Courier " + id()
                    + " cannot change online status while delivering order #" + activeOrderNumber + ".");
        }
        this.available = available;
    }
}
