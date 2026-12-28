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
  static final String HOST = "elafapps.blogspot.com";
  WebView web;
  GoogleSignInClient google;
  ValueCallback<Uri[]> filePick;

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    google = GoogleSignIn.getClient(this, new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
        .requestIdToken(getString(R.string.default_web_client_id)).requestEmail().build());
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
    requestPermissions(new String[]{Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO}, 3);
    web.loadUrl("https://" + HOST + "/?m=1");
  }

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
