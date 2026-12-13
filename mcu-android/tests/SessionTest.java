import dev.slimp.konkrmcu.*;
import static dev.slimp.konkrmcu.Session.State.*;

public class SessionTest {
    static int checks;
    static void check(boolean b) {
        if (!b) throw new AssertionError("Session check "+checks);
        checks++;
    }

    public static void main(String[] args) throws Exception {
        Session.Checks c = new Session.Checks();
        c.variant="KR02 B";
        c.battery=60;
        for (java.lang.reflect.Field f: c.getClass().getFields())
            if (f.getType()==boolean.class) f.setBoolean(c,true);
        check(c.blockers().isEmpty());
        for (java.lang.reflect.Field f: c.getClass().getFields()) if (f.getType()==boolean.class) {
            f.setBoolean(c,false);
            check(!c.blockers().isEmpty());
            f.setBoolean(c,true);
        }
        c.battery=59;
        check(!c.blockers().isEmpty());
        c.battery=100;
        c.variant="KR02 AB";
        check(!c.blockers().isEmpty());
        for (boolean restore : new boolean[]{true,false}) {
            StringBuilder b = new StringBuilder();
            int i=0;
            for (String h: TransferReport.start(restore)) {
                b.append(h).append('\n');
                i++;
                Session live=Session.read("RUNNING",b.toString(),restore,false,false);
                check(!live.calibrationAllowed());
                check((live.state==WAITING_FOR_WRITE_AUTHORIZATION)==(i==5));
                check(Session.read("FINISHED 1 BUSY",b.toString(),restore,true,true).state==RECOVERY_REQUIRED);
            }
            for (i=0;i<1010;i++) b.append("TX_BLOCK "+i+" T_MS "+i+"\nACK_BLOCK "+i+" T_MS "+i+"\nPROGRESS_ACK "+(i+1)+"\n");
            for (String e:TransferReport.END) b.append(e).append('\n');
            String log=b.toString();
            check(Session.read("RUNNING",log,restore,true,true).state==WRITING);
            check(Session.read("FINISHED 0 FREE",log,restore,false,true).state==TRANSFER_CONFIRMED);
            check(Session.read("FINISHED 0 FREE",log,restore,true,false).state==TRANSFER_CONFIRMED);
            for (int n=0;n<3;n++) check(Session.read("FINISHED 0 FREE",log,restore,true,true).calibrationAllowed());
            check(!TransferReport.parse(log,!restore).complete);
            for (String broken:new String[]{log+"EXIT_CODE 0\n",log.replace("WAIT_ARM\n",""),
                    log.replace("ACK_BLOCK 12 ","ACK_BLOCK 11 "),log.replace("ACK_BLOCK 1 ","ACK_BLOCK 1 T_MS 1\nACK_BLOCK 1 "),
                    log.replace("TX_BLOCK 0 ","TX_BLOCK 1 "),log.replace("STARTUP_MARKER 1","STARTUP_MARKER 0"),
                    log.replace("QUIT_SENT 1","QUIT_SENT 0"),log.replace("T_MS 99\n","T_MS 0\n"),
                    log.replace("BOOT_MARKER VERIFIED","BAD"),log.replace("ACKS_VERIFIED 1010","ACKS_VERIFIED 1011")})
                check(Session.read("FINISHED 0 FREE",broken,restore,true,true).state==RECOVERY_REQUIRED);
        }
        System.out.println("PASS "+checks+" session assertions");
    }
}
