package dev.slimp.konkrmcu;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.FutureTask;

/** Preview: offline patch, root availability probe and post-flash guidance. No UART writes. */
public final class MainActivity extends Activity {
    private static final int IMPORT=10, EXPORT=11, LOG=12;
    private byte[] candidate;
    private TextView status;
    private Button export;
    private boolean ru;
    private String tr(String en,String russian) { return ru?russian:en; }
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        ru=Locale.getDefault().getLanguage().equals("ru");
        ScrollView scroll=new ScrollView(this); LinearLayout panel=new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL); int pad=(int)(20*getResources().getDisplayMetrics().density); panel.setPadding(pad,pad,pad,pad); scroll.addView(panel); setContentView(scroll);
        TextView title=new TextView(this); title.setText("KONKR MCU Flasher"); title.setTextSize(26); panel.addView(title);
        label(panel,"0.1.0-preview  |  KR02 B  |  v8.1 Alpha 6");
        label(panel,tr("Experimental preview. Does not flash the MCU. Pocket FIT Elite only; do not use a different model or revision.","Экспериментальная версия. Не записывает MCU. Только Pocket FIT Elite; не для других моделей или ревизий."));
        action(panel,tr("Check device / root","Проверить устройство / root"),v->probe());
        action(panel,tr("Import original stock v8","Импортировать оригинальную stock v8"),v->open(IMPORT));
        export=action(panel,tr("Export verified Alpha 6 image","Экспортировать проверенный образ Alpha 6"),v->{Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT); i.setType("application/octet-stream"); i.addCategory(Intent.CATEGORY_OPENABLE); i.putExtra(Intent.EXTRA_TITLE,"dfu_update_b_kr02_v81_alpha6.bin"); startActivityForResult(i,EXPORT);}); export.setEnabled(false);
        action(panel,tr("Check a saved Alpha 6 transfer log","Проверить сохранённый лог Alpha 6"),v->open(LOG));
        status=new TextView(this); status.setTextIsSelectable(true); status.setTextSize(14); panel.addView(status);
        label(panel,tr("After a verified flash and controller restart","После подтверждённой прошивки и перезапуска контроллера"));
        action(panel,tr("Calibration and controller check","Калибровка и проверка контроллера"),v->calibration());
        label(panel,tr("No firmware or device logs are bundled. No automatic calibration, flash, reboot or retry. Public preview only.","Прошивки и логи устройства не встроены. Нет автокалибровки, записи, перезагрузки или повторной прошивки. Публичный preview."));
    }
    private void label(LinearLayout p,String text){TextView t=new TextView(this);t.setText(text);t.setTextSize(16);t.setPadding(0,12,0,12);p.addView(t);}
    private Button action(LinearLayout p,String text,View.OnClickListener listener){Button b=new Button(this);b.setText(text);b.setAllCaps(false);b.setOnClickListener(listener);p.addView(b);return b;}
    private void open(int request){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,request);}
    private void calibration(){new AlertDialog.Builder(this).setTitle(tr("Controller check after reboot","Проверка контроллера после перезагрузки"))
        .setMessage(tr("Only after the transfer was confirmed, the UART released and the controller responds. Test both sticks, buttons, LT and RT. If sticks or a trigger do not work or have an incorrect range, use the vendor calibration reset: hold LB + RB + D-pad Left + B together. Then retest full range and release. This changes calibration; do not reset a working controller unnecessarily. Never do this during flashing or an uncertain session.","Только после подтверждённой передачи, освобождения UART и запуска контроллера. Проверь оба стика, кнопки, LT и RT. Если стики или триггер не работают либо диапазон некорректен, выполни штатный сброс калибровки: одновременно удерживай LB + RB + крестовина влево + B. Затем повторно проверь полный диапазон и отпускание. Сброс меняет калибровку; не делай его без необходимости. Не выполнять во время прошивки или при неопределённом состоянии."))
        .setPositiveButton("OK",null).show();}
    private static byte[] read(InputStream source,int limit) throws IOException {
        if(source==null)throw new IOException("No input stream");
        try(InputStream in=source;ByteArrayOutputStream out=new ByteArrayOutputStream()) { byte[] buffer=new byte[4096]; int n; while((n=in.read(buffer))!=-1){if(out.size()+n>limit)throw new IOException("File exceeds size limit");out.write(buffer,0,n);}return out.toByteArray(); }
    }
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(result!=RESULT_OK||data==null||data.getData()==null)return;
        if(request==IMPORT){candidate=null;export.setEnabled(false);}
        try {
            if(request==IMPORT){candidate=FirmwarePatch.apply(read(getContentResolver().openInputStream(data.getData()),FirmwarePatch.SIZE));export.setEnabled(true);status.setText(tr("Exact stock image verified. Local patch created; nothing written to MCU.\nSHA-256: ","Оригинал проверен. Локальный патч создан; MCU не записан.\nSHA-256: ")+FirmwarePatch.PATCH_SHA);}
            else if(request==EXPORT){if(candidate==null||!FirmwarePatch.PATCH_SHA.equals(FirmwarePatch.sha256(candidate)))throw new IOException("No verified image; import again");try(OutputStream out=getContentResolver().openOutputStream(data.getData(),"wt")){if(out==null)throw new IOException("No output stream");out.write(candidate);}status.setText(tr("Exported to selected file. MCU unchanged.","Образ сохранён в выбранный файл. MCU не изменён."));}
            else if(request==LOG){String log=new String(read(getContentResolver().openInputStream(data.getData()),2*1024*1024),StandardCharsets.UTF_8);boolean ok=TransferReport.valid(log);status.setText(ok?tr("Saved log has all 1010 ordered ACKs and success markers. Not Flash readback; not current device verification.","В сохранённом логе 1010 последовательных ACK и признаки успеха. Это не чтение Flash и не проверка текущего устройства."):tr("Log is incomplete or unconfirmed. Do not retry or reboot based on this log.","Лог неполный или не подтверждён. Не повторяй прошивку и не перезагружайся на основании такого лога."));if(ok)calibration();}
        }catch(Exception e){status.setText(tr("Rejected: ","Отклонено: ")+e.getMessage());}
    }
    private static String command(String... args) throws Exception {
        Process p=new ProcessBuilder(args).redirectErrorStream(true).start();
        FutureTask<byte[]> task=new FutureTask<>(()->read(p.getInputStream(),8192));Thread reader=new Thread(task);reader.setDaemon(true);reader.start();
        try {if(!p.waitFor(8,TimeUnit.SECONDS))throw new IOException("Timeout");String text=new String(task.get(2,TimeUnit.SECONDS),StandardCharsets.UTF_8).trim();if(p.exitValue()!=0)throw new IOException("Exit "+p.exitValue()+": "+text);return text;}finally{p.destroyForcibly();}
    }
    private void probe(){status.setText(tr("Checking (read only)...","Проверка (только чтение)..."));new Thread(()->{
        String info="Device: "+Build.DEVICE+"\nBuild: "+Build.DISPLAY+"\nABI: "+Arrays.toString(Build.SUPPORTED_ABIS);
        boolean exact="PocketFITElite".equals(Build.DEVICE)&&"01.00_20260409_private_user".equals(Build.DISPLAY)&&Arrays.asList(Build.SUPPORTED_ABIS).contains("arm64-v8a");
        try {if(exact){String root=command("/product/bin/xsu","id");if(!root.contains("uid=0(root)"))throw new IOException("Root not confirmed");info+="\nxsu: "+root;String mcu=command("/product/bin/xsu","cat","/data/system/aya/aya_firmware_local_version.conf");info+="\nCached MCU (not a hardware ID): "+mcu;}else info+="\nUnsupported device/build; root probe skipped.";}catch(Exception e){info+="\nxsu unconfirmed: "+e.getMessage();}
        final String text=info+"\n"+tr("No flash capability enabled in this preview.","Запись MCU в этом preview отключена.");runOnUiThread(()->{if(!isFinishing())status.setText(text);});
    }).start();}
}
