package com.mikebrucker.bruckerr;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.Key;
import java.security.KeyStore;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Saved logins, one per site (scheme, host and port), encrypted with an Android Keystore key. The key never
 * leaves the phone, so a login restored from a backup can't be read and is dropped.
 */
final class Logins {

    private static final String PREFS = "logins";
    private static final String KEYSTORE = "AndroidKeyStore";
    private static final String KEY_ALIAS = "logins";
    private static final String CIPHER = "AES/GCM/NoPadding";
    private static final int IV_LENGTH = 12;
    private static final int TAG_BITS = 128;
    private static final String NEVER = "never";

    private Logins() {}

    record Login(String username, String password) {}

    /** Like http://192.168.1.10:7878, port always given. Null if not http(s). */
    static String site(String url) {
        Uri uri = url == null ? null : Uri.parse(url);
        String scheme = uri == null ? null : uri.getScheme();
        if (uri == null || uri.getHost() == null || scheme == null || !("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))) {
            return null;
        }
        scheme = scheme.toLowerCase(Locale.ROOT);
        int port = uri.getPort() != -1 ? uri.getPort() : scheme.equals("https") ? 443 : 80;
        return scheme + "://" + uri.getHost().toLowerCase(Locale.ROOT) + ":" + port;
    }

    /** Never sites included */
    static List<String> sites(Context context) {
        List<String> sites = new ArrayList<>(prefs(context).getAll().keySet());
        sites.sort(null);
        return sites;
    }

    static Login get(Context context, String site) {
        String stored = site == null ? null : prefs(context).getString(site, null);
        if (stored == null || stored.equals(NEVER)) {
            return null;
        }
        try {
            byte[] data = Base64.decode(stored, Base64.NO_WRAP);
            Cipher cipher = Cipher.getInstance(CIPHER);
            cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(TAG_BITS, data, 0, IV_LENGTH));
            JSONObject login = new JSONObject(new String(cipher.doFinal(data, IV_LENGTH, data.length - IV_LENGTH), StandardCharsets.UTF_8));
            return new Login(login.getString("username"), login.getString("password"));
        } catch (AEADBadTagException | JSONException | IllegalArgumentException e) {
            // Another phone's key (a restored backup), or damaged
            remove(context, site);
            return null;
        } catch (GeneralSecurityException | IOException e) {
            // The Keystore failed. Kept, to try again next time.
            return null;
        }
    }

    static void save(Context context, String site, String username, String password) {
        try {
            Cipher cipher = Cipher.getInstance(CIPHER);
            // The Keystore picks a fresh IV for every encryption.
            cipher.init(Cipher.ENCRYPT_MODE, key());
            byte[] login = new JSONObject().put("username", username).put("password", password).toString().getBytes(StandardCharsets.UTF_8);
            byte[] encrypted = cipher.doFinal(login);
            byte[] data = Arrays.copyOf(cipher.getIV(), IV_LENGTH + encrypted.length);
            System.arraycopy(encrypted, 0, data, IV_LENGTH, encrypted.length);
            prefs(context).edit().putString(site, Base64.encodeToString(data, Base64.NO_WRAP)).apply();
        } catch (GeneralSecurityException | IOException | JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    static boolean isNever(Context context, String site) {
        return NEVER.equals(prefs(context).getString(site, null));
    }

    /** Replaces a login saved there. */
    static void setNever(Context context, String site) {
        prefs(context).edit().putString(site, NEVER).apply();
    }

    static void remove(Context context, String site) {
        prefs(context).edit().remove(site).apply();
    }

    static void removeAll(Context context) {
        prefs(context).edit().clear().apply();
    }

    private static SecretKey key() throws GeneralSecurityException, IOException {
        KeyStore store = KeyStore.getInstance(KEYSTORE);
        store.load(null);
        Key key = store.getKey(KEY_ALIAS, null);
        if (key instanceof SecretKey) {
            return (SecretKey) key;
        }
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE);
        generator.init(
            new KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        );
        return generator.generateKey();
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
