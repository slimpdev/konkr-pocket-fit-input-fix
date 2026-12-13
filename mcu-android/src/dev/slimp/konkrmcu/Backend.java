package dev.slimp.konkrmcu;

import android.content.*;
import android.os.*;
import android.provider.Settings;
import android.util.AtomicFile;
import android.util.Base64;
import android.view.InputDevice;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

final class Backend {
    static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private final Context app;
    private final SharedPreferences ticket;
    private final AtomicFile stock;
    private static final String XSU="/product/bin/xsu";
    private static final String BUILD="01.00_20260409_private_user";
    static final String WARNING="Keep power connected. Do not press Power, retry, reboot or reset the controller.";
    String detail="Compatibility has not been checked.";
    Session.Checks checks=new Session.Checks();

    Backend(Context context) {
        app=context.getApplicationContext();
        ticket=app.getSharedPreferences("mcu",0);
        stock=new AtomicFile(new File(app.getNoBackupFilesDir(),"stock-v8.bin"));
    }

    static byte[] read(InputStream source,int limit) throws IOException {
        if(source==null) throw new IOException();
        try(InputStream in=source; ByteArrayOutputStream out=new ByteArrayOutputStream()) {
            byte[] buf=new byte[4096];
            for(int n;(n=in.read(buf))!=-1;) {
                if(out.size()+n>limit) throw new IOException();
                out.write(buf,0,n);
            }
            return out.toByteArray();
        }
    }

    void save(byte[] image) throws IOException {
        FirmwarePatch.apply(image);
        if(active()) throw new IOException();
        FileOutputStream f=stock.startWrite();
        try { f.write(image); stock.finishWrite(f); }
        catch(IOException e) { stock.failWrite(f); throw e; }
        image(false);
    }

    byte[] image(boolean restore) throws IOException {
        byte[] base=read(stock.openRead(),FirmwarePatch.SIZE);
        byte[] alpha=FirmwarePatch.apply(base);
        return restore ? base : alpha;
    }

    boolean verified() {
        try { image(false); return true; } catch(Exception e) { return false; }
    }

    static boolean platform() {
        return Build.VERSION.SDK_INT>=31 && "PocketFITElite".equals(Build.DEVICE)
            && "Pocket FIT Elite".equals(Build.MODEL) && "SM8750P".equals(Build.SOC_MODEL)
            && BUILD.equals(Build.DISPLAY) && Build.SUPPORTED_ABIS.length>0
            && "arm64-v8a".equals(Build.SUPPORTED_ABIS[0]);
    }

    static InputDevice pad() {
        for(int id:InputDevice.getDeviceIds()) {
            InputDevice d=InputDevice.getDevice(id);
            if(d!=null && d.getVendorId()==0x4001 && d.getProductId()==0x0428
                && d.supportsSource(InputDevice.SOURCE_JOYSTICK)) return d;
        }
        return null;
    }

    private static String exec(byte[] input,String... args) throws Exception {
        java.lang.Process p=new ProcessBuilder(args).redirectErrorStream(true).start();
        FutureTask<byte[]> output=new FutureTask<>(()->read(p.getInputStream(),256*1024));
        FutureTask<Void> writer=new FutureTask<>(()->{
            try(OutputStream s=p.getOutputStream()) { if(input!=null) s.write(input); }
            return null;
        });
        new Thread(output).start();
        new Thread(writer).start();
        try {
            if(!p.waitFor(15,TimeUnit.SECONDS) || p.exitValue()!=0) throw new IOException();
            byte[] bytes=output.get(2,TimeUnit.SECONDS);
            return new String(bytes,StandardCharsets.UTF_8);
        } finally { p.destroyForcibly(); }
    }

    private static String id() { return UUID.randomUUID().toString().replace("-",""); }
    private static String encode(byte[] bytes) { return Base64.encodeToString(bytes,Base64.NO_WRAP); }
    private byte[] asset(String name) throws IOException { return read(app.getAssets().open(name),131072); }
    private String command(String verb,String key,boolean restore) throws Exception {
        if(!platform() || !key.matches("[0-9a-f]{32}")) throw new IOException();
        String target=restore ? "stock" : "alpha6";
        byte[] worker=asset("session.sh");
        String script=new String(worker,StandardCharsets.UTF_8);
        if(verb.equals("prepare") || verb.equals("probe")) {
            byte[] helper=asset(target);
            script=script.replace("@HELPER@",encode(helper)).replace("@ELF_SHA@",FirmwarePatch.sha256(helper));
        }
        if(verb.equals("prepare")) script=script.replace("@IMAGE@",encode(image(restore)))
            .replace("@WORKER@",encode(worker)).replace("@WORKER_SHA@",FirmwarePatch.sha256(worker));
        return exec(script.getBytes(StandardCharsets.UTF_8),XSU,"/system/bin/sh","-s","--",verb,key,target);
    }

    Session.Checks check() {
        Session.Checks c=new Session.Checks();
        c.image=verified();
        c.platform=platform();
        Intent b=app.registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if(b!=null) {
            int plug=b.getIntExtra(BatteryManager.EXTRA_PLUGGED,0);
            c.powered=plug==BatteryManager.BATTERY_PLUGGED_AC || plug==BatteryManager.BATTERY_PLUGGED_USB;
            if(b.getIntExtra(BatteryManager.EXTRA_SCALE,-1)==100)
                c.battery=b.getIntExtra(BatteryManager.EXTRA_LEVEL,-1);
        }
        c.input=pad()!=null && ticket.getBoolean("padChecked",false);
        if(c.platform) try {
            c.platform="sun".equals(exec(null,"/system/bin/getprop","ro.board.platform").trim());
            if(c.platform && exec(null,XSU,"id").startsWith("uid=0(root)")
                && exec(null,XSU,"id","-Z").trim().equals("u:r:xsud:s0")) {
                c.root=true;
                List<String> flags=Arrays.asList(command("probe",id(),false).split("\n"));
                c.uart=flags.contains("UART");
                c.free=flags.contains("FREE");
                c.helper=flags.contains("HELPER");
                c.idle=!active() && flags.contains("IDLE");
            }
        } catch(Exception ignored) { /* Unconfirmed checks remain false. */ }
        // Never infer hardware identity, recovery readiness or mobile validation from a cache.
        detail=!c.platform?"Unsupported platform. Requires Pocket FIT Elite, SM8750P, sun, arm64 and Android "+BUILD+". Root and UART checks skipped.":"Battery "+(c.battery<0?"unknown":c.battery+"%")+(c.powered?" • external power":" • no USB/AC confirmed")
            +"\n"+String.join("\n",c.blockers());
        checks=c;
        return c;
    }

    boolean active() { return ticket.contains("id"); }
    boolean restore() { return ticket.getBoolean("restore",false); }
    int boot() { return Settings.Global.getInt(app.getContentResolver(),Settings.Global.BOOT_COUNT,-1); }

    void prepare(boolean restore) throws Exception {
        if(active() || !check().blockers().isEmpty() || boot()<0) throw new IOException();
        String key=id();
        if(!ticket.edit().putString("id",key).putBoolean("restore",restore).putInt("boot",boot())
            .putBoolean("padChecked",false).commit()) throw new IOException();
        if(!command("prepare",key,restore).trim().equals("STARTED")) throw new IOException();
    }

    private String current(String verb) throws Exception {
        return command(verb,ticket.getString("id",""),restore());
    }

    Session status() throws Exception {
        String[] parts=current("status").split("\n",2);
        int start=ticket.getInt("boot",-1);
        if(parts.length!=2) throw new IOException();
        return Session.read(parts[0],parts[1],restore(),start>=0 && boot()>start,pad()!=null);
    }

    String log() throws Exception {
        if(!active() && !ticket.contains("last")) return detail;
        String raw=active()?current("status"):command("archive",ticket.getString("last",""),restore());
        StringBuilder safe=new StringBuilder(restore()?"Stock v8\n":"Alpha 6\n");
        for(String line:raw.split("\n"))
            if(line.matches("[A-Z0-9_ ]{1,80}") && !line.contains("HEX")) safe.append(line).append('\n');
        return safe.toString();
    }

    void authorize() throws Exception {
        if(status().state!=Session.State.WAITING_FOR_WRITE_AUTHORIZATION
            || !current("authorize").trim().equals("AUTHORIZED")) throw new IOException();
    }

    void confirmController() throws Exception {
        if(pad()==null) throw new IOException();
        SharedPreferences.Editor change=ticket.edit();
        if(active()) {
            if(!status().calibrationAllowed() || !current("complete").trim().equals("CLOSED")) throw new IOException();
            change.putString("last",ticket.getString("id","")).remove("id");
        }
        if(!change.putBoolean("padChecked",true).commit()) throw new IOException();
    }
}
