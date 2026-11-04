package com.mikebrucker.bruckerr;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.webkit.WebView;
import android.widget.ImageView;
import android.widget.TextView;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.function.Supplier;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

/** The drawer's Now playing, through Jellyfin's API with the Jellyfin tab's own sign-in. */
final class NowPlaying {

    private static final long INTERVAL = 5000;
    private static final int TIMEOUT = 5000;
    /** Active in the last 16 minutes, as Jellyfin's own dashboard asks */
    private static final String SESSIONS = "Sessions?activeWithinSeconds=960";
    /**
     * The web app's last used sign-in from localStorage, and the server's address (the page's minus web/). Null
     * while signed out or off Jellyfin's page.
     */
    private static final String SIGN_IN = """
        (() => {
            try {
                const server = JSON.parse(localStorage.getItem('jellyfin_credentials')).Servers
                    .filter(server => server.AccessToken && server.UserId)
                    .sort((a, b) => (b.DateLastAccessed || 0) - (a.DateLastAccessed || 0))[0];
                return server ? { address: new URL('..', location.href).href, token: server.AccessToken, userId: server.UserId } : null;
            } catch (e) {
                return null;
            }
        })()
        """;

    private record SignIn(String address, String token, String userId) {}

    /** progress is in thousandths, -1 without a length. about and artUrl may be null. */
    private record Playing(String name, String about, String device, boolean paused, int progress, String artUrl) {}

    private final Activity activity;
    private final Executor executor;
    /** Gives null while the tab is off */
    private final Supplier<WebView> jellyfin;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable next = this::check;
    private final View view;
    private final TextView state;
    private final ImageView art;
    private final TextView name;
    private final TextView about;
    private final TextView device;
    private final LinearProgressIndicator progress;
    private final int artSize;
    private boolean running;
    /** Bumped by stop, so a check under way is dropped */
    private int generation;
    /** Art is only downloaded again when its address changes */
    private Bitmap shownArt;
    private String shownArtUrl;

    NowPlaying(Activity activity, View view, Executor executor, Supplier<WebView> jellyfin) {
        this.activity = activity;
        this.view = view;
        this.executor = executor;
        this.jellyfin = jellyfin;
        state = view.findViewById(R.id.now_playing_state);
        art = view.findViewById(R.id.now_playing_art);
        name = view.findViewById(R.id.now_playing_name);
        about = view.findViewById(R.id.now_playing_about);
        device = view.findViewById(R.id.now_playing_device);
        progress = view.findViewById(R.id.now_playing_progress);
        artSize = art.getMaxHeight();
    }

    void start() {
        if (running) {
            return;
        }
        running = true;
        check();
    }

    void stop() {
        running = false;
        generation++;
        handler.removeCallbacks(next);
    }

    private void check() {
        WebView webView = jellyfin.get();
        if (webView == null) {
            show(null, null);
            return;
        }
        int current = generation;
        webView.evaluateJavascript(SIGN_IN, result -> {
            if (current != generation) {
                return;
            }
            SignIn signIn = signIn(result);
            if (signIn == null) {
                show(null, null);
                handler.postDelayed(next, INTERVAL);
                return;
            }
            String artUrl = shownArtUrl;
            Bitmap art = shownArt;
            executor.execute(() -> {
                Playing playing = fetch(signIn);
                Bitmap newArt = playing == null || playing.artUrl() == null ? null : playing.artUrl().equals(artUrl) ? art : fetchArt(signIn, playing.artUrl());
                activity.runOnUiThread(() -> {
                    if (current != generation) {
                        return;
                    }
                    show(playing, newArt);
                    handler.postDelayed(next, INTERVAL);
                });
            });
        });
    }

    private void show(Playing playing, Bitmap newArt) {
        view.setVisibility(playing == null ? View.GONE : View.VISIBLE);
        // Art that couldn't be downloaded is tried again next time.
        shownArt = newArt;
        shownArtUrl = newArt == null || playing == null ? null : playing.artUrl();
        if (playing == null) {
            return;
        }
        state.setText(playing.paused() ? R.string.now_playing_paused : R.string.now_playing);
        art.setImageBitmap(newArt);
        art.setVisibility(newArt == null ? View.GONE : View.VISIBLE);
        name.setText(playing.name());
        about.setText(playing.about());
        about.setVisibility(playing.about() == null ? View.GONE : View.VISIBLE);
        device.setText(playing.device());
        device.setVisibility(playing.device() == null ? View.GONE : View.VISIBLE);
        progress.setVisibility(playing.progress() < 0 ? View.GONE : View.VISIBLE);
        if (playing.progress() >= 0) {
            progress.setProgressCompat(playing.progress(), true);
        }
    }

    private static SignIn signIn(String result) {
        try {
            Object value = new JSONTokener(result).nextValue();
            if (!(value instanceof JSONObject signIn)) {
                return null;
            }
            return new SignIn(signIn.getString("address"), signIn.getString("token"), signIn.getString("userId"));
        } catch (JSONException e) {
            return null;
        }
    }

    /** Blocking. The user's playing session, else a paused one. Null if none, or on any error. */
    private Playing fetch(SignIn signIn) {
        try {
            JSONArray sessions = new JSONArray(read(signIn, signIn.address() + SESSIONS));
            JSONObject chosen = null;
            for (int i = 0; i < sessions.length(); i++) {
                JSONObject session = sessions.getJSONObject(i);
                if (!session.isNull("NowPlayingItem") && sameId(session.optString("UserId"), signIn.userId()) && (chosen == null || isPaused(chosen) && !isPaused(session))) {
                    chosen = session;
                }
            }
            if (chosen == null) {
                return null;
            }
            JSONObject item = chosen.getJSONObject("NowPlayingItem");
            long length = item.optLong("RunTimeTicks");
            long position = chosen.optJSONObject("PlayState") == null ? 0 : chosen.getJSONObject("PlayState").optLong("PositionTicks");
            int done = length > 0 ? (int) Math.min(1000, Math.max(0, position * 1000 / length)) : -1;
            return new Playing(text(item, "Name"), about(item), text(chosen, "DeviceName"), isPaused(chosen), done, artUrl(signIn, item));
        } catch (IOException | JSONException | IllegalArgumentException e) {
            return null;
        }
    }

    private String about(JSONObject item) {
        switch (item.optString("Type")) {
            case "Episode":
                String series = text(item, "SeriesName");
                return series != null && item.has("ParentIndexNumber") && item.has("IndexNumber")
                    ? activity.getString(R.string.series_episode, series, item.optInt("ParentIndexNumber"), item.optInt("IndexNumber"))
                    : series;
            case "Audio":
                List<String> artists = new ArrayList<>();
                JSONArray names = item.optJSONArray("Artists");
                for (int i = 0; names != null && i < names.length(); i++) {
                    artists.add(names.optString(i));
                }
                return artists.isEmpty() ? text(item, "AlbumArtist") : String.join(", ", artists);
            case "Movie":
                return item.has("ProductionYear") ? String.valueOf(item.optInt("ProductionYear")) : null;
            default:
                return null;
        }
    }

    private String artUrl(SignIn signIn, JSONObject item) {
        String id;
        String tag;
        if (text(item, "SeriesPrimaryImageTag") != null && text(item, "SeriesId") != null) {
            id = text(item, "SeriesId");
            tag = text(item, "SeriesPrimaryImageTag");
        } else if (text(item, "AlbumPrimaryImageTag") != null && text(item, "AlbumId") != null) {
            id = text(item, "AlbumId");
            tag = text(item, "AlbumPrimaryImageTag");
        } else if (item.optJSONObject("ImageTags") != null && text(item.optJSONObject("ImageTags"), "Primary") != null) {
            id = text(item, "Id");
            tag = text(item.optJSONObject("ImageTags"), "Primary");
        } else {
            return null;
        }
        return signIn.address() + "Items/" + id + "/Images/Primary?maxWidth=" + artSize + "&maxHeight=" + artSize + "&tag=" + tag;
    }

    private static Bitmap fetchArt(SignIn signIn, String url) {
        HttpURLConnection connection = null;
        try {
            connection = open(signIn, url);
            try (InputStream in = connection.getInputStream()) {
                return BitmapFactory.decodeStream(in);
            }
        } catch (IOException | IllegalArgumentException e) {
            return null;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private static String read(SignIn signIn, String url) throws IOException {
        HttpURLConnection connection = open(signIn, url);
        try (InputStream in = connection.getInputStream()) {
            ByteArrayOutputStream body = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            for (int count; (count = in.read(buffer)) != -1; ) {
                body.write(buffer, 0, count);
            }
            return body.toString(StandardCharsets.UTF_8.name());
        } finally {
            connection.disconnect();
        }
    }

    /** By the web app's token alone, as Jellyfin's API documents */
    private static HttpURLConnection open(SignIn signIn, String url) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) URI.create(url).toURL().openConnection();
        connection.setConnectTimeout(TIMEOUT);
        connection.setReadTimeout(TIMEOUT);
        connection.setRequestProperty("Authorization", "MediaBrowser Token=\"" + signIn.token() + "\"");
        return connection;
    }

    private static boolean isPaused(JSONObject session) {
        JSONObject playState = session.optJSONObject("PlayState");
        return playState != null && playState.optBoolean("IsPaused");
    }

    /** Jellyfin writes ids without dashes, but compares them either way. */
    private static boolean sameId(String a, String b) {
        return a.replace("-", "").equalsIgnoreCase(b.replace("-", ""));
    }

    /** Null if missing, JSON null or empty. optString alone gives "null" for JSON null. */
    private static String text(JSONObject object, String key) {
        String value = object.isNull(key) ? null : object.optString(key);
        return value == null || value.isEmpty() ? null : value;
    }
}
