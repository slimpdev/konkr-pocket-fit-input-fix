package dev.slimp.konkrmcu;

import java.io.*;
import java.util.zip.*;

/** Read a single raw image or inspect a small local vendor ZIP without extracting paths. */
public final class StockImport {
    private static final int LIMIT=32*1024*1024;

    private static byte[] checked(byte[] data) {
        FirmwarePatch.apply(data);
        return data;
    }

    public static byte[] read(InputStream source) throws IOException {
        if(source==null) throw new IOException();
        try(BufferedInputStream stream=new BufferedInputStream(source)) {
            stream.mark(4);
            boolean archive=stream.read()=='P' && stream.read()=='K' && stream.read()==3 && stream.read()==4;
            stream.reset();
            if(!archive) {
                byte[] raw=new byte[FirmwarePatch.SIZE];
                new DataInputStream(stream).readFully(raw);
                if(stream.read()!=-1) throw new IOException();
                return checked(raw);
            }
            try(ZipInputStream zip=new ZipInputStream(new FilterInputStream(stream) {
                int remaining=LIMIT;
                @Override public int read() throws IOException {
                    if(--remaining<0) throw new IOException();
                    return super.read();
                }
                @Override public int read(byte[] b,int off,int len) throws IOException {
                    if(remaining<=0) throw new IOException();
                    int n=super.read(b,off,Math.min(len,remaining));
                    if(n>0) remaining-=n;
                    return n;
                }
            })) {
                int entries=0, total=0;
                byte[] buf=new byte[8192];
                for(ZipEntry e;(e=zip.getNextEntry())!=null;) {
                    if(++entries>512) throw new IOException();
                    ByteArrayOutputStream part=new ByteArrayOutputStream();
                    int size=0;
                    for(int n;(n=zip.read(buf))!=-1;) {
                        size+=n;
                        total+=n;
                        if(total>LIMIT) throw new IOException();
                        if(size<=FirmwarePatch.SIZE) part.write(buf,0,n);
                    }
                    if(!e.isDirectory() && size==FirmwarePatch.SIZE
                        && FirmwarePatch.STOCK_SHA.equals(FirmwarePatch.sha256(part.toByteArray())))
                        return checked(part.toByteArray());
                }
            }
        }
        throw new IOException();
    }
}
