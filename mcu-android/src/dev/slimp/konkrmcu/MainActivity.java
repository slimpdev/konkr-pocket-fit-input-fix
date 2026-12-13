package dev.slimp.konkrmcu;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Callable;
import static dev.slimp.konkrmcu.Session.State.*;

public final class MainActivity extends Screen {
    static final int IMPORT=1, EXPORT=2, REVIEW=3, LOG=4, BACKUP=5;
    TextView device,compat,firmware,progress;
    Button install,restore,alpha,backup,select,authorize,check,test;
    ProgressBar bar;
    Session live;
    boolean foreground, busy, prompted;
    final Handler timer=new Handler(Looper.getMainLooper());
    final Runnable monitor=()->refresh();

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        text(page,"KONKR MCU Flasher",26,WHITE);
        text(page,"COMMUNITY EDITION     /     0.1.0 ALPHA     /     TEST BUILD",12,ACCENT);
        LinearLayout row=box();
        if(getResources().getConfiguration().screenWidthDp>=680) row.setOrientation(LinearLayout.HORIZONTAL);
        page.addView(row);
        LinearLayout left=card(row), right=card(row);
        text(left,"Device",20,WHITE);
        device=text(left,"",15,TEXT);
        check=action(left,"Check compatibility",true,v->work(()->{
            backend.check();
            return "Compatibility check complete.";
        }));
        compat=text(left,"",14,AMBER);
        text(right,"Community firmware v8.1",20,WHITE);
        text(right,"Alpha 6   /   SPI stability fix",15,ACCENT);
        text(right,"Limits the MCU’s SPI busy wait to address false RT inputs. No input filter. Tested on one Pocket FIT Elite.",14,TEXT);
        firmware=text(right,"",14,WHITE);
        select=action(right,"Import original firmware",true,v->document(IMPORT,null));
        install=action(right,"Install community firmware",false,v->prepare(false));
        restore=action(right,"Restore original firmware",false,v->prepare(true));
        text(right,"Both operations are locked until every compatibility check passes. A failed write can disable the controller.",14,AMBER);
        LinearLayout session=card(page);
        if(backend.active()) {
            page.removeView(session);
            page.addView(session,2);
        }
        text(session,"Session",19,WHITE);
        progress=text(session,b==null?"No operation in progress.":b.getString("message","No operation in progress."),15,TEXT);
        bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        bar.setMax(1010);
        session.addView(bar);
        authorize=action(session,"Authorize physical write",true,v->confirm("Write "+target()+" now?",
            "The bootloader was detected. Release all buttons and keep external power connected. This can disable the controller. Authorization expires after 45 seconds.",
            "Write "+target(),()->work(()->{ backend.authorize(); return Backend.WARNING; })));
        LinearLayout tools=box();
        tools.setOrientation(row.getOrientation());
        page.addView(tools);
        LinearLayout input=card(tools), files=card(tools);
        text(input,"Controller",19,WHITE);
        test=action(input,"Test controller",false,v->controller());
        action(input,"Controller calibration",false,v->calibration(false));
        action(input,"About",false,v->about());
        text(files,"Local files",19,WHITE);
        alpha=action(files,"Export verified Alpha 6",false,v->document(EXPORT,"dfu_update_b_kr02_v81_alpha6.bin"));
        backup=action(files,"Back up original stock v8",false,v->document(BACKUP,"dfu_update_b_kr02.bin"));
        action(files,"Check a saved transfer log",false,v->document(REVIEW,null));
        action(files,"View / export logs",false,v->logs());
        support(page);
        render();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if(!backend.active() && !busy) out.putString("message",progress.getText().toString());
    }

    String target() { return backend.restore()?"stock v8":"Alpha 6"; }
    void render() {
        boolean active=backend.active(), verified=backend.verified();
        boolean ok=!busy && !active && verified && backend.checks.blockers().isEmpty();
        device.setText("Model    "+Build.MODEL+"\nSoC    "+(Build.VERSION.SDK_INT>=31?Build.SOC_MODEL:"Unknown")
            +"\nMCU    Unknown • physical ID required\nAndroid    "+Build.DISPLAY
            +"\nRoot    "+(backend.checks.root?"xsu verified":"Unconfirmed")
            +"\nCompatibility    "+(ok?"Ready":"Blocked"));
        compat.setText(backend.detail);
        if(active) compat.setText("An existing session must be resolved first.");
        firmware.setText(verified?"Stock v8 saved • both SHA-256 checks passed":
            "Select the original KR02 B stock v8 file or vendor ZIP. Exports require successful verification.");
        enable(check,!active && !busy);
        enable(select,!active && !busy);
        enable(alpha,verified && !active && !busy);
        enable(backup,verified && !active && !busy);
        enable(install,ok);
        enable(restore,ok);
        enable(test,!active || live!=null && live.calibrationAllowed());
        bar.setVisibility(active?View.VISIBLE:View.GONE);
        authorize.setVisibility(active && live!=null && live.state==WAITING_FOR_WRITE_AUTHORIZATION?View.VISIBLE:View.GONE);
        enable(authorize,!busy);
        if(active) {
            String message="Session status unknown. "+Backend.WARNING;
            if(live!=null) {
                bar.setProgress(live.count);
                message=target()+" • "+live.state.name().replace('_',' ')+"\n"
                    +live.count+" / 1010 blocks acknowledged  •  "+(live.count*100/1010)+"%\n";
                if(live.calibrationAllowed()) message+="Check the controller before completing this session.";
                else if(live.state==TRANSFER_CONFIRMED) message+="Transfer confirmed without Flash readback. UART released. Verify restart and test the controller. Keep power connected.";
                else if(live.state==PREPARING) message+="Waiting for the validated screen-off sequence. Keep power connected.";
                else message+=Backend.WARNING;
            }
            progress.setText(message);
        }
    }

    @Override protected void onResume() { super.onResume(); foreground=true; refresh(); }
    @Override protected void onPause() { foreground=false; timer.removeCallbacks(monitor); super.onPause(); }

    void refresh() {
        timer.removeCallbacks(monitor);
        if(!foreground || busy) return;
        if(!backend.active()) {
            if(live!=null) progress.setText("Controller check complete. Original power settings restored.");
            live=null;
            render();
            return;
        }
        busy=true;
        Backend.IO.execute(()->{
            Session result;
            try { result=backend.status(); } catch(Exception e) { result=null; }
            Session current=result;
            runOnUiThread(()->{
                busy=false;
                if(!foreground || isDestroyed()) return;
                live=current;
                render();
                if(current!=null && current.calibrationAllowed()) {
                    if(!prompted) { prompted=true; calibration(true); }
                } else timer.postDelayed(monitor,current==null?3500:900);
            });
        });
    }

    void work(Callable<String> task) {
        if(busy) return;
        busy=true;
        progress.setText("Checking local data…");
        render();
        Backend.IO.execute(()->{
            String result;
            try { result=task.call(); }
            catch(Exception e) { result=backend.active()?Backend.WARNING:
                "Operation failed. Check file access and use the exact KR02 B stock v8 image. No automatic retry."; }
            String message=result;
            runOnUiThread(()->{
                busy=false;
                if(isDestroyed()) return;
                progress.setText(message);
                if(backend.active() && live==null && foreground) {
                    recreate();
                    return;
                }
                refresh();
                if(!backend.active() && foreground) Toast.makeText(this,message,Toast.LENGTH_LONG).show();
            });
        });
    }

    void confirm(String title,String message,String yes,Runnable apply) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(message).setNegativeButton("Decline",null)
            .setPositiveButton(yes,(dialog,which)->apply.run()).show();
    }
    void prepare(boolean stock) {
        String name=stock?"original stock v8":"community Alpha 6";
        confirm("Prepare "+name+"?","This reserves the UART and changes temporary power settings. A second confirmation is required after bootloader detection. Vendor recovery is not guaranteed.",
            "Prepare",()->work(()->{backend.prepare(stock); return "Preparation requested."; }));
    }

    void controller() { startActivity(new Intent(this,ControllerActivity.class)); }
    void calibration(boolean required) {
        if(backend.active() && (live==null || !live.calibrationAllowed()) || Backend.pad()==null) {
            info("Controller calibration","Wait for a confirmed restart and a responsive controller. "+Backend.WARNING);
            return;
        }
        if(!required) {
            confirm("Controller calibration","Continue only if the controller has started normally, responds to input and no MCU update or recovery is in progress.",
                "Controller is running",()->calibration(true));
            return;
        }
        LinearLayout body=box();
        body.setPadding(dp(24),dp(10),dp(24),dp(12));
        text(body,"Test both sticks, buttons and LT / RT. If a stick or trigger fails or has the wrong range, hold these buttons together to reset calibration.",16,WHITE);
        TextView combo=text(body,"LB  +  RB  +  ←  +  B",22,ACCENT);
        combo.setGravity(Gravity.CENTER);
        combo.setBackground(shape(SECONDARY,12));
        text(body,"Use D-pad Left for the arrow. Retest full travel and release. A working controller needs no reset.",15,TEXT);
        new AlertDialog.Builder(this).setTitle("Controller calibration").setView(body)
            .setPositiveButton("Test controller",(d,w)->controller()).setNegativeButton("Later",null).show();
    }

    void document(int request,String name) {
        Intent i=new Intent(name==null?Intent.ACTION_OPEN_DOCUMENT:Intent.ACTION_CREATE_DOCUMENT)
            .setType(name==null?"*/*":request==LOG?"text/plain":"application/octet-stream")
            .addCategory(Intent.CATEGORY_OPENABLE);
        if(name!=null) i.putExtra(Intent.EXTRA_TITLE,name);
        try { startActivityForResult(i,request); }
        catch(ActivityNotFoundException e) { info("Files unavailable","No document provider found."); }
    }
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(result!=RESULT_OK || data==null || data.getData()==null) return;
        Uri uri=data.getData();
        work(()->{
            if(request==IMPORT) {
                backend.save(StockImport.read(getContentResolver().openInputStream(uri)));
                return "Original saved. Alpha 6 verified locally. MCU unchanged.";
            }
            if(request==REVIEW) {
                String s=new String(Backend.read(getContentResolver().openInputStream(uri),512*1024),StandardCharsets.UTF_8);
                boolean valid=TransferReport.valid(s) || TransferReport.parse(s,true).complete;
                return valid?"Saved log has 1010 ordered ACKs and startup. No Flash readback or current device verification.":
                    "Unconfirmed log. Do not retry or reboot based on this file.";
            }
            byte[] out=request==LOG?backend.log().getBytes(StandardCharsets.UTF_8):backend.image(request==BACKUP);
            try(OutputStream stream=getContentResolver().openOutputStream(uri,"wt")) { stream.write(out); }
            return "Export saved to your selected location.";
        });
    }

    void logs() {
        Backend.IO.execute(()->{
            try {
                String s=backend.log();
                String excerpt=s.length()>2400?"Latest entries\n"+s.substring(s.length()-2400):s;
                runOnUiThread(()->{ if(foreground) new AlertDialog.Builder(this).setTitle("Local diagnostics")
                    .setMessage(excerpt).setPositiveButton("Export",(d,w)->document(LOG,"konkr-diagnostics.txt"))
                    .setNegativeButton("Close",null).show(); });
            } catch(Exception e) { runOnUiThread(()->{ if(foreground) info("Log unavailable",Backend.WARNING); }); }
        });
    }

    void support(LinearLayout parent) {
        Uri uri=Uri.parse(Config.SUPPORT_URL);
        if(!"https".equals(uri.getScheme()) || uri.getHost()==null || uri.getUserInfo()!=null) return;
        LinearLayout section=card(parent);
        text(section,"Enjoying KONKR MCU Flasher?",19,WHITE);
        text(section,"This project is free and open source, developed independently for the KONKR community. If it helped fix your controller, consider supporting its development.",15,TEXT);
        Button link=action(section,"Support development",false,v->{
            try { startActivity(new Intent(Intent.ACTION_VIEW,uri).addCategory(Intent.CATEGORY_BROWSABLE)); }
            catch(ActivityNotFoundException e) { info("Browser unavailable","Install a browser to open this page."); }
        });
        link.setCompoundDrawablesWithIntrinsicBounds(getResources().getIdentifier("heart","drawable",getPackageName()),0,0,0);
    }
    void about() {
        ScrollView scroll=new ScrollView(this);
        LinearLayout layout=box();
        scroll.addView(layout);
        text(card(layout),"KONKR MCU Flasher 0.1.0-alpha\nUnofficial community test build for Pocket FIT Elite. All features are free. No ads or telemetry. Firmware stays local. Physical writes are blocked pending validation.",16,WHITE);
        support(layout);
        new AlertDialog.Builder(this).setTitle("About").setView(scroll).setPositiveButton("Close",null).show();
    }
}
