package com.mikebrucker.bruckerr;

import android.app.Activity;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import org.json.JSONObject;

/** Fills a tab's sign-in form with its saved login, and offers to save a new one, like a browser. */
final class LoginForms {

    /**
     * Takes the saved login ({username, password}) or null. A sign-in form has one password field, not
     * new-password, so sign-up and change password forms are left alone.
     */
    private static final String SCRIPT = """
        saved => {
            if (window.bruckerrLogins) {
                return;
            }
            window.bruckerrLogins = true;
            const visible = input => input.getClientRects().length > 0;
            // Once a password field, always one, so showing the password doesn't hide the form
            const known = new WeakSet();
            const isPassword = input => {
                if (input.type === 'password') {
                    known.add(input);
                }
                return known.has(input);
            };
            const passwords = scope => [...scope.querySelectorAll('input')].filter(input => isPassword(input) && visible(input));
            const findPassword = (scope = document) =>
                passwords(scope).find(input => input.autocomplete !== 'new-password' && passwords(input.form || document).length === 1) || null;
            const findUsername = password => {
                const fields = [...(password.form || document).querySelectorAll('input')]
                    .filter(input => visible(input) && ['text', 'email', 'tel'].includes(input.type));
                return fields.find(input => input.autocomplete === 'username')
                    || fields.filter(input => input.compareDocumentPosition(password) & Node.DOCUMENT_POSITION_FOLLOWING).pop()
                    || null;
            };
            // The native setter and input events, so React-style forms see the value
            const type = (input, value) => {
                Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value').set.call(input, value);
                input.dispatchEvent(new Event('input', { bubbles: true }));
                input.dispatchEvent(new Event('change', { bubbles: true }));
            };
            const filled = new WeakSet();
            let shown = null;
            const check = () => {
                const password = findPassword();
                // Once per field, so a cleared one stays clear. Never over typed text or another username.
                if (password && saved && !filled.has(password)) {
                    filled.add(password);
                    const username = findUsername(password);
                    if (!password.value && !(username && username.value && username.value !== saved.username)) {
                        if (username && !username.value) {
                            type(username, saved.username);
                        }
                        type(password, saved.password);
                    }
                }
                if (shown !== !!password) {
                    shown = !!password;
                    BruckerrLogins.formShown(shown);
                }
            };
            const send = scope => {
                const password = findPassword(scope);
                if (password && password.value) {
                    const username = findUsername(password);
                    BruckerrLogins.submitted(location.origin, username ? username.value : '', password.value);
                }
            };
            document.addEventListener('submit', event => send(event.target), true);
            // Some sign-ins never submit a form, like VueTorrent's: Enter is prevented and the button is outside it
            document.addEventListener('keydown', event => {
                if (event.key === 'Enter' && event.target instanceof HTMLInputElement) {
                    send(event.target.form || document);
                }
            }, true);
            document.addEventListener('click', event => {
                if (event.target.closest('button, input[type=submit], [role=button]')) {
                    send(document);
                }
            }, true);
            let queued = false;
            new MutationObserver(() => {
                if (!queued) {
                    queued = true;
                    setTimeout(() => {
                        queued = false;
                        check();
                    }, 250);
                }
            }).observe(document, { subtree: true, childList: true, attributes: true, attributeFilter: ['class', 'style', 'hidden'] });
            check();
        }
        """;

    private final Activity activity;
    private final WebView webView;
    private final Service service;
    /** The last login sent, until it's known whether it worked */
    private Submitted submitted;
    /** From a page's start until its script first reports */
    private boolean newPage;

    private record Submitted(String site, String username, String password) {}

    LoginForms(Activity activity, WebView webView, Service service) {
        this.activity = activity;
        this.webView = webView;
        this.service = service;
        webView.addJavascriptInterface(this, "BruckerrLogins");
    }

    synchronized void onPageStarted() {
        newPage = true;
    }

    /** Only hands the page a login saved for its own site. */
    void onPageFinished(String url) {
        Logins.Login saved = Logins.get(activity, Logins.site(url));
        String login = saved == null ? "null" : "{username:" + JSONObject.quote(saved.username()) + ",password:" + JSONObject.quote(saved.password()) + "}";
        webView.evaluateJavascript("(" + SCRIPT + ")(" + login + ")", null);
    }

    @JavascriptInterface
    public synchronized void submitted(String origin, String username, String password) {
        submitted = new Submitted(Logins.site(origin), username, password);
        newPage = false;
    }

    /**
     * On load, and whenever a sign-in form shows or goes. After a submit, gone means the sign-in worked and
     * back on the next page means it didn't. Back on the same page is an error message or a retry.
     */
    @JavascriptInterface
    public synchronized void formShown(boolean shown) {
        boolean firstOnPage = newPage;
        newPage = false;
        Submitted login = submitted;
        if (login == null || shown && !firstOnPage) {
            return;
        }
        submitted = null;
        if (!shown) {
            webView.post(() -> offerToSave(login));
        }
    }

    private void offerToSave(Submitted login) {
        String site = Logins.site(webView.getUrl());
        if (activity.isFinishing() || activity.isDestroyed() || login.site() == null || !login.site().equals(site) || Logins.isNever(activity, site)) {
            return;
        }
        Logins.Login saved = Logins.get(activity, site);
        if (saved != null && saved.username().equals(login.username()) && saved.password().equals(login.password())) {
            return;
        }
        // One login per site, so another username replaces the saved one.
        boolean update = saved != null && saved.username().equals(login.username());
        String note = activity.getString(R.string.login_filled_in);
        MaterialAlertDialogBuilder dialog = new MaterialAlertDialogBuilder(activity)
            .setTitle(activity.getString(update ? R.string.update_login_title : R.string.save_login_title, service.label(activity)))
            .setMessage(login.username().isEmpty() ? note : activity.getString(R.string.login_username, login.username()) + "\n\n" + note)
            .setNegativeButton(R.string.not_now, null)
            .setPositiveButton(update ? R.string.update : R.string.save, (d, which) -> {
                Logins.save(activity, site, login.username(), login.password());
                Snackbars.make(webView, update ? R.string.password_updated : R.string.login_saved, Snackbar.LENGTH_SHORT).show();
            });
        // Never would drop the saved login, so it's only offered while there's none.
        if (saved == null) {
            dialog.setNeutralButton(R.string.never, (d, which) -> Logins.setNever(activity, site));
        }
        dialog.show();
    }
}
