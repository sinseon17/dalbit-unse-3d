package com.greencare.bid;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import java.util.HashMap;
import java.util.Map;

/**
 * 그린케어 입찰 관리 — 웹 앱(https://sinseon17.github.io/dalbit-unse-3d/greencare-bid/)을 감싸는 안드로이드 앱.
 *
 * - 화면은 항상 웹에서 새로 받아 온다(HTML만 갱신해도 앱 재설치 없이 새 공고가 바로 보인다).
 * - 인터넷이 없거나 페이지를 못 열면 앱에 넣어 둔 저장 화면(assets/offline)을 보여 준다.
 * - 아래로 당기면 새로고침, 앱으로 돌아올 때 오래된 화면이면 자동으로 새로 받는다.
 * - 나라장터·코리아비드·전화·메일 등 바깥 링크는 안드로이드 기본 앱으로 넘긴다.
 * - 입찰 메모는 웹 페이지의 localStorage에 남으므로 앱을 껐다 켜도 유지된다.
 */
public class MainActivity extends Activity {

    private static final String START_URL = "https://sinseon17.github.io/dalbit-unse-3d/greencare-bid/";
    private static final String OFFLINE_URL = "file:///android_asset/offline/index.html";
    private static final String SITE_HOST = "sinseon17.github.io";
    private static final String SITE_PATH = "/dalbit-unse-3d/greencare-bid";

    /** 앱으로 돌아왔을 때 이 시간이 지났으면 화면을 새로 받는다. */
    private static final long FRESH_RELOAD_INTERVAL_MS = 10L * 60L * 1000L;
    private static final long BACK_EXIT_INTERVAL_MS = 2000L;

    private WebView webView;
    private SwipeRefreshLayout swipe;
    private View splashPanel;
    private View errorPanel;
    private ProgressBar progressBar;

    private boolean pageLoaded = false;
    private boolean showingOffline = false;
    /** 이번에 불러온 화면 본문이 실패했는지(실패 뒤에 오는 onPageFinished·진행률 100% 를 무시한다). */
    private boolean mainFrameFailed = false;
    private long lastLoadedAt = 0L;
    private long lastBackPressedAt = 0L;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        View root = findViewById(R.id.root);
        applySystemBarPadding(root);
        setLightSystemBars();

        webView = findViewById(R.id.webview);
        swipe = findViewById(R.id.swipe);
        splashPanel = findViewById(R.id.splash);
        errorPanel = findViewById(R.id.errorPanel);
        progressBar = findViewById(R.id.progress);

        swipe.setColorSchemeColors(Color.parseColor("#0F4C81"));
        swipe.setOnRefreshListener(() -> loadFresh(true));

        findViewById(R.id.retry).setOnClickListener(v -> loadFresh(false));
        findViewById(R.id.openOffline).setOnClickListener(v -> openOffline(true));

        configureWebView();
        loadFresh(false);
    }

    /* ------------------------------------------------------------------
       웹 화면 열기 / 오프라인 화면 / 오류 화면
       ------------------------------------------------------------------ */

    private void loadFresh(boolean fromPull) {
        showingOffline = false;
        mainFrameFailed = false;
        pageLoaded = false;
        errorPanel.setVisibility(View.GONE);

        if (!isOnline()) {
            openOffline(true);
            return;
        }

        if (fromPull) {
            swipe.setRefreshing(true);
        } else {
            progressBar.setProgress(0);
            splashPanel.setVisibility(View.VISIBLE);
            webView.setVisibility(View.INVISIBLE);
        }

        // 화면(HTML)은 캐시를 쓰지 않고 매번 새로 확인한다 → 웹만 고치면 앱에 바로 반영된다.
        Map<String, String> headers = new HashMap<>();
        headers.put("Cache-Control", "no-cache, no-store, must-revalidate");
        headers.put("Pragma", "no-cache");
        webView.loadUrl(START_URL, headers);
    }

    private void openOffline(boolean tellUser) {
        showingOffline = true;
        mainFrameFailed = false;
        pageLoaded = false;
        errorPanel.setVisibility(View.GONE);
        splashPanel.setVisibility(View.VISIBLE);
        webView.setVisibility(View.INVISIBLE);
        progressBar.setProgress(0);
        if (tellUser) {
            Toast.makeText(this, R.string.offline_toast, Toast.LENGTH_LONG).show();
        }
        webView.loadUrl(OFFLINE_URL);
    }

    private void showLoadedPage() {
        pageLoaded = true;
        lastLoadedAt = System.currentTimeMillis();
        splashPanel.setVisibility(View.GONE);
        errorPanel.setVisibility(View.GONE);
        webView.setVisibility(View.VISIBLE);
        swipe.setRefreshing(false);
    }

    private void showError() {
        pageLoaded = false;
        lastLoadedAt = System.currentTimeMillis();
        splashPanel.setVisibility(View.GONE);
        webView.setVisibility(View.INVISIBLE);
        errorPanel.setVisibility(View.VISIBLE);
        swipe.setRefreshing(false);
    }

    private boolean isOnline() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return true;
            NetworkInfo info = cm.getActiveNetworkInfo();
            return info != null && info.isConnected();
        } catch (Exception e) {
            return true; // 확인할 수 없으면 그냥 시도한다
        }
    }

    /* ------------------------------------------------------------------
       WebView 설정
       ------------------------------------------------------------------ */

    @SuppressLint("SetJavaScriptEnabled")
    private void configureWebView() {
        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);      // 입찰 메모(localStorage) 유지
        s.setDatabaseEnabled(true);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setDisplayZoomControls(false);
        s.setJavaScriptCanOpenWindowsAutomatically(true);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setAllowFileAccess(false);        // android_asset 은 이 설정과 무관하게 열린다
        s.setAllowContentAccess(false);
        s.setTextZoom(100);
        String ua = s.getUserAgentString();
        if (ua != null && !ua.contains("GreenCareBidApp")) {
            s.setUserAgentString(ua + " GreenCareBidApp/" + getString(R.string.app_version_name));
        }

        webView.setBackgroundColor(Color.parseColor("#FFF4F6F9"));
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        webView.setVerticalScrollBarEnabled(false);
        webView.setHorizontalScrollBarEnabled(false);
        webView.setWebContentsDebuggingEnabled(false);

        webView.setWebViewClient(new WebViewClient() {

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (isAppUrl(uri)) return false;
                openOutside(uri);
                return true;
            }

            @SuppressWarnings("deprecation")
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                Uri uri = Uri.parse(url);
                if (isAppUrl(uri)) return false;
                openOutside(uri);
                return true;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                if (!pageLoaded && !mainFrameFailed) showLoadedPage();
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (!request.isForMainFrame()) return;
                handleMainFrameError();
            }

            @SuppressWarnings("deprecation")
            @Override
            public void onReceivedError(WebView view, int errorCode, String description, String failingUrl) {
                handleMainFrameError();
            }

            @Override
            public void onReceivedHttpError(WebView view, WebResourceRequest request,
                                            android.webkit.WebResourceResponse errorResponse) {
                if (!request.isForMainFrame()) return;
                if (errorResponse != null && errorResponse.getStatusCode() >= 400) {
                    showError();
                }
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                if (progressBar != null && !pageLoaded) {
                    progressBar.setProgress(newProgress);
                }
                if (newProgress >= 100 && !pageLoaded && !mainFrameFailed) {
                    showLoadedPage();
                }
            }

            @Override
            public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture,
                                          android.os.Message resultMsg) {
                // target=_blank 창은 앱 안에서 띄우지 않고 바깥 브라우저/앱으로 넘긴다.
                return false;
            }
        });
    }

    /** 앱 안에서 열어야 하는 주소인지(사이트 자체 + 오프라인 저장 화면). */
    private boolean isAppUrl(Uri uri) {
        if (uri == null) return false;
        String scheme = uri.getScheme();
        if (scheme == null) return false;

        if ("file".equalsIgnoreCase(scheme)) {
            String url = uri.toString();
            return url.startsWith("file:///android_asset/");
        }
        if (!"https".equalsIgnoreCase(scheme) && !"http".equalsIgnoreCase(scheme)) return false;
        String host = uri.getHost();
        if (host == null || !SITE_HOST.equalsIgnoreCase(host)) return false;
        String path = uri.getPath();
        return path == null || path.startsWith(SITE_PATH);
    }

    /** 바깥 링크(나라장터·코리아비드·전화·메일 등)는 안드로이드 기본 앱으로 넘긴다. */
    private void openOutside(Uri uri) {
        if (uri == null) return;
        String scheme = uri.getScheme();
        try {
            if ("intent".equalsIgnoreCase(scheme)) {
                Intent intent = Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME);
                intent.addCategory(Intent.CATEGORY_BROWSABLE);
                startActivity(intent);
                return;
            }
            Intent intent = new Intent(Intent.ACTION_VIEW, uri);
            intent.addCategory(Intent.CATEGORY_BROWSABLE);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, R.string.no_app_for_link, Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, R.string.no_app_for_link, Toast.LENGTH_SHORT).show();
        }
    }

    /** 화면 본문을 못 받았을 때: 인터넷이 없으면 저장 화면, 있으면 오류 안내. */
    private void handleMainFrameError() {
        if (showingOffline) return;
        mainFrameFailed = true;
        if (isOnline()) {
            showError();
        } else {
            openOffline(true);
        }
    }

    /* ------------------------------------------------------------------
       화면 가장자리(상태바·내비게이션바) 처리
       ------------------------------------------------------------------ */

    private void applySystemBarPadding(View root) {
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            int left, top, right, bottom;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                android.graphics.Insets bars = insets.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                left = bars.left;
                top = bars.top;
                right = bars.right;
                bottom = bars.bottom;
            } else {
                left = insets.getSystemWindowInsetLeft();
                top = insets.getSystemWindowInsetTop();
                right = insets.getSystemWindowInsetRight();
                bottom = insets.getSystemWindowInsetBottom();
            }
            v.setPadding(left, top, right, bottom);
            return insets;
        });
    }

    private void setLightSystemBars() {
        Window window = getWindow();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowInsetsController controller = window.getInsetsController();
            if (controller != null) {
                controller.setSystemBarsAppearance(
                        WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                                | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
                        WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                                | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
            }
        } else {
            int flags = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            }
            window.getDecorView().setSystemUiVisibility(flags);
        }
    }

    /* ------------------------------------------------------------------
       뒤로 가기 · 생명주기
       ------------------------------------------------------------------ */

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastBackPressedAt < BACK_EXIT_INTERVAL_MS) {
            super.onBackPressed();
            return;
        }
        lastBackPressedAt = now;
        Toast.makeText(this, R.string.exit_hint, Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (webView != null) webView.onResume();

        // 하루 종일 켜 두어도 새 공고가 보이도록: 한참 뒤에 돌아오면 새로 받는다.
        if (!showingOffline && pageLoaded && lastLoadedAt > 0
                && System.currentTimeMillis() - lastLoadedAt > FRESH_RELOAD_INTERVAL_MS) {
            loadFresh(false);
        }
    }

    @Override
    protected void onPause() {
        if (webView != null) webView.onPause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            ViewGroup parent = (ViewGroup) webView.getParent();
            if (parent != null) parent.removeView(webView);
            webView.stopLoading();
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
