package com.mikebrucker.bruckerr;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import androidx.appcompat.app.AppCompatDelegate;
import com.google.android.material.color.DynamicColors;
import com.google.android.material.color.DynamicColorsOptions;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public class App extends Application {

    static final int DEFAULT_SERVER = 0;
    /** The default included. Settings hides Add server once reached. */
    static final int MAX_SERVERS = 16;

    private static final String PREFS = "settings";
    private static final String NIGHT_MODE = "night_mode";
    private static final String ACCENT = "accent";
    private static final String CUSTOM_ACCENT = "custom_accent";
    private static final String HOST = "host";
    private static final String SERVERS = "servers";
    private static final String SERVER_NEXT_ID = "server_next_id";
    private static final String HTTPS = "https";
    private static final String MENU_LEFT = "menu_left";
    private static final String ACTIVE_TAB_NAME_ONLY = "active_tab_name_only";
    private static final String APP_NAME = "app_name";

    private static boolean reloadRequested = false;
    /** The open screens, so a new accent can recreate them, like AppCompat does for the theme */
    private static final Set<Activity> activities = new HashSet<>();

    @Override
    public void onCreate() {
        super.onCreate();
        registerActivityLifecycleCallbacks(
            new ActivityLifecycleCallbacks() {
                // Per screen, not applyToActivitiesIfAvailable, whose options are fixed, so each opens in the saved
                // accent. Android 10+ only, but Material You colors are Android 12+.
                @Override
                public void onActivityPreCreated(Activity activity, Bundle savedInstanceState) {
                    DynamicColorsOptions.Builder options = new DynamicColorsOptions.Builder();
                    Integer accent = accent(activity);
                    if (accent != null) {
                        options.setContentBasedSource(accent);
                    }
                    DynamicColors.applyToActivityIfAvailable(activity, options.build());
                }

                @Override
                public void onActivityCreated(Activity activity, Bundle savedInstanceState) {
                    activities.add(activity);
                }

                @Override
                public void onActivityDestroyed(Activity activity) {
                    activities.remove(activity);
                }

                @Override
                public void onActivityStarted(Activity activity) {}

                @Override
                public void onActivityResumed(Activity activity) {}

                @Override
                public void onActivityPaused(Activity activity) {}

                @Override
                public void onActivityStopped(Activity activity) {}

                @Override
                public void onActivitySaveInstanceState(Activity activity, Bundle outState) {}
            }
        );
        // Before any activity starts, so the first one opens in the saved theme without a recreate.
        AppCompatDelegate.setDefaultNightMode(prefs(this).getInt(NIGHT_MODE, AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM));
    }

    static void setNightMode(Context context, int mode) {
        prefs(context).edit().putInt(NIGHT_MODE, mode).apply();
        AppCompatDelegate.setDefaultNightMode(mode);
    }

    /** The seed Material builds the app's colors from. Null follows the wallpaper. */
    static Integer accent(Context context) {
        SharedPreferences prefs = prefs(context);
        return prefs.contains(ACCENT) ? prefs.getInt(ACCENT, 0) : null;
    }

    /** Recreates the open screens, since a screen takes its colors as it opens. */
    static void setAccent(Context context, Integer accent) {
        if (Objects.equals(accent, accent(context))) {
            return;
        }
        SharedPreferences.Editor editor = prefs(context).edit();
        (accent == null ? editor.remove(ACCENT) : editor.putInt(ACCENT, accent)).apply();
        for (Activity activity : new ArrayList<>(activities)) {
            activity.recreate();
        }
    }

    /** The last custom accent, kept after picking another, so Custom opens on it. Null if none yet. */
    static Integer customAccent(Context context) {
        SharedPreferences prefs = prefs(context);
        return prefs.contains(CUSTOM_ACCENT) ? prefs.getInt(CUSTOM_ACCENT, 0) : null;
    }

    static void setCustomAccent(Context context, int accent) {
        prefs(context).edit().putInt(CUSTOM_ACCENT, accent).apply();
    }

    static List<Integer> servers(Context context) {
        List<Integer> servers = new ArrayList<>(List.of(DEFAULT_SERVER));
        for (String id : prefs(context).getString(SERVERS, "").split(",")) {
            if (!id.isEmpty()) {
                servers.add(Integer.valueOf(id));
            }
        }
        return servers;
    }

    /** Servers with a host set. */
    static List<Integer> namedServers(Context context) {
        List<Integer> named = new ArrayList<>();
        for (int server : servers(context)) {
            if (!host(context, server).isEmpty()) {
                named.add(server);
            }
        }
        return named;
    }

    static String host(Context context, int server) {
        return prefs(context).getString(hostKey(server), "");
    }

    static void setHost(Context context, int server, String host) {
        prefs(context).edit().putString(hostKey(server), host).apply();
    }

    static boolean hostTaken(Context context, String host, int except) {
        for (int server : servers(context)) {
            if (server != except && !host.trim().isEmpty() && host(context, server).equalsIgnoreCase(host.trim())) {
                return true;
            }
        }
        return false;
    }

    static int addServer(Context context) {
        int id = prefs(context).getInt(SERVER_NEXT_ID, 1);
        List<Integer> servers = servers(context);
        servers.add(id);
        saveServers(context, servers);
        prefs(context).edit().putInt(SERVER_NEXT_ID, id + 1).apply();
        return id;
    }

    /** Its tabs are deleted separately. */
    static void removeServer(Context context, int server) {
        List<Integer> servers = servers(context);
        servers.remove(Integer.valueOf(server));
        saveServers(context, servers);
        prefs(context).edit().remove(hostKey(server)).remove(httpsKey(server)).apply();
    }

    /** The default is always first, so only the others are saved. */
    private static void saveServers(Context context, List<Integer> servers) {
        List<String> ids = new ArrayList<>();
        for (int server : servers.subList(1, servers.size())) {
            ids.add(String.valueOf(server));
        }
        prefs(context).edit().putString(SERVERS, String.join(",", ids)).apply();
    }

    /** The default keeps the single-server pref, so its host carries over. */
    private static String hostKey(int server) {
        return server == DEFAULT_SERVER ? HOST : HOST + "_" + server;
    }

    static boolean https(Context context, int server) {
        return prefs(context).getBoolean(httpsKey(server), false);
    }

    static void setHttps(Context context, int server, boolean https) {
        prefs(context).edit().putBoolean(httpsKey(server), https).apply();
    }

    /** The default keeps the old app-wide pref, so its setting carries over. */
    private static String httpsKey(int server) {
        return server == DEFAULT_SERVER ? HTTPS : HTTPS + "_" + server;
    }

    static boolean menuOnLeft(Context context) {
        return prefs(context).getBoolean(MENU_LEFT, false);
    }

    static void setMenuOnLeft(Context context, boolean left) {
        prefs(context).edit().putBoolean(MENU_LEFT, left).apply();
    }

    static boolean activeTabNameOnly(Context context) {
        return prefs(context).getBoolean(ACTIVE_TAB_NAME_ONLY, false);
    }

    static void setActiveTabNameOnly(Context context, boolean only) {
        prefs(context).edit().putBoolean(ACTIVE_TAB_NAME_ONLY, only).apply();
    }

    /** The name the menu shows: the one set in Settings, else the app's own. */
    static String appName(Context context) {
        return prefs(context).getString(APP_NAME, context.getString(R.string.app_name));
    }

    /** The app's own name clears the setting, so it's only saved while different. */
    static void setAppName(Context context, String name) {
        SharedPreferences.Editor editor = prefs(context).edit();
        (name.equals(context.getString(R.string.app_name)) ? editor.remove(APP_NAME) : editor.putString(APP_NAME, name)).apply();
    }

    static void requestReload() {
        reloadRequested = true;
    }

    static boolean takeReloadRequest() {
        boolean requested = reloadRequested;
        reloadRequested = false;
        return requested;
    }

    static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
