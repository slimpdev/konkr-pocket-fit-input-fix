package dev.slimp.konkrfix;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.os.Build;
import android.content.Intent;
import android.net.Uri;
import android.graphics.Color;
import android.view.View;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    private static final String ROOT="/product/bin/xsu";
    private static final String STOCK="/vendor_dlkm/lib/modules/tc_mcu_joystick.ko";
    private static final String KERNEL="6.6.82-android15-8-maybe-dirty-4k";
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private TextView status; private CheckBox spikes; private Button check,apply,restore,logs;
    private static String q(String p){return "'"+p.replace("'","'\"'\"'")+"'";}
    private boolean supported(){
        String d=(Build.MODEL+" "+Build.DEVICE+" "+Build.PRODUCT).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]","");
        return d.contains("pocketfitelite")&&KERNEL.equals(System.getProperty("os.version"));
    }
    private void label(LinearLayout l,String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setPadding(0,12,0,8);l.addView(t);}
    private Button btn(LinearLayout l,String s){Button b=new Button(this);b.setText(s);b.setAllCaps(false);l.addView(b);return b;}
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        ScrollView sc=new ScrollView(this);LinearLayout l=new LinearLayout(this);l.setOrientation(1);int p=(int)(20*getResources().getDisplayMetrics().density);l.setPadding(p,p,p,p);sc.addView(l);setContentView(sc);
        label(l,"KONKR Input Fix",28);label(l,"Android alpha 0.1.1 • Pocket FIT Elite only",15);
        label(l,"Phantom buttons fix: drops the known 0x454F key frame. No firmware or system partition writes.",16);
        spikes=new CheckBox(this);spikes.setText("Experimental right-stick spike guard");spikes.setChecked(false);l.addView(spikes);
        label(l,"Optional: holds the previous right-stick position for one suspicious frame only. R3 is not filtered. A reboot restores the stock driver.",14);
        check=btn(l,"Check compatibility");apply=btn(l,"Apply selected fixes");restore=btn(l,"Restore stock driver");logs=btn(l,"Read kernel diagnostics");
        status=new TextView(this);status.setTextIsSelectable(true);status.setText("Device: "+Build.MODEL+"\nKernel: "+System.getProperty("os.version"));l.addView(status);
        Button issues=btn(l,"Project / report an issue");issues.setOnClickListener(v->open("https://github.com/slimpdev/konkr-pocket-fit-input-fix"));
        Button support=btn(l,"Support the project");support.setOnClickListener(v->open("https://github.com/slimpdev/konkr-pocket-fit-input-fix#support"));
        label(l,"Donation links will be added when the maintainer configures them. All fixes are free.",13);
        check.setOnClickListener(v->run("check",false));logs.setOnClickListener(v->run("logs",false));
        apply.setOnClickListener(v->confirm(false));restore.setOnClickListener(v->confirm(true));
    }
    private void open(String url){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(Exception e){status.setText(e.toString());}}
    private void confirm(boolean stock){
        final boolean guard=spikes.isChecked();
        new AlertDialog.Builder(this).setTitle(stock?"Restore stock?":"Replace live controller module?")
          .setMessage("Close games first. Controller input can disappear temporarily; use the touchscreen or power button. If it does not recover, reboot. No persistent changes. "+(!stock&&guard?"The spike guard is experimental and may suppress a legitimate frame.":""))
          .setNegativeButton("Cancel",null).setPositiveButton("Continue",(d,w)->run(stock?"restore":"apply",guard)).show();
    }
    private void busy(boolean b){check.setEnabled(!b);apply.setEnabled(!b);restore.setEnabled(!b);logs.setEnabled(!b);spikes.setEnabled(!b);}
    private void run(String action,boolean guard){
        busy(true);status.setText("Working…");
        worker.execute(()->{
            String result;
            boolean swapped=false;
            try {
                result=perform(action,guard);
                swapped=action.equals("apply")||action.equals("restore");
            } catch(Exception e) {
                result="FAILED: "+e.getMessage()+"\nIf the controller stopped responding, reboot using the power button.";
                swapped=result.contains("KONKR_ROLLBACK_OK");
            }
            final String s=result;
            final boolean screenCycle=swapped;
            runOnUiThread(()->{
                if(isFinishing()||isDestroyed())return;
                status.setText(s);
                busy(false);
                if(screenCycle) showScreenCycleDialog();
            });
        });
    }
    private void showScreenCycleDialog(){
        AlertDialog dialog=new AlertDialog.Builder(this)
            .setTitle("Required: turn the screen off and on")
            .setMessage("The controller driver has been reloaded.\n\n1. Briefly press the physical power button to turn the screen OFF.\n2. Press it again to turn the screen ON. Unlock if needed.\n3. Tap the button below and test the controller.\n\nDo not skip this step: the controller may not work until the screen is cycled. If it still does not respond, reboot the device.")
            .setCancelable(false)
            .setPositiveButton("I have turned the screen off and on",null)
            .create();
        dialog.setCanceledOnTouchOutside(false);
        dialog.show();
    }
    private String shell(String commands)throws Exception{
        File script=new File(getFilesDir(),"operation.sh");
        try(FileOutputStream f=new FileOutputStream(script)){f.write(("#!/system/bin/sh\n"+commands+"\n").getBytes(StandardCharsets.UTF_8));}
        Process p=new ProcessBuilder(ROOT,"sh",script.getAbsolutePath()).redirectErrorStream(true).start();
        ByteArrayOutputStream o=new ByteArrayOutputStream();try(InputStream in=p.getInputStream()){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){if(o.size()<262144)o.write(b,0,n);}}
        p.waitFor();return new String(o.toByteArray(),StandardCharsets.UTF_8);
    }
    private String preamble(){
        return "set -eu\n[ \"$(id -u)\" = 0 ] || exit 10\n[ \"$(uname -r)\" = "+q(KERNEL)+" ] || exit 11\nstock="+q(STOCK)+"\n[ -f \"$stock\" ] || exit 12\n[ \"$(sha256sum \"$stock\" | cut -d ' ' -f1)\" = "+q(Patcher.STOCK)+" ] || { echo 'Unsupported stock hash'; exit 13; }\n";
    }
    private String perform(String action,boolean guard)throws Exception{
        if(!supported())throw new IOException("Unsupported model or kernel; no changes made");
        if(!new File(ROOT).exists())throw new IOException("Vendor xsu is unavailable");
        if(action.equals("logs"))return shell(preamble()+"dmesg | grep -E 'mcu_joystick|KONKRDBG' | tail -100 || true\necho KONKR_DONE");
        File copy=new File(getFilesDir(),"stock-copy.ko");
        if(copy.exists()&&!copy.delete())throw new IOException("Cannot clear old copy");
        String probe=shell(preamble()+"cp \"$stock\" "+q(copy.getAbsolutePath())+"\nchmod 0644 "+q(copy.getAbsolutePath())+"\ncat /proc/modules | grep '^tc_mcu_joystick ' || true\necho KONKR_COMPATIBLE");
        if(!probe.contains("KONKR_COMPATIBLE"))throw new IOException("Root or stock validation failed:\n"+probe);
        byte[] original=java.nio.file.Files.readAllBytes(copy.toPath());
        if(!Patcher.sha(original).equals(Patcher.STOCK))throw new IOException("Local copy hash mismatch");
        if(action.equals("check"))return "Compatible stock file and root backend.\n"+probe+"\nThis does not identify the currently loaded module variant.";
        String target=STOCK, expected=Patcher.STOCK;
        if(action.equals("apply")){
            File module=new File(getFilesDir(),"patched.ko");byte[] data=Patcher.patch(original,guard);
            try(FileOutputStream f=new FileOutputStream(module)){f.write(data);}
            target=module.getAbsolutePath();expected=guard?Patcher.SPIKE:Patcher.PHANTOM;
        }
        String swap=preamble()+"target="+q(target)+"\n[ \"$(sha256sum \"$target\" | cut -d ' ' -f1)\" = "+q(expected)+" ] || exit 14\n"+
          "loaded() { grep -q '^tc_mcu_joystick ' /proc/modules; }\n"+
          "if loaded; then rmmod tc_mcu_joystick || { echo 'Unload failed; unchanged'; exit 15; }; fi\n"+
          "if insmod \"$target\" && loaded && [ -L /sys/bus/spi/devices/spi0.0/driver ]; then echo KONKR_SWAP_OK; else\n"+
          "  echo 'Load/bind failed; attempting stock rollback'; if loaded; then rmmod tc_mcu_joystick || exit 17; fi\n"+
          "  insmod \"$stock\" && loaded && echo KONKR_ROLLBACK_OK; exit 16\nfi\n";
        String output=shell(swap);
        if(!output.contains("KONKR_SWAP_OK"))throw new IOException(output);
        return (action.equals("restore")?"Stock module loaded.":"Patched module loaded: "+(guard?"phantom + experimental spike guard":"phantom only"))+"\nTurn the screen off and back on to reinitialize the controller. Test all buttons and sticks.\n"+output;
    }
    @Override protected void onDestroy(){worker.shutdown();super.onDestroy();}
}
