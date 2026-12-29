package com.tekeligame.meydannobeti;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.window.OnBackInvokedDispatcher;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialException;
import androidx.webkit.WebViewAssetLoader;
import androidx.webkit.WebViewClientCompat;
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import org.json.JSONObject;

/** Oyunu paketin içindeki dosyalardan açar. */
public class MainActivity extends Activity {
    private static final String ADRES = "https://appassets.androidplatform.net/assets/index.html";
    // Herkese açık istemci kimliği (gizli anahtar değildir)
    private static final String GOOGLE_KIMLIK =
            "372397866165-s4ebuej2cavch38od817jiufpijvhqlm.apps.googleusercontent.com";
    private WebView web;
    private int ust, sag, alt, sol;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (BuildConfig.DEBUG) WebView.setWebContentsDebuggingEnabled(true); // yalnızca otomatik deneme için
        web = new WebView(this);
        web.setBackgroundColor(Color.rgb(12, 12, 14));
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        web.setLongClickable(false);
        web.setHapticFeedbackEnabled(false);
        setContentView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setTextZoom(100);

        final WebViewAssetLoader yukleyici = new WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this)).build();
        web.setWebViewClient(new WebViewClientCompat() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                return yukleyici.shouldInterceptRequest(r.getUrl());
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                if (WebViewAssetLoader.DEFAULT_DOMAIN.equals(u.getHost())) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception ignored) { }
                return true;
            }

            @Override
            public void onPageFinished(WebView v, String url) { paylariYaz(); }

            @Override
            public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) {
                recreate(); // Bellek azalınca sayfa kapanırsa oyun çökmesin, yeniden açılsın
                return true;
            }
        });

        web.setOnApplyWindowInsetsListener((v, i) -> {
            int klavye = 0;
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets c = i.getInsets(WindowInsets.Type.displayCutout());
                ust = c.top; sag = c.right; alt = c.bottom; sol = c.left;
                klavye = i.getInsets(WindowInsets.Type.ime()).bottom;
            } else if (Build.VERSION.SDK_INT >= 28 && i.getDisplayCutout() != null) {
                ust = i.getDisplayCutout().getSafeInsetTop();
                alt = i.getDisplayCutout().getSafeInsetBottom();
                sag = i.getDisplayCutout().getSafeInsetRight();
                sol = i.getDisplayCutout().getSafeInsetLeft();
            }
            ((android.widget.FrameLayout.LayoutParams) v.getLayoutParams()).bottomMargin = klavye;
            v.requestLayout();
            paylariYaz();
            return i;
        });

        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::geri);
        }
        web.addJavascriptInterface(new Giris(), "AndroidGiris");
        web.addJavascriptInterface(new Cikis(), "AndroidCikis");
        web.addJavascriptInterface(new Paylas(this), "AndroidPaylas");
        Reklam.kur(this, web);
        web.loadUrl(ADRES);
    }

    /** Durdurma menüsündeki "Oyundan çık" düğmesi. Oyun arka planda kalır, geri gelince kaldığı yerden sürer. */
    private class Cikis {
        @JavascriptInterface
        public void cik() { runOnUiThread(() -> moveTaskToBack(true)); }
    }

    /** Oyundaki "Google ile giriş yap" düğmesi telefonun hesap seçme ekranını açar. */
    private class Giris {
        @JavascriptInterface
        public void giris() { runOnUiThread(MainActivity.this::googleGiris); }
    }

    private void googleGiris() {
        try {
            GetCredentialRequest istek = new GetCredentialRequest.Builder()
                    .addCredentialOption(new GetSignInWithGoogleOption.Builder(GOOGLE_KIMLIK).build()).build();
            CredentialManager.create(this).getCredentialAsync(this, istek, null, this::runOnUiThread,
                    new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                        @Override
                        public void onResult(GetCredentialResponse r) {
                            try {
                                Credential c = r.getCredential();
                                if (!(c instanceof CustomCredential)) throw new Exception("type");
                                girisSonucu(GoogleIdTokenCredential.createFrom(c.getData()).getIdToken(), "");
                            } catch (Exception e) { girisSonucu("", "token: " + e.getMessage()); }
                        }

                        @Override
                        public void onError(GetCredentialException e) {
                            girisSonucu("", e.getClass().getSimpleName() + " " + e.getMessage());
                        }
                    });
        } catch (Exception e) { girisSonucu("", e.toString()); }
    }

    private void girisSonucu(String jeton, String hata) {
        web.evaluateJavascript("window.__giris&&window.__giris(" + JSONObject.quote(jeton) + ","
                + JSONObject.quote(hata) + ")", null);
    }

    /** Çentik payını sayfaya bildirir (eski WebView sürümleri bunu kendisi vermiyor). */
    private void paylariYaz() {
        float d = getResources().getDisplayMetrics().density;
        web.evaluateJavascript("(function(){var e=document.documentElement;if(!e)return;var s=e.style;s.setProperty('--g-top','"
                + Math.round(ust / d) + "px');s.setProperty('--g-right','" + Math.round(sag / d)
                + "px');s.setProperty('--g-bottom','" + Math.round(alt / d)
                + "px');s.setProperty('--g-left','" + Math.round(sol / d) + "px');window.dispatchEvent(new Event('resize'))})()", null);
    }

    private void geri() {
        web.evaluateJavascript("window.__back?window.__back():'exit'", r -> {
            if (r == null || r.contains("exit") || r.equals("null")) moveTaskToBack(true);
        });
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() { geri(); }

    private void tamEkran() {
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            WindowInsetsController c = getWindow().getInsetsController();
            if (c != null) {
                c.hide(WindowInsets.Type.systemBars());
                c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        } else {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }
    }

    @Override
    public void onWindowFocusChanged(boolean odak) {
        super.onWindowFocusChanged(odak);
        if (odak) tamEkran();
    }

    @Override
    protected void onPause() { web.onPause(); super.onPause(); }

    @Override
    protected void onResume() { super.onResume(); web.onResume(); }

    @Override
    protected void onDestroy() { web.destroy(); super.onDestroy(); }
}
