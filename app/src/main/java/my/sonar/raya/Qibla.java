package my.sonar.raya;
import android.app.*;
import android.os.*;
import android.graphics.*;
import android.hardware.*;
import android.location.*;
import android.view.*;
import android.widget.*;
import java.util.Locale;

public final class Qibla extends Activity implements LocationListener,SensorEventListener {
 final Handler handler=new Handler(Looper.getMainLooper());
 SensorManager sensors;
 LocationManager locations;
 TextView target,hint,source;
 Dial dial;
 double bearing=Double.NaN,heading=Double.NaN,declination;
 boolean active,manual,available;
 Location best;
 final float[] matrix=new float[9],screen=new float[9],angles=new float[3];
 float[] gravity,field;
 final PrayerMath.Alignment alignment=new PrayerMath.Alignment();
 Vibrator motor;
 boolean buzz;
 void vibrationControl(LinearLayout box){
  try{
   if(Build.VERSION.SDK_INT>=31){
    VibratorManager manager=getSystemService(VibratorManager.class);
    motor=manager==null?null:manager.getDefaultVibrator();
   }
   if(motor==null)motor=(Vibrator)getSystemService(VIBRATOR_SERVICE);
   if(motor==null||!motor.hasVibrator()){motor=null;return;}
  }catch(RuntimeException unavailable){motor=null;return;}
  android.content.SharedPreferences prefs=getSharedPreferences("qibla",0);
  buzz=prefs.getBoolean("vibrate",true);
  Switch toggle=new Switch(this);
  toggle.setText(t("Vibrate when aligned","Getar apabila sejajar"));
  toggle.setTextColor(Color.WHITE);toggle.setMinHeight(dp(48));toggle.setChecked(buzz);
  toggle.setOnCheckedChangeListener((v,on)->{
   buzz=on;alignment.reset();prefs.edit().putBoolean("vibrate",on).apply();
  });
  box.addView(toggle,-1,-2);
 }
 final PrayerMath.Stability check=new PrayerMath.Stability();
 long checkUntil;
 TextView sensorStatus;
 void calibration(){
  if(!available){toast(t("No compass sensor","Tiada sensor kompas"));return;}
  new AlertDialog.Builder(this).setTitle(t("Calibrate compass","Kalibrasi kompas"))
    .setMessage(t("Remove magnetic cases. Move away from speakers and metal. Slowly trace a figure eight with the phone several times, turning your wrist. Then tap Check and hold the phone flat and still for two seconds. Android handles sensor calibration. Compare with a verified Qibla marker.",
    "Tanggalkan sarung magnet. Jauhi pembesar suara dan logam. Gerakkan telefon perlahan membentuk angka 8 beberapa kali sambil memusing pergelangan tangan. Tekan Semak dan pegang telefon mendatar tanpa bergerak selama dua saat. Android mengendalikan kalibrasi sensor. Bandingkan dengan tanda kiblat yang disahkan."))
    .setNegativeButton(android.R.string.cancel,null)
    .setPositiveButton(t("Check","Semak"),(d,n)->{
      check.reset();alignment.reset();heading=Double.NaN;
      checkUntil=SystemClock.elapsedRealtime()+15000;
      sensorStatus.setText(t("Checking • hold flat and still","Menyemak • pegang mendatar dan stabil"));
      handler.removeCallbacks(timeout);handler.postDelayed(timeout,15000);
      refresh();
    }).show();
 }
 final Runnable timeout=()->{
  if(checkUntil==0)return;
  checkUntil=0;check.reset();
  sensorStatus.setText(t("Unstable or weak sensor • try again","Bacaan tidak stabil atau lemah • cuba lagi"));
  refresh();
 };
 void toast(String message){Toast.makeText(this,message,Toast.LENGTH_SHORT).show();}
 void pulse(boolean test){
  if(!active||(!buzz&&!test)||motor==null||!hasWindowFocus())return;
  try{
   long[] rhythm={0,200,120,200};
   if(Build.VERSION.SDK_INT>=26){
    VibrationEffect effect=motor.hasAmplitudeControl()
     ?VibrationEffect.createWaveform(rhythm,new int[]{0,255,0,255},-1)
     :VibrationEffect.createWaveform(rhythm,-1);
    if(Build.VERSION.SDK_INT>=33){
     motor.vibrate(effect,VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH));
    }else{
     android.media.AudioAttributes attrs=new android.media.AudioAttributes.Builder()
      .setUsage(android.media.AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
      .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
     motor.vibrate(effect,attrs);
    }
   }else motor.vibrate(rhythm,-1);
   if(test)toast(t("Two pulses requested. If absent, check system haptics.","Dua getaran diminta. Jika tiada, semak tetapan getaran sistem."));
  }catch(RuntimeException failure){
   if(!dial.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS))
    toast(t("Check system vibration settings","Semak tetapan getaran sistem"));
  }
 }
 int quality=-1;
 long last;
 String t(String en,String bm){return Library.ms?bm:en;}
 int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
 TextView label(LinearLayout box,int size,int color){
  TextView v=new TextView(this);v.setGravity(17);v.setTextSize(size);v.setTextColor(color);
  v.setPadding(0,dp(6),0,dp(6));box.addView(v,-1,-2);return v;
 }
 void button(LinearLayout box,String name,Runnable action){
  Button b=new Button(this);b.setText(name);b.setAllCaps(false);b.setOnClickListener(v->action.run());
  box.addView(b,new LinearLayout.LayoutParams(0,-2,1));
 }
 protected void onCreate(Bundle state){
  super.onCreate(state);Library.initLang(this);
  sensors=(SensorManager)getSystemService(SENSOR_SERVICE);
  locations=(LocationManager)getSystemService(LOCATION_SERVICE);
  ScrollView scroll=new ScrollView(this);scroll.setFitsSystemWindows(true);
  LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.setGravity(17);
  box.setPadding(dp(18),dp(16),dp(18),dp(24));scroll.addView(box);
  LinearLayout row=new LinearLayout(this);box.addView(row,-1,-2);
  button(row,t("Back","Kembali"),this::finish);
  button(row,t("Locate","Kesan"),()->{manual=false;if(!allowed())permission();else locate();});
  button(row,t("Manual","Manual"),this::coordinates);
  label(box,21,-1).setText(t("Qibla compass","Kompas kiblat"));
  target=label(box,19,0xff86f1d4);
  dial=new Dial();box.addView(dial,-1,dp(264));
  hint=label(box,17,-1);source=label(box,14,0xffb2bfcc);
  vibrationControl(box);
  LinearLayout actions=new LinearLayout(this);box.addView(actions,-1,-2);
  button(actions,t("Calibrate","Kalibrasi"),this::calibration);
  if(motor!=null)button(actions,t("Test vibration","Uji getaran"),()->pulse(true));
  sensorStatus=label(box,14,0xff86f1d4);
  label(box,14,0xffb2bfcc).setText(t("Lay the phone flat, away from metal and magnets. Rotate the phone until the arrow points up. Check against a verified local direction.","Letak telefon mendatar, jauh daripada logam dan magnet. Pusing telefon sehingga anak panah menghala ke atas. Semak dengan tanda kiblat yang disahkan."));
  setContentView(scroll);
  if(state!=null&&state.containsKey("lat"))use(state.getDouble("lat"),state.getDouble("lon"),0,true);
  if(!manual&&!allowed())permission();
 }
 boolean allowed(){return Build.VERSION.SDK_INT<23||checkSelfPermission(Prayer.COARSE)==0||checkSelfPermission(Prayer.FINE)==0;}
 void permission(){if(Build.VERSION.SDK_INT>=23)requestPermissions(new String[]{Prayer.COARSE,Prayer.FINE},82);}
 protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);if(manual){b.putDouble("lat",lat);b.putDouble("lon",lon);}}
 protected void onResume(){
  super.onResume();active=true;quality=-1;gravity=field=null;last=0;
  available=listen(Sensor.TYPE_ROTATION_VECTOR);
  if(!available)available=listen(Sensor.TYPE_ACCELEROMETER)&&listen(Sensor.TYPE_MAGNETIC_FIELD);
  if(!manual)locate();else refresh();
  handler.post(watch);
 }
 boolean listen(int id){
  if(sensors==null)return false;
  Sensor s=sensors.getDefaultSensor(id);
  return s!=null&&sensors.registerListener(this,s,SensorManager.SENSOR_DELAY_UI);
 }
 protected void onPause(){
  active=false;checkUntil=0;check.reset();sensorStatus.setText("");alignment.reset();handler.removeCallbacksAndMessages(null);unregister();
  if(sensors!=null)sensors.unregisterListener(this);
  heading=Double.NaN;super.onPause();
 }
 void unregister(){try{if(locations!=null)locations.removeUpdates(this);}catch(Exception ignored){}}
 final Runnable watch=new Runnable(){public void run(){
  if(!active)return;
  if(SystemClock.elapsedRealtime()-last>4000){alignment.interrupt();heading=Double.NaN;refresh();}
  if(!manual&&best!=null&&!fresh(best))locate();
  handler.postDelayed(this,2000);
 }};
 boolean fresh(Location l){
  if(l==null||!l.hasAccuracy()||l.getAccuracy()>5000)return false;
  long age=SystemClock.elapsedRealtimeNanos()-l.getElapsedRealtimeNanos();
  return age>=0&&age<180000000000L;
 }
 void locate(){
  alignment.reset();unregister();best=null;bearing=heading=Double.NaN;refresh();
  source.setText(t("Use Manual or enable location.","Pilih Manual atau aktifkan lokasi."));
  if(!allowed()||locations==null)return;
  for(String p:new String[]{"gps","network","passive"})try{
   if(!locations.isProviderEnabled(p))continue;
   if(!p.equals("passive"))locations.requestLocationUpdates(p,15000,10,this,Looper.getMainLooper());
   Location l=locations.getLastKnownLocation(p);if(fresh(l))onLocationChanged(l);
  }catch(Exception ignored){}
 }
 public void onLocationChanged(Location l){
  if(!active||manual||!fresh(l))return;
  if(fresh(best)&&best.getAccuracy()<l.getAccuracy()&&l.getElapsedRealtimeNanos()-best.getElapsedRealtimeNanos()<30000000000L)return;
  best=l;use(l.getLatitude(),l.getLongitude(),l.getAccuracy(),false);
 }
 public void onProviderEnabled(String p){}
 public void onProviderDisabled(String p){}
 public void onStatusChanged(String p,int s,Bundle b){}
 double lat,lon;
 void use(double a,double b,float accuracy,boolean entered){
  if(entered){alignment.reset();heading=Double.NaN;}manual=entered;lat=a;lon=b;
  if(entered){unregister();best=null;}
  bearing=PrayerMath.bearing(a,b);
  declination=new GeomagneticField((float)a,(float)b,0,System.currentTimeMillis()).getDeclination();
  if(Math.hypot(a-21.4225,(b-39.8262)*0.93)*110000<Math.max(accuracy,10))bearing=Double.NaN;
  source.setText(entered?t("Manual coordinates","Koordinat manual"):String.format(Locale.US,t("Location ±%.0f m","Lokasi ±%.0f m"),accuracy));
  refresh();
 }
 void coordinates(){
  EditText input=new EditText(this);input.setSingleLine(true);input.setHint("6.4414, 100.1986");
  AlertDialog d=new AlertDialog.Builder(this).setTitle(t("Latitude, longitude","Latitud, longitud")).setView(input)
    .setNegativeButton(android.R.string.cancel,null).setPositiveButton("OK",null).show();
  d.getButton(-1).setOnClickListener(v->{
   try{
    String[] pair=input.getText().toString().split(",",-1);
    if(pair.length!=2)throw new IllegalArgumentException();
    double a=Double.parseDouble(pair[0]),b=Double.parseDouble(pair[1]);
    if(Double.isNaN(PrayerMath.bearing(a,b)))throw new IllegalArgumentException();
    use(a,b,0,true);d.dismiss();
   }catch(Exception e){input.setError(t("Check coordinates","Semak koordinat"));}
  });
 }
 public void onAccuracyChanged(Sensor s,int q){if(s.getType()!=Sensor.TYPE_ACCELEROMETER){quality=q;if(q<2){check.reset();sensorStatus.setText("");alignment.interrupt();heading=Double.NaN;if(active)refresh();}}}
 public void onSensorChanged(SensorEvent e){
  if(!active)return;
  int type=e.sensor.getType();
  if(type!=Sensor.TYPE_ACCELEROMETER)quality=e.accuracy;
  if(type==Sensor.TYPE_ROTATION_VECTOR)SensorManager.getRotationMatrixFromVector(matrix,e.values);
  else{
   if(type==Sensor.TYPE_ACCELEROMETER)gravity=e.values.clone();else field=e.values.clone();
   if(gravity==null||field==null||!SensorManager.getRotationMatrix(matrix,null,gravity,field))return;
  }
  int r=getWindowManager().getDefaultDisplay().getRotation();
  int x=r==1?2:r==2?129:r==3?130:1,y=r==1?129:r==2?130:r==3?1:2;
  if(!SensorManager.remapCoordinateSystem(matrix,x,y,screen)){alignment.interrupt();return;}
  SensorManager.getOrientation(screen,angles);
  last=SystemClock.elapsedRealtime();
  double value=PrayerMath.norm(Math.toDegrees(angles[0])+declination);
  if(quality<2||screen[8]<0.85)heading=Double.NaN;
  else heading=Double.isNaN(heading)?value:PrayerMath.norm(heading+0.25*PrayerMath.delta(value,heading));
  boolean usable=available&&hasWindowFocus()&&(manual||fresh(best))&&quality>=2&&screen[8]>=0.85;
  if(checkUntil>0){
   if(last>=checkUntil){timeout.run();return;}
   if(check.sample(value,quality,hasWindowFocus()&&screen[8]>=0.96,last)){
    checkUntil=0;handler.removeCallbacks(timeout);alignment.reset();
    sensorStatus.setText(quality>=3?t("Stable • high sensor quality","Stabil • kualiti sensor tinggi"):t("Stable • medium sensor quality","Stabil • kualiti sensor sederhana"));
   }
  }
  if(alignment.sample(bearing,heading,value,usable&&checkUntil==0,last))pulse(false);
  refresh();
 }
 void refresh(){
  boolean ready=!Double.isNaN(bearing);
  String title=ready?String.format(Locale.US,t("%.1f° from true north","%.1f° dari utara benar"),bearing):t("Location needed","Lokasi diperlukan");
  if(!title.contentEquals(target.getText()))target.setText(title);
  String msg;
  if(checkUntil>0)msg=t("Hold flat for 2 seconds","Pegang mendatar selama 2 saat");
  else if(!ready)msg=t("Check your coordinates","Semak koordinat anda");
  else if(!available)msg=t("No compass sensor. Use the bearing above.","Tiada sensor kompas. Gunakan bacaan di atas.");
  else if(Double.isNaN(heading))msg=quality<2?t("Calibrate with a figure eight","Gerakkan telefon membentuk angka 8"):t("Hold flat and wait for sensor","Pegang mendatar dan tunggu bacaan");
  else{
   double turn=PrayerMath.delta(bearing,heading);
   msg=alignment.confirmed?t("Aligned • estimate","Sejajar • anggaran"):
       Math.abs(turn)<=PrayerMath.Alignment.WINDOW?t("Hold steady…","Pegang seketika…"):String.format(Locale.US,turn>0?t("Turn right %.0f°","Pusing kanan %.0f°"):t("Turn left %.0f°","Pusing kiri %.0f°"),Math.abs(turn));
  }
  if(!msg.contentEquals(hint.getText())){
   hint.setTextColor(alignment.confirmed?0xff86f1d4:Color.WHITE);hint.setText(msg);
  }
  dial.invalidate();
 }
 final class Dial extends View {
  final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
  final Path arrow=new Path();
  Dial(){super(Qibla.this);arrow.moveTo(0,-77);arrow.lineTo(15,20);arrow.lineTo(0,10);arrow.lineTo(-15,20);arrow.close();}
  protected void onDraw(Canvas c){
   c.translate(getWidth()/2f,getHeight()/2f);float s=Math.min(getWidth(),getHeight())/220f;c.scale(s,s);
   p.setColor(0xff133138);c.drawCircle(0,0,98,p);
   boolean valid=!Double.isNaN(heading)&&!Double.isNaN(bearing);
   if(!valid){p.setColor(0xff9abbbb);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(24);c.drawText("—",0,8,p);return;}
   if(alignment.confirmed){
    p.setStyle(Paint.Style.STROKE);p.setColor(0xff86f1d4);p.setStrokeWidth(3);c.drawCircle(0,0,99,p);p.setStyle(Paint.Style.FILL);
   }
   c.save();c.rotate((float)-heading);
   for(int i=0;i<72;i++){p.setColor(i%9==0?-1:0xff61858a);p.setStrokeWidth(i%9==0?2:1);c.drawLine(0,-96,0,i%9==0?-86:-91,p);c.rotate(5);}
   p.setColor(-1);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(11);c.drawText("N",0,-75,p);c.restore();
   p.setColor(0xffffa882);p.setStrokeWidth(3);c.drawLine(0,-108,0,-99,p);
   c.rotate((float)PrayerMath.delta(bearing,heading));p.setColor(0xff87f6d8);c.drawPath(arrow,p);
  }
 }
}
