package com.mikebrucker.bruckerr;

import android.content.Context;
import android.os.SystemClock;
import java.io.IOException;
import java.net.ConnectException;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.UnknownHostException;
import javax.net.ssl.SSLException;

/** Check connection, for Settings and the drawer. */
final class ConnectionCheck {

    private static final int TIMEOUT = 5000;

    record Result(boolean reachable, String message) {}

    private ConnectionCheck() {}

    /** Blocking. Any HTTP answer counts as reachable, even a redirect or 401. */
    static Result run(Context context, String address) {
        long start = SystemClock.elapsedRealtime();
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) URI.create(address).toURL().openConnection();
            connection.setConnectTimeout(TIMEOUT);
            connection.setReadTimeout(TIMEOUT);
            connection.setInstanceFollowRedirects(false);
            int code = connection.getResponseCode();
            return new Result(true, context.getString(R.string.reachable, code, SystemClock.elapsedRealtime() - start));
        } catch (UnknownHostException e) {
            return new Result(false, context.getString(R.string.host_not_found));
        } catch (ConnectException e) {
            return new Result(false, context.getString(R.string.nothing_answering));
        } catch (SocketTimeoutException e) {
            return new Result(false, context.getString(R.string.timed_out));
        } catch (SSLException e) {
            return new Result(false, context.getString(R.string.https_failed));
        } catch (IOException | IllegalArgumentException e) {
            return new Result(false, e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName());
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }
}
