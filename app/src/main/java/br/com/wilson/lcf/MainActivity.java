
package br.com.wilson.lcf;

import android.app.Activity;
import android.os.Bundle;
import android.os.Build;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.view.View;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.Toast;

import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebResourceRequest;
import android.webkit.ValueCallback;
import android.webkit.JavascriptInterface;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {

    private WebView webView;

    private ValueCallback<Uri[]> fileCallback;

    private static final int FILE_REQUEST = 1001;
    private static final int BACKUP_REQUEST = 1002;

    private String pendingBackup;

    private static final String HOME =
        "file:///android_asset/index.html";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().setStatusBarColor(
            Color.parseColor("#08182E")
        );

        getWindow().setNavigationBarColor(
            Color.parseColor("#08182E")
        );

        getWindow().getDecorView()
            .setSystemUiVisibility(0);

        FrameLayout container = new FrameLayout(this);

        container.setBackgroundColor(
            Color.parseColor("#08182E")
        );

        webView = new WebView(this);

        webView.setBackgroundColor(
            Color.parseColor("#08182E")
        );

        container.addView(
            webView,
            new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        );

        if (Build.VERSION.SDK_INT >= 30) {

            getWindow().setDecorFitsSystemWindows(false);

            container.setOnApplyWindowInsetsListener(
                (view, insets) -> {

                    android.graphics.Insets bars =
                        insets.getInsets(
                            WindowInsets.Type.systemBars()
                            | WindowInsets.Type.displayCutout()
                            | WindowInsets.Type.ime()
                        );

                    view.setPadding(
                        bars.left,
                        bars.top,
                        bars.right,
                        bars.bottom
                    );

                    return insets;
                }
            );
        }

        setContentView(container);
        container.requestApplyInsets();

        WebSettings settings = webView.getSettings();

        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(true);

        settings.setAllowFileAccessFromFileURLs(false);
        settings.setAllowUniversalAccessFromFileURLs(false);

        settings.setJavaScriptCanOpenWindowsAutomatically(false);

        webView.addJavascriptInterface(
            new AndroidBridge(),
            "LFAndroid"
        );

        webView.setWebViewClient(new WebViewClient() {

            @Override
            public boolean shouldOverrideUrlLoading(
                WebView view,
                WebResourceRequest request
            ) {
                return handleUrl(
                    request.getUrl().toString()
                );
            }

            @Override
            public boolean shouldOverrideUrlLoading(
                WebView view,
                String url
            ) {
                return handleUrl(url);
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {

            @Override
            public boolean onShowFileChooser(
                WebView view,
                ValueCallback<Uri[]> callback,
                FileChooserParams params
            ) {

                if (fileCallback != null) {
                    fileCallback.onReceiveValue(null);
                }

                fileCallback = callback;

                Intent intent = new Intent(
                    Intent.ACTION_OPEN_DOCUMENT
                );

                intent.addCategory(
                    Intent.CATEGORY_OPENABLE
                );

                intent.setType("*/*");

                intent.putExtra(
                    Intent.EXTRA_MIME_TYPES,
                    new String[] {
                        "application/json",
                        "text/plain",
                        "application/octet-stream"
                    }
                );

                try {
                    startActivityForResult(
                        intent,
                        FILE_REQUEST
                    );
                } catch (Exception e) {

                    fileCallback.onReceiveValue(null);
                    fileCallback = null;

                    showMessage(
                        "Não foi possível abrir os arquivos."
                    );
                }

                return true;
            }
        });

        webView.loadUrl(HOME);
    }

    private boolean handleUrl(String url) {

        if (url.equals(HOME)
            || url.startsWith(HOME + "#")) {
            return false;
        }

        Uri uri = Uri.parse(url);

        String scheme = uri.getScheme();

        if ("https".equalsIgnoreCase(scheme)
            || "http".equalsIgnoreCase(scheme)) {

            try {

                Intent intent = new Intent(
                    Intent.ACTION_VIEW,
                    uri
                );

                startActivity(intent);

            } catch (Exception e) {

                showMessage(
                    "Não foi possível abrir o link."
                );
            }
        }

        return true;
    }

    public class AndroidBridge {
        @JavascriptInterface
        public void keepScreenAwake(boolean enabled) {
            runOnUiThread(() -> {
                if (enabled) getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                else getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            });
        }

        @JavascriptInterface
        public void restAlert(boolean sound, boolean vibrate, int volume) {
            runOnUiThread(() -> {
                if (vibrate) {
                    android.os.Vibrator v = (android.os.Vibrator) getSystemService(VIBRATOR_SERVICE);
                    if (v != null && v.hasVibrator()) v.vibrate(android.os.VibrationEffect.createWaveform(new long[]{0,200,150,200,150,200}, -1));
                }
                if (sound) {
                    try {
                        android.media.ToneGenerator tone = new android.media.ToneGenerator(android.media.AudioManager.STREAM_MUSIC, Math.max(0, Math.min(100, Math.round(volume * 1.2f))));
                        android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
                        for (int i=0;i<3;i++) handler.postDelayed(() -> tone.startTone(android.media.ToneGenerator.TONE_PROP_BEEP, 250), i*420L);
                        handler.postDelayed(tone::release, 1200);
                    } catch (RuntimeException ignored) {}
                }
            });
        }


        @JavascriptInterface
        public void exportBackup(String json) {

            runOnUiThread(() -> {

                if (json == null || json.trim().isEmpty()) {

                    showMessage(
                        "Não existem dados para exportar."
                    );

                    return;
                }

                pendingBackup = json;

                Intent intent = new Intent(
                    Intent.ACTION_CREATE_DOCUMENT
                );

                intent.addCategory(
                    Intent.CATEGORY_OPENABLE
                );

                intent.setType("application/json");

                intent.putExtra(
                    Intent.EXTRA_TITLE,
                    "LF_backup_" +
                    System.currentTimeMillis() +
                    ".json"
                );

                try {

                    startActivityForResult(
                        intent,
                        BACKUP_REQUEST
                    );

                } catch (Exception e) {

                    pendingBackup = null;

                    showMessage(
                        "Não foi possível exportar o backup."
                    );
                }
            });
        }
    }

    @Override
    protected void onActivityResult(
        int requestCode,
        int resultCode,
        Intent data
    ) {

        super.onActivityResult(
            requestCode,
            resultCode,
            data
        );

        if (requestCode == FILE_REQUEST) {

            if (fileCallback != null) {

                Uri[] result = null;

                if (resultCode == RESULT_OK
                    && data != null
                    && data.getData() != null) {

                    result = new Uri[] {
                        data.getData()
                    };
                }

                fileCallback.onReceiveValue(result);
                fileCallback = null;
            }

            return;
        }

        if (requestCode == BACKUP_REQUEST) {

            if (resultCode == RESULT_OK
                && data != null
                && data.getData() != null
                && pendingBackup != null) {

                try (
                    OutputStream output =
                        getContentResolver()
                            .openOutputStream(
                                data.getData(),
                                "wt"
                            )
                ) {

                    if (output == null) {
                        throw new Exception(
                            "Arquivo indisponível"
                        );
                    }

                    output.write(
                        pendingBackup.getBytes(
                            StandardCharsets.UTF_8
                        )
                    );

                    output.flush();

                    showMessage(
                        "Backup LF salvo com sucesso!"
                    );

                } catch (Exception e) {

                    showMessage(
                        "Erro ao salvar o backup."
                    );
                }
            }

            pendingBackup = null;
        }
    }

    private void showMessage(String message) {

        Toast.makeText(
            this,
            message,
            Toast.LENGTH_LONG
        ).show();
    }

    @Override
    public void onBackPressed() {

        if (webView != null && webView.canGoBack()) {

            webView.goBack();

        } else {

            super.onBackPressed();
        }
    }
}
