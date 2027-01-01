package elaf.apps;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.*;
import android.widget.Toast;
import com.google.android.gms.auth.api.signin.*;
import org.json.JSONObject;

public class MainActivity extends Activity {
  static final String HOST = "tolkzora.blogspot.com";
  WebView web;
  GoogleSignInClient google;
  ValueCallback<Uri[]> filePick;
  volatile String fcm = "";

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    overLock(getIntent());
    com.google.firebase.messaging.FirebaseMessaging.getInstance().getToken().addOnSuccessListener(t -> fcm = t);
    if (android.os.Build.VERSION.SDK_INT >= 34 && !getSystemService(android.app.NotificationManager.class).canUseFullScreenIntent())
      startActivity(new Intent("android.settings.MANAGE_APP_USE_FULL_SCREEN_INTENT", Uri.parse("package:" + getPackageName())));
    google = GoogleSignIn.getClient(this, new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
        .requestIdToken(getString(R.string.default_web_client_id)).requestEmail().build());
    if (!getSystemService(android.os.PowerManager.class).isIgnoringBatteryOptimizations(getPackageName()))
      try { startActivity(new Intent("android.settings.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS", Uri.parse("package:" + getPackageName()))); } catch (Exception e) {}
    web = new WebView(this);
    setContentView(web);
    WebSettings s = web.getSettings();
    s.setJavaScriptEnabled(true);
    s.setDomStorageEnabled(true);
    s.setMediaPlaybackRequiresUserGesture(false);
    web.addJavascriptInterface(this, "ElafNative");
    web.setWebViewClient(new WebViewClient() {
      @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
        if (HOST.equals(r.getUrl().getHost())) return false;
        startActivity(new Intent(Intent.ACTION_VIEW, r.getUrl()));
        return true;
      }
    });
    web.setWebChromeClient(new WebChromeClient() {
      @Override public void onPermissionRequest(PermissionRequest r) {
        if (HOST.equals(r.getOrigin().getHost())) r.grant(r.getResources()); else r.deny();
      }
      @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
        if (filePick != null) filePick.onReceiveValue(null);
        filePick = cb;
        startActivityForResult(p.createIntent(), 2);
        return true;
      }
    });
    requestPermissions(new String[]{Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO, "android.permission.POST_NOTIFICATIONS"}, 3);
    web.loadUrl("https://" + HOST + "/?m=1");
  }

  @JavascriptInterface public void update() { runOnUiThread(this::downloadUpdate); }
  void downloadUpdate() {
    if (android.os.Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
      Toast.makeText(this, "Allow installing, then tap Update again", Toast.LENGTH_LONG).show();
      startActivity(new Intent("android.settings.MANAGE_UNKNOWN_APP_SOURCES", Uri.parse("package:" + getPackageName())));
      return;
    }
    final android.app.DownloadManager dm = getSystemService(android.app.DownloadManager.class);
    android.app.DownloadManager.Request q = new android.app.DownloadManager.Request(
        Uri.parse("https://github.com/Himu2012/tolkzora-download/releases/latest/download/tolkzora.apk"));
    q.setTitle("TolkZora update");
    q.setMimeType("application/vnd.android.package-archive");
    q.setNotificationVisibility(android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
    q.setDestinationInExternalFilesDir(this, android.os.Environment.DIRECTORY_DOWNLOADS, "tolkzora.apk");
    final long id = dm.enqueue(q);
    Toast.makeText(this, "Downloading update...", Toast.LENGTH_LONG).show();
    android.content.BroadcastReceiver done = new android.content.BroadcastReceiver() {
      @Override public void onReceive(android.content.Context c, Intent i) {
        if (i.getLongExtra(android.app.DownloadManager.EXTRA_DOWNLOAD_ID, -1) != id) return;
        unregisterReceiver(this);
        Uri apk = dm.getUriForDownloadedFile(id);
        if (apk == null) { Toast.makeText(MainActivity.this, "Download failed", Toast.LENGTH_LONG).show(); return; }
        startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(apk, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK));
      }
    };
    android.content.IntentFilter f = new android.content.IntentFilter(android.app.DownloadManager.ACTION_DOWNLOAD_COMPLETE);
    if (android.os.Build.VERSION.SDK_INT >= 33) registerReceiver(done, f, android.content.Context.RECEIVER_EXPORTED);
    else registerReceiver(done, f);
  }
  @JavascriptInterface public int version() {
    try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionCode; } catch (Exception e) { return 0; }
  }
  @JavascriptInterface public String fcmToken() { return fcm; }
  void overLock(Intent i) {
    boolean call = i.getBooleanExtra("call", false);
    if (android.os.Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(call); setTurnScreenOn(call); }
  }
  @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); overLock(i); }
  @Override public void onUserInteraction() { getSystemService(android.app.NotificationManager.class).cancel(1); }
  @Override protected void onStop() { super.onStop(); if (android.os.Build.VERSION.SDK_INT >= 27) setShowWhenLocked(false); }
  @JavascriptInterface public void signIn() { startActivityForResult(google.getSignInIntent(), 1); }
  @JavascriptInterface public void signOut() { google.signOut(); }

  @Override protected void onActivityResult(int code, int result, Intent data) {
    if (code == 1) {
      try {
        String token = GoogleSignIn.getSignedInAccountFromIntent(data)
            .getResult(com.google.android.gms.common.api.ApiException.class).getIdToken();
        web.evaluateJavascript("window.elafToken(" + JSONObject.quote(token) + ")", null);
      } catch (Exception e) {
        Toast.makeText(this, "Login: " + e.getMessage(), Toast.LENGTH_LONG).show();
      }
    } else if (code == 2 && filePick != null) {
      filePick.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(result, data));
      filePick = null;
    }
  }
}
