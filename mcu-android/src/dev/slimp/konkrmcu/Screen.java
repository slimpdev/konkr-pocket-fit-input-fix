package dev.slimp.konkrmcu;

import android.app.*;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.util.Locale;

abstract class Screen extends Activity {
    static final int BG=0xff0c1016, PANEL=0xff171e28, WHITE=0xfff1f5fb, TEXT=0xffb5c3d6,
        ACCENT=0xff78e6bf, AMBER=0xffffc476, SECONDARY=0xff283547;
    LinearLayout page;
    Backend backend;
    int dp(int px) { return Math.round(px*getResources().getDisplayMetrics().density); }

    @Override protected void attachBaseContext(Context base) {
        Configuration c=new Configuration(base.getResources().getConfiguration());
        c.setLocale(Locale.ENGLISH);
        c.setLayoutDirection(Locale.ENGLISH);
        super.attachBaseContext(base.createConfigurationContext(c));
    }
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Object retained=getLastNonConfigurationInstance();
        backend=retained instanceof Backend?(Backend)retained:new Backend(this);
        ScrollView root=new ScrollView(this);
        root.setBackgroundColor(BG);
        root.setOnApplyWindowInsetsListener((view,insets)->{
            view.setPadding(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),
                insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());
            return insets.consumeSystemWindowInsets();
        });
        page=box();
        page.setPadding(dp(18),dp(14),dp(18),dp(22));
        root.addView(page);
        setContentView(root);
    }
    @Override public Object onRetainNonConfigurationInstance() { return backend; }
    LinearLayout box() {
        LinearLayout l=new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }
    GradientDrawable shape(int color,int radius) {
        GradientDrawable g=new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
    }
    LinearLayout card(LinearLayout row) {
        LinearLayout c=box();
        c.setPadding(dp(16),dp(12),dp(16),dp(16));
        c.setBackground(shape(PANEL,18));
        boolean wide=row.getOrientation()==LinearLayout.HORIZONTAL;
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(wide?0:-1,-2,wide?1:0);
        lp.setMargins(dp(4),dp(6),dp(4),dp(6));
        row.addView(c,lp);
        return c;
    }
    TextView text(LinearLayout parent,String value,int size,int color) {
        TextView t=new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        if(size>=19 || color==ACCENT) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0,dp(4),0,dp(5));
        t.setLineSpacing(dp(2),1);
        parent.addView(t);
        return t;
    }
    Button action(LinearLayout parent,String name,boolean primary,View.OnClickListener tap) {
        Button b=new Button(this);
        b.setText(name);
        b.setTextSize(15);
        b.setAllCaps(false);
        b.setMinHeight(dp(48));
        b.setPadding(dp(12),dp(7),dp(12),dp(7));
        b.setTextColor(primary?BG:WHITE);
        b.setBackground(new android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(0x4467ccff),shape(primary?ACCENT:SECONDARY,12),null));
        b.setOnFocusChangeListener((v,f)->v.setAlpha(f?0.78f:1));
        b.setOnClickListener(tap);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
        lp.topMargin=dp(7);
        parent.addView(b,lp);
        return b;
    }
    void enable(Button b,boolean on) { b.setEnabled(on); b.setAlpha(on?1f:0.46f); }
    void info(String title,String message) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(message).setPositiveButton("Close",null).show();
    }
}
