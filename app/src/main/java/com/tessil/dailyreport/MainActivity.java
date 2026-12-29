package com.tessil.dailyreport;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.os.Bundle;
import android.os.StrictMode;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;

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

    private void exportAndSharePdf(String fileName) {
        if (webView == null) return;

        StrictMode.VmPolicy oldPolicy = StrictMode.getVmPolicy();
        Bitmap bitmap = null;
        PdfDocument pdfDocument = null;

        try {
            int width = webView.getWidth();
            int height = webView.getContentHeight();
            float scale = webView.getScale();
            int contentHeight = Math.max(1, (int) (height * scale));
            int contentWidth = Math.max(1, width);

            bitmap = Bitmap.createBitmap(contentWidth, contentHeight, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            webView.draw(canvas);

            // أبعاد A4 أفقي بالنقاط (842 x 595 pt)
            int pageWidth = 842;
            int pageHeight = 595;

            pdfDocument = new PdfDocument();
            PdfDocument.PageInfo pageInfo = new PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create();
            PdfDocument.Page page = pdfDocument.startPage(pageInfo);

            float scaleX = (float) pageWidth / contentWidth;
            float scaleY = (float) pageHeight / contentHeight;
            float fitScale = Math.min(scaleX, scaleY);

            Canvas pdfCanvas = page.getCanvas();
            pdfCanvas.save();
            pdfCanvas.scale(fitScale, fitScale);
            pdfCanvas.drawBitmap(bitmap, 0, 0, null);
            pdfCanvas.restore();
            pdfDocument.finishPage(page);

            File pdfDir = new File(getCacheDir(), "pdfs");
            if (!pdfDir.exists()) {
                //noinspection ResultOfMethodCallIgnored
                pdfDir.mkdirs();
            }

            String cleanName = (fileName == null || fileName.trim().isEmpty())
                    ? "Tessil_Report.pdf"
                    : fileName.trim().replaceAll("[^a-zA-Z0-9._-]", "_");
            if (!cleanName.toLowerCase().endsWith(".pdf")) {
                cleanName += ".pdf";
            }

            File outFile = new File(pdfDir, cleanName);
            try (FileOutputStream fos = new FileOutputStream(outFile)) {
                pdfDocument.writeTo(fos);
                fos.flush();
            }

            // السماح بمشاركة ملف الكاش عبر Intent في نسخة Debug
            StrictMode.setVmPolicy(new StrictMode.VmPolicy.Builder().build());

            Uri fileUri = Uri.fromFile(outFile);
            Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType("application/pdf");
            shareIntent.putExtra(Intent.EXTRA_STREAM, fileUri);
            shareIntent.putExtra(Intent.EXTRA_SUBJECT, "تقرير زيارات يومية مندوبين تيسيل");
            shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

            startActivity(Intent.createChooser(shareIntent, "مشاركة التقرير PDF"));
        } catch (Exception e) {
            Toast.makeText(this, "تعذر إنشاء ملف PDF للمشاركة: " + e.getMessage(), Toast.LENGTH_LONG).show();
        } finally {
            StrictMode.setVmPolicy(oldPolicy);
            if (pdfDocument != null) {
                pdfDocument.close();
            }
            if (bitmap != null && !bitmap.isRecycled()) {
                bitmap.recycle();
            }
        }
    }

    private class WebAppInterface {
        @JavascriptInterface
        public void sharePdf(String fileName) {
            runOnUiThread(() -> exportAndSharePdf(fileName));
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
