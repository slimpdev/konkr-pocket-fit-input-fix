import dev.slimp.konkrmcu.FirmwarePatch;
import dev.slimp.konkrmcu.TransferReport;
import java.nio.file.*;
import java.util.Arrays;
import java.nio.charset.StandardCharsets;

public final class OfflineTest {
    static void require(boolean ok,String name){if(!ok)throw new AssertionError(name);System.out.println("PASS "+name);}
    static boolean rejected(byte[] bytes){try{FirmwarePatch.apply(bytes);return false;}catch(IllegalArgumentException e){return true;}}
    public static void main(String[] args) throws Exception {
        require(rejected(new byte[0]),"empty image rejected");
        require(rejected(new byte[FirmwarePatch.SIZE]),"wrong same-size image rejected");
        if(args.length>=2){byte[] stock=Files.readAllBytes(Paths.get(args[0])), expected=Files.readAllBytes(Paths.get(args[1]));byte[] copy=stock.clone(), result=FirmwarePatch.apply(stock);require(Arrays.equals(result,expected),"matches exact Alpha 6 image");require(Arrays.equals(stock,copy),"input unchanged");require(rejected(expected),"double patch rejected");copy[100]^=1;require(rejected(copy),"one-byte corruption rejected");int diff=0;for(int i=0;i<stock.length;i++)if(stock[i]!=result[i])diff++;require(diff==2,"exactly two changed bytes");}
        if(args.length>=3){String log=new String(Files.readAllBytes(Paths.get(args[2])),StandardCharsets.UTF_8);require(TransferReport.valid(log),"real successful log accepted");require(!TransferReport.valid(log.replaceFirst("(?m)^ACK_BLOCK 17 T_MS [0-9]+\\r?\\n","")),"missing ACK rejected");require(!TransferReport.valid(log.replace("EXIT_CODE 0","EXIT_CODE 1")),"failed exit rejected");require(!TransferReport.valid(log.replace("ACK_BLOCK 17 ","ACK_BLOCK 18 ")),"out-of-order ACK rejected");require(!TransferReport.valid(log+"\nERROR injected\n"),"error rejected");}
        require(!TransferReport.valid("ACKS_VERIFIED 1010\nEXIT_CODE 0"),"summary-only false positive rejected");
    }
}
