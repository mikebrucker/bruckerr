package com.mikebrucker.bruckerr;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import androidx.appcompat.content.res.AppCompatResources;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** A tab: one of the apps below, or a custom tab. */
public final class Service {

    /** Not private: the drawer's Now playing reads its page's sign-in. */
    static final Service JELLYFIN =new Service("jellyfin", R.string.jellyfin, null, R.drawable.ic_jellyfin, 8096);
    private static final Service SEERR = new Service("seerr", R.string.seerr, null, R.drawable.ic_seerr, 5055);
    private static final Service SONARR = new Service("sonarr", R.string.sonarr, null, R.drawable.ic_sonarr, 8989);
    private static final Service RADARR = new Service("radarr", R.string.radarr, null, R.drawable.ic_radarr, 7878);
    private static final Service LIDARR = new Service("lidarr", R.string.lidarr, null, R.drawable.ic_lidarr, 8686);
    private static final Service SPORTARR = new Service("sportarr", R.string.sportarr, null, R.drawable.ic_sportarr, 1867);
    private static final Service PROWLARR = new Service("prowlarr", R.string.prowlarr, null, R.drawable.ic_prowlarr, 9696);
    private static final Service QBITTORRENT = new Service("qbittorrent", R.string.qbittorrent, null, R.drawable.ic_qbittorrent, 8080);
    /** qBittorrent's alternative web UI, served on qBittorrent's own port */
    private static final Service VUETORRENT = new Service("vuetorrent", R.string.vuetorrent, null, R.drawable.ic_vuetorrent, 8080);
    private static final Service FLARESOLVERR = new Service("flaresolverr", R.string.flaresolverr, null, R.drawable.ic_flaresolverr, 8191);
    private static final Service TDARR = new Service("tdarr", R.string.tdarr, null, R.drawable.ic_tdarr, 8265);
    /** The apps Add tab offers, one tab each, in their default order */
    public static final List<Service> MAIN = List.of(JELLYFIN, SEERR, SONARR, RADARR, LIDARR, SPORTARR, PROWLARR, QBITTORRENT, VUETORRENT, FLARESOLVERR, TDARR);

    /** Apps and custom tabs together. Settings hides Add tab once reached. */
    public static final int MAX_TABS = 48;
    /** Page width's choices, in percent. 2.5x reaches most sites' desktop layout on a phone held upright. */
    public static final int[] PAGE_WIDTHS = {100, 150, 200, 250};
    /**
     * Saved by key, since resource ids change between builds. CUSTOM_ICONS and CUSTOM_ICON_LABELS follow this
     * order. Never "image", which is IMAGE_ICON's.
     */
    public static final String[] CUSTOM_ICON_KEYS = {
        "movie", "live_tv", "music_note", "headphones", "menu_book", "photo_library",
        "download", "videocam", "dns", "home", "dashboard", "search",
        "storage", "folder", "shield", "vpn_key", "lan", "router",
        "insights", "podcasts", "sports_esports", "subtitles", "notifications", "terminal",
        "tv", "radio", "album", "mic", "rss_feed", "cast",
        "upload", "sync", "database", "inventory_2", "description", "bookmark",
        "monitoring", "speed", "memory", "hub", "wifi", "code",
        "mail", "chat", "calendar_month", "schedule", "lightbulb", "smart_toy",
    };
    public static final int[] CUSTOM_ICONS = {
        R.drawable.ic_tab_movie, R.drawable.ic_tab_live_tv, R.drawable.ic_tab_music_note, R.drawable.ic_tab_headphones, R.drawable.ic_tab_menu_book, R.drawable.ic_tab_photo_library,
        R.drawable.ic_tab_download, R.drawable.ic_tab_videocam, R.drawable.ic_tab_dns, R.drawable.ic_tab_home, R.drawable.ic_tab_dashboard, R.drawable.ic_tab_search,
        R.drawable.ic_tab_storage, R.drawable.ic_tab_folder, R.drawable.ic_tab_shield, R.drawable.ic_tab_vpn_key, R.drawable.ic_tab_lan, R.drawable.ic_tab_router,
        R.drawable.ic_tab_insights, R.drawable.ic_tab_podcasts, R.drawable.ic_tab_sports_esports, R.drawable.ic_tab_subtitles, R.drawable.ic_tab_notifications, R.drawable.ic_tab_terminal,
        R.drawable.ic_tab_tv, R.drawable.ic_tab_radio, R.drawable.ic_tab_album, R.drawable.ic_tab_mic, R.drawable.ic_tab_rss_feed, R.drawable.ic_tab_cast,
        R.drawable.ic_tab_upload, R.drawable.ic_tab_sync, R.drawable.ic_tab_database, R.drawable.ic_tab_inventory_2, R.drawable.ic_tab_description, R.drawable.ic_tab_bookmark,
        R.drawable.ic_tab_monitoring, R.drawable.ic_tab_speed, R.drawable.ic_tab_memory, R.drawable.ic_tab_hub, R.drawable.ic_tab_wifi, R.drawable.ic_tab_code,
        R.drawable.ic_tab_mail, R.drawable.ic_tab_chat, R.drawable.ic_tab_calendar_month, R.drawable.ic_tab_schedule, R.drawable.ic_tab_lightbulb, R.drawable.ic_tab_smart_toy,
    };
    public static final int[] CUSTOM_ICON_LABELS = {
        R.string.icon_movie, R.string.icon_live_tv, R.string.icon_music_note, R.string.icon_headphones, R.string.icon_menu_book, R.string.icon_photo_library,
        R.string.icon_download, R.string.icon_videocam, R.string.icon_dns, R.string.icon_home, R.string.icon_dashboard, R.string.icon_search,
        R.string.icon_storage, R.string.icon_folder, R.string.icon_shield, R.string.icon_vpn_key, R.string.icon_lan, R.string.icon_router,
        R.string.icon_insights, R.string.icon_podcasts, R.string.icon_sports_esports, R.string.icon_subtitles, R.string.icon_notifications, R.string.icon_terminal,
        R.string.icon_tv, R.string.icon_radio, R.string.icon_album, R.string.icon_mic, R.string.icon_rss_feed, R.string.icon_cast,
        R.string.icon_upload, R.string.icon_sync, R.string.icon_database, R.string.icon_inventory_2, R.string.icon_description, R.string.icon_bookmark,
        R.string.icon_monitoring, R.string.icon_speed, R.string.icon_memory, R.string.icon_hub, R.string.icon_wifi, R.string.icon_code,
        R.string.icon_mail, R.string.icon_chat, R.string.icon_calendar_month, R.string.icon_schedule, R.string.icon_lightbulb, R.string.icon_smart_toy,
    };
    /** The icon key of a custom tab with its own image (TabImage) */
    private static final String IMAGE_ICON = "image";
    private static final String MAIN_TABS = "main_tabs";
    private static final String CUSTOM_TABS = "custom_tabs";
    private static final String CUSTOM_NEXT_ID = "custom_next_id";
    private static final String TAB_ORDER = "tab_order";

    /** Loaded once per process, so every screen shares the same objects and can compare them with ==. */
    private static List<Service> main;
    private static List<Service> custom;

    /** Bumped by each in-place edit, so MainActivity notices new names and icons */
    private static int edits;

    /** Names its prefs and its saved state */
    public final String key;
    private final int labelRes;
    private String name;
    /** For a tab with its own image, the first Symbol, shown if the image is gone */
    private int iconRes;
    public int defaultPort;
    /** A CUSTOM_ICON_KEYS entry or IMAGE_ICON; null for the apps */
    String iconKey;
    private Bitmap image;

    private Service(String key, int labelRes, String name, int iconRes, int defaultPort) {
        this(key, labelRes, name, iconRes, defaultPort, null);
    }

    private Service(String key, int labelRes, String name, int iconRes, int defaultPort, String iconKey) {
        this.key = key;
        this.labelRes = labelRes;
        this.name = name;
        this.iconRes = iconRes;
        this.defaultPort = defaultPort;
        this.iconKey = iconKey;
    }

    /** Every tab, on or off, in tab order */
    public static List<Service> all(Context context) {
        load(context);
        List<Service> all = new ArrayList<>(main);
        all.addAll(custom);
        List<String> order = Arrays.asList(App.prefs(context).getString(TAB_ORDER, "").split(","));
        // Stable, so tabs missing from the order keep theirs
        all.sort(Comparator.comparingInt(service -> {
            int index = order.indexOf(service.key);
            return index < 0 ? Integer.MAX_VALUE : index;
        }));
        return all;
    }

    public static void setOrder(Context context, List<Service> order) {
        List<String> keys = new ArrayList<>();
        for (Service service : order) {
            keys.add(service.key);
        }
        App.prefs(context).edit().putString(TAB_ORDER, String.join(",", keys)).apply();
    }

    public static List<Service> custom(Context context) {
        load(context);
        return Collections.unmodifiableList(custom);
    }

    public static Service find(Context context, String key) {
        for (Service service : all(context)) {
            if (service.key.equals(key)) {
                return service;
            }
        }
        return null;
    }

    public static boolean nameTaken(Context context, String name, Service except) {
        for (Service service : all(context)) {
            if (service != except && service.label(context).toString().trim().equalsIgnoreCase(name.trim())) {
                return true;
            }
        }
        return false;
    }

    public static Service usingPort(Context context, int server, int port, Service except) {
        for (Service service : all(context)) {
            if (service != except && service.server(context) == server && service.port(context) == port) {
                return service;
            }
        }
        return null;
    }

    public int freePort(Context context) {
        return freePort(context, server(context));
    }

    public int freePort(Context context, int server) {
        return freePort(context, server, null);
    }

    /**
     * The default port, or if another tab on the server has it, the next free one up (65535 wraps to 1). except's
     * port counts as free: the tab an edit replaces.
     */
    public int freePort(Context context, int server, Service except) {
        int port = defaultPort;
        Service user;
        while ((user = usingPort(context, server, port, this)) != null && user != except) {
            port = port == 65535 ? 1 : port + 1;
        }
        return port;
    }

    public static void addMain(Context context, Service app, int server, int port) {
        load(context);
        main.add(app);
        main.sort(Comparator.comparingInt(MAIN::indexOf));
        saveMain(context);
        app.setEnabled(context, true);
        app.setServer(context, server);
        app.setPort(context, port);
        moveToEnd(context, app);
    }

    public static Service addCustom(Context context, String name, String iconKey, int server, int port) {
        load(context);
        int id = App.prefs(context).getInt(CUSTOM_NEXT_ID, 0);
        Service service = new Service("custom_" + id, 0, name, iconFor(iconKey), port, iconKey);
        custom.add(service);
        App.prefs(context).edit().putInt(CUSTOM_NEXT_ID, id + 1).apply();
        saveCustom(context);
        service.setEnabled(context, true);
        service.setServer(context, server);
        moveToEnd(context, service);
        return service;
    }

    public static Service addCustom(Context context, String name, Bitmap image, int server, int port) {
        Service service = addCustom(context, name, IMAGE_ICON, server, port);
        service.image = image;
        TabImage.save(context, service.key, image);
        return service;
    }

    /** In place, so the tab keeps its key, switch and page. Deletes an image it had. */
    public void editCustom(Context context, String name, String iconKey, int port) {
        if (hasImage()) {
            TabImage.delete(context, key);
            image = null;
        }
        this.name = name;
        this.iconKey = iconKey;
        iconRes = iconFor(iconKey);
        defaultPort = port;
        saveCustom(context);
        edits++;
    }

    public void editCustom(Context context, String name, Bitmap image, int port) {
        editCustom(context, name, IMAGE_ICON, port);
        this.image = image;
        TabImage.save(context, key, image);
    }

    public void place(Context context, int server, int port) {
        setServer(context, server);
        setPort(context, port);
    }

    /**
     * For an edit that changes what kind of tab it is: the just added replacement takes old's place, on/off and
     * page options, and old is deleted.
     */
    public static void replace(Context context, Service old, Service replacement) {
        List<Service> order = all(context);
        order.remove(replacement);
        order.add(order.indexOf(old), replacement);
        setOrder(context, order);
        replacement.setEnabled(context, old.isEnabled(context));
        replacement.setPinchZoom(context, old.pinchZoom(context));
        replacement.setPageWidth(context, old.pageWidth(context));
        delete(context, old);
    }

    public static int edits() {
        return edits;
    }

    public static void delete(Context context, Service service) {
        load(context);
        if (service.isCustom()) {
            custom.remove(service);
            saveCustom(context);
            if (service.hasImage()) {
                TabImage.delete(context, service.key);
            }
        } else {
            main.remove(service);
            saveMain(context);
        }
        service.removeSettings(context);
    }

    /** Where Settings adds its row */
    private static void moveToEnd(Context context, Service service) {
        List<Service> order = all(context);
        order.remove(service);
        order.add(service);
        setOrder(context, order);
    }

    public boolean isCustom() {
        return iconKey != null;
    }

    boolean hasImage() {
        return IMAGE_ICON.equals(iconKey);
    }

    Bitmap image(Context context) {
        if (hasImage() && image == null) {
            image = TabImage.load(context, key);
        }
        return image;
    }

    /** Whether its icon keeps its own colors: an app's logo or a custom image, not a Symbol */
    public boolean isLogo() {
        return !isCustom() || hasImage();
    }

    /** A new drawable each time */
    public Drawable icon(Context context) {
        Bitmap image = image(context);
        return image != null ? TabImage.drawable(context, image) : AppCompatResources.getDrawable(context, iconRes);
    }

    public CharSequence label(Context context) {
        return name != null ? name : context.getText(labelRes);
    }

    /** On by default: the starting tabs and every added one start on. */
    public boolean isEnabled(Context context) {
        return App.prefs(context).getBoolean(key("enabled"), true);
    }

    public void setEnabled(Context context, boolean enabled) {
        App.prefs(context).edit().putBoolean(key("enabled"), enabled).apply();
    }

    public int port(Context context) {
        return App.prefs(context).getInt(key("port"), defaultPort);
    }

    public void setPort(Context context, int port) {
        App.prefs(context).edit().putInt(key("port"), port).apply();
    }

    public int server(Context context) {
        return App.prefs(context).getInt(key("server"), App.DEFAULT_SERVER);
    }

    private void setServer(Context context, int server) {
        App.prefs(context).edit().putInt(key("server"), server).apply();
    }

    /** Off by default, like a browser's mobile view. Pages that block zooming get it too. */
    public boolean pinchZoom(Context context) {
        return App.prefs(context).getBoolean(key("pinch_zoom"), false);
    }

    public void setPinchZoom(Context context, boolean on) {
        App.prefs(context).edit().putBoolean(key("pinch_zoom"), on).apply();
    }

    /**
     * In percent of the screen: laid out that wide and shown to fit, for pages that don't fit a phone. A
     * PAGE_WIDTHS entry. Double width, the switch before it, carries over as 200.
     */
    public int pageWidth(Context context) {
        SharedPreferences prefs = App.prefs(context);
        return prefs.getInt(key("page_width"), prefs.getBoolean(key("double_width"), false) ? 200 : 100);
    }

    /** Its place in PAGE_WIDTHS, 1x for one no longer offered */
    public int pageWidthIndex(Context context) {
        int percent = pageWidth(context);
        for (int i = 0; i < PAGE_WIDTHS.length; i++) {
            if (PAGE_WIDTHS[i] == percent) {
                return i;
            }
        }
        return 0;
    }

    public void setPageWidth(Context context, int percent) {
        App.prefs(context).edit().putInt(key("page_width"), percent).remove(key("double_width")).apply();
    }

    public String host(Context context) {
        return App.host(context, server(context));
    }

    /** The host while two or more servers have one, else null */
    public String shownHost(Context context) {
        String host = host(context);
        return host.isEmpty() || App.namedServers(context).size() < 2 ? null : host;
    }

    /** "Port 5055", or with two or more servers "nas:5055" */
    public String portLabel(Context context) {
        String host = shownHost(context);
        return host == null ? context.getString(R.string.port_value, port(context)) : context.getString(R.string.host_port, host, port(context));
    }

    /** Null while off or its server has no host */
    public String url(Context context) {
        return host(context).isEmpty() || !isEnabled(context) ? null : address(context);
    }

    /** Like url, but also while off */
    public String address(Context context) {
        return (App.https(context, server(context)) ? "https" : "http") + "://" + host(context) + ":" + port(context) + "/";
    }

    private void removeSettings(Context context) {
        App.prefs(context).edit().remove(key("enabled")).remove(key("port")).remove(key("server")).remove(key("pinch_zoom")).remove(key("page_width")).remove(key("double_width")).apply();
    }

    private String key(String setting) {
        return key + "_" + setting;
    }

    private static int iconFor(String iconKey) {
        return CUSTOM_ICONS[iconIndex(iconKey)];
    }

    /** An icon no longer offered falls back to the first. */
    static int iconIndex(String iconKey) {
        return Math.max(Arrays.asList(CUSTOM_ICON_KEYS).indexOf(iconKey), 0);
    }

    private static Service findMain(String key) {
        for (Service app : MAIN) {
            if (app.key.equals(key)) {
                return app;
            }
        }
        return null;
    }

    /**
     * Once per process. Without main_tabs (a new install, or one from before it), migrates: Prowlarr was always
     * listed, and qBittorrent, VueTorrent and FlareSolverr were custom tabs with their logo.
     */
    private static void load(Context context) {
        if (main != null) {
            return;
        }
        SharedPreferences prefs = App.prefs(context);
        String savedMain = prefs.getString(MAIN_TABS, null);
        boolean first = savedMain == null;
        List<String> mainKeys = new ArrayList<>(savedMain == null ? List.of(SEERR.key, SONARR.key, RADARR.key) : Arrays.asList(savedMain.split(",")));
        if (first && prefs.contains(PROWLARR.key("enabled"))) {
            mainKeys.add(PROWLARR.key);
        }
        List<String> order = new ArrayList<>(Arrays.asList(prefs.getString(TAB_ORDER, "").split(",")));
        custom = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(prefs.getString(CUSTOM_TABS, "[]"));
            for (int i = 0; i < array.length(); i++) {
                JSONObject saved = array.getJSONObject(i);
                String iconKey = saved.getString("icon");
                Service tab = new Service(saved.getString("key"), 0, saved.getString("name"), iconFor(iconKey), saved.getInt("port"), iconKey);
                Service app = first ? findMain(iconKey) : null;
                if (app == null) {
                    custom.add(tab);
                    continue;
                }
                app.setEnabled(context, tab.isEnabled(context));
                app.setPort(context, tab.port(context));
                tab.removeSettings(context);
                mainKeys.add(app.key);
                order.replaceAll(key -> key.equals(tab.key) ? app.key : key);
            }
        } catch (JSONException e) {
            // Unreadable, so start over with the ones read so far.
        }
        main = new ArrayList<>();
        for (Service app : MAIN) {
            if (mainKeys.contains(app.key)) {
                main.add(app);
            }
        }
        if (first) {
            saveMain(context);
            saveCustom(context);
            prefs.edit().putString(TAB_ORDER, String.join(",", order)).apply();
        }
    }

    private static void saveMain(Context context) {
        List<String> keys = new ArrayList<>();
        for (Service app : main) {
            keys.add(app.key);
        }
        App.prefs(context).edit().putString(MAIN_TABS, String.join(",", keys)).apply();
    }

    private static void saveCustom(Context context) {
        JSONArray array = new JSONArray();
        try {
            for (Service service : custom) {
                array.put(new JSONObject().put("key", service.key).put("name", service.name).put("icon", service.iconKey).put("port", service.defaultPort));
            }
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        App.prefs(context).edit().putString(CUSTOM_TABS, array.toString()).apply();
    }
}
