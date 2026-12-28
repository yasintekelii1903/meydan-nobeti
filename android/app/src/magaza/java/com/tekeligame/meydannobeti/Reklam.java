package com.tekeligame.meydannobeti;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import com.google.android.libraries.ads.mobile.sdk.MobileAds;
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback;
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest;
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError;
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError;
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig;
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAd;
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAdEventCallback;
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAd;
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAdEventCallback;
import com.google.android.ump.ConsentInformation;
import com.google.android.ump.ConsentRequestParameters;
import com.google.android.ump.UserMessagingPlatform;

/**
 * Play sürümünün reklamları. Oyun ne zaman reklam isteneceğine kendisi karar verir (AndroidReklam),
 * sonuç window.__reklam(1 gösterildi/ödül, 0 yarıda kaldı, -1 reklam yok) ile döner.
 * Bütün durum ana iş parçacığında tutulur; kütüphanenin geri çağrıları oraya aktarılır.
 */
final class Reklam {
    private static final String ETIKET = "OyunReklam";
    private static final long OMUR = 55 * 60 * 1000L;   // yüklenen reklam 1 saat sonra geçersiz olur
    private static final long BEKLE = 12 * 1000L;       // ödüllü reklam için en uzun bekleme

    private final Activity a;
    private final WebView web;
    private final Handler ana = new Handler(Looper.getMainLooper());
    private final ConsentInformation izin;
    private boolean izinSoruluyor, basladi, hazir, gYukleniyor, oYukleniyor, gIstendi, oIstendi, oBekliyor, kazandi;
    private InterstitialAd gecis;
    private RewardedAd odul;
    private long gZaman, oZaman;
    private volatile boolean gecisHazir, tercihVar;
    private final Runnable sureBitti = () -> { if (oBekliyor) { oBekliyor = false; sonuc(-1); } };

    static void kur(Activity a, WebView w) {
        Reklam r = new Reklam(a, w);
        w.addJavascriptInterface(r.new Kopru(), "AndroidReklam");
        r.izinAl();
    }

    private Reklam(Activity a, WebView w) {
        this.a = a;
        web = w;
        izin = UserMessagingPlatform.getConsentInformation(a);
    }

    private class Kopru {
        @JavascriptInterface public void hazirla(String t) { ana.post(() -> hazirlaIc("odul".equals(t))); }
        @JavascriptInterface public boolean gecis() {
            if (!gecisHazir) return false;
            gecisHazir = false;
            ana.post(Reklam.this::gecisGoster);
            return true;
        }
        @JavascriptInterface public void odul() { ana.post(Reklam.this::odulIste); }
        @JavascriptInterface public boolean tercihVar() { return tercihVar; }
        @JavascriptInterface public void tercih() {
            ana.post(() -> { if (acik()) UserMessagingPlatform.showPrivacyOptionsForm(a, h -> { }); });
        }
    }

    private boolean acik() { return !a.isFinishing() && !a.isDestroyed(); }

    private void sonuc(int s) {
        if (acik()) web.evaluateJavascript("window.__reklam&&window.__reklam(" + s + ")", null);
    }

    // --- Gereken ülkelerde önce izin sorulur; izin durumu belli olmadan reklam istenmez
    private void izinAl() {
        if (izinSoruluyor || basladi) return;
        izinSoruluyor = true;
        izin.requestConsentInfoUpdate(a, new ConsentRequestParameters.Builder().build(), () -> {
            if (!acik()) return;
            UserMessagingPlatform.loadAndShowConsentFormIfRequired(a, h -> {
                if (h != null) Log.w(ETIKET, "izin formu: " + h.getMessage());
                izinBitti();
            });
        }, h -> { Log.w(ETIKET, "izin: " + h.getMessage()); izinBitti(); });
        baslat(); // önceki açılışta alınmış izin varsa bekleme
    }

    private void izinBitti() {
        izinSoruluyor = false;
        tercihVar = izin.getPrivacyOptionsRequirementStatus()
                == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED;
        baslat();
    }

    private void baslat() {
        if (basladi || !izin.canRequestAds()) return;
        basladi = true;
        new Thread(() -> {
            MobileAds.initialize(a.getApplicationContext(),
                    new InitializationConfig.Builder(BuildConfig.ADMOB_UYG).build(), d -> { });
            ana.post(() -> {
                hazir = true;
                if (gIstendi) gecisYukle();
                if (oIstendi || oBekliyor) odulYukle();
            });
        }).start();
    }

    private void hazirlaIc(boolean o) {
        if (o) oIstendi = true; else gIstendi = true;
        if (!basladi) izinAl();
        if (hazir) { if (o) odulYukle(); else gecisYukle(); }
    }

    private static boolean taze(long z) { return SystemClock.elapsedRealtime() - z < OMUR; }

    // --- Geçiş reklamı
    private void gecisYukle() {
        if (gYukleniyor || (gecis != null && taze(gZaman))) { gecisHazir = gecis != null; return; }
        gecis = null; gecisHazir = false; gYukleniyor = true;
        InterstitialAd.load(new AdRequest.Builder(BuildConfig.ADMOB_GECIS).build(), new AdLoadCallback<InterstitialAd>() {
            @Override public void onAdLoaded(InterstitialAd r) {
                ana.post(() -> { gYukleniyor = false; gecis = r; gZaman = SystemClock.elapsedRealtime(); gecisHazir = true; });
            }
            @Override public void onAdFailedToLoad(LoadAdError h) {
                Log.w(ETIKET, "geçiş yüklenmedi: " + h.getMessage());
                ana.post(() -> gYukleniyor = false);
            }
        });
    }

    private void gecisGoster() {
        InterstitialAd r = gecis;
        gecis = null;
        if (r == null || !taze(gZaman) || !acik()) { sonuc(0); return; }
        r.setAdEventCallback(new InterstitialAdEventCallback() {
            @Override public void onAdDismissedFullScreenContent() { ana.post(() -> { gIstendi = false; sonuc(1); }); }
            @Override public void onAdFailedToShowFullScreenContent(FullScreenContentError h) {
                Log.w(ETIKET, "geçiş gösterilmedi: " + h.getMessage());
                ana.post(() -> sonuc(0));
            }
        });
        r.show(a);
    }

    // --- Ödüllü reklam
    private void odulYukle() {
        if (oYukleniyor) return;
        if (odul != null && taze(oZaman)) { if (oBekliyor) odulGoster(); return; }
        odul = null; oYukleniyor = true;
        RewardedAd.load(new AdRequest.Builder(BuildConfig.ADMOB_ODUL).build(), new AdLoadCallback<RewardedAd>() {
            @Override public void onAdLoaded(RewardedAd r) {
                ana.post(() -> {
                    oYukleniyor = false; odul = r; oZaman = SystemClock.elapsedRealtime();
                    if (oBekliyor) odulGoster();
                });
            }
            @Override public void onAdFailedToLoad(LoadAdError h) {
                Log.w(ETIKET, "ödül yüklenmedi: " + h.getMessage());
                ana.post(() -> { oYukleniyor = false; ana.removeCallbacks(sureBitti); sureBitti.run(); });
            }
        });
    }

    private void odulIste() {
        if (oBekliyor) return;
        oBekliyor = true;
        ana.postDelayed(sureBitti, BEKLE);
        hazirlaIc(true);
    }

    private void odulGoster() {
        ana.removeCallbacks(sureBitti);
        oBekliyor = false;
        // Oyuncu beklerken uygulamadan çıktıysa reklam açma
        if (!acik() || !a.hasWindowFocus()) { sonuc(-1); return; }
        RewardedAd r = odul;
        odul = null; kazandi = false;
        r.setAdEventCallback(new RewardedAdEventCallback() {
            @Override public void onAdDismissedFullScreenContent() {
                ana.post(() -> { sonuc(kazandi ? 1 : 0); odulYukle(); });
            }
            @Override public void onAdFailedToShowFullScreenContent(FullScreenContentError h) {
                Log.w(ETIKET, "ödül gösterilmedi: " + h.getMessage());
                ana.post(() -> sonuc(-1));
            }
        });
        r.show(a, x -> ana.post(() -> kazandi = true));
    }
}
