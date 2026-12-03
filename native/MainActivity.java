package com.appforge.goldenpro;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Message;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import com.getcapacitor.BridgeActivity;
import com.getcapacitor.BridgeWebChromeClient;

public class MainActivity extends BridgeActivity {
    private WebView website;
    private FrameLayout content;
    private View fullscreenVideo;
    private WebChromeClient.CustomViewCallback fullscreenVideoCallback;
    private final boolean allowHttp = false;

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        if (bridge == null) return;
        website = new WebView(this);
        content = new FrameLayout(this);
        content.setBackgroundColor(Color.parseColor("#0f0f12"));
        WebSettings settings = website.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        // Keep remote video, thumbnail image, and poster requests available.
        settings.setBlockNetworkLoads(false);
        settings.setLoadsImagesAutomatically(true);
        settings.setBlockNetworkImage(false);
        // Use the normal WebView cache policy; do not force stale media segments.
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setSupportMultipleWindows(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        CookieManager.getInstance().setAcceptCookie(true);
        // Embedded players may need their own cookies for thumbnails and playback.
        CookieManager.getInstance().setAcceptThirdPartyCookies(website, true);
        website.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return navigate(request.getUrl());
            }
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return navigate(Uri.parse(url));
            }
            @Override
            public void onPageFinished(WebView view, String url) {
                CookieManager.getInstance().flush();
            }
        });
        // Preserve file pickers and permission requests initiated by the website.
        website.setWebChromeClient(new BridgeWebChromeClient(bridge) {
            @Override
            public void onShowCustomView(View view, CustomViewCallback callback) {
                if (fullscreenVideo != null) {
                    callback.onCustomViewHidden();
                    return;
                }
                fullscreenVideo = view;
                fullscreenVideoCallback = callback;
                website.setVisibility(View.GONE);
                content.addView(view, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
                updateSystemBars();
            }

            @Override
            public void onHideCustomView() {
                hideFullscreenVideo();
                super.onHideCustomView();
            }

            @Override
            public boolean onCreateWindow(WebView view, boolean dialog, boolean userGesture, Message result) {
                if (!userGesture) return false;
                final WebView popup = new WebView(MainActivity.this);
                popup.setWebViewClient(new WebViewClient() {
                    private boolean handled = false;
                    private boolean forward(Uri url) {
                        if (handled || "about".equals(url.getScheme())) return true;
                        handled = true;
                        if (!navigate(url)) website.loadUrl(url.toString());
                        popup.post(popup::destroy);
                        return true;
                    }
                    @Override
                    public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                        return forward(request.getUrl());
                    }
                    @Override
                    public boolean shouldOverrideUrlLoading(WebView view, String url) {
                        return forward(Uri.parse(url));
                    }
                });
                ((WebView.WebViewTransport) result.obj).setWebView(popup);
                result.sendToTarget();
                return true;
            }
        });
        content.addView(website, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(content);
        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().setNavigationBarColor(Color.BLACK);
        updateSystemBars();
        // Open the configured site directly instead of waiting for a local redirect.
        website.loadUrl("https://pink-button-video-club.lovable.app/");
    }

    private void updateSystemBars() {
        int flags = View.SYSTEM_UI_FLAG_VISIBLE;
        if (fullscreenVideo != null) {
            flags = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY |
                View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION;
        }
        getWindow().getDecorView().setSystemUiVisibility(flags);
    }

    private void hideFullscreenVideo() {
        if (fullscreenVideo == null) return;
        content.removeView(fullscreenVideo);
        fullscreenVideo = null;
        website.setVisibility(View.VISIBLE);
        updateSystemBars();
        if (fullscreenVideoCallback != null) {
            fullscreenVideoCallback.onCustomViewHidden();
            fullscreenVideoCallback = null;
        }
    }

    private boolean navigate(Uri url) {
        String scheme = url.getScheme();
        if ("https".equalsIgnoreCase(scheme) || (allowHttp && "http".equalsIgnoreCase(scheme))) return false;
        // Explicit phone/mail links may open their dedicated apps, never arbitrary intents.
        if ("tel".equalsIgnoreCase(scheme) || "mailto".equalsIgnoreCase(scheme) || "sms".equalsIgnoreCase(scheme)) {
            try { startActivity(new Intent(Intent.ACTION_VIEW, url)); }
            catch (ActivityNotFoundException ignored) { }
        }
        return true;
    }

    private void fullscreen() {
        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN |
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN |
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) updateSystemBars();
    }

    @Override
    public void onPause() {
        CookieManager.getInstance().flush();
        super.onPause();
    }

    @Override
    public void onBackPressed() {
        if (fullscreenVideo != null) {
            hideFullscreenVideo();
            return;
        }
        if (website != null && website.canGoBack()) website.goBack();
        else super.onBackPressed();
    }

    @Override
    public void onDestroy() {
        hideFullscreenVideo();
        if (website != null) website.destroy();
        super.onDestroy();
    }
}
