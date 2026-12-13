import dev.slimp.konkrmcu.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

public class ImportTest {
    static byte[] zip(byte[] data) throws IOException {
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        try(ZipOutputStream z=new ZipOutputStream(bytes)) {
            z.putNextEntry(new ZipEntry("irrelevant.bin"));
            z.write(new byte[58568]);
            z.putNextEntry(new ZipEntry("vendor/dfu_update_b.txt"));
            z.write(data);
        }
        return bytes.toByteArray();
    }
    public static void main(String[] args) throws Exception {
        for(byte[] b:new byte[][]{new byte[58569],new byte[58567],zip(new byte[58568]),zip(new byte[33554432])}) {
            try { StockImport.read(new ByteArrayInputStream(b)); throw new AssertionError(); }
            catch(IOException | IllegalArgumentException expected) {}
        }
        if(args.length>0) {
            byte[] stock=Files.readAllBytes(Paths.get(args[0]));
            for(byte[] data:new byte[][]{stock,zip(stock)})
                if(!Arrays.equals(stock,StockImport.read(new ByteArrayInputStream(data)))) throw new AssertionError();
        }
        System.out.println("PASS bounded raw and ZIP import checks");
    }
}
