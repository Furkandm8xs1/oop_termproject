package foodflow.domain.model;

import foodflow.domain.Texts;

public abstract class PlatformParticipant {

    private final String id;
    private final String name;
    private final String email;

    protected PlatformParticipant(String id, String name, String email) {
        this.id = Texts.requireText(id, "Participant ID");
        this.name = Texts.requireText(name, "Participant name");
        this.email = Texts.requireText(email, "Participant email");
    }

    public String id() {
        return id;
    }

    public String name() {
        return name;
    }

    public String email() {
        return email;
    }
}
