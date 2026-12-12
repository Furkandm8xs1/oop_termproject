package foodflow.domain.controllers;

import java.util.ArrayList;
import java.util.List;

import foodflow.domain.repositories.AuditLogger;

/** Keeps log lines in memory as "OK op detail" or "REFUSED op reason". */
class RecordingLogger implements AuditLogger {

    final List<String> lines = new ArrayList<>();

    @Override
    public void logOperation(String actor, String op, String detail) {
        lines.add("OK " + op + " " + detail);
    }

    @Override
    public void logRefusal(String actor, String op, String reason) {
        lines.add("REFUSED " + op + " " + reason);
    }

    /** Returns the last line, or empty text when nothing was logged. */
    String last() {
        if (lines.isEmpty()) {
            return "";
        }
        return lines.get(lines.size() - 1);
    }
}
