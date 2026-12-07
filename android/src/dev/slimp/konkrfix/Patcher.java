package dev.slimp.konkrfix;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.security.MessageDigest;
import java.util.Arrays;

/** Exact-stock-only binary transformation. No vendor binary is distributed. */
public final class Patcher {
    public static final String STOCK="31ef3470afc8c614c29d3e94b80b22fc2726728708a6aeb869f4a678be599ecf";
    public static final String PHANTOM="e7ae60157c3a26378fd7481e431a3dbe3d0fae9867b3cda6918db804ecc47507";
    public static final String SPIKE="d601721469a5ddc087ff658a8f702217b95525a6253d87dc866fc0bcf94605c3";
    private static final String STUB="0c0000908c0100918d0140399f010039cd030035a83c00131f01007108a5885a1f0108712803005469cac0796acec0793f01007128a5895a1f094071630200545f01007148a58a5a1f094071e3010054cb3c00136801096b08a5885a1f0120714801005468010a6b08a5885a0dd087521f010d6ba30000542d0080528d010039253d0053463d005365ca0079687643391f2003d5";
    private static final String[][] EDITS={
        {"14dc","ff01086b","ff090071"},{"14e0","e8c1881a","6a070054"},
        {"1534","1f090071","e2034079"},{"1538","aa040054","5f00046b"},
        {"153c","e2034079","c0010054"}
    };
    public static String sha(byte[] b) throws Exception {
        byte[] d=MessageDigest.getInstance("SHA-256").digest(b);
        StringBuilder s=new StringBuilder(); for(byte v:d) s.append(String.format(java.util.Locale.ROOT,"%02x",v & 255)); return s.toString();
    }
    private static void require(boolean v,String msg){if(!v)throw new IllegalArgumentException(msg);}
    private static byte[] hex(String s){byte[] b=new byte[s.length()/2];for(int i=0;i<b.length;i++)b[i]=(byte)Integer.parseInt(s.substring(i*2,i*2+2),16);return b;}
    private static ByteBuffer le(byte[] b){return ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN);}
    private static int branch(int from,int to){int d=to-from;require(d%4==0&&d>=-(1<<27)&&d<(1<<27),"branch range");return 0x14000000|((d/4)&0x3ffffff);}
    public static byte[] patch(byte[] original,boolean spikes)throws Exception{
        require(original.length==102304&&sha(original).equals(STOCK),"Unsupported stock driver SHA-256");
        byte[] v1=original.clone();
        for(String[] e:EDITS){int p=0x45f4+Integer.parseInt(e[0],16);require(Arrays.equals(Arrays.copyOfRange(v1,p,p+4),hex(e[1])),"Unexpected instruction");System.arraycopy(hex(e[2]),0,v1,p,4);}
        require(sha(v1).equals(PHANTOM),"v1 output mismatch");
        if(!spikes)return v1;
        ByteBuffer old=le(v1);int sh=(int)old.getLong(40);
        require(sh==0x18520&&old.getShort(58)==64&&old.getShort(60)==42,"ELF layout mismatch");
        int bss=sh+2*64, th=sh+5*64, rh=sh+15*64;
        int to=(int)old.getLong(th+24),ts=(int)old.getLong(th+32);
        int ro=(int)old.getLong(rh+24),rs=(int)old.getLong(rh+32);
        require(ts==0x43b8&&old.getLong(bss+32)==0x30&&rs==0x5a30,"Unexpected sections");
        byte[] stub=hex(STUB);
        int nt=v1.length, nts=ts+stub.length, nr=(nt+nts+7)&~7;
        byte[] out=Arrays.copyOf(v1,nr+rs+48);ByteBuffer b=le(out);
        System.arraycopy(v1,to,out,nt,ts);System.arraycopy(stub,0,out,nt+ts,stub.length);
        require(b.getInt(nt+0x1564)==0x7900ca65,"Unexpected spike hook");
        b.putInt(nt+0x1564,branch(0x1564,ts));
        b.putInt(nt+nts-4,branch(nts-4,0x1568));
        b.putLong(th+24,nt);b.putLong(th+32,nts);b.putLong(bss+32,0x31);
        System.arraycopy(v1,ro,out,nr,rs);
        b.putLong(rh+24,nr);b.putLong(rh+32,rs+48);
        int r=nr+rs;b.putLong(r,ts);b.putLong(r+8,(234L<<32)|275);b.putLong(r+16,0x30);
        b.putLong(r+24,ts+4);b.putLong(r+32,(234L<<32)|277);b.putLong(r+40,0x30);
        require(sha(out).equals(SPIKE),"Spike output mismatch");
        return out;
    }
    public static void main(String[] args)throws Exception{
        if(args.length!=3)throw new IllegalArgumentException("stock.ko out.ko phantom|spike");
        if(!args[2].equals("phantom")&&!args[2].equals("spike"))throw new IllegalArgumentException("unknown mode");
        java.nio.file.Files.write(java.nio.file.Paths.get(args[1]),patch(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(args[0])),args[2].equals("spike")),java.nio.file.StandardOpenOption.CREATE_NEW);
    }
}
