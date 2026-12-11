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

    public void setAvailable(boolean available) {
        if (available && activeOrderNumber != null) {
            throw new IllegalStateException("Cannot mark courier available while delivering order #" + activeOrderNumber);
        }
        this.available = available;
    }
}
