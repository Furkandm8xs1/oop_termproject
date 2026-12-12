package foodflow.domain.model;

import foodflow.domain.Texts;

public final class Courier extends PlatformParticipant {

    private String currentDistrict;
    private boolean available;
    private Integer activeOrderNumber;

    public Courier(String id, String name, String email, String currentDistrict) {
        super(id, name, email);
        this.currentDistrict = Texts.requireText(currentDistrict, "Current district");
        this.available = true;
        this.activeOrderNumber = null;
    }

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

    public boolean isAvailable() {
        return available && activeOrderNumber == null;
    }

    public Integer activeOrderNumber() {
        return activeOrderNumber;
    }

    public void assignOrder(int orderNumber) {
        if (!isAvailable()) {
            throw new IllegalStateException("Courier " + id() + " is not available for new orders.");
        }
        this.activeOrderNumber = orderNumber;
        this.available = false;
    }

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
