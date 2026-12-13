package dev.slimp.konkrmcu;

import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Offline log validation, not Flash readback or proof of a current session. */
public final class TransferReport {
    private static final String[] REQUIRED = {"ALPHA 6 SHA256 VERIFIED", "BOOT_MARKER VERIFIED", "FIRST_WRITE_ATTEMPT", "BLOCKS_SENT 1010", "ACKS_VERIFIED 1010", "QUIT_SENT 1", "STARTUP_MARKER 1", "ENGINE_CODE 0", "EXIT_CODE 0"};
    private static final Pattern EVENT = Pattern.compile("^(TX|ACK)_BLOCK ([0-9]+) T_MS ([0-9]+)$");
    private TransferReport() {}
    public static boolean valid(String log) {
        Set<String> seen = new HashSet<>(); int eventCount = 0; long last = -1;
        for (String line : log.replace("\r\n", "\n").replace('\r','\n').split("\n")) {
            seen.add(line);
            if (line.startsWith("ERROR") || line.startsWith("ARM_TIMEOUT") || line.startsWith("EXIT_CODE ") && !line.equals("EXIT_CODE 0") || line.startsWith("ENGINE_CODE ") && !line.equals("ENGINE_CODE 0")) return false;
            if (line.startsWith("TX_BLOCK") || line.startsWith("ACK_BLOCK")) {
                Matcher m = EVENT.matcher(line);
                if (!m.matches() || eventCount >= 2020) return false;
                try {
                    long t = Long.parseLong(m.group(3));
                    if (!m.group(1).equals(eventCount % 2 == 0 ? "TX" : "ACK") || Integer.parseInt(m.group(2)) != eventCount / 2 || t < last) return false;
                    last = t; eventCount++;
                } catch (NumberFormatException e) { return false; }
            }
        }
        if (eventCount != 2020) return false;
        for (String line : REQUIRED) if (!seen.contains(line)) return false;
        return true;
    }
}
