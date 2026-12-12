package foodflow.domain.model;

import foodflow.domain.Texts;

/**
 * Common abstract base class for identified FoodFlow participants (SOLID LSP).
 */
public abstract class PlatformParticipant {

    private final String id;
    private final String name;
    private final String email;

    /** Creates a participant with non-blank ID, display name, and credential/contact text. */
    protected PlatformParticipant(String id, String name, String email) {
        this.id = Texts.requireText(id, "Participant ID");
        this.name = Texts.requireText(name, "Participant name");
        this.email = Texts.requireText(email, "Participant email");
    }

    /** Returns the participant's unique identifier. */
    public String id() {
        return id;
    }

    /** Returns the participant's display name. */
    public String name() {
        return name;
    }

    /** Returns the participant's contact or credential string. */
    public String email() {
        return email;
    }
}
