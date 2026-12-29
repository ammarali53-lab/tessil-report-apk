package com.tessil.dailyreport;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import android.print.PageRange;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.core.content.FileProvider;

import java.io.File;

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
        s.setMediaPlaybackRequiresUserGesture(false);

        webView.addJavascriptInterface(new WebAppInterface(), "AndroidBridge");
        webView.setWebChromeClient(new WebChromeClient());
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                if ("print://report".equals(url)) {
                    createWebPrintJob(view);
                    return true;
                }
                return false;
            }
        });

        webView.loadUrl("file:///android_asset/index.html");
    }

    private void createWebPrintJob(WebView view) {
        PrintManager printManager = (PrintManager) getSystemService(Context.PRINT_SERVICE);
        PrintDocumentAdapter adapter = view.createPrintDocumentAdapter("Tessil_Daily_Report");
        PrintAttributes attrs = new PrintAttributes.Builder()
                .setMediaSize(PrintAttributes.MediaSize.ISO_A4.asLandscape())
                .build();

        if (printManager != null) {
            printManager.print("تقرير زيارات تيسيل", adapter, attrs);
        }
    }

    private class WebAppInterface {
        @JavascriptInterface
        public void sharePdf(String fileName) {
            runOnUiThread(() -> {
                String safeName = (fileName == null || fileName.trim().isEmpty())
                        ? "Tessil_Report.pdf"
                        : fileName.replaceAll("[^a-zA-Z0-9._-]", "_");
                if (!safeName.toLowerCase().endsWith(".pdf")) {
                    safeName += ".pdf";
                }

                File pdfDir = new File(getCacheDir(), "pdfs");
                if (!pdfDir.exists()) {
                    //noinspection ResultOfMethodCallIgnored
                    pdfDir.mkdirs();
                }
                File outFile = new File(pdfDir, safeName);

                PrintAttributes attrs = new PrintAttributes.Builder()
                        .setMediaSize(PrintAttributes.MediaSize.ISO_A4.asLandscape())
                        .setResolution(new PrintAttributes.Resolution("pdf", "pdf", 300, 300))
                        .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                        .build();

                PrintDocumentAdapter baseAdapter = webView.createPrintDocumentAdapter(safeName);

                PrintDocumentAdapter fileAdapter = new PrintDocumentAdapter() {
                    @Override
                    public void onLayout(PrintAttributes oldAttributes,
                                         PrintAttributes newAttributes,
                                         CancellationSignal cancellationSignal,
                                         LayoutResultCallback callback,
                                         Bundle extras) {
                        baseAdapter.onLayout(oldAttributes, attrs, cancellationSignal, callback, extras);
                    }

                    @Override
                    public void onWrite(PageRange[] pages,
                                        ParcelFileDescriptor destination,
                                        CancellationSignal cancellationSignal,
                                        WriteResultCallback callback) {
                        baseAdapter.onWrite(pages, destination, cancellationSignal, new WriteResultCallback() {
                            @Override
                            public void onWriteFinished(PageRange[] writtenPages) {
                                callback.onWriteFinished(writtenPages);
                                shareFile(outFile);
                            }

                            @Override
                            public void onWriteFailed(CharSequence error) {
                                callback.onWriteFailed(error);
                            }

                            @Override
                            public void onWriteCancelled() {
                                callback.onWriteCancelled();
                            }
                        });
                    }
                };

                // ملاحظة: في Android SDK القياسي لا يوجد writeFile مباشر لـ PrintDocumentAdapter
                // لذلك إذا أردت حفظ PDF إلى ملف تلقائياً دون نافذة النظام، الأضمن هو استخدام PdfDocument أو فتح الطباعة.
                createWebPrintJob(webView);
            });
        }
    }

    private void shareFile(File file) {
        if (!file.exists()) return;
        Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", file);
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("application/pdf");
        intent.putExtra(Intent.EXTRA_STREAM, uri);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(intent, "مشاركة التقرير PDF"));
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
