package com.tekeligame.meydannobeti;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import java.io.OutputStream;

/** Oyundaki paylaş, kopyala, yapıştır ve fotoğraf kaydet düğmeleri. */
final class Paylas {
    private final Activity a;

    Paylas(Activity a) { this.a = a; }

    @JavascriptInterface
    public void paylas(String m) {
        a.runOnUiThread(() -> {
            try {
                a.startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, m), null));
            } catch (Exception ignored) { }
        });
    }

    private ClipboardManager pano() { return (ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE); }

    @JavascriptInterface
    public void kopyala(String m) { pano().setPrimaryClip(ClipData.newPlainText("", m)); }

    @JavascriptInterface
    public String yapistir() {
        try {
            ClipData c = pano().getPrimaryClip();
            return c == null || c.getItemCount() == 0 ? "" : String.valueOf(c.getItemAt(0).coerceToText(a));
        } catch (Exception e) { return ""; }
    }

    /** Fotoğrafı galeriye kaydeder (izin gerektirmeyen yol Android 10 ve üstünde var). */
    @JavascriptInterface
    public boolean kaydet(String veri, String ad) {
        if (Build.VERSION.SDK_INT < 29) return false;
        ContentResolver r = a.getContentResolver();
        Uri u = null;
        try {
            ContentValues v = new ContentValues();
            v.put(MediaStore.Images.Media.DISPLAY_NAME, ad);
            v.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
            v.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Meydan Nöbeti");
            u = r.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
            if (u == null) return false;
            try (OutputStream o = r.openOutputStream(u)) {
                o.write(Base64.decode(veri.substring(veri.indexOf(',') + 1), Base64.DEFAULT));
            }
            return true;
        } catch (Exception e) {
            if (u != null) r.delete(u, null, null);
            return false;
        }
    }
}
