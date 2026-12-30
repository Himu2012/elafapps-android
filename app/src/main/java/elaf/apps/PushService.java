package elaf.apps;

import android.app.*;
import android.content.Intent;
import android.media.*;
import com.google.firebase.messaging.*;

public class PushService extends FirebaseMessagingService {
  @Override public void onMessageReceived(RemoteMessage m) {
    String type = m.getData().get("type"), name = m.getData().get("name");
    NotificationManager nm = getSystemService(NotificationManager.class);
    if ("cancel".equals(type)) { nm.cancel(1); return; }
    boolean call = "call".equals(type);
    String id = call ? "calls" : "messages";
    if (android.os.Build.VERSION.SDK_INT >= 26) {
      NotificationChannel c = new NotificationChannel(id, call ? "Calls" : "Messages", NotificationManager.IMPORTANCE_HIGH);
      if (call) {
        c.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE),
            new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE).build());
        c.setVibrationPattern(new long[]{0, 800, 600, 800});
      }
      nm.createNotificationChannel(c);
    }
    PendingIntent open = PendingIntent.getActivity(this, call ? 1 : 2,
        new Intent(this, MainActivity.class).putExtra("call", call).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    Notification.Builder b = android.os.Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, id) : new Notification.Builder(this);
    b.setSmallIcon(R.drawable.icon).setContentTitle(name).setContentText(call ? "Incoming call" : "New message")
        .setContentIntent(open).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PUBLIC);
    if (call) {
      b.setCategory(Notification.CATEGORY_CALL).setFullScreenIntent(open, true).setOngoing(true);
      if (android.os.Build.VERSION.SDK_INT >= 26) b.setTimeoutAfter(45000);
    }
    Notification n = b.build();
    if (call) n.flags |= Notification.FLAG_INSISTENT;
    nm.notify(call ? 1 : 2, n);
  }
}
