package com.fixmix.app;

import android.app.Activity;
import android.content.ClipData;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Intent;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.view.Window;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;

/**
 * Fix&Mix: wraps the editor (assets/index.html) in a full screen WebView.
 * Adds a photo picker for the page's file inputs and a bridge that saves exports to Pictures/Fix&Mix.
 */
public class MainActivity extends Activity {

    private static final int PICK_FILES = 4101;

    private WebView web;
    private ValueCallback<Uri[]> pickCallback;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);

        web = new WebView(this);
        web.setBackgroundColor(0xFF1F2023);
        // no long-press buzz or text-selection menu: holds (like the eye button) are handled by the page
        web.setHapticFeedbackEnabled(false);
        web.setLongClickable(false);
        web.setOnLongClickListener(new android.view.View.OnLongClickListener(){public boolean onLongClick(android.view.View v){return true;}});
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);

        web.addJavascriptInterface(new NativeBridge(), "FixMixNative");
        web.setWebViewClient(new WebViewClient());
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (pickCallback != null) pickCallback.onReceiveValue(null);
                pickCallback = callback;
                Intent i = new Intent(Intent.ACTION_GET_CONTENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("image/*");
                i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, params.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE);
                try {
                    startActivityForResult(Intent.createChooser(i, "Choose photos"), PICK_FILES);
                } catch (Exception e) {
                    pickCallback = null;
                    callback.onReceiveValue(null);
                    return false;
                }
                return true;
            }
        });

        setContentView(web);
        if (savedInstanceState != null) web.restoreState(savedInstanceState);
        else web.loadUrl("file:///android_asset/index.html");
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != PICK_FILES || pickCallback == null) return;
        Uri[] result = null;
        if (resultCode == RESULT_OK && data != null) {
            ClipData clip = data.getClipData();
            if (clip != null && clip.getItemCount() > 0) {
                result = new Uri[clip.getItemCount()];
                for (int k = 0; k < clip.getItemCount(); k++) result[k] = clip.getItemAt(k).getUri();
            } else if (data.getData() != null) {
                result = new Uri[]{data.getData()};
            }
        }
        pickCallback.onReceiveValue(result);
        pickCallback = null;
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (web != null) web.saveState(outState);
    }

    @Override
    protected void onDestroy() {
        if (web != null) web.destroy();
        super.onDestroy();
    }

    private void toast(final String msg) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                Toast.makeText(MainActivity.this, msg, Toast.LENGTH_LONG).show();
            }
        });
    }

    /** Called from the page: begin(name, mime), append(base64 chunk) as many times as needed, then finish(). */
    private class NativeBridge {
        private OutputStream out;
        private Uri pendingUri;
        private File pendingFile;
        private String fileName;

        /** Next free name FM_Image_NN.ext, counting what is already in Pictures/Fix&Mix. */
        @JavascriptInterface
        public String nextName(String ext) {
            int max = 0;
            java.util.regex.Pattern pat = java.util.regex.Pattern.compile("^FM_Image_(\\d+)\\.[A-Za-z]+$");
            try {
                if (Build.VERSION.SDK_INT >= 29) {
                    String[] proj = {MediaStore.MediaColumns.DISPLAY_NAME};
                    String selq = MediaStore.MediaColumns.RELATIVE_PATH + " LIKE ? AND " + MediaStore.MediaColumns.DISPLAY_NAME + " LIKE ?";
                    String[] args = {Environment.DIRECTORY_PICTURES + "/Fix&Mix%", "FM_Image_%"};
                    android.database.Cursor c = getContentResolver().query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, proj, selq, args, null);
                    if (c != null) {
                        while (c.moveToNext()) {
                            java.util.regex.Matcher m = pat.matcher(c.getString(0));
                            if (m.matches()) max = Math.max(max, Integer.parseInt(m.group(1)));
                        }
                        c.close();
                    }
                } else {
                    File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Fix&Mix");
                    String[] names = dir.list();
                    if (names != null) for (String n : names) {
                        java.util.regex.Matcher m = pat.matcher(n);
                        if (m.matches()) max = Math.max(max, Integer.parseInt(m.group(1)));
                    }
                }
            } catch (Exception e) {
                // fall through with what we found
            }
            return String.format(java.util.Locale.US, "FM_Image_%02d.%s", max + 1, ext);
        }

        @JavascriptInterface
        public boolean begin(String name, String mime) {
            closeQuietly();
            fileName = name;
            try {
                if (Build.VERSION.SDK_INT >= 29) {
                    ContentValues v = new ContentValues();
                    v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
                    v.put(MediaStore.MediaColumns.MIME_TYPE, mime);
                    v.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Fix&Mix");
                    v.put(MediaStore.MediaColumns.IS_PENDING, 1);
                    ContentResolver cr = getContentResolver();
                    pendingUri = cr.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
                    if (pendingUri == null) return false;
                    out = cr.openOutputStream(pendingUri);
                } else {
                    File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Fix&Mix");
                    if (!dir.exists() && !dir.mkdirs()) {
                        dir = getExternalFilesDir(Environment.DIRECTORY_PICTURES);
                    }
                    pendingFile = new File(dir, name);
                    out = new FileOutputStream(pendingFile);
                }
                return out != null;
            } catch (Exception e) {
                closeQuietly();
                return false;
            }
        }

        @JavascriptInterface
        public boolean append(String base64Chunk) {
            if (out == null) return false;
            try {
                out.write(Base64.decode(base64Chunk, Base64.DEFAULT));
                return true;
            } catch (Exception e) {
                closeQuietly();
                return false;
            }
        }

        @JavascriptInterface
        public boolean finish() {
            if (out == null) return false;
            try {
                out.flush();
                out.close();
                out = null;
                if (pendingUri != null) {
                    ContentValues v = new ContentValues();
                    v.put(MediaStore.MediaColumns.IS_PENDING, 0);
                    getContentResolver().update(pendingUri, v, null, null);
                } else if (pendingFile != null) {
                    MediaScannerConnection.scanFile(MainActivity.this, new String[]{pendingFile.getAbsolutePath()}, null, null);
                }
                toast("Saved " + fileName + " to Pictures/Fix&Mix");
                pendingUri = null;
                pendingFile = null;
                return true;
            } catch (Exception e) {
                closeQuietly();
                return false;
            }
        }

        private void closeQuietly() {
            try {
                if (out != null) out.close();
            } catch (Exception ignored) {
            }
            out = null;
            if (pendingUri != null) {
                try {
                    getContentResolver().delete(pendingUri, null, null);
                } catch (Exception ignored) {
                }
            }
            pendingUri = null;
            pendingFile = null;
        }
    }
}
