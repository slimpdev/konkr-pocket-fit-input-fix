package dev.slimp.konkrmcu;

import android.content.*;
import android.graphics.*;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import static android.view.MotionEvent.*;
import static android.view.KeyEvent.*;

public final class ControllerActivity extends Screen {
    static final int[] KEYS={KEYCODE_BUTTON_A,KEYCODE_BUTTON_B,KEYCODE_BUTTON_X,KEYCODE_BUTTON_Y,
        KEYCODE_BUTTON_L1,KEYCODE_BUTTON_R1,KEYCODE_BUTTON_THUMBL,KEYCODE_BUTTON_THUMBR,
        KEYCODE_DPAD_LEFT,KEYCODE_DPAD_UP,KEYCODE_DPAD_RIGHT,KEYCODE_DPAD_DOWN,
        KEYCODE_BUTTON_START,KEYCODE_BUTTON_SELECT,KEYCODE_BUTTON_L2,KEYCODE_BUTTON_R2};
    static final String[] NAMES={"A","B","X","Y","LB","RB","L3","R3","Left","Up","Right","Down","Start","Select","LT","RT"};
    static final String[] AXES={"LX","LY","RX","RY","LT","RT","Hat X","Hat Y"};
    final boolean[] down=new boolean[KEYS.length],seen=new boolean[KEYS.length];
    final float[] values=new float[8],low=new float[8],high=new float[8];
    final InputDevice.MotionRange[] range=new InputDevice.MotionRange[8];
    int device=-1,samples;
    Graph graph;
    Button confirm;
    final android.hardware.input.InputManager.InputDeviceListener devices =
        new android.hardware.input.InputManager.InputDeviceListener() {
            public void onInputDeviceAdded(int id) { if(device<0) reset(); }
            public void onInputDeviceChanged(int id) { if(id==device || device<0) reset(); }
            public void onInputDeviceRemoved(int id) { if(id==device) reset(); }
        };
    String export;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        text(page,"Controller test",23,WHITE);
        text(page,"Rotate the right stick without touching LT or RT. Watch peak RT. Then test both sticks, triggers, D-pad and buttons through their full ranges.",15,TEXT);
        graph=new Graph();
        page.addView(graph,-1,dp(300));
        action(page,"Reset test readings",false,v->reset());
        action(page,"Export test results",false,v->{
            export=report();
            try { startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("text/plain")
                .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,"controller-test.txt"),1); }
            catch(ActivityNotFoundException e) { info("Export unavailable","No document provider found."); }
        });
        text(page,"Confirmation requires a connected controller, motion samples and an A press.",14,TEXT);
        confirm=action(page,"I tested all controls and they work",true,v->{
            if(device<0 || samples==0 || !seen[0]) {
                info("Test incomplete","Move the sticks and triggers and press A before confirming."); return;
            }
            Backend.IO.execute(()->{
                try { backend.confirmController(); runOnUiThread(this::finish); }
                catch(Exception e) { runOnUiThread(()->info("Check not saved","Verify controller and session status. Keep power connected.")); }
            });
        });
        action(page,"Back",false,v->finish());
        if(state!=null) export=state.getString("export");
        reset();
    }
    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("export",export);
    }
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(result!=RESULT_OK || data==null || data.getData()==null || export==null) return;
        try(OutputStream s=getContentResolver().openOutputStream(data.getData(),"wt")) {
            s.write(export.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            info("Test exported","Only axis ranges, readings and tested buttons were saved.");
        } catch(Exception e) { info("Export failed","Choose another writable location."); }
    }
    void reset() {
        samples=0;
        Arrays.fill(values,0);
        Arrays.fill(down,false);
        Arrays.fill(seen,false);
        Arrays.fill(range,null);
        InputDevice d=Backend.pad();
        device=d==null?-1:d.getId();
        if(d!=null) {
            int[][] map={{AXIS_X},{AXIS_Y},{AXIS_Z,AXIS_RX},{AXIS_RZ,AXIS_RY},
                {AXIS_LTRIGGER,AXIS_BRAKE},{AXIS_RTRIGGER,AXIS_GAS},{AXIS_HAT_X},{AXIS_HAT_Y}};
            for(int i=0;i<8;i++) for(int axis:map[i]) {
                InputDevice.MotionRange r=d.getMotionRange(axis,InputDevice.SOURCE_JOYSTICK);
                if(r!=null && r.getRange()>0) { range[i]=r; break; }
            }
        }
        enable(confirm,false);
        graph.invalidate();
    }
    void updateConfirmation() {
        boolean ready=device>=0 && samples>0 && seen[0];
        if(ready!=confirm.isEnabled()) enable(confirm,ready);
    }
    @Override protected void onPause() {
        getSystemService(android.hardware.input.InputManager.class).unregisterInputDeviceListener(devices);
        super.onPause();
    }
    @Override protected void onResume() {
        super.onResume();
        getSystemService(android.hardware.input.InputManager.class).registerInputDeviceListener(devices,null);
        InputDevice d=Backend.pad();
        if((d==null?-1:d.getId())!=device) reset();
    }
    @Override public boolean dispatchGenericMotionEvent(MotionEvent e) {
        if(graph==null || device<0 || e.getDeviceId()!=device || !e.isFromSource(InputDevice.SOURCE_JOYSTICK))
            return super.dispatchGenericMotionEvent(e);
        for(int h=0;h<=e.getHistorySize();h++) {
            for(int i=0;i<8;i++) if(range[i]!=null) {
                int a=range[i].getAxis();
                float v=h==e.getHistorySize()?e.getAxisValue(a):e.getHistoricalAxisValue(a,h);
                values[i]=v;
                if(samples==0 || v<low[i]) low[i]=v;
                if(samples==0 || v>high[i]) high[i]=v;
            }
            samples++;
        }
        updateConfirmation();
        graph.postInvalidateOnAnimation();
        return true;
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if(device>=0 && e.getDeviceId()==device) for(int i=0;i<KEYS.length;i++) if(e.getKeyCode()==KEYS[i]) {
            down[i]=e.getAction()==KeyEvent.ACTION_DOWN;
            seen[i]|=down[i];
            updateConfirmation();
            graph.invalidate();
            return true;
        }
        return super.dispatchKeyEvent(e);
    }
    boolean lit(int i) {
        return down[i] || (i==8 && values[6]<0) || (i==9 && values[7]<0)
            || (i==10 && values[6]>0) || (i==11 && values[7]>0);
    }
    String report() {
        StringBuilder s=new StringBuilder("KONKR controller test\nSamples "+samples+"\n");
        for(int i=0;i<8;i++) {
            s.append(AXES[i]+" ");
            if(range[i]==null) s.append("Unavailable");
            else {
                s.append(axisToString(range[i].getAxis())+" range "+range[i].getMin()+" to "+range[i].getMax());
                if(samples>0) s.append(" observed "+low[i]+" to "+high[i]+" current "+values[i]);
            }
            s.append('\n');
        }
        s.append("Keys observed");
        for(int i=0;i<KEYS.length;i++) if(seen[i]) s.append(" "+NAMES[i]);
        return s.toString();
    }
    class Graph extends View {
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        Graph(){ super(ControllerActivity.this); setBackground(shape(PANEL,16)); }
        void label(Canvas c,String s,float x,int y,int color) {
            paint.setColor(color);
            paint.setTextSize(dp(13));
            paint.setTextAlign(Paint.Align.CENTER);
            c.drawText(s,x,dp(y),paint);
        }
        float fraction(int i) { return range[i]==null?0.5f:(values[i]-range[i].getMin())/range[i].getRange(); }
        String val(int i) { return range[i]==null || samples==0?"—":String.format(Locale.US,"%.3f",values[i]); }
        @Override protected void onDraw(Canvas c) {
            float w=getWidth();
            if(device<0) { label(c,"No 4001:0428 controller detected",w/2,135,AMBER); return; }
            for(int i=0;i<2;i++) {
                float x=w*(1+2*i)/4, y=dp(58), r=dp(40);
                paint.setColor(SECONDARY);
                c.drawCircle(x,y,r,paint);
                paint.setColor(0xff506478);
                c.drawLine(x-r,y,x+r,y,paint);
                c.drawLine(x,y-r,x,y+r,paint);
                paint.setColor(ACCENT);
                if(samples>0 && range[2*i]!=null && range[2*i+1]!=null)
                    c.drawCircle(x+(2*fraction(2*i)-1)*r,y+(2*fraction(2*i+1)-1)*r,dp(6),paint);
                label(c,(i==0?"L  ":"R  ")+val(2*i)+"   "+val(2*i+1),x,119,WHITE);
                int t=4+i;
                float left=x-w*.21f,width=w*.42f;
                paint.setColor(SECONDARY);
                c.drawRect(left,dp(134),left+width,dp(143),paint);
                if(range[t]!=null && samples>0) {
                    paint.setColor(i==0?ACCENT:AMBER);
                    c.drawRect(left,dp(134),left+width*fraction(t),dp(143),paint);
                }
                label(c,AXES[t]+"  "+val(t),x,163,WHITE);
                label(c,"Peak  "+(samples>0 && range[t]!=null?Float.toString(high[t]):"—"),x,182,AMBER);
            }
            int cols=w<dp(430)?4:8;
            for(int i=0;i<KEYS.length;i++) {
                float x=w*(i%cols+.5f)/cols;
                int y=208+(i/cols)*22;
                label(c,NAMES[i],x,y,lit(i)?ACCENT:seen[i]?WHITE:0xff899aae);
            }
            if(cols==8) label(c,"Hat  "+val(6)+"   "+val(7)+"      •      "+samples+" samples",w/2,270,TEXT);
        }
    }
}
