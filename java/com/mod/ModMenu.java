package com.mod;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.InputType;
import android.view.*;
import android.widget.*;
public class ModMenu {
    static { System.loadLibrary("mod"); }
    public native void nativeScan(int v,boolean next);
    public native void nativeFreeze(int v);
    public native void nativeSetLag(int id,boolean on);
    public native int nativeResultCount();
    static boolean shown=false;
    public static void start(final Activity a){
        if(shown) return; shown=true;
        if(Build.VERSION.SDK_INT>=23 && !Settings.canDrawOverlays(a)){
            a.startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:"+a.getPackageName()))); return;
        }
        final ModMenu m=new ModMenu();
        final WindowManager wm=(WindowManager)a.getSystemService(Context.WINDOW_SERVICE);
        final int type=Build.VERSION.SDK_INT>=26?2038:2002;
        final WindowManager.LayoutParams p=new WindowManager.LayoutParams(
            -2,-2,type,8,PixelFormat.TRANSLUCENT);
        p.gravity=Gravity.TOP|Gravity.LEFT; p.x=20; p.y=120;
        final TextView dot=new TextView(a); dot.setText("MOD");
        dot.setTextColor(Color.WHITE); dot.setBackgroundColor(0xCC222222);
        dot.setPadding(18,12,18,12);
        final LinearLayout panel=new LinearLayout(a);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackgroundColor(0xEE222222); panel.setPadding(16,16,16,16);
        panel.setVisibility(View.GONE);
        final EditText input=new EditText(a);
        input.setHint("Nhap so: 100"); input.setTextColor(Color.WHITE);
        input.setHintTextColor(Color.GRAY);
        input.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_SIGNED);
        panel.addView(input);
        LinearLayout row=new LinearLayout(a);
        String[] names={"Scan","Next","Freeze"};
        for(int i=0;i<3;i++){ final int id=i; Button b=new Button(a); b.setText(names[i]);
            b.setOnClickListener(new View.OnClickListener(){public void onClick(View v){
                try{int val=Integer.parseInt(input.getText().toString());
                    if(id==0)m.nativeScan(val,false);
                    else if(id==1)m.nativeScan(val,true);
                    else m.nativeFreeze(val);
                    Toast.makeText(a,"Con "+m.nativeResultCount()+" ket qua",0).show();
                }catch(Exception e){Toast.makeText(a,"Nhap so truoc",0).show();}
            }}); row.addView(b); }
        panel.addView(row);
        String[] lags={"Potato 75%","Unlock FPS","Texture Lite"};
        for(int i=0;i<3;i++){ final int id=i; CheckBox c=new CheckBox(a);
            c.setText(lags[i]); c.setTextColor(Color.WHITE); c.setChecked(i>0);
            c.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener(){
                public void onCheckedChanged(CompoundButton b,boolean on){m.nativeSetLag(id,on);}});
            panel.addView(c); }
        LinearLayout rootView=new LinearLayout(a);
        rootView.setOrientation(LinearLayout.VERTICAL);
        rootView.addView(dot); rootView.addView(panel);
        dot.setOnClickListener(new View.OnClickListener(){public void onClick(View v){
            panel.setVisibility(panel.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE);}});
        wm.addView(rootView,p);
    }
}
