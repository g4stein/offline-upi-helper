package dev.g4stein.swadeshpay;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;

import android.content.ClipboardManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PersistableBundle;
import android.telecom.TelecomManager;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.NotFoundException;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.common.HybridBinarizer;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.io.InputStream;
import java.text.DateFormat;
import java.util.Collections;
import java.util.Date;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

public final class MainActivity extends Activity {
    private static final int CAMERA_PERMISSION=101, SCAN=102, IMAGE=103;
    private static final int BG=0xFFF3F6F0, INK=0xFF172920, MOSS=0xFF173F2B,
        BRIGHT=0xFFDAF2A9, WHITE=0xFFFFFFFF, SOFT=0xFFE8EFE1, MUTED=0xFF415245,
        LINE=0xFF7A8B7D, WARN=0xFF69441E, WARN_BG=0xFFFAECD4;
    // Contrast: MUTED text is 7.6:1 on BG and 8.3:1 on WHITE; LINE borders (fields, outline
    // buttons, cards) are 3.6:1 on WHITE and 3.3:1 on BG, above the 3:1 minimum for UI parts.
    private static final String DIAL_CODE="*99#", DEMO_VPA="demo@invalid";
    private static final String PENDING="pending", NO_DEBIT="no_debit", SELF_REPORTED="self_reported";
    private LinearLayout page;
    private ScrollView scroll;
    private SharedPreferences store;
    private Payment review;
    private String reviewRaw, reviewVpa, reviewName, reviewAmount;
    private int viewGeneration;
    private String screen="home", reviewDraft="", inputVpa="",inputName="",inputAmount="";
    private boolean reviewApproved=false;
    private EditText amountField, vpaField, nameField, manualAmount;
    private CheckBox checkoutAccepted;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        store=getSharedPreferences("local_ledger", MODE_PRIVATE);
        if (state!=null) {
            inputVpa=state.getString("mv",""); inputName=state.getString("mn","");inputAmount=state.getString("ma","");
            if ("review".equals(state.getString("screen"))) {
                try {
                    reviewRaw=state.getString("raw"); reviewVpa=state.getString("rv");
                    reviewName=state.getString("rn","");reviewAmount=state.getString("ra","");
                    review=reviewRaw==null?Payment.manual(reviewVpa,reviewName,reviewAmount):Payment.parse(reviewRaw);
                    reviewDraft=state.getString("amount",review.amount);
                    reviewApproved=state.getBoolean("ack",false); showReview();return;
                } catch (IllegalArgumentException ignored) { }
            }
            switch(state.getString("screen","home")) {
                case "manual": showManual(); return;
                case "history": showHistory(); return;
                case "help": showHelp(); return;
                case "saved": showSaved(); return;
            }
        }
        showHome();
    }
    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b); b.putString("screen",screen);
        cacheManual(); b.putString("mv",inputVpa);b.putString("mn",inputName);b.putString("ma",inputAmount);
        if ("review".equals(screen)&&review!=null) {
            b.putString("raw",reviewRaw); b.putString("rv",reviewVpa);b.putString("rn",reviewName);
            b.putString("ra",reviewAmount);
            b.putString("amount",amountField==null?reviewDraft:amountField.getText().toString());
            b.putBoolean("ack",checkoutAccepted!=null&&checkoutAccepted.isChecked());
        }
    }
    // Android 13+ uses the OnBackInvokedCallback below (opted in via the manifest), which keeps
    // in-app back working with predictive back on Android 16. Android 10-12 (minSdk 29) have no
    // platform alternative to this method, and the app avoids an AndroidX dependency for it.
    @SuppressLint("GestureBackNavigation")
    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() {
        if (!"home".equals(screen)) {cacheManual();showHome();} else super.onBackPressed();
    }
    private OnBackInvokedCallback backToHome;
    private boolean backRegistered;
    private void syncBack(){
        if(Build.VERSION.SDK_INT<33)return;
        boolean inner=!"home".equals(screen);
        if(backToHome==null)backToHome=()->{cacheManual();showHome();};
        if(inner&&!backRegistered){
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT,backToHome);backRegistered=true;
        }else if(!inner&&backRegistered){
            getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(backToHome);backRegistered=false;
        }
    }
    /** Vertical column that fills the available width up to a readable maximum. */
    @SuppressLint("ViewConstructor")
    private static final class MaxWidthColumn extends LinearLayout {
        private final int max;
        MaxWidthColumn(android.content.Context context,int max){super(context);this.max=max;setOrientation(VERTICAL);}
        @Override protected void onMeasure(int widthSpec,int heightSpec){
            if(MeasureSpec.getMode(widthSpec)!=MeasureSpec.UNSPECIFIED&&MeasureSpec.getSize(widthSpec)>max)
                widthSpec=MeasureSpec.makeMeasureSpec(max,MeasureSpec.EXACTLY);
            super.onMeasure(widthSpec,heightSpec);
        }
    }
    private int dp(float n) {return (int)(getResources().getDisplayMetrics().density*n+.5f);}
    private LinearLayout vertical() {LinearLayout a=new LinearLayout(this);a.setOrientation(LinearLayout.VERTICAL);return a;}
    private LinearLayout horizontal() {LinearLayout a=new LinearLayout(this);a.setGravity(Gravity.CENTER_VERTICAL);return a;}
    private GradientDrawable box(int color,int radius,int stroke) {
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));
        if(stroke!=0)d.setStroke(dp(1),stroke);return d;
    }
    private TextView label(String text,float size,int color,boolean bold) {
        TextView t=new TextView(this);t.setText(text);t.setTextColor(color);t.setTextSize(size);
        t.setTypeface(Typeface.create(bold?"sans-serif-medium":"sans-serif",Typeface.NORMAL));
        t.setLineSpacing(dp(2),1.04f); return t;
    }
    private void space(LinearLayout l,int h) {View v=new View(this);l.addView(v,new LinearLayout.LayoutParams(1,dp(h)));}
    private void add(LinearLayout l,View v) {l.addView(v,new LinearLayout.LayoutParams(-1,-2));}
    private TextView eyebrow(String s,int color) {TextView t=label(s,11,color,true);t.setLetterSpacing(.16f);return t;}
    private void header(String title,String sub){
        TextView heading=label(title,31,INK,true);heading.setAccessibilityHeading(true);add(page,heading);space(page,4);add(page,label(sub,15,MUTED,false));space(page,18);
    }
    private LinearLayout card(int color,int border) {
        LinearLayout panel=vertical();panel.setPadding(dp(16),dp(15),dp(16),dp(15));
        panel.setBackground(box(color,19,border));add(page,panel);return panel;
    }
    private Button action(String text,boolean solid,Runnable fn) {
        Button b=new Button(this);b.setAllCaps(false);b.setText(text);b.setTextSize(15);
        b.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        b.setTextColor(solid?WHITE:MOSS);b.setGravity(Gravity.CENTER);b.setMinHeight(dp(50));
        b.setPadding(dp(10),dp(12),dp(10),dp(12));
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x2267A073),
            box(solid?MOSS:WHITE,14,solid?0:LINE),box(WHITE,14,0)));
        b.setOnClickListener(v->fn.run());return b;
    }
    private void act(LinearLayout l,String s,boolean filled,Runnable fn){add(l,action(s,filled,fn));space(l,8);}
    private void pair(LinearLayout l,String a,Runnable fa,String b,Runnable fb) {
        LinearLayout row=horizontal();LinearLayout.LayoutParams one=new LinearLayout.LayoutParams(0,-2,1);
        one.setMarginEnd(dp(8));row.addView(action(a,false,fa),one);
        row.addView(action(b,false,fb),new LinearLayout.LayoutParams(0,-2,1));add(l,row);space(l,8);
    }
    private void scaffold(String which) {
        viewGeneration++;screen=which;vpaField=null;nameField=null;manualAmount=null;amountField=null;checkoutAccepted=null;
        scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(BG);
        // Android 15+ (enforced for targetSdk 35+, no opt-out at 36) draws edge-to-edge. Pad the
        // scroller by bars, cutout and keyboard, and clip to that padding so scrolled content
        // never sits under the status-bar icons or the navigation bar.
        scroll.setClipToPadding(true);
        if (Build.VERSION.SDK_INT>=35) scroll.setOnApplyWindowInsetsListener((v,w)->{
          android.graphics.Insets a=w.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
          int ime=w.getInsets(WindowInsets.Type.ime()).bottom;
          v.setPadding(a.left,a.top,a.right,Math.max(a.bottom,ime));
          return w;
        });
        LinearLayout center=vertical(); center.setGravity(Gravity.TOP|Gravity.CENTER_HORIZONTAL);
        page=new MaxWidthColumn(this,dp(610));page.setPadding(dp(18),dp(15),dp(18),dp(26));page.setFocusableInTouchMode(true);
        // Width follows the padded scroller at measure time, so side insets in landscape are respected.
        center.addView(page,new LinearLayout.LayoutParams(-1,-2));
        scroll.addView(center,new ScrollView.LayoutParams(-1,-2));setContentView(scroll);page.requestFocus();
        LinearLayout top=horizontal();
        Button mark=action("SwadeshPay",false,()->{cacheManual();showHome();});top.addView(mark,new LinearLayout.LayoutParams(-2,-2));
        View fill=new View(this);top.addView(fill,new LinearLayout.LayoutParams(0,1,1));
        if ("home".equals(which)) top.addView(action("Guide",false,this::showHelp),new LinearLayout.LayoutParams(-2,-2));
        else top.addView(action("Home",false,()->{cacheManual();showHome();}),new LinearLayout.LayoutParams(-2,-2));
        add(page,top);space(page,15);syncBack();
    }
    private void showHome(){
        scaffold("home");
        LinearLayout hero=card(MOSS,0);
        add(hero,eyebrow("INDEPENDENT ANDROID UTILITY",BRIGHT));space(hero,9);
        add(hero,label("No data?\nTry the dialer.",35,WHITE,true));space(hero,8);
        add(hero,label("Read a UPI QR offline. Review it here, then use *99# in your phone app where supported.",16,0xFFE3EEE4,false));space(hero,14);
        add(hero,label("Cell signal and a bank-linked SIM required",13,BRIGHT,true));space(page,15);
        act(page,"Scan a UPI QR",true,this::requestScan);
        pair(page,"Open local QR",this::openImage,"Enter UPI ID",this::showManual);
        pair(page,"Saved payees",this::showSaved,"Local history",this::showHistory);
        space(page,5);
        LinearLayout panel=card(WHITE,LINE);
        add(panel,eyebrow("PRACTICE MODE",MOSS));space(panel,5);
        add(panel,label("Try a fictional payment without dialing or writing a record.",15,MUTED,false));space(panel,10);
        act(panel,"Preview the demo",false,()->receive(Payment.DEMO_URI));
        space(page,13);
        add(page,label("Independent app. Not affiliated with any bank, payment network or government body. No server. No UPI PIN or SMS access. This app does not transfer money or confirm settlement.",13,MUTED,false));
    }
    private void requestScan(){
        if(checkSelfPermission(Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED) startScan();
        else requestPermissions(new String[]{Manifest.permission.CAMERA},CAMERA_PERMISSION);
    }
    private void startScan(){startActivityForResult(new Intent(this,ScanActivity.class),SCAN);}
    @Override public void onRequestPermissionsResult(int code,String[] p,int[] result){
        super.onRequestPermissionsResult(code,p,result);
        if(code==CAMERA_PERMISSION) {
            if(result.length>0&&result[0]==PackageManager.PERMISSION_GRANTED)startScan();
            else info("Camera not available","You can pick an offline QR image or enter a UPI ID instead.");
        }
    }
    private void openImage(){
        try { startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_LOCAL_ONLY,true),IMAGE); }
        catch(ActivityNotFoundException e){info("No image picker","Scan with the camera or enter the UPI ID.");}
    }
    @Override protected void onActivityResult(int req,int result,Intent data){
        super.onActivityResult(req,result,data);if(result!=RESULT_OK||data==null)return;
        if(req==SCAN){receive(data.getStringExtra("payload"));return;}
        if(req!=IMAGE||data.getData()==null)return;
        Uri uri=data.getData();int generation=++viewGeneration;toast("Reading QR image…");
        new Thread(()->{
            try{
                String raw=readImage(uri); runOnUiThread(()->{if(generation==viewGeneration&&!isFinishing()&&!isDestroyed())receive(raw);});
            }catch(Exception ex){
                runOnUiThread(()->{if(generation==viewGeneration&&!isFinishing()&&!isDestroyed())info("Couldn't read a QR","Try a clear, cropped QR image stored on your phone.");});
            }
        },"local-qr-image").start();
    }
    private String readImage(Uri uri) throws IOException,NotFoundException {
        if (!"content".equals(uri.getScheme())) throw new IOException("Bad source");
        BitmapFactory.Options opt=new BitmapFactory.Options();opt.inJustDecodeBounds=true;
        try(InputStream in=getContentResolver().openInputStream(uri)){if(in==null)throw new IOException();BitmapFactory.decodeStream(in,null,opt);}
        if(opt.outWidth<1||opt.outHeight<1)throw new IOException();
        int sample=1;
        while((opt.outWidth/(long)sample)*(opt.outHeight/(long)sample)>2_000_000L ||
                Math.max(opt.outWidth,opt.outHeight)/sample>2200) sample*=2;
        opt.inJustDecodeBounds=false;opt.inSampleSize=sample;opt.inPreferredConfig=Bitmap.Config.ARGB_8888;
        try(InputStream in=getContentResolver().openInputStream(uri)){
            if(in==null)throw new IOException(); Bitmap bm=BitmapFactory.decodeStream(in,null,opt);
            if(bm==null)throw new IOException();
            try {
                int w=bm.getWidth(),h=bm.getHeight();long area=(long)w*h;
                if(w<1||h<1||area>3_000_000L)throw new IOException();
                int[] pixels=new int[(int)area]; bm.getPixels(pixels,0,w,0,0,w,h);
                RGBLuminanceSource src=new RGBLuminanceSource(w,h,pixels);
                Map<DecodeHintType,Object> hints=new EnumMap<>(DecodeHintType.class);
                hints.put(DecodeHintType.POSSIBLE_FORMATS,Collections.singletonList(BarcodeFormat.QR_CODE));
                hints.put(DecodeHintType.TRY_HARDER,Boolean.TRUE);
                MultiFormatReader reader=new MultiFormatReader();
                try{return reader.decode(new BinaryBitmap(new HybridBinarizer(src)),hints).getText();}
                catch(NotFoundException first){return reader.decode(new BinaryBitmap(new HybridBinarizer(src.invert())),hints).getText();}
            }finally{bm.recycle();}
        }
    }
    private void receive(String raw){
        try{
            review=Payment.parse(raw);reviewRaw=raw;reviewVpa=null;reviewDraft=review.amount;reviewApproved=false;showReview();
        }catch(IllegalArgumentException e){info("Not a supported UPI QR",e.getMessage());}
    }
    private void receiveManual(String v,String n,String a){
        try{
            review=Payment.manual(v,n,a);reviewRaw=null;reviewVpa=v;reviewName=n;reviewAmount=a;
            reviewDraft=review.amount;reviewApproved=false;hideKeys();showReview();
        }catch(IllegalArgumentException e){info("Check the details",e.getMessage());}
    }
    private EditText field(LinearLayout at,String title,String hint,String value,int mode,int max){
        TextView fieldLabel=label(title,13,INK,true);add(at,fieldLabel);space(at,5);
        EditText edit=new EditText(this);edit.setId(View.generateViewId());fieldLabel.setLabelFor(edit.getId());edit.setSingleLine(true);edit.setTextSize(16);
        edit.setInputType(mode);edit.setHint(hint);edit.setTextColor(INK);edit.setHintTextColor(MUTED);
        edit.setPadding(dp(12),dp(12),dp(12),dp(12));edit.setMinHeight(dp(50));edit.setBackground(box(WHITE,12,LINE));
        edit.setFilters(new InputFilter[]{new InputFilter.LengthFilter(max)});edit.setText(value);
        add(at,edit);space(at,10);return edit;
    }
    private void cacheManual(){
        if(vpaField!=null){inputVpa=vpaField.getText().toString();inputName=nameField.getText().toString();inputAmount=manualAmount.getText().toString();}
    }
    private void showManual(){
        scaffold("manual");header("Enter a payee","Use the merchant's UPI ID. The dialer will ask you to enter it again.");
        vpaField=field(page,"UPI ID","name@bank",inputVpa,InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,260);
        nameField=field(page,"Label (optional)","My local shop",inputName,InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES,100);
        manualAmount=field(page,"Amount in rupees (optional)","150.00",inputAmount,InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL,15);
        act(page,"Review details",true,()->{cacheManual();receiveManual(inputVpa,inputName,inputAmount);});
        act(page,"Paste or enter UPI QR text",false,this::pasteQr);
    }
    private void pasteQr(){
        final EditText e=new EditText(this);e.setHint("upi://pay?…");e.setTextSize(14);e.setMinLines(2);
        e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(4096)});
        new AlertDialog.Builder(this).setTitle("Enter UPI QR text").setView(e)
            .setMessage("Paste it yourself if the source is trusted. The app does not read your clipboard automatically.")
            .setNegativeButton("Cancel",null).setPositiveButton("Review",(d,w)->receive(e.getText().toString())).show();
    }
    private boolean demo(){return review!=null&&(DEMO_VPA.equalsIgnoreCase(review.vpa)||review.vpa.toLowerCase(java.util.Locale.ROOT).endsWith("@invalid"));}
    private void showReview(){
        scaffold("review");if(review==null){showHome();return;}
        boolean practice=demo();
        header(practice?"Practice review":"Review payee",practice?"Fictional example. Dialing, copying and saving are disabled.":"QR details are not proof of identity. Check the bank-returned name.");
        LinearLayout data=card(WHITE,LINE);
        add(data,eyebrow("UPI ID  /  UNVERIFIED",MOSS));space(data,5);
        TextView address=label(review.vpa,20,INK,true);address.setTextDirection(View.TEXT_DIRECTION_LTR);add(data,address);
        if(!review.name.isEmpty()){space(data,6);add(data,label(review.name+"  ·  given label",14,MUTED,false));}
        if(!review.reference.isEmpty()){space(data,6);add(data,label("Checkout reference: "+review.reference,13,MUTED,false));}
        if(!review.note.isEmpty()){space(data,6);add(data,label("QR note: "+review.note,13,MUTED,false));}
        space(page,13);
        amountField=field(page,"Amount in rupees","150.00",reviewDraft,
            InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL,15);
        if(reviewRaw!=null&&!review.amount.isEmpty()){
            amountField.setFocusable(false);
            add(page,label("Amount from QR. Enter the same amount in the carrier menu.",13,MUTED,false));space(page,11);
        }
        if(review.dynamic){
            LinearLayout warn=card(WARN_BG,0);
            add(warn,label("Checkout QR",17,WARN,true));space(warn,4);
            add(warn,label("A separate *99# transfer may not pass the order reference or close the merchant checkout.",14,WARN,false));
            checkoutAccepted=new CheckBox(this);checkoutAccepted.setText("Merchant accepts a separate manual transfer");
            checkoutAccepted.setTextColor(WARN);checkoutAccepted.setChecked(reviewApproved);add(warn,checkoutAccepted);space(page,11);
        }
        if(practice){
            act(page,"Show the carrier steps",true,this::showHelp);return;
        }
        act(page,"Continue to *99# dialer",true,this::confirmDial);
        pair(page,"Copy UPI ID",()->copy(review.vpa),"Save payee",this::savePayee);
        add(page,label("Choose your bank-linked SIM in the Phone app. Never enter a UPI PIN in SwadeshPay.",13,MUTED,false));
    }
    private void confirmDial(){
        if(review==null||demo())return;
        if(review.dynamic&&(checkoutAccepted==null||!checkoutAccepted.isChecked())){
            info("Check with the merchant first","This flow cannot pass their checkout reference. Use the original checkout if they need automatic reconciliation.");return;
        }
        final String amount;
        try{ amount=Payment.validatedAmount(amountField.getText().toString()); }
        catch(IllegalArgumentException e){info("Check the amount",e.getMessage());return;}
        // A recent unverified handoff is not permission to retry. Require checking the bank first.
        String recent=recentHandoff(review.vpa,amount);
        if(PENDING.equals(recent)){
            new AlertDialog.Builder(this).setTitle("Check before trying again")
              .setMessage("You already opened the dialer for this payee and amount. Check your bank before retrying to avoid a second debit.")
              .setNegativeButton("Cancel",null).setPositiveButton("Open history",(d,w)->showHistory()).show();return;
        }
        if(SELF_REPORTED.equals(recent)){
            new AlertDialog.Builder(this).setTitle("Is this a new transfer?")
              .setMessage("You reported a debit for this same payee and amount. Only continue if you intend to make a separate payment.")
              .setNegativeButton("Cancel",null).setPositiveButton("New transfer",(d,w)->showDialConfirmation(amount)).show();return;
        }
        showDialConfirmation(amount);
    }
    private void showDialConfirmation(String amount){
        if(review==null||demo())return;
        String detail="Payee: "+review.vpa+"\nAmount: ₹"+amount+"\n\n"
             +"1. Choose the bank-linked SIM and dial *99#.\n"
             +"2. Choose Send Money and the UPI ID option. Paste or type the ID and enter the amount.\n"
             +"3. Verify the name shown by the bank. Enter your PIN only in the carrier or bank prompt.\n\n"
             +"Opening the dialer does not send money.";
        new AlertDialog.Builder(this).setTitle("Hand off to your phone").setMessage(detail)
            .setNegativeButton("Cancel",null).setPositiveButton("Copy ID & open dialer",(d,w)->dial(amount)).show();
    }
    private void dial(String amount){
        if(review==null||demo())return;
        try {
            TelecomManager telecom=getSystemService(TelecomManager.class);
            String dialer=telecom==null?null:telecom.getDefaultDialerPackage();
            if(dialer==null||dialer.isEmpty()){
                info("Open your Phone app","No default dialer was found. Copy the ID separately and type *99# in a Phone app you trust.");
                return;
            }
            hideKeys();
            copy(review.vpa);
            startActivity(new Intent(Intent.ACTION_DIAL,Uri.fromParts("tel",DIAL_CODE,null)).setPackage(dialer));
            logHandoff(review,amount);showHistory();
        } catch(ActivityNotFoundException|SecurityException e) {
            info("Dialer handoff unavailable","Open the Phone app and enter *99# yourself. Nothing was sent. Check your network and bank before retrying any transfer.");
        }
    }
    private void copy(String vpa){
        if(vpa==null||vpa.toLowerCase(java.util.Locale.ROOT).endsWith("@invalid"))return;
        ClipboardManager cm=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);if(cm==null){toast("Clipboard unavailable");return;}
        ClipData clip=ClipData.newPlainText("UPI ID",vpa);
        PersistableBundle privacy=new PersistableBundle();privacy.putBoolean("android.content.extra.IS_SENSITIVE",true);
        clip.getDescription().setExtras(privacy);cm.setPrimaryClip(clip);
        if(Build.VERSION.SDK_INT<33)toast("UPI ID copied");
    }
    private void savePayee(){
        if(review==null||demo())return;
        final Payment payee=review;
        JSONArray arr=list("saved");
        for(int i=0;i<arr.length();i++){JSONObject var=arr.optJSONObject(i);if(var!=null&&payee.vpa.equalsIgnoreCase(var.optString("vpa"))){toast("Payee already saved");return;}}
        // A QR's pn is chosen by whoever printed the QR. Only a label the user types is saved.
        final EditText e=new EditText(this);e.setSingleLine(true);e.setTextSize(16);e.setHint("e.g. Corner shop");
        e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(60)});
        if(reviewRaw==null)e.setText(payee.name);
        new AlertDialog.Builder(this).setTitle("Save "+payee.vpa).setView(e)
            .setMessage("Add your own label (optional). The name inside a QR isn't saved because anyone can print it.")
            .setNegativeButton("Cancel",null).setPositiveButton("Save",(d,w)->storePayee(payee.vpa,e.getText().toString())).show();
    }
    private void storePayee(String vpa,String typed){
        final String own;
        try{own=Payment.manual(vpa,typed,"").name;}
        catch(IllegalArgumentException ex){info("Check the label",ex.getMessage());return;}
        JSONArray arr=list("saved"),next=new JSONArray();
        try{next.put(new JSONObject().put("vpa",vpa).put("name",own).put("label","user"));}
        catch(JSONException ex){toast("Couldn't save the payee");return;}
        for(int i=0;i<Math.min(29,arr.length());i++){
            JSONObject old=arr.optJSONObject(i);if(old!=null&&!vpa.equalsIgnoreCase(old.optString("vpa")))next.put(old);
        }
        write("saved",next);toast("Payee saved locally");
    }
    private void showSaved(){
        scaffold("saved");header("Saved payees","Stored only in this app. Always verify the account shown by the bank.");
        JSONArray entries=list("saved");
        if(entries.length()==0){add(page,label("No saved payees yet.",16,MUTED,false));space(page,14);}
        for(int i=0;i<entries.length();i++){
            JSONObject j=entries.optJSONObject(i);if(j==null)continue;String v=j.optString("vpa"),n=j.optString("name");int index=i;
            // The UPI ID leads; labels saved before this change may have come from a QR.
            LinearLayout item=card(WHITE,LINE);TextView id=label(v,18,INK,true);id.setTextDirection(View.TEXT_DIRECTION_LTR);add(item,id);
            if(!n.isEmpty())add(item,label(("user".equals(j.optString("label"))?"Your label: ":"Saved label, not verified: ")+n,14,MUTED,false));
            space(item,8);pair(item,"Review",()->receiveManual(v,n,""),"Remove",()->{
                new AlertDialog.Builder(this).setTitle("Remove saved payee?").setNegativeButton("Cancel",null)
                    .setPositiveButton("Remove",(d,w)->{JSONArray a=list("saved");a.remove(index);write("saved",a);showSaved();}).show();
            });space(page,8);
        }
        act(page,"Enter a UPI ID",true,this::showManual);
    }
    private JSONArray list(String k) {
        try{return new JSONArray(store.getString(k,"[]"));}catch(JSONException ex){return new JSONArray();}
    }
    private void write(String k,JSONArray value){store.edit().putString(k,value.toString()).apply();}
    private void logHandoff(Payment p,String a){
        JSONArray next=new JSONArray(),old=list("history");
        try{next.put(new JSONObject().put("id",UUID.randomUUID().toString()).put("vpa",p.vpa).put("amount",a)
                .put("when",System.currentTimeMillis()).put("status",PENDING));}
        catch(JSONException ex){toast("Couldn't save a local handoff record");return;}
        for(int i=0;i<Math.min(49,old.length());i++)next.put(old.optJSONObject(i));write("history",next);
    }
    private String recentHandoff(String v,String a){
        JSONArray history=list("history");
        long now=System.currentTimeMillis();
        for(int i=0;i<history.length();i++){
            JSONObject j=history.optJSONObject(i);
            if(j!=null&&v.equalsIgnoreCase(j.optString("vpa"))&&a.equals(j.optString("amount"))){
                if(!HandoffRecency.mayStillBeRecent(j.opt("when"),now))return "";
                String status=j.optString("status",PENDING);
                if(SELF_REPORTED.equals(status)||NO_DEBIT.equals(status))return status;
                return PENDING;
            }
        }
        return "";
    }
    private void showHistory(){
        scaffold("history");header("Local history","This is not a bank receipt. Until you check your bank, the outcome is unknown.");
        JSONArray entries=list("history");
        if(entries.length()==0){add(page,label("No dialer handoffs recorded.",16,MUTED,false));return;}
        for(int i=0;i<entries.length();i++){
            JSONObject j=entries.optJSONObject(i);if(j==null)continue;
            final String id=j.optString("id"),status=j.optString("status",PENDING);
            LinearLayout item=card(WHITE,LINE);
            String state=SELF_REPORTED.equals(status)?"USER-REPORTED DEBIT":NO_DEBIT.equals(status)?"USER-REPORTED NO DEBIT":"UNVERIFIED HANDOFF";
            add(item,eyebrow(state,PENDING.equals(status)?WARN:MOSS));space(item,5);
            add(item,label("₹"+j.optString("amount"),22,INK,true));
            add(item,label(j.optString("vpa"),14,MUTED,false));space(item,3);
            long recorded=HandoffRecency.timestamp(j.opt("when"));
            String when=recorded==0?"Time not recorded":DateFormat.getDateTimeInstance(DateFormat.MEDIUM,DateFormat.SHORT).format(new Date(recorded));
            add(item,label(when,12,MUTED,false));space(item,8);
            act(item,"Review status",false,()->statusDialog(id));space(page,9);
        }
        act(page,"Clear local history",false,()->new AlertDialog.Builder(this)
            .setTitle("Delete all local history?").setMessage("This only erases your records in SwadeshPay. It does not change any payment.")
            .setNegativeButton("Cancel",null).setPositiveButton("Delete",(d,w)->{write("history",new JSONArray());showHistory();}).show());
    }
    private void statusDialog(String id){
        String[] choices={"Leave unverified","I checked my bank: debit found","I checked my bank: no debit"};
        new AlertDialog.Builder(this).setTitle("Record what you checked").setItems(choices,(d,w)->{
            if(w==0){saveStatus(id,PENDING);return;}
            new AlertDialog.Builder(this).setTitle(choices[w])
                .setMessage("Check your bank's transaction details, not this log. A debit is not proof the merchant received or matched your order. If the result is unclear, leave it unverified and don't retry yet.")
                .setNegativeButton("Cancel",null).setPositiveButton("Save local note",(x,y)->saveStatus(id,w==1?SELF_REPORTED:NO_DEBIT)).show();
        }).setNegativeButton("Cancel",null).show();
    }
    private void saveStatus(String id,String state){
        JSONArray entries=list("history");
        for(int i=0;i<entries.length();i++){
            JSONObject j=entries.optJSONObject(i);if(j==null||!id.equals(j.optString("id")))continue;
            try{j.put("status",state);}catch(JSONException ignored){return;}write("history",entries);break;
        }
        showHistory();
    }
    private void showHelp(){
        scaffold("help");header("How to use *99#","The helper prepares the details. Your bank and phone service handle everything else.");
        guide("01  Set up before you need it","Use the SIM tied to your bank account. Try *99# in your Phone app and follow the service's setup prompts. For PIN setup or reset, follow only your bank's official instructions.");
        guide("02  Mobile data off, signal on","Switch off Wi-Fi and mobile data, but keep your SIM enabled and airplane mode off for this step. Not every carrier, phone, or plan supports this USSD session.");
        guide("03  Follow the prompts","Choose Send Money, then the option for a UPI ID. Some menus don't support paste. Type the ID if needed, verify the bank-returned name and amount, and enter your PIN only in the official prompt.");
        guide("04  Check before retrying","After a timeout, unclear response or lost signal, stop and check your bank's transaction history or official messages. Don't assume the transfer failed. If your carrier doesn't support *99#, ask your bank about other official ways to pay by phone.");
        guide("05  Limits and privacy","This helper accepts up to ₹5,000 per entry; your bank/service may apply lower limits. The app does not read PINs, SMS, bank logins or account balances. A bank-linked SIM and network service are still needed.");
    }
    private void guide(String title,String copy){
        LinearLayout b=card(WHITE,LINE);add(b,label(title,17,MOSS,true));space(b,5);add(b,label(copy,14,MUTED,false));space(page,9);
    }
    private void hideKeys(){
        View v=getCurrentFocus();
        if(v!=null){InputMethodManager manager=getSystemService(InputMethodManager.class);if(manager!=null)manager.hideSoftInputFromWindow(v.getWindowToken(),0);v.clearFocus();}
    }
    private void info(String headline,String copy){new AlertDialog.Builder(this).setTitle(headline).setMessage(copy).setPositiveButton("OK",null).show();}
    private void toast(String t){Toast.makeText(this,t,Toast.LENGTH_SHORT).show();}
}
