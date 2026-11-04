package com.mikebrucker.bruckerr;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.InsetDrawable;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.http.SslError;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.SslErrorHandler;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.SystemBarStyle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.view.MenuItemCompat;
import androidx.core.view.ViewCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.navigation.NavigationView;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.tabs.TabLayout;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    /** Toast.LENGTH_SHORT's length, so the prompt and the window to act expire together */
    private static final long EXIT_PROMPT_DURATION = 2000;
    private static final String STATE_ACTIVE = "active";
    private static final String STATE_URL = "url";
    /**
     * For pull to refresh. These web UIs scroll inside panels, so the WebView's scrollY stays 0. Reports on each
     * touch whether the touched element and all its ancestors are scrolled to the top.
     */
    private static final String TRACK_SCROLL_TOP = """
        if (!window.bruckerrScrollTop) {
            window.bruckerrScrollTop = true;
            document.addEventListener('touchstart', event => {
                let atTop = true;
                for (let node = event.target; atTop && node instanceof Element; node = node.parentElement) {
                    atTop = node.scrollTop <= 0;
                }
                BruckerrScrollTop.set(atTop);
            }, { capture: true, passive: true });
        }
        """;
    /**
     * Rewrites the page's viewport tags, and again whenever the page changes them. Formatted with whether to zoom, the
     * width (0 for the page's own) and Page width's percent.
     * <ul>
     *   <li>Every page: the minimum scale is the one that fits it. Anything wider than the screen lowers Chrome's
     *   minimum zoom, and fixed elements fill the screen at that zoom: a full-screen modal (Radarr's Interactive
     *   search) grows with its own overflow, to 10x in a WebView.
     *   <li>Zoom drops the zoom limits.
     *   <li>A width lays the page out that wide, shown to fit.
     * </ul>
     * Splits the tags like Chromium: on commas, semicolons and spaces, with spaces allowed around "=". Watches the
     * whole document, so a replaced head is still watched.
     */
    private static final String VIEWPORT = """
        (() => {
            const viewport = window.bruckerrViewport ??= {};
            viewport.zoom = %b;
            viewport.width = %d;
            viewport.scale = 100 / %d;
            if (!viewport.apply) {
                viewport.apply = () => {
                    const dropped = ['minimum-scale'];
                    if (viewport.zoom) {
                        dropped.push('user-scalable', 'maximum-scale');
                    }
                    if (viewport.width) {
                        dropped.push('width', 'initial-scale');
                    }
                    let tags = [...document.querySelectorAll('meta[name="viewport" i]')];
                    if (!tags.length && document.head) {
                        const tag = document.createElement('meta');
                        tag.name = 'viewport';
                        document.head.append(tag);
                        tags = [tag];
                    }
                    for (const tag of tags) {
                        const parts = tag.content.replace(/\\s*=\\s*/g, '=').split(/[\\s,;]+/)
                            .filter(part => part && !dropped.includes(part.split('=')[0].toLowerCase()));
                        if (viewport.width) {
                            parts.push('width=' + viewport.width, 'initial-scale=' + viewport.scale);
                        }
                        parts.push('minimum-scale=' + viewport.scale);
                        const content = parts.join(', ');
                        if (tag.content !== content) {
                            tag.content = content;
                        }
                    }
                };
                new MutationObserver(viewport.apply).observe(document, {
                    subtree: true, childList: true, attributes: true, attributeFilter: ['name', 'content']
                });
            }
            viewport.apply();
        })();
        """;

    private final Map<Service, WebView> webViews = new HashMap<>();
    private final Map<Service, String> urls = new HashMap<>();
    private final Map<Service, String> errors = new HashMap<>();
    private final Map<Service, MenuItem> navItems = new HashMap<>();
    private List<Service> shown = new ArrayList<>();
    /** Service.edits() at the last showPages, to catch in-place edits */
    private int shownEdits;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable disarmExit = () -> exitArmed = false;
    private DrawerLayout drawer;
    private View drawerPanel;
    private MaterialToolbar toolbar;
    private NavigationView navigation;
    private NavigationView troubleshooting;
    private final ExecutorService checks = Executors.newCachedThreadPool();
    private NowPlaying nowPlaying;
    private TabLayout tabs;
    private SwipeRefreshLayout refresh;
    private FrameLayout pages;
    private View empty;
    private View pageError;
    private int surface;
    private List<String> hosts = new ArrayList<>();
    /** Null while no tab is on */
    private Service active;
    private boolean exitArmed = false;
    private ConnectivityManager connectivity;
    /** The default network, null while offline. Only touched on the main thread. */
    private Network network;
    /** Whether the default network is Wi-Fi. Only touched on the main thread. */
    private boolean wifi;
    /** Null where there's no Wi-Fi settings screen */
    private Intent wifiSettings;
    /** Posts to the main thread, in order, so a lost network after the new one doesn't count as off Wi-Fi. */
    private final ConnectivityManager.NetworkCallback networkCallback = new ConnectivityManager.NetworkCallback() {
        @Override
        public void onCapabilitiesChanged(Network changed, NetworkCapabilities capabilities) {
            boolean onWifi = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
            handler.post(() -> {
                network = changed;
                onWifi(onWifi);
            });
        }

        @Override
        public void onLost(Network lost) {
            handler.post(() -> {
                if (lost.equals(network)) {
                    network = null;
                    onWifi(false);
                }
            });
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this, SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT), SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT));
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        drawer = findViewById(R.id.drawer);
        navigation = findViewById(R.id.navigation);
        troubleshooting = findViewById(R.id.navigation_troubleshooting);
        tabs = findViewById(R.id.tabs);
        refresh = findViewById(R.id.refresh);
        pages = findViewById(R.id.pages);
        empty = findViewById(R.id.empty);
        pageError = findViewById(R.id.page_error);
        drawerPanel = findViewById(R.id.drawer_panel);
        toolbar = findViewById(R.id.toolbar);
        MaterialButton exitButton = findViewById(R.id.exit_button);
        MaterialButton openSettings = findViewById(R.id.open_settings);

        if (savedInstanceState != null) {
            String key = savedInstanceState.getString(STATE_ACTIVE);
            active = key == null ? null : Service.find(this, key);
        }

        connectivity = getSystemService(ConnectivityManager.class);
        network = connectivity.getActiveNetwork();
        NetworkCapabilities capabilities = connectivity.getNetworkCapabilities(network);
        wifi = capabilities != null && capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
        connectivity.registerDefaultNetworkCallback(networkCallback);
        Intent intent = new Intent(Settings.ACTION_WIFI_SETTINGS);
        wifiSettings = intent.resolveActivity(getPackageManager()) == null ? null : intent;

        surface = MaterialColors.getColor(pages, com.google.android.material.R.attr.colorSurface);
        drawer.setStatusBarBackgroundColor(surface);
        syncPages(savedInstanceState);
        showPages();
        reloadIfRequested();

        refresh.setColorSchemeColors(MaterialColors.getColor(refresh, androidx.appcompat.R.attr.colorPrimary));
        refresh.setProgressBackgroundColorSchemeColor(MaterialColors.getColor(refresh, com.google.android.material.R.attr.colorSurfaceContainerHigh));
        refresh.setOnChildScrollUpCallback((parent, child) -> {
            WebView webView = webViews.get(active);
            if (webView == null) {
                return true;
            }
            ScrollTop scrollTop = (ScrollTop) webView.getTag();
            return webView.getScrollY() > 0 || !scrollTop.atTop || scrollTop.pinching;
        });
        // Page width follows the pages' width, as on rotating.
        pages.addOnLayoutChangeListener((view, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            if (right - left != oldRight - oldLeft) {
                for (Map.Entry<Service, WebView> entry : webViews.entrySet()) {
                    fitViewport(entry.getKey(), entry.getValue());
                }
            }
        });
        refresh.setOnRefreshListener(() -> webViews.get(active).reload());

        tabs.addOnTabSelectedListener(
            new TabLayout.OnTabSelectedListener() {
                @Override
                public void onTabSelected(TabLayout.Tab tab) {
                    selectService((Service) tab.getTag());
                }

                @Override
                public void onTabUnselected(TabLayout.Tab tab) {}

                @Override
                public void onTabReselected(TabLayout.Tab tab) {}
            }
        );

        toolbar.setOnMenuItemClickListener(item -> {
            drawer.openDrawer(drawerPanel);
            return true;
        });
        toolbar.setNavigationOnClickListener(view -> drawer.openDrawer(drawerPanel));
        // DrawerLayout hands a touch nothing in the menu takes (its header, clock, gaps) to the page under it.
        // A touch listener rather than clickable, which would make TalkBack read the whole menu as one button.
        drawerPanel.setOnTouchListener((view, event) -> true);
        applyMenuSide();
        applyTabNames();
        applyAppName();

        navigation.setNavigationItemSelectedListener(item -> {
            drawer.closeDrawer(drawerPanel);
            if (item.getItemId() == R.id.nav_settings) {
                openSettings();
                return false;
            }
            for (Map.Entry<Service, MenuItem> entry : navItems.entrySet()) {
                if (entry.getValue() == item) {
                    selectService(entry.getKey());
                }
            }
            return true;
        });

        troubleshooting.setNavigationItemSelectedListener(item -> {
            drawer.closeDrawer(drawerPanel);
            int id = item.getItemId();
            if (id == R.id.nav_refresh) {
                refresh.setRefreshing(true);
                webViews.get(active).reload();
            } else if (id == R.id.nav_check_connection) {
                checkConnection();
            } else if (id == R.id.nav_pinch_zoom) {
                togglePinchZoom();
            } else {
                choosePageWidth();
            }
            return false;
        });

        // The locale's own date order; TextClock picks 12 or 24 hours from the phone's setting.
        Locale locale = getResources().getConfiguration().getLocales().get(0);
        TextClock clock = findViewById(R.id.clock);
        clock.setFormat12Hour(DateFormat.getBestDateTimePattern(locale, "yMMMdhmm"));
        clock.setFormat24Hour(DateFormat.getBestDateTimePattern(locale, "yMMMdHHmm"));

        // From when the drawer starts to open until it's closed
        nowPlaying = new NowPlaying(this, findViewById(R.id.now_playing), checks, () -> webViews.get(Service.JELLYFIN));
        drawer.addDrawerListener(
            new DrawerLayout.SimpleDrawerListener() {
                @Override
                public void onDrawerSlide(View drawerView, float slideOffset) {
                    if (slideOffset > 0) {
                        nowPlaying.start();
                    }
                }

                @Override
                public void onDrawerClosed(View drawerView) {
                    nowPlaying.stop();
                }
            }
        );

        exitButton.setOnClickListener(view ->
            new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.exit_app_title)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.exit, (dialog, which) -> finish())
                .show()
        );
        openSettings.setOnClickListener(view -> openSettings());
        findViewById(R.id.page_error_retry).setOnClickListener(view -> {
            refresh.setRefreshing(true);
            webViews.get(active).reload();
        });
        findViewById(R.id.page_error_wifi).setOnClickListener(view -> {
            try {
                startActivity(wifiSettings);
            } catch (ActivityNotFoundException ignored) {}
        });

        getOnBackPressedDispatcher().addCallback(
            this,
            new OnBackPressedCallback(true) {
                @Override
                public void handleOnBackPressed() {
                    onBack();
                }
            }
        );
    }

    /** Adds, drops or reloads WebViews to match the settings. Returns whether any changed. */
    private boolean syncPages(Bundle savedInstanceState) {
        hosts = new ArrayList<>();
        for (int server : App.namedServers(this)) {
            hosts.add(App.host(this, server));
        }
        boolean changed = false;
        List<Service> services = Service.all(this);
        // Deleted tabs too, so their WebViews go
        List<Service> checked = new ArrayList<>(services);
        for (Service service : urls.keySet()) {
            if (!services.contains(service)) {
                checked.add(service);
            }
        }
        for (Service service : checked) {
            String url = services.contains(service) ? service.url(this) : null;
            if (Objects.equals(url, urls.get(service))) {
                continue;
            }
            changed = true;
            WebView old = webViews.remove(service);
            errors.remove(service);
            if (old != null) {
                pages.removeView(old);
                old.destroy();
            }
            if (url == null) {
                urls.remove(service);
                continue;
            }
            WebView webView = createWebView(service);
            // After a recreate (theme, language), each tab goes back to its page.
            Bundle state = savedInstanceState == null ? null : savedInstanceState.getBundle(service.key);
            if (state == null || !url.equals(state.getString(STATE_URL)) || webView.restoreState(state) == null) {
                webView.loadUrl(url);
            }
            // Underneath the empty and error views
            pages.addView(webView, 0);
            webViews.put(service, webView);
            urls.put(service, url);
        }
        return changed;
    }

    private void showPages() {
        shown = shownServices();
        shownEdits = Service.edits();
        if (!webViews.containsKey(active)) {
            active = shown.isEmpty() ? null : shown.get(0);
        }
        tabs.removeAllTabs();
        Menu menu = navigation.getMenu();
        menu.clear();
        navItems.clear();
        for (int i = 0; i < shown.size(); i++) {
            Service service = shown.get(i);
            // Unique ids, since NavigationView checks by id. Added before the tab, whose selection checks it.
            navItems.put(service, menu.add(Menu.NONE, i + 1, i, service.label(this)).setIcon(listIcon(service)).setCheckable(true));
            menu.setGroupCheckable(Menu.NONE, true, true);
            // For TalkBack and the tooltip, also while only the icon shows
            TabLayout.Tab tab = tabs.newTab().setText(service.label(this)).setContentDescription(service.label(this)).setIcon(listIcon(service)).setTag(service);
            tabs.addTab(tab, service == active);
        }
        // Settings, after the tabs in the same list
        getMenuInflater().inflate(R.menu.drawer_app, menu);
        empty.setVisibility(active == null ? View.VISIBLE : View.GONE);
        refresh.setEnabled(active != null);
        // Without tabs: no tab to troubleshoot
        troubleshooting.setVisibility(active == null ? View.GONE : View.VISIBLE);
        if (active != null) {
            selectService(active);
        }
        showPageError();
    }

    /** For the tab bar and drawer, which tint every icon. Symbols take the tint; logos and images don't. */
    private Drawable listIcon(Service service) {
        Drawable icon = service.icon(this);
        return service.isLogo() ? new Logo(icon) : icon;
    }

    /** Ignores tinting. No constant state, so NavigationView can't tint a copy instead. */
    private static final class Logo extends InsetDrawable {

        Logo(Drawable logo) {
            super(logo, 0);
        }

        @Override
        public void setTintList(ColorStateList tint) {}

        @Override
        public ConstantState getConstantState() {
            return null;
        }
    }

    private List<Service> shownServices() {
        List<Service> services = new ArrayList<>();
        for (Service service : Service.all(this)) {
            if (webViews.containsKey(service)) {
                services.add(service);
            }
        }
        return services;
    }

    private WebView createWebView(Service service) {
        WebView webView = new WebView(this);
        webView.setLayoutParams(new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        webView.setBackgroundColor(surface);
        webView.setVisibility(View.GONE);
        ViewCompat.setImportantForAutofill(webView, View.IMPORTANT_FOR_AUTOFILL_YES);
        ScrollTop scrollTop = new ScrollTop();
        webView.setTag(scrollTop);
        webView.addJavascriptInterface(scrollTop, "BruckerrScrollTop");
        // From a second finger until the last lifts. Not cleared on the next down: SwipeRefreshLayout sees it first,
        // and would skip noting where that touch started.
        webView.setOnTouchListener((view, event) -> {
            int action = event.getActionMasked();
            if (event.getPointerCount() > 1) {
                scrollTop.pinching = true;
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                scrollTop.pinching = false;
            }
            return false;
        });
        LoginForms loginForms = new LoginForms(this, webView, service);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDisplayZoomControls(false);
        applyPageOptions(service, webView);

        webView.setWebChromeClient(new WebChromeClient());
        webView.setWebViewClient(
            new WebViewClient() {
                @Override
                public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                    Uri url = request.getUrl();
                    for (String host : hosts) {
                        if (host.equalsIgnoreCase(url.getHost())) {
                            return false;
                        }
                    }
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, url));
                    } catch (ActivityNotFoundException ignored) {}
                    return true;
                }

                @Override
                public void onPageStarted(WebView view, String url, Bitmap favicon) {
                    scrollTop.atTop = true;
                    loginForms.onPageStarted();
                    errors.remove(service);
                    showPageError();
                }

                @Override
                public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                    if (request.isForMainFrame()) {
                        errors.put(service, errorReason(error));
                        showPageError();
                    }
                }

                @Override
                public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError error) {
                    super.onReceivedSslError(view, handler, error);
                    errors.put(service, getString(R.string.https_failed));
                    showPageError();
                }

                // As soon as the page shows, so it relayouts early. Again when it's done, in case it was too soon.
                @Override
                public void onPageCommitVisible(WebView view, String url) {
                    fitViewport(service, view);
                }

                @Override
                public void onPageFinished(WebView view, String url) {
                    fitViewport(service, view);
                    view.evaluateJavascript(TRACK_SCROLL_TOP, null);
                    loginForms.onPageFinished(url);
                    if (view == webViews.get(active)) {
                        refresh.setRefreshing(false);
                    }
                }
            }
        );
        return webView;
    }

    /** The tab's Pinch to zoom and Page width settings. Page width's layout is VIEWPORT's. */
    private void applyPageOptions(Service service, WebView webView) {
        WebSettings settings = webView.getSettings();
        settings.setBuiltInZoomControls(service.pinchZoom(this));
        // Without it, the viewport tag's width is ignored.
        settings.setUseWideViewPort(service.pageWidth(this) != 100);
    }

    /** Runs VIEWPORT. Page width is in percent of the pages' width; VIEWPORT gets it in CSS pixels. */
    private void fitViewport(Service service, WebView webView) {
        boolean zoom = service.pinchZoom(this);
        int percent = service.pageWidth(this);
        int width = 0;
        if (percent != 100) {
            float dp = pages.getWidth() > 0 ? pages.getWidth() / getResources().getDisplayMetrics().density : getResources().getConfiguration().screenWidthDp;
            width = Math.round(dp * percent / 100);
        }
        // Not formatted(), which is Android 14+. ROOT keeps the digits ASCII.
        webView.evaluateJavascript(String.format(Locale.ROOT, VIEWPORT, zoom, width, percent), null);
    }

    /** Turning it on works on the page as it is, so it keeps what's open. Off loads the page again. */
    private void togglePinchZoom() {
        WebView webView = webViews.get(active);
        boolean on = !active.pinchZoom(this);
        active.setPinchZoom(this, on);
        showPageOptions();
        applyPageOptions(active, webView);
        if (on) {
            fitViewport(active, webView);
        } else {
            loadAgain(webView);
        }
    }

    /** Like Settings' choices. Loads the page again with the new width. */
    private void choosePageWidth() {
        Service service = active;
        new MaterialAlertDialogBuilder(this)
            .setTitle(R.string.page_width)
            .setSingleChoiceItems(R.array.page_widths, service.pageWidthIndex(this), (dialog, which) -> {
                dialog.dismiss();
                WebView webView = webViews.get(service);
                // Dropped if the tab went meanwhile, or the width is the same
                if (webView == null || Service.PAGE_WIDTHS[which] == service.pageWidth(this)) {
                    return;
                }
                service.setPageWidth(this, Service.PAGE_WIDTHS[which]);
                applyPageOptions(service, webView);
                if (service == active) {
                    showPageOptions();
                }
                loadAgain(webView);
            })
            .setNegativeButton(android.R.string.cancel, null)
            .show();
    }

    /**
     * A page can't be put back the way it was, so it loads again. A load, not reload(), which would bring back the
     * old zoom, maybe one that can't be zoomed out of now.
     */
    private void loadAgain(WebView webView) {
        refresh.setRefreshing(true);
        String url = webView.getUrl();
        if (url == null) {
            webView.reload();
        } else {
            webView.loadUrl(url);
        }
    }

    /** The drawer's Pinch to zoom and Page width, for the showing tab */
    private void showPageOptions() {
        showSwitch(R.id.nav_pinch_zoom, active.pinchZoom(this));
        MenuItem item = troubleshooting.getMenu().findItem(R.id.nav_page_width);
        CharSequence value = getResources().getStringArray(R.array.page_widths)[active.pageWidthIndex(this)];
        ((TextView) item.getActionView().findViewById(R.id.value)).setText(value);
        // The value is hidden from TalkBack, so the item says it.
        MenuItemCompat.setContentDescription(item, getString(R.string.item_value, item.getTitle(), value));
    }

    /** The switch is hidden from TalkBack, so the item says its state. */
    private void showSwitch(int id, boolean on) {
        MenuItem item = troubleshooting.getMenu().findItem(id);
        MaterialSwitch toggle = (MaterialSwitch) item.getActionView();
        toggle.setChecked(on);
        SettingsActivity.showIconWhenOn(toggle, R.drawable.ic_check);
        MenuItemCompat.setContentDescription(item, getString(on ? R.string.switch_on : R.string.switch_off, item.getTitle()));
    }

    /** Off Wi-Fi, every tab shows it right away, without waiting for its page to fail. */
    private void showPageError() {
        boolean offline = !wifi;
        String reason = errors.get(active);
        boolean show = active != null && (offline || reason != null);
        pageError.setVisibility(show ? View.VISIBLE : View.GONE);
        if (!show) {
            return;
        }
        ((ImageView) findViewById(R.id.page_error_icon)).setImageDrawable(active.icon(this));
        ((TextView) findViewById(R.id.page_error_title)).setText(getString(R.string.cant_reach, active.label(this)));
        ((TextView) findViewById(R.id.page_error_reason)).setText(offline ? getString(R.string.connect_to_wifi) : reason);
        ((TextView) findViewById(R.id.page_error_address)).setText(urls.get(active));
        findViewById(R.id.page_error_retry).setVisibility(offline ? View.GONE : View.VISIBLE);
        findViewById(R.id.page_error_wifi).setVisibility(offline && wifiSettings != null ? View.VISIBLE : View.GONE);
    }

    private void onWifi(boolean wifi) {
        if (isDestroyed() || wifi == this.wifi) {
            return;
        }
        this.wifi = wifi;
        showPageError();
    }

    private String errorReason(WebResourceError error) {
        switch (error.getErrorCode()) {
            case WebViewClient.ERROR_HOST_LOOKUP:
                return getString(R.string.host_not_found);
            case WebViewClient.ERROR_CONNECT:
                return getString(R.string.nothing_answering);
            case WebViewClient.ERROR_TIMEOUT:
                return getString(R.string.timed_out);
            case WebViewClient.ERROR_FAILED_SSL_HANDSHAKE:
                return getString(R.string.https_failed);
            default:
                return error.getDescription().toString();
        }
    }

    private void checkConnection() {
        Service service = active;
        String address = urls.get(service);
        CharSequence label = service.label(this);
        Snackbar checking = Snackbars.make(pages, getString(R.string.check_result, label, getString(R.string.checking)), Snackbar.LENGTH_INDEFINITE);
        checking.show();
        checks.execute(() -> {
            ConnectionCheck.Result result = ConnectionCheck.run(this, address);
            runOnUiThread(() -> {
                // Dropped if the tab was turned off, deleted or moved since
                if (isDestroyed() || !address.equals(urls.get(service))) {
                    checking.dismiss();
                    return;
                }
                checking.setText(getString(R.string.check_result, label, result.message())).setDuration(Snackbar.LENGTH_LONG).show();
            });
        });
    }

    private void openSettings() {
        startActivity(new Intent(this, SettingsActivity.class));
    }

    private void applyMenuSide() {
        boolean left = App.menuOnLeft(this);
        DrawerLayout.LayoutParams params = (DrawerLayout.LayoutParams) drawerPanel.getLayoutParams();
        params.gravity = left ? Gravity.LEFT : Gravity.RIGHT;
        drawerPanel.setLayoutParams(params);
        drawerPanel.setBackgroundResource(left ? R.drawable.drawer_background_left : R.drawable.drawer_background_right);
        toolbar.setNavigationIcon(left ? AppCompatResources.getDrawable(this, R.drawable.ic_menu) : null);
        toolbar.setNavigationContentDescription(R.string.open_menu);
        toolbar.getMenu().findItem(R.id.open_menu).setVisible(!left);
    }

    /** Scrollable while only the active tab is named: auto mode makes every tab as wide as the widest. */
    private void applyTabNames() {
        tabs.setTabMode(App.activeTabNameOnly(this) ? TabLayout.MODE_SCROLLABLE : TabLayout.MODE_AUTO);
        showTabNames();
    }

    private void applyAppName() {
        ((TextView) navigation.getHeaderView(0).findViewById(R.id.app_name)).setText(App.appName(this));
    }

    private void showTabNames() {
        boolean activeOnly = App.activeTabNameOnly(this);
        for (int i = 0; i < tabs.getTabCount(); i++) {
            TabLayout.Tab tab = tabs.getTabAt(i);
            Service service = (Service) tab.getTag();
            tab.setText(!activeOnly || service == active ? service.label(this) : null);
        }
    }

    private void selectService(Service service) {
        active = service;
        refresh.setRefreshing(false);
        showPageError();
        for (Map.Entry<Service, WebView> entry : webViews.entrySet()) {
            entry.getValue().setVisibility(entry.getKey() == service ? View.VISIBLE : View.GONE);
        }

        for (int i = 0; i < tabs.getTabCount(); i++) {
            TabLayout.Tab tab = tabs.getTabAt(i);
            if (tab != null && tab.getTag() == service && !tab.isSelected()) {
                tab.select();
            }
        }
        navigation.setCheckedItem(navItems.get(service));
        showTabNames();
        showTabInfo();
        showPageOptions();
    }

    /** Settings changes reach here through showPages, which selects the tab again. */
    private void showTabInfo() {
        View info = troubleshooting.getHeaderView(0);
        boolean https = App.https(this, active.server(this));
        ((ImageView) info.findViewById(R.id.tab_address_icon)).setImageResource(https ? R.drawable.ic_lock : R.drawable.ic_lock_open_right);
        TextView address = info.findViewById(R.id.tab_address);
        address.setText(getString(R.string.host_port, active.host(this), active.port(this)));
        // The lock is hidden from TalkBack, so the address says it.
        address.setContentDescription(getString(https ? R.string.address_https : R.string.address_no_https, address.getText()));
    }

    private static final class ScrollTop {

        volatile boolean atTop = true;
        /** A pinch isn't a pull to refresh. Only touched on the main thread. */
        boolean pinching;

        @JavascriptInterface
        public void set(boolean atTop) {
            this.atTop = atTop;
        }
    }

    private void onBack() {
        if (drawer.isDrawerOpen(drawerPanel)) {
            drawer.closeDrawer(drawerPanel);
            return;
        }

        WebView webView = active == null ? null : webViews.get(active);
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else if (exitArmed) {
            finish();
        } else {
            exitArmed = true;
            Toast.makeText(this, R.string.press_back_again, Toast.LENGTH_SHORT).show();
            handler.postDelayed(disarmExit, EXIT_PROMPT_DURATION);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_ACTIVE, active == null ? null : active.key);
        for (Map.Entry<Service, WebView> entry : webViews.entrySet()) {
            Bundle state = new Bundle();
            entry.getValue().saveState(state);
            state.putString(STATE_URL, urls.get(entry.getKey()));
            outState.putBundle(entry.getKey().key, state);
        }
    }

    @Override
    protected void onRestart() {
        super.onRestart();
        // Back from Settings or the background: rebuild only if a setting, the order or a tab changed.
        if (syncPages(null) || !shownServices().equals(shown) || Service.edits() != shownEdits) {
            showPages();
        }
        applyMenuSide();
        applyTabNames();
        applyAppName();
        reloadIfRequested();
    }

    private void reloadIfRequested() {
        if (App.takeReloadRequest()) {
            for (WebView webView : webViews.values()) {
                webView.reload();
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        for (WebView webView : webViews.values()) {
            webView.onResume();
        }
        // Resumed with the drawer open, or recreated open after a theme change
        if (drawer.isDrawerOpen(drawerPanel)) {
            nowPlaying.start();
        }
    }

    @Override
    protected void onPause() {
        nowPlaying.stop();
        for (WebView webView : webViews.values()) {
            webView.onPause();
        }
        CookieManager.getInstance().flush();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        connectivity.unregisterNetworkCallback(networkCallback);
        handler.removeCallbacks(disarmExit);
        nowPlaying.stop();
        checks.shutdownNow();
        for (WebView webView : webViews.values()) {
            webView.destroy();
        }
        super.onDestroy();
    }
}
