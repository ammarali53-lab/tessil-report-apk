package com.tessil.dailyreport;

import android.app.Activity;
import android.content.Context;
import android.os.Bundle;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

public class MainActivity extends Activity {
    private WebView webView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        webView = new WebView(this);
        setContentView(webView);

        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setMediaPlaybackRequiresUserGesture(false);

        webView.addJavascriptInterface(new WebAppInterface(), "AndroidBridge");
        webView.setWebChromeClient(new WebChromeClient());
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                if (url != null && url.startsWith("print://")) {
                    createWebPrintJob(view, "Tessil_Daily_Report");
                    return true;
                }
                return false;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                String bridgeHook =
                        "javascript:(function(){" +
                        "window.print = function(){" +
                        "  if (window.AndroidBridge && window.AndroidBridge.printReport) {" +
                        "    window.AndroidBridge.printReport();" +
                        "  }" +
                        "};" +
                        "})()";
                view.evaluateJavascript(bridgeHook, null);
            }
        });

        webView.loadUrl("file:///android_asset/index.html");
    }

    private void createWebPrintJob(WebView view, String jobName) {
        PrintManager printManager = (PrintManager) getSystemService(Context.PRINT_SERVICE);
        if (printManager == null || view == null) return;

        String safeName = (jobName == null || jobName.trim().isEmpty())
                ? "Tessil_Daily_Report"
                : jobName.trim();

        PrintDocumentAdapter adapter = view.createPrintDocumentAdapter(safeName);
        PrintAttributes attrs = new PrintAttributes.Builder()
                .setMediaSize(PrintAttributes.MediaSize.ISO_A4.asLandscape())
                .setResolution(new PrintAttributes.Resolution("pdf", "pdf", 300, 300))
                .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                .build();

        printManager.print(safeName, adapter, attrs);
    }

    private class WebAppInterface {
        @JavascriptInterface
        public void sharePdf(String fileName) {
            runOnUiThread(() -> createWebPrintJob(webView, fileName));
        }

        @JavascriptInterface
        public void printReport() {
            runOnUiThread(() -> createWebPrintJob(webView, "Tessil_Daily_Report"));
        }

        @JavascriptInterface
        public void printPage() {
            runOnUiThread(() -> createWebPrintJob(webView, "Tessil_Daily_Report"));
        }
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
