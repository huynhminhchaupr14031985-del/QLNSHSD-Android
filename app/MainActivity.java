
package vn.qlnshsd.app;

import android.app.Activity;
import android.os.Bundle;
import android.annotation.SuppressLint;
import android.content.Intent;
import android.net.Uri;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.ConsoleMessage;
import android.webkit.JsResult;
import android.webkit.PermissionRequest;
import android.widget.Toast;

import androidx.annotation.Nullable;

import com.google.mlkit.vision.codescanner.GmsBarcodeScanner;
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning;

public class MainActivity extends Activity {

    private WebView webView;

    private GmsBarcodeScanner barcodeScanner;

    private ValueCallback<Uri[]> filePathCallback;

    private static final int FILE_CHOOSER_REQUEST = 1001;

    private static final String WEB_APP_URL =
        "https://script.google.com/macros/s/AKfycbxKRejrsJqk8uIFpr6Guaivvss0pRccO7Rog9AxZOb8wvaW6d--JY5zZYn7y8zZ64-d/exec";

    @SuppressLint({"SetJavaScriptEnabled", "JavascriptInterface"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        webView = new WebView(this);
        setContentView(webView);

        // Khởi tạo Google Barcode Scanner
        barcodeScanner = GmsBarcodeScanning.getClient(this);

        // Cấu hình WebView
        WebSettings settings = webView.getSettings();

        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(true);
        settings.setSupportMultipleWindows(false);
        settings.setLoadsImagesAutomatically(true);
        settings.setMixedContentMode(
            WebSettings.MIXED_CONTENT_NEVER_ALLOW
        );

        // Cookie
        android.webkit.CookieManager cookieManager =
            android.webkit.CookieManager.getInstance();

        cookieManager.setAcceptCookie(true);
        cookieManager.setAcceptThirdPartyCookies(webView, true);

        // Kết nối JavaScript với Android
        webView.addJavascriptInterface(
            new AndroidScannerBridge(),
            "AndroidScanner"
        );

        // Xử lý trang web
        webView.setWebViewClient(new WebViewClient() {

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);

                String message =
                    "AndroidScanner: DA KET NOI";

                view.evaluateJavascript(
                    "console.log(" +
                    org.json.JSONObject.quote(message) +
                    ");",
                    null
                );
            }

            @Override
            public void onReceivedError(
                WebView view,
                WebResourceRequest request,
                WebResourceError error
            ) {
                super.onReceivedError(view, request, error);

                if (request.isForMainFrame()) {
                    Toast.makeText(
                        MainActivity.this,
                        "Lỗi tải trang: " +
                        error.getDescription(),
                        Toast.LENGTH_LONG
                    ).show();
                }
            }
        });

        // Xử lý camera, chọn ảnh và hộp thoại JavaScript
        webView.setWebChromeClient(new WebChromeClient() {

            @Override
            public boolean onShowFileChooser(
                WebView webView,
                ValueCallback<Uri[]> filePathCallback,
                FileChooserParams fileChooserParams
            ) {
                if (MainActivity.this.filePathCallback != null) {
                    MainActivity.this.filePathCallback
                        .onReceiveValue(null);
                }

                MainActivity.this.filePathCallback =
                    filePathCallback;

                Intent intent =
                    fileChooserParams.createIntent();

                try {
                    startActivityForResult(
                        intent,
                        FILE_CHOOSER_REQUEST
                    );
                } catch (Exception e) {
                    MainActivity.this.filePathCallback = null;

                    Toast.makeText(
                        MainActivity.this,
                        "Không thể mở trình chọn tệp",
                        Toast.LENGTH_SHORT
                    ).show();

                    return false;
                }

                return true;
            }

            @Override
            public boolean onJsAlert(
                WebView view,
                String url,
                String message,
                JsResult result
            ) {
                new android.app.AlertDialog.Builder(
                    MainActivity.this
                )
                    .setMessage(message)
                    .setPositiveButton("OK",
                        (dialog, which) -> result.confirm())
                    .setOnCancelListener(
                        dialog -> result.cancel()
                    )
                    .show();

                return true;
            }

            @Override
            public boolean onJsConfirm(
                WebView view,
                String url,
                String message,
                JsResult result
            ) {
                new android.app.AlertDialog.Builder(
                    MainActivity.this
                )
                    .setMessage(message)
                    .setPositiveButton("Đồng ý",
                        (dialog, which) -> result.confirm())
                    .setNegativeButton("Hủy",
                        (dialog, which) -> result.cancel())
                    .setOnCancelListener(
                        dialog -> result.cancel()
                    )
                    .show();

                return true;
            }

            @Override
            public boolean onConsoleMessage(
                ConsoleMessage consoleMessage
            ) {
                android.util.Log.d(
                    "WebViewConsole",
                    consoleMessage.message()
                );

                return true;
            }

            @Override
            public void onPermissionRequest(
                PermissionRequest request
            ) {
                runOnUiThread(() -> request.grant(
                    request.getResources()
                ));
            }
        });

        // Mở ứng dụng web
        webView.loadUrl(WEB_APP_URL);
    }

    // Cầu nối JavaScript - Android
    private class AndroidScannerBridge {

        @JavascriptInterface
        public void startScanner() {
            runOnUiThread(() -> openBarcodeScanner());
        }
    }

    // Mở máy quét mã vạch Google
    
    
private void openBarcodeScanner() {

    if (barcodeScanner == null) {
        barcodeScanner = GmsBarcodeScanning.getClient(this);
    }

    barcodeScanner.startScan()
        .addOnSuccessListener(barcode -> {

            String code = barcode.getRawValue();

            if (code == null || code.trim().isEmpty()) {
                Toast.makeText(
                    MainActivity.this,
                    "Không đọc được mã vạch",
                    Toast.LENGTH_SHORT
                ).show();
                return;
            }

            final String scannedCode = code.trim();

            runOnUiThread(() -> {

                if (webView == null) return;

                String jsCode =
                    org.json.JSONObject.quote(scannedCode);

                String javascript =
                    "(function() {" +
                    "  var code = " + jsCode + ";" +

                    "  if (typeof window.setScannedCode === 'function') {" +
                    "    try { window.setScannedCode(code); }" +
                    "    catch(e) { console.error('setScannedCode:', e); }" +
                    "  }" +

                    "  var input = document.getElementById('code');" +

                    "  if (!input) {" +
                    "    return 'ERROR:NO_CODE_FIELD';" +
                    "  }" +

                    "  if (input.value !== code) {" +
                    "    input.value = code;" +
                    "    input.dispatchEvent(new Event('input', {bubbles:true}));" +
                    "    input.dispatchEvent(new Event('change', {bubbles:true}));" +
                    "  }" +

                    "  return input.value === code" +
                    "    ? 'SUCCESS:CODE_FILLED'" +
                    "    : 'ERROR:CODE_NOT_FILLED';" +

                    "})();";

                webView.evaluateJavascript(
                    javascript,
                    result -> {

                        android.util.Log.d(
                            "BarcodeScanner",
                            "Ma quet: " + scannedCode +
                            " | HTML: " + result
                        );

                        if (result != null &&
                            result.contains("SUCCESS")) {

                            Toast.makeText(
                                MainActivity.this,
                                "Đã điền mã: " + scannedCode,
                                Toast.LENGTH_LONG
                            ).show();

                        } else {

                            Toast.makeText(
                                MainActivity.this,
                                "Quét được mã nhưng HTML chưa nhận được. Kết quả: " + result,
                                Toast.LENGTH_LONG
                            ).show();
                        }
                    }
                );
            });
        })
        .addOnCanceledListener(() -> {

            Toast.makeText(
                MainActivity.this,
                "Đã hủy quét mã",
                Toast.LENGTH_SHORT
            ).show();
        })
        .addOnFailureListener(error -> {

            Toast.makeText(
                MainActivity.this,
                "Lỗi quét mã: " + error.getMessage(),
                Toast.LENGTH_LONG
            ).show();

            android.util.Log.e(
                "BarcodeScanner",
                "Scanner error",
                error
            );
        });
}

    

    // Nhận kết quả chọn ảnh hoặc tệp
    @Override
    protected void onActivityResult(
        int requestCode,
        int resultCode,
        @Nullable Intent data
    ) {
        super.onActivityResult(
            requestCode,
            resultCode,
            data
        );

        if (requestCode == FILE_CHOOSER_REQUEST) {

            Uri[] results = null;

            if (resultCode == Activity.RESULT_OK && data != null) {

                if (data.getClipData() != null) {

                    int count = data.getClipData().getItemCount();

                    results = new Uri[count];

                    for (int i = 0; i < count; i++) {
                        results[i] =
                            data.getClipData().getItemAt(i).getUri();
                    }

                } else if (data.getData() != null) {

                    results = new Uri[]{
                        data.getData()
                    };
                }
            }

            if (filePathCallback != null) {
                filePathCallback.onReceiveValue(results);
                filePathCallback = null;
            }
        }
    }

    // Nút quay lại
    @Override
    public void onBackPressed() {

        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {

        if (filePathCallback != null) {
            filePathCallback.onReceiveValue(null);
            filePathCallback = null;
        }

        if (webView != null) {
            webView.stopLoading();
            webView.removeJavascriptInterface("AndroidScanner");
            webView.destroy();
            webView = null;
        }

        super.onDestroy();
    }
                    }
