package dev.slimp.konkrmcu;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Only the exact ordered transcript counts. An imported file never becomes a session. */
public final class TransferReport {
    private static final Pattern EVENT = Pattern.compile("(TX|ACK)_BLOCK ([0-9]+) T_MS ([0-9]+)");
    public static final int BLOCKS = 1010;
    public static final String[] END = {"SENDING_QUIT", "WAIT_STARTUP_MARKER",
        "STARTUP_MARKER VERIFIED", "BLOCKS_SENT 1010", "ACKS_VERIFIED 1010",
        "QUIT_SENT 1", "STARTUP_MARKER 1", "ENGINE_CODE 0", "EXIT_CODE 0"};

    public static String[] start(boolean stock) {
        String target = stock ? "STOCK V8" : "ALPHA 6";
        return new String[]{target+" SHA256 VERIFIED", "READY "+target+" UART", "WAIT_BOOT_MARKER",
            "BOOT_MARKER VERIFIED", "WAIT_ARM", "ARM_CONFIRMED", "PREWRITE_COUNTDOWN 4",
            "PREWRITE_COUNTDOWN 3", "PREWRITE_COUNTDOWN 2", "PREWRITE_COUNTDOWN 1", "FIRST_WRITE_ATTEMPT"};
    }

    public static boolean valid(String text) {
        return parse(text, false).complete;
    }

    public int lines, acknowledgments;
    public boolean invalid, complete;

    public static TransferReport parse(String text, boolean stock) {
        TransferReport r = new TransferReport();
        String[] header = start(stock);
        long last = -1;
        String log = text.replace("\r\n","\n");
        if (log.endsWith("\n")) log = log.substring(0,log.length()-1);
        if (log.isEmpty()) return r;
        for (String line : log.split("\n",-1)) {
            int pos = r.lines-header.length;
            boolean ok;
            if (pos < 0) ok = header[r.lines].equals(line);
            else if (pos >= 3*BLOCKS) {
                int i = pos-3*BLOCKS;
                ok = i < END.length && END[i].equals(line);
            } else if (pos%3 == 2) {
                ok = line.equals("PROGRESS_ACK "+(pos/3+1));
                if (ok) r.acknowledgments++;
            } else {
                Matcher m = EVENT.matcher(line);
                ok = m.matches() && m.group(1).equals(pos%3==0 ? "TX" : "ACK")
                    && m.group(2).equals(Integer.toString(pos/3));
                if (ok) {
                    try {
                        long tick = Long.parseLong(m.group(3));
                        ok = tick >= last;
                        last = tick;
                    } catch (NumberFormatException e) { ok=false; }
                }
            }
            if (!ok) { r.invalid=true; return r; }
            r.lines++;
        }
        r.complete = r.lines == header.length+3*BLOCKS+END.length;
        return r;
    }
}
