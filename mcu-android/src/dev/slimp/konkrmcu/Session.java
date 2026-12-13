package dev.slimp.konkrmcu;

import java.util.ArrayList;
import java.util.List;

/** Reconstruct from the root ticket and its transcript, never from a saved UI screen. */
public final class Session {
    public enum State {
        IDLE, COMPATIBILITY_CHECK, IMAGE_VERIFIED, PREPARING, WAITING_FOR_BOOTLOADER,
        WAITING_FOR_WRITE_AUTHORIZATION, WRITING, TRANSFER_CONFIRMED,
        CONTROLLER_CHECK_REQUIRED, COMPLETED, FAILED, RECOVERY_REQUIRED
    }

    public static final class Checks {
        public boolean platform, root, helper, uart, free, powered, input, recovery,
            mobileValidated, image, idle;
        public String variant = "Unknown";
        public int battery = -1;

        public List<String> blockers() {
            List<String> why = new ArrayList<>();
            if (!platform) why.add("Expected Pocket FIT Elite, SM8750P, sun, arm64 and the tested Android build.");
            if (!root) why.add("APK root and SELinux context unconfirmed.");
            if (!helper) why.add("Helper execution or journal access unconfirmed.");
            if (!"KR02 B".equals(variant)) why.add("Physical KR02 B identity unconfirmed.");
            if (!uart) why.add("UART unavailable or unconfirmed.");
            else if (!free) why.add("UART busy or ownership unknown.");
            if (!input) why.add("Controller operation unconfirmed.");
            if (!recovery) why.add("Vendor recovery unverified.");
            if (!idle) why.add("Prior session unresolved or unknown.");
            if (!powered || battery < 60 || battery > 100) why.add("Connect USB or AC power and charge to at least 60%.");
            if (!image) why.add("Import exact stock v8.");
            if (!mobileValidated) why.add("Screen-off procedure pending hardware validation.");
            return why;
        }
    }

    public final State state;
    public final int count;
    private Session(State state, int count) { this.state=state; this.count=count; }

    public static Session read(String status, String log, boolean stock, boolean restarted, boolean controller) {
        // A live read can end halfway through a write. Never authorize from a partial line.
        boolean running = status.equals("RUNNING");
        boolean partial = running && !log.endsWith("\n");
        TransferReport report = TransferReport.parse(partial ? log.substring(0,log.lastIndexOf('\n')+1) : log,stock);
        State s = State.RECOVERY_REQUIRED;
        if (!report.invalid) {
            if (status.equals("FINISHED 0 FREE") && report.complete) {
                s = restarted && controller ? State.CONTROLLER_CHECK_REQUIRED : State.TRANSFER_CONFIRMED;
            } else if (running) {
                if (report.lines >= 6) s=State.WRITING;
                else if (report.lines == 5 && !partial) s=State.WAITING_FOR_WRITE_AUTHORIZATION;
                else if (report.lines >= 2) s=State.WAITING_FOR_BOOTLOADER;
                else s=State.PREPARING;
            }
        }
        return new Session(s,report.acknowledgments);
    }

    public boolean calibrationAllowed() {
        return state==State.CONTROLLER_CHECK_REQUIRED;
    }
}
