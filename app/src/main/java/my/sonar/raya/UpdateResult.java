package my.sonar.raya;
import android.content.*;
import android.content.pm.PackageInstaller;
public class UpdateResult extends BroadcastReceiver {
 public void onReceive(Context c,Intent intent){
  String action=intent.getAction();
  if(Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)){
   Updates.cleanup(c);Updates.schedule(c);return;
  }
  SharedPreferences p=Updates.prefs(c);
  int sid=p.getInt("sid",-1);
  if(sid<0||!("my.sonar.INSTALL."+sid).equals(action))return;
  int status=intent.getIntExtra(PackageInstaller.EXTRA_STATUS,PackageInstaller.STATUS_FAILURE);
  if(status==PackageInstaller.STATUS_SUCCESS){Updates.cleanup(c);return;}
  if(status==PackageInstaller.STATUS_PENDING_USER_ACTION){
   Intent ask=intent.getParcelableExtra(Intent.EXTRA_INTENT);
   if(ask==null)return;
   ask.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
   Main a=Updates.screen.get();
   if(a!=null&&a.active&&!Updates.busy())try{a.startActivity(ask);return;}catch(RuntimeException ignored){}
   Updates.notice(c,"",true,ask);
  }else{
   p.edit().remove("sid").apply();
   if(status!=PackageInstaller.STATUS_FAILURE_ABORTED)
    Updates.message("Installation failed • "+status,"Pemasangan gagal • "+status);
  }
 }
}
