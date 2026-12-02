package org.telegram.messenger.focus;

/** Process foreground visits; internal activity hand-offs and rotations preserve acknowledgement. */
public final class FocusEntrySession {
    private int started;
    private boolean configurationChange;
    private boolean required;

    public boolean start(boolean enabled) {
        boolean newVisit = started == 0 && !configurationChange;
        if (newVisit) required = enabled;
        started++;
        configurationChange = false;
        return newVisit;
    }

    public void stop(boolean changingConfiguration) {
        if (started == 0) return;
        started--;
        if (started == 0) {
            configurationChange = changingConfiguration;
            if (!changingConfiguration) required = false;
        }
    }

    public boolean required() { return required; }
    public boolean background() { return started == 0; }
    public void acknowledge(String purpose) { FocusPurpose.checked(purpose); required = false; }
}
