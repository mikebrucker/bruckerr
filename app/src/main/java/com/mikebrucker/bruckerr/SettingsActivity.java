package com.mikebrucker.bruckerr;

import android.annotation.SuppressLint;
import android.app.UiModeManager;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.content.res.TypedArray;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextWatcher;
import android.transition.TransitionManager;
import android.text.style.TextAppearanceSpan;
import android.util.TypedValue;
import android.view.ContextThemeWrapper;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityEvent;
import android.view.inputmethod.EditorInfo;
import android.webkit.CookieManager;
import android.webkit.WebView;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.RequiresApi;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.os.LocaleListCompat;
import androidx.core.view.AccessibilityDelegateCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.color.DynamicColors;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.color.utilities.DynamicScheme;
import com.google.android.material.color.utilities.Hct;
import com.google.android.material.color.utilities.MaterialDynamicColors;
import com.google.android.material.color.utilities.SchemeContent;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.slider.Slider;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputLayout;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/** Every change is saved right away. */
public class SettingsActivity extends AppCompatActivity {

    private static final int ICON_COLUMNS = 6;
    /** Empty follows the phone, which falls back to English if the app doesn't have its language. */
    private static final String[] LANGUAGE_TAGS = { "", "en", "de" };
    private static final int[] LANGUAGE_LABELS = { R.string.system_default, R.string.language_english, R.string.language_german };
    private static final int[] THEME_MODES = {
        AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM,
        AppCompatDelegate.MODE_NIGHT_NO,
        AppCompatDelegate.MODE_NIGHT_YES,
    };
    private static final int[] THEME_LABELS = { R.string.system_default, R.string.theme_light, R.string.theme_dark };
    private static final int[] THEME_ICONS = { R.drawable.ic_theme_system, R.drawable.ic_theme_light, R.drawable.ic_theme_dark };
    /** Seeds Material builds the app's colors from, after System default (the wallpaper) and before Custom */
    private static final int[] ACCENT_SEEDS = { 0xFFE53935, 0xFFFB8C00, 0xFFFDD835, 0xFF43A047, 0xFF00897B, 0xFF1E88E5, 0xFF8E24AA, 0xFFD81B60 };
    private static final int[] ACCENT_LABELS = {
        R.string.accent_red,
        R.string.accent_orange,
        R.string.accent_yellow,
        R.string.accent_green,
        R.string.accent_teal,
        R.string.accent_blue,
        R.string.accent_purple,
        R.string.accent_pink,
    };
    private static final int[] MENU_SIDE_LABELS = { R.string.menu_left, R.string.menu_right };
    private static final int[] MENU_SIDE_ICONS = { R.drawable.ic_menu_left, R.drawable.ic_menu_right };
    private static final String STATE_SERVERS_OPEN = "servers_open";

    private final Map<Service, View> rows = new HashMap<>();
    private final Map<Service, MaterialSwitch> toggles = new HashMap<>();
    private final Map<Service, TextInputLayout> ports = new HashMap<>();
    private final Map<Service, View> checkButtons = new HashMap<>();
    private final Map<TextInputLayout, Integer> hostFields = new HashMap<>();
    private final ExecutorService background = Executors.newCachedThreadPool();
    /** Set by an open Add tab dialog, since the launcher must be registered up front */
    private Consumer<Uri> onImagePicked;
    private final ActivityResultLauncher<PickVisualMediaRequest> pickImage = registerForActivityResult(
        new ActivityResultContracts.PickVisualMedia(),
        uri -> {
            if (uri != null && onImagePicked != null) {
                onImagePicked.accept(uri);
            }
        }
    );
    private LinearLayout services;
    /** The servers after the default one */
    private LinearLayout servers;
    private View serversHeader;
    private View serversFold;
    private boolean serversOpen;
    private View settingsContent;
    /** A state list, so it grays out when disabled */
    private ColorStateList secondaryText;
    private TapOutside tapOutside;
    private View hostNeeded;
    private View addServer;
    private View addTab;
    private View checkConnection;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this, SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT), SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT));
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        services = findViewById(R.id.services);
        servers = findViewById(R.id.servers);
        settingsContent = findViewById(R.id.settings_content);
        TypedArray colors = obtainStyledAttributes(new int[] { android.R.attr.textColorSecondary });
        secondaryText = colors.getColorStateList(0);
        colors.recycle();
        hostNeeded = findViewById(R.id.host_needed);
        LinearLayout display = findViewById(R.id.display);
        LinearLayout troubleshooting = findViewById(R.id.troubleshooting);

        toolbar.setNavigationOnClickListener(view -> finish());
        // Tapping away from a host also locks it, unless it's empty.
        tapOutside = new TapOutside(getWindow(), settingsContent, focused -> {
            for (Map.Entry<TextInputLayout, Integer> field : hostFields.entrySet()) {
                if (field.getKey().getEditText() == focused && !App.host(this, field.getValue()).isEmpty()) {
                    setHostEditing(field.getKey(), false, false);
                }
            }
        });

        setUpHost(findViewById(R.id.host_layout), App.DEFAULT_SERVER);
        setUpHttps(findViewById(R.id.https), findViewById(R.id.host_layout), App.DEFAULT_SERVER);

        serversFold = findViewById(R.id.servers_fold);
        serversOpen = savedInstanceState != null && savedInstanceState.getBoolean(STATE_SERVERS_OPEN);
        serversHeader = addRow(findViewById(R.id.servers_header), R.drawable.ic_tab_dns, R.string.more_servers, "");
        ImageView chevron = serversHeader.findViewById(R.id.end_icon);
        chevron.setImageResource(R.drawable.ic_expand_more);
        chevron.setVisibility(View.VISIBLE);
        chevron.setRotation(serversOpen ? 180 : 0);
        serversHeader.setOnClickListener(view -> {
            TransitionManager.beginDelayedTransition((ViewGroup) settingsContent);
            serversOpen = !serversOpen;
            updateServersFold();
        });
        for (int server : App.servers(this)) {
            if (server != App.DEFAULT_SERVER) {
                addServerRow(server);
            }
        }
        updateServersFold();
        addServer = addRow(findViewById(R.id.server_actions), R.drawable.ic_add, R.string.add_server, "");
        addServer.findViewById(R.id.summary).setVisibility(View.GONE);
        setOneLineHeight(addServer);
        addServer.setOnClickListener(view -> {
            TransitionManager.beginDelayedTransition((ViewGroup) settingsContent);
            // Stays open if this server starts the More servers fold.
            serversOpen = true;
            TextInputLayout added = addServerRow(App.addServer(this));
            updatePageControls();
            added.post(() -> setHostEditing(added, true, true));
        });

        for (Service service : Service.all(this)) {
            addServiceRow(service);
        }
        LinearLayout tabActions = findViewById(R.id.tab_actions);
        addTab = addRow(tabActions, R.drawable.ic_add, R.string.add_tab, R.string.add_tab_summary);
        addTab.setOnClickListener(view -> showTabDialog(null, null));
        updateAddRow();
        addRow(tabActions, R.drawable.ic_reorder, R.string.reorder_tabs, R.string.reorder_tabs_summary).setOnClickListener(view -> showReorderDialog());

        int language = languageIndex();
        View languageRow = addRow(display, R.drawable.ic_language, R.string.language, languageSummary(language));
        languageRow.setOnClickListener(view ->
            choose(R.string.language, LANGUAGE_LABELS, languageIndex(), which -> {
                ((TextView) languageRow.findViewById(R.id.summary)).setText(languageSummary(which));
                // AppCompat stores it (Android 13+ does itself) and recreates the open screens.
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(LANGUAGE_TAGS[which]));
            })
        );

        int theme = themeIndex();
        View themeRow = addRow(display, THEME_ICONS[theme], R.string.theme, themeSummary(theme));
        themeRow.setOnClickListener(view ->
            choose(R.string.theme, THEME_LABELS, themeIndex(), which -> {
                setIconAndSummary(themeRow, THEME_ICONS[which], themeSummary(which));
                App.setNightMode(this, THEME_MODES[which]);
            })
        );
        // Material builds colors from a seed only where it has Material You colors. The version check is for lint.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && DynamicColors.isDynamicColorAvailable()) {
            addAccentRow(display);
        }
        int menuSide = App.menuOnLeft(this) ? 0 : 1;
        View menuSideRow = addRow(display, MENU_SIDE_ICONS[menuSide], R.string.menu_side, MENU_SIDE_LABELS[menuSide]);
        menuSideRow.setOnClickListener(view ->
            choose(R.string.menu_side, MENU_SIDE_LABELS, App.menuOnLeft(this) ? 0 : 1, which -> {
                setIconAndSummary(menuSideRow, MENU_SIDE_ICONS[which], MENU_SIDE_LABELS[which]);
                App.setMenuOnLeft(this, which == 0);
            })
        );
        addSwitchRow(display, R.drawable.ic_tabs, R.string.tab_names, R.string.tab_names_summary, App.activeTabNameOnly(this), only ->
            App.setActiveTabNameOnly(this, only)
        );

        addRow(findViewById(R.id.logins), R.drawable.ic_password, R.string.saved_logins, R.string.saved_logins_summary).setOnClickListener(view -> showSavedLogins());

        checkConnection = addRow(troubleshooting, R.drawable.ic_network_check, R.string.check_connection, R.string.check_connection_summary);
        checkConnection.setOnClickListener(view -> {
            for (Service service : toggles.keySet()) {
                if (service.isEnabled(this) && !service.host(this).isEmpty()) {
                    checkConnection(service);
                }
            }
        });
        addRow(troubleshooting, R.drawable.ic_refresh, R.string.reload_pages, R.string.reload_pages_summary).setOnClickListener(view ->
            confirm(R.string.reload_pages_title, R.string.reload_pages_message, R.string.reload, () -> reloadLater(R.string.pages_will_reload))
        );
        addRow(troubleshooting, R.drawable.ic_delete_sweep, R.string.clear_cache, R.string.clear_cache_summary).setOnClickListener(view ->
            confirm(R.string.clear_cache_title, R.string.clear_cache_message, R.string.clear, () -> {
                // The cache is app-wide, so a throwaway WebView clears it.
                WebView webView = new WebView(this);
                webView.clearCache(true);
                webView.destroy();
                reloadLater(R.string.cache_cleared);
            })
        );
        addRow(troubleshooting, R.drawable.ic_cookie, R.string.clear_cookies, R.string.clear_cookies_summary).setOnClickListener(view ->
            confirm(R.string.clear_cookies_title, R.string.clear_cookies_message, R.string.clear, () ->
                CookieManager.getInstance().removeAllCookies(removed -> {
                    CookieManager.getInstance().flush();
                    reloadLater(R.string.cookies_cleared);
                })
            )
        );

        View appNameRow = addRow(findViewById(R.id.app), R.drawable.ic_cognition, R.string.about, "");
        appNameRow.findViewById(R.id.summary).setVisibility(View.GONE);
        setOneLineHeight(appNameRow);
        appNameRow.setOnClickListener(view -> showAppNameDialog());
        updatePageControls();
    }

    private void setUpHost(TextInputLayout layout, int server) {
        EditText host = layout.getEditText();
        host.setText(App.host(this, server));
        host.addTextChangedListener(
            afterTextChanged(text -> {
                // Not saved while taken, so the server keeps its last good host.
                boolean taken = App.hostTaken(this, text, server);
                layout.setError(taken ? getString(R.string.host_in_use) : null);
                if (taken) {
                    return;
                }
                App.setHost(this, server, text.trim());
                updatePageControls();
                updateServersFold();
                resetLabels();
            })
        );
        host.setOnFocusChangeListener((view, hasFocus) -> {
            if (!hasFocus && App.hostTaken(this, host.getText().toString(), server)) {
                host.setText(App.host(this, server));
            }
        });
        layout.setEndIconOnClickListener(view -> setHostEditing(layout, !host.isFocusable(), true));
        host.setOnEditorActionListener((view, actionId, event) -> {
            if (actionId != EditorInfo.IME_ACTION_DONE) {
                return false;
            }
            setHostEditing(layout, false, true);
            return true;
        });
        setHostEditing(layout, App.host(this, server).isEmpty(), false);
        hostFields.put(layout, server);
    }

    /** The switch sits before the host, which shows the scheme as a prefix that can't be typed away. */
    private void setUpHttps(MaterialSwitch https, TextInputLayout layout, int server) {
        https.setChecked(App.https(this, server));
        showHttps(https, layout);
        // Centered on the host box, like a tab's check button on its port box
        View hostRow = (View) layout.getParent();
        hostRow.addOnLayoutChangeListener((view, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) ->
            https.setTranslationY(centerIn(layout.getEditText(), hostRow) - (https.getTop() + https.getBottom()) / 2f)
        );
        https.setOnCheckedChangeListener((button, isChecked) -> {
            App.setHttps(this, server, isChecked);
            showHttps(https, layout);
            for (Map.Entry<Service, MaterialSwitch> entry : toggles.entrySet()) {
                showTabIcon(entry.getValue(), entry.getKey());
            }
            resetLabels();
        });
    }

    private TextInputLayout addServerRow(int server) {
        View row = getLayoutInflater().inflate(R.layout.settings_server, servers, false);
        // Rows share view ids, so Android can't restore them. They're filled from prefs instead.
        row.setSaveFromParentEnabled(false);
        TextInputLayout layout = row.findViewById(R.id.host_layout);
        setUpHost(layout, server);
        setUpHttps(row.findViewById(R.id.https), layout, server);
        View remove = row.findViewById(R.id.remove);
        remove.setOnClickListener(view -> removeServer(server, row));
        // Centered on the host box, like a tab's check button on its port box
        View hostRow = row.findViewById(R.id.host_row);
        hostRow.addOnLayoutChangeListener((view, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) ->
            remove.setTranslationY(centerIn(layout.getEditText(), hostRow) - (remove.getTop() + remove.getBottom()) / 2f)
        );
        servers.addView(row);
        numberServers();
        updateServersFold();
        return layout;
    }

    private void numberServers() {
        for (int i = 0; i < servers.getChildCount(); i++) {
            View row = servers.getChildAt(i);
            TextInputLayout layout = row.findViewById(R.id.host_layout);
            layout.setHint(getString(R.string.server_host_number, i + 2));
            row.findViewById(R.id.divider).setVisibility(i < servers.getChildCount() - 1 ? View.VISIBLE : View.GONE);
        }
    }

    private void updateServersFold() {
        boolean fold = servers.getChildCount() >= 2;
        serversHeader.setVisibility(fold ? View.VISIBLE : View.GONE);
        serversFold.setVisibility(!fold || serversOpen ? View.VISIBLE : View.GONE);
        serversHeader.findViewById(R.id.end_icon).animate().rotation(serversOpen ? 180 : 0);
        List<CharSequence> hosts = new ArrayList<>();
        for (int i = 0; i < servers.getChildCount(); i++) {
            TextInputLayout layout = servers.getChildAt(i).findViewById(R.id.host_layout);
            String host = App.host(this, hostFields.get(layout));
            hosts.add(host.isEmpty() ? layout.getHint() : host);
        }
        ((TextView) serversHeader.findViewById(R.id.summary)).setText(String.join(", ", hosts));
        ViewCompat.setStateDescription(serversHeader, getString(serversOpen ? R.string.expanded : R.string.collapsed));
    }

    private void removeServer(int server, View row) {
        List<Service> tabs = new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (Service service : Service.all(this)) {
            if (service.server(this) == server) {
                tabs.add(service);
                names.add(service.label(this).toString());
            }
        }
        Runnable remove = () -> {
            TransitionManager.beginDelayedTransition((ViewGroup) settingsContent);
            for (Service service : tabs) {
                deleteTab(service);
            }
            App.removeServer(this, server);
            hostFields.remove(row.findViewById(R.id.host_layout));
            servers.removeView(row);
            numberServers();
            updateServersFold();
            updatePageControls();
            updateAddRow();
            // With one server left, tabs stop showing their host.
            resetLabels();
        };
        String host = App.host(this, server);
        if (host.isEmpty() && tabs.isEmpty()) {
            remove.run();
            return;
        }
        MaterialAlertDialogBuilder dialog = new MaterialAlertDialogBuilder(this)
            .setTitle(host.isEmpty() ? getString(R.string.remove_unnamed_server_title) : getString(R.string.remove_server_title, host))
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.remove, (d, which) -> remove.run());
        if (!tabs.isEmpty()) {
            dialog.setMessage(getString(R.string.remove_server_message, String.join(", ", names)));
        }
        dialog.show();
    }

    private void addServiceRow(Service service) {
        addServiceRow(service, -1);
    }

    private void addServiceRow(Service service, int index) {
        View row = getLayoutInflater().inflate(R.layout.settings_service, services, false);
        // Rows share view ids, so Android can't restore them. They're filled from prefs instead.
        row.setSaveFromParentEnabled(false);
        MaterialSwitch toggle = row.findViewById(R.id.toggle);
        TextInputLayout portLayout = row.findViewById(R.id.port_layout);
        EditText port = portLayout.getEditText();

        View portRow = row.findViewById(R.id.port_row);

        toggle.setCompoundDrawablesRelativeWithIntrinsicBounds(service.icon(this), null, null, null);
        toggle.setChecked(service.isEnabled(this));
        showTabIcon(toggle, service);
        port.setText(String.valueOf(service.port(this)));
        portRow.setVisibility(toggle.isChecked() ? View.VISIBLE : View.GONE);

        toggle.setOnCheckedChangeListener((button, isChecked) -> {
            service.setEnabled(this, isChecked);
            showTabIcon(toggle, service);
            // Drops a half-typed port
            port.setText(String.valueOf(service.port(this)));
            TransitionManager.beginDelayedTransition((ViewGroup) settingsContent);
            portRow.setVisibility(isChecked ? View.VISIBLE : View.GONE);
            resetLabel(service);
            updatePageControls();
        });
        portLayout.setEndIconOnClickListener(view -> port.setText(String.valueOf(service.freePort(this))));
        port.setOnFocusChangeListener((view, hasFocus) -> {
            if (!hasFocus && portError(parsePort(port.getText().toString()), service.server(this), service) != null) {
                port.setText(String.valueOf(service.freePort(this)));
            }
        });
        View check = row.findViewById(R.id.check);
        check.setOnClickListener(view -> checkConnection(service));
        // Centered on the port box, not the field, whose label pokes out above. On the row, which lays out last.
        portRow.addOnLayoutChangeListener((view, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) ->
            check.setTranslationY(centerIn(port, portRow) - (check.getTop() + check.getBottom()) / 2f)
        );
        port.addTextChangedListener(
            afterTextChanged(text -> {
                int value = parsePort(text);
                if (value != service.port(this)) {
                    resetLabel(service);
                }
                // Not saved while bad or taken, so the tab keeps its last good port.
                String error = portError(value, service.server(this), service);
                if (error == null) {
                    service.setPort(this, value);
                }
                portLayout.setError(error);
            })
        );

        services.addView(row, index);
        rows.put(service, row);
        toggles.put(service, toggle);
        ports.put(service, portLayout);
        checkButtons.put(service, check);
        resetLabel(service);
    }

    /**
     * Add tab, or Edit tab for editing (onEdited gets the result). An edit that keeps the app, or keeps a custom
     * tab custom, changes the tab in place. Otherwise the new tab takes its place.
     */
    private void showTabDialog(Service editing, Consumer<Service> onEdited) {
        View content = getLayoutInflater().inflate(R.layout.dialog_custom_tab, null);
        TextInputLayout portLayout = content.findViewById(R.id.port_layout);
        TextInputLayout nameLayout = content.findViewById(R.id.name_layout);
        EditText name = nameLayout.getEditText();
        EditText port = portLayout.getEditText();
        LinearLayout appIcons = content.findViewById(R.id.app_icons);
        LinearLayout genericIcons = content.findViewById(R.id.generic_icons);
        int logos = Service.MAIN.size();
        // The logos, then the Symbols, then imagePick; -1 for none
        int[] picked = { -1 };
        int imagePick = logos + Service.CUSTOM_ICONS.length;
        Bitmap[] image = { null };
        // The typed name and port, given back when a logo is unpicked
        String[] typed = { "", "" };
        // An edited tab's own server stays pickable even if it lost its host.
        List<Integer> servers = App.namedServers(this);
        int[] server = { editing != null ? editing.server(this) : servers.size() > 1 ? servers.get(0) : App.DEFAULT_SERVER };
        if (editing != null && servers.size() > 1 && !servers.contains(server[0])) {
            servers.add(server[0]);
        }

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
            .setTitle(editing == null ? R.string.add_tab : R.string.edit_tab)
            .setView(content)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(editing == null ? R.string.add : R.string.save, (d, which) -> {
                int value = parsePort(port.getText().toString());
                Service service;
                if (editing != null && (picked[0] < logos ? Service.MAIN.get(picked[0]) == editing : editing.isCustom())) {
                    service = editing;
                    if (picked[0] == imagePick) {
                        editing.editCustom(this, name.getText().toString().trim(), image[0], value);
                    } else if (picked[0] >= logos) {
                        editing.editCustom(this, name.getText().toString().trim(), Service.CUSTOM_ICON_KEYS[picked[0] - logos], value);
                    }
                    editing.place(this, server[0], value);
                } else if (picked[0] < logos) {
                    service = Service.MAIN.get(picked[0]);
                    Service.addMain(this, service, server[0], value);
                } else if (picked[0] == imagePick) {
                    service = Service.addCustom(this, name.getText().toString().trim(), image[0], server[0], value);
                } else {
                    service = Service.addCustom(this, name.getText().toString().trim(), Service.CUSTOM_ICON_KEYS[picked[0] - logos], server[0], value);
                }
                if (editing == null) {
                    addServiceRow(service);
                } else {
                    // A new row in the old one's place
                    int index = services.indexOfChild(rows.get(editing));
                    removeServiceRow(editing);
                    if (service != editing) {
                        Service.replace(this, editing, service);
                    }
                    addServiceRow(service, index);
                    onEdited.accept(service);
                }
                updatePageControls();
                updateAddRow();
            })
            .setOnDismissListener(d -> onImagePicked = null)
            .show();
        new TapOutside(dialog.getWindow(), content.findViewById(R.id.dialog_content), null).install();
        Button add = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        Runnable validate = () ->
            add.setEnabled(
                !name.getText().toString().trim().isEmpty() &&
                !Service.nameTaken(this, name.getText().toString(), editing) &&
                picked[0] >= 0 &&
                portError(parsePort(port.getText().toString()), server[0], editing) == null
            );
        Runnable checkPort = () -> {
            String text = port.getText().toString();
            // Empty is just not filled in yet.
            portLayout.setError(text.isEmpty() ? null : portError(parsePort(text), server[0], editing));
            validate.run();
        };

        if (servers.size() > 1) {
            CharSequence[] hosts = new CharSequence[servers.size()];
            for (int i = 0; i < hosts.length; i++) {
                hosts[i] = App.host(this, servers.get(i));
            }
            LinearLayout serverPick = content.findViewById(R.id.server_pick);
            View serverRow = addDialogRow(serverPick, R.drawable.ic_tab_dns, R.string.server, hosts[servers.indexOf(server[0])]);
            showLock(serverRow, server[0]);
            serverRow.setOnClickListener(view ->
                choose(R.string.server, hosts, servers.indexOf(server[0]), which -> {
                    int previous = server[0];
                    server[0] = servers.get(which);
                    ((TextView) serverRow.findViewById(R.id.summary)).setText(hosts[which]);
                    showLock(serverRow, server[0]);
                    // A logo's port follows to the app's free port there, unless it was typed over.
                    if (picked[0] >= 0 && picked[0] < logos) {
                        Service app = Service.MAIN.get(picked[0]);
                        if (port.getText().toString().equals(String.valueOf(app.freePort(this, previous, editing)))) {
                            port.setText(String.valueOf(app.freePort(this, server[0], editing)));
                        }
                    }
                    checkPort.run();
                })
            );
            serverPick.setVisibility(View.VISIBLE);
        }

        // The edited tab doesn't count, so it can keep its logo or Symbol.
        List<Service> tabs = Service.all(this);
        tabs.remove(editing);
        List<String> used = new ArrayList<>();
        for (Service service : Service.custom(this)) {
            if (service != editing) {
                used.add(service.iconKey);
            }
        }

        View imageRow = addDialogRow(content.findViewById(R.id.image_pick), R.drawable.ic_add, R.string.custom_icon, getText(R.string.custom_icon_summary));
        ImageView imageIcon = imageRow.findViewById(R.id.icon);
        TextView imageSummary = imageRow.findViewById(R.id.summary);
        ColorStateList addTint = imageIcon.getImageTintList();

        List<MaterialButton> icons = new ArrayList<>();
        // Also re-checks a picked button tapped again, since a checkable button flips itself.
        IntConsumer pick = index -> {
            for (int i = 0; i < icons.size(); i++) {
                icons.get(i).setChecked(i == index);
            }
            boolean logo = index < logos;
            boolean wasLogo = picked[0] >= 0 && picked[0] < logos;
            picked[0] = index;
            if (logo) {
                Service app = Service.MAIN.get(index);
                if (!wasLogo) {
                    typed[0] = name.getText().toString();
                    typed[1] = port.getText().toString();
                }
                name.setText(app.label(this));
                port.setText(String.valueOf(app.freePort(this, server[0], editing)));
            } else if (wasLogo) {
                name.setText(typed[0]);
                port.setText(typed[1]);
            }
            setNameEditable(dialog, name, !logo);
            // A custom tab's port is its default, which reset puts back. An app's default is fixed.
            portLayout.setHint(logo ? R.string.port : R.string.default_port);
            if (index != imagePick) {
                image[0] = null;
                imageIcon.setImageResource(R.drawable.ic_add);
                imageIcon.setImageTintList(addTint);
                imageSummary.setText(R.string.custom_icon_summary);
                imageSummary.setTextColor(secondaryText);
            }
            validate.run();
        };

        Consumer<Bitmap> showImage = read -> {
            image[0] = read;
            imageIcon.setImageDrawable(TabImage.drawable(this, read));
            imageIcon.setImageTintList(null);
            imageSummary.setText(R.string.custom_icon_picked);
            imageSummary.setTextColor(secondaryText);
            pick.accept(imagePick);
        };

        imageRow.setOnClickListener(view -> {
            onImagePicked = uri -> background.execute(() -> {
                Bitmap read = TabImage.read(this, uri);
                runOnUiThread(() -> {
                    if (isDestroyed() || !dialog.isShowing()) {
                        return;
                    }
                    if (read == null) {
                        imageSummary.setText(R.string.image_unreadable);
                        imageSummary.setTextColor(MaterialColors.getColor(imageRow, androidx.appcompat.R.attr.colorError));
                        return;
                    }
                    showImage.accept(read);
                });
            });
            pickImage.launch(new PickVisualMediaRequest.Builder().setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE).build());
        });

        LinearLayout line = null;
        for (int i = 0; i < logos + Service.CUSTOM_ICONS.length; i++) {
            boolean logo = i < logos;
            // The logos, then the Symbols, each fill their own rows.
            int place = logo ? i : i - logos;
            if (line == null || place % ICON_COLUMNS == 0) {
                line = new LinearLayout(this);
                // So a short row lines up with the full ones
                line.setWeightSum(ICON_COLUMNS);
                (logo ? appIcons : genericIcons).addView(line);
            }
            FrameLayout cell = new FrameLayout(this);
            line.addView(cell, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            MaterialButton icon = (MaterialButton) getLayoutInflater().inflate(R.layout.dialog_custom_tab_icon, cell, false);
            boolean free;
            if (logo) {
                Service app = Service.MAIN.get(place);
                icon.setIcon(app.icon(this));
                icon.setContentDescription(app.label(this));
                free = !tabs.contains(app);
                // Untinted, so a taken logo is faded by hand, to Material's disabled 38%.
                icon.setIconTint(null);
                icon.getIcon().setAlpha(free ? 255 : 97);
            } else {
                icon.setIconResource(Service.CUSTOM_ICONS[place]);
                icon.setContentDescription(getString(Service.CUSTOM_ICON_LABELS[place]));
                free = !used.contains(Service.CUSTOM_ICON_KEYS[place]);
            }
            icon.setEnabled(free);
            int index = i;
            icon.setOnClickListener(view -> pick.accept(index));
            cell.addView(icon);
            icons.add(icon);
        }

        name.addTextChangedListener(
            afterTextChanged(text -> {
                nameLayout.setError(Service.nameTaken(this, text, editing) ? getString(R.string.name_in_use) : null);
                validate.run();
            })
        );
        port.addTextChangedListener(afterTextChanged(text -> checkPort.run()));

        // The icon first, since picking a logo fills in the name and port.
        if (editing != null) {
            Bitmap own = editing.image(this);
            if (!editing.isCustom()) {
                pick.accept(Service.MAIN.indexOf(editing));
            } else if (own != null) {
                showImage.accept(own);
            } else {
                pick.accept(logos + Service.iconIndex(editing.iconKey));
            }
            name.setText(editing.label(this));
            port.setText(String.valueOf(editing.port(this)));
        }
        validate.run();
    }

    private void setNameEditable(AlertDialog dialog, EditText name, boolean editable) {
        if (!editable && name.hasFocus()) {
            WindowCompat.getInsetsController(dialog.getWindow(), name).hide(WindowInsetsCompat.Type.ime());
        }
        name.setFocusable(editable);
        name.setFocusableInTouchMode(editable);
        name.setCursorVisible(editable);
    }

    private void confirmDelete(Service service, Runnable onDeleted) {
        confirm(getString(R.string.delete_tab_title, service.label(this)), R.string.delete_tab_message, R.string.delete, () -> {
            deleteTab(service);
            updatePageControls();
            updateAddRow();
            onDeleted.run();
        });
    }

    private void deleteTab(Service service) {
        Service.delete(this, service);
        removeServiceRow(service);
    }

    private void removeServiceRow(Service service) {
        services.removeView(rows.remove(service));
        toggles.remove(service);
        ports.remove(service);
        checkButtons.remove(service);
    }

    private void showReorderDialog() {
        RecyclerView list = new RecyclerView(this);
        list.setLayoutManager(new LinearLayoutManager(this));
        TabOrderAdapter adapter = new TabOrderAdapter(this, list);
        adapter.setOnEdit(service -> showTabDialog(service, edited -> adapter.update(service, edited)));
        adapter.setOnDelete(service -> confirmDelete(service, () -> adapter.remove(service)));
        list.setAdapter(adapter);
        new MaterialAlertDialogBuilder(this)
            .setTitle(R.string.reorder_tabs)
            .setView(list)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.save, (dialog, which) -> {
                Service.setOrder(this, adapter.order());
                services.removeAllViews();
                for (Service service : adapter.order()) {
                    services.addView(rows.get(service));
                }
            })
            .show();
    }

    private void showSavedLogins() {
        // Site to username or Never save. Logins.get drops logins it can't read.
        Map<String, String> details = new LinkedHashMap<>();
        for (String site : Logins.sites(this)) {
            if (Logins.isNever(this, site)) {
                details.put(site, getString(R.string.never_save));
            } else {
                Logins.Login login = Logins.get(this, site);
                if (login != null) {
                    details.put(site, login.username());
                }
            }
        }
        if (details.isEmpty()) {
            new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.saved_logins)
                .setMessage(R.string.no_saved_logins)
                .setNegativeButton(R.string.close, null)
                .show();
            return;
        }

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(list);
        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
            .setTitle(R.string.saved_logins)
            .setView(scroll)
            .setNegativeButton(R.string.close, null)
            .setNeutralButton(R.string.remove_all, (d, which) ->
                confirm(R.string.remove_all_logins_title, R.string.remove_all_logins_message, R.string.remove_all, () -> {
                    Logins.removeAll(this);
                    Snackbars.make(services, R.string.logins_removed, Snackbar.LENGTH_SHORT).show();
                })
            )
            .create();
        for (Map.Entry<String, String> entry : details.entrySet()) {
            String site = entry.getKey();
            Service service = siteService(site);
            CharSequence label = service == null ? site : service.label(this);
            View row = getLayoutInflater().inflate(R.layout.saved_login_item, list, false);
            ImageView icon = row.findViewById(R.id.icon);
            if (service == null) {
                icon.setImageResource(R.drawable.ic_language);
            } else {
                icon.setImageDrawable(service.icon(this));
            }
            ((TextView) row.findViewById(R.id.name)).setText(label);
            TextView detail = row.findViewById(R.id.detail);
            detail.setText(entry.getValue());
            if (entry.getValue().isEmpty()) {
                detail.setVisibility(View.GONE);
                setOneLineHeight(row);
            }
            View remove = row.findViewById(R.id.remove);
            remove.setContentDescription(getString(R.string.remove_site, label));
            Runnable onRemove = () -> {
                Logins.remove(this, site);
                TransitionManager.beginDelayedTransition(list);
                list.removeView(row);
                if (list.getChildCount() == 0) {
                    dialog.dismiss();
                }
            };
            remove.setOnClickListener(view -> {
                if (Logins.isNever(this, site)) {
                    confirm(getString(R.string.allow_saving_title, label), R.string.allow_saving_message, R.string.allow, onRemove);
                } else {
                    confirm(getString(R.string.remove_login_title, label), R.string.remove_login_message, R.string.remove, onRemove);
                }
            });
            list.addView(row);
        }
        dialog.show();
    }

    /** The name the menu shows. It can't be saved empty; reset puts the app's own back. */
    private void showAppNameDialog() {
        View content = getLayoutInflater().inflate(R.layout.dialog_app_name, null);
        TextInputLayout nameLayout = content.findViewById(R.id.name_layout);
        EditText name = nameLayout.getEditText();
        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
            .setTitle(R.string.about)
            .setView(content)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.save, (d, which) -> App.setAppName(this, name.getText().toString().trim()))
            .show();
        new TapOutside(dialog.getWindow(), content, null).install();
        Button save = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        name.addTextChangedListener(afterTextChanged(text -> save.setEnabled(!text.trim().isEmpty())));
        nameLayout.setEndIconOnClickListener(view -> {
            name.setText(R.string.app_name);
            name.setSelection(name.length());
        });
        name.setText(App.appName(this));
        name.setSelection(name.length());
    }

    /** Null if no tab is on the site anymore */
    private Service siteService(String site) {
        for (Service service : Service.all(this)) {
            if (site.equals(Logins.site(service.address(this)))) {
                return service;
            }
        }
        return null;
    }

    private void updateAddRow() {
        addTab.setVisibility(Service.all(this).size() < Service.MAX_TABS ? View.VISIBLE : View.GONE);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        return tapOutside.dispatch(event, super::dispatchTouchEvent);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(STATE_SERVERS_OPEN, serversOpen);
    }

    @Override
    protected void onDestroy() {
        background.shutdownNow();
        super.onDestroy();
    }

    private void updatePageControls() {
        boolean hasHost = !App.host(this, App.DEFAULT_SERVER).isEmpty();
        // Once every server has a host, so the first host typed is the default's
        addServer.setEnabled(App.namedServers(this).size() == App.servers(this).size());
        addServer.setVisibility(App.servers(this).size() < App.MAX_SERVERS ? View.VISIBLE : View.GONE);
        boolean anyLocked = false;
        boolean anyOn = false;
        for (Service service : toggles.keySet()) {
            boolean tabHasHost = !service.host(this).isEmpty();
            MaterialSwitch toggle = toggles.get(service);
            toggle.setEnabled(tabHasHost);
            ports.get(service).setEnabled(tabHasHost && toggle.isChecked());
            checkButtons.get(service).setEnabled(tabHasHost && toggle.isChecked());
            anyLocked |= !tabHasHost;
            anyOn |= tabHasHost && toggle.isChecked();
        }
        hostNeeded.setVisibility(hasHost && !anyLocked ? View.GONE : View.VISIBLE);
        checkConnection.setEnabled(anyOn);
    }

    /** Locked, a host looks the same but can't be focused, so a stray tap can't change it. */
    private void setHostEditing(TextInputLayout layout, boolean editing, boolean moveKeyboard) {
        EditText host = layout.getEditText();
        host.setFocusable(editing);
        host.setFocusableInTouchMode(editing);
        host.setCursorVisible(editing);
        layout.setEndIconDrawable(editing ? R.drawable.ic_check : R.drawable.ic_edit);
        layout.setEndIconContentDescription(editing ? R.string.done_editing : R.string.edit_host);
        if (!moveKeyboard) {
            return;
        }
        if (editing) {
            host.requestFocus();
            host.setSelection(host.length());
            WindowCompat.getInsetsController(getWindow(), host).show(WindowInsetsCompat.Type.ime());
        } else {
            WindowCompat.getInsetsController(getWindow(), host).hide(WindowInsetsCompat.Type.ime());
        }
    }

    private View addRow(LinearLayout list, int icon, int title, int summary) {
        return addRow(list, icon, title, getText(summary));
    }

    private View addRow(LinearLayout list, int icon, int title, CharSequence summary) {
        View row = getLayoutInflater().inflate(R.layout.settings_row, list, false);
        ((TextView) row.findViewById(R.id.title)).setText(title);
        ((ImageView) row.findViewById(R.id.icon)).setImageResource(icon);
        ((TextView) row.findViewById(R.id.summary)).setText(summary);
        list.addView(row);
        return row;
    }

    /** The row flips the switch, and tells TalkBack it's a switch, since the switch itself can't be focused. */
    private void addSwitchRow(LinearLayout list, int icon, int title, int summary, boolean checked, Consumer<Boolean> onChanged) {
        View row = addRow(list, icon, title, summary);
        MaterialSwitch toggle = row.findViewById(R.id.end_switch);
        toggle.setChecked(checked);
        toggle.setVisibility(View.VISIBLE);
        showIconWhenOn(toggle, R.drawable.ic_check);
        toggle.setOnCheckedChangeListener((button, isChecked) -> {
            showIconWhenOn(toggle, R.drawable.ic_check);
            onChanged.accept(isChecked);
        });
        row.setOnClickListener(view -> toggle.toggle());
        // Compat, since the framework's setChecked(boolean) is deprecated from Android 16.
        ViewCompat.setAccessibilityDelegate(
            row,
            new AccessibilityDelegateCompat() {
                @Override
                public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfoCompat info) {
                    super.onInitializeAccessibilityNodeInfo(host, info);
                    info.setClassName(Switch.class.getName());
                    info.setCheckable(true);
                    info.setChecked(toggle.isChecked());
                }

                // The click is announced after the listener has flipped it, so this is the new state.
                @Override
                public void onInitializeAccessibilityEvent(View host, AccessibilityEvent event) {
                    super.onInitializeAccessibilityEvent(host, event);
                    event.setChecked(toggle.isChecked());
                }
            }
        );
    }

    /** The list is edge to edge for the ripple, so the row is padded to line up with the dialog's fields. */
    private View addDialogRow(LinearLayout list, int icon, int title, CharSequence summary) {
        View row = addRow(list, icon, title, summary);
        int side = ((View) list.getParent()).getPaddingStart();
        row.setPaddingRelative(side, row.getPaddingTop(), side, row.getPaddingBottom());
        return row;
    }

    private void showLock(View row, int server) {
        ImageView lock = row.findViewById(R.id.end_icon);
        lock.setImageResource(App.https(this, server) ? R.drawable.ic_lock : R.drawable.ic_lock_open_right);
        lock.setVisibility(View.VISIBLE);
    }

    /** Material's one-line list item, 56dp instead of 72dp */
    private void setOneLineHeight(View row) {
        row.setMinimumHeight(Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 56, getResources().getDisplayMetrics())));
    }

    private void setIconAndSummary(View row, int icon, int summary) {
        setIconAndSummary(row, icon, getText(summary));
    }

    private static void setIconAndSummary(View row, int icon, CharSequence summary) {
        ((ImageView) row.findViewById(R.id.icon)).setImageResource(icon);
        ((TextView) row.findViewById(R.id.summary)).setText(summary);
    }

    private void choose(int title, int[] options, int checked, IntConsumer onChosen) {
        CharSequence[] labels = new CharSequence[options.length];
        for (int i = 0; i < options.length; i++) {
            labels[i] = getText(options[i]);
        }
        choose(title, labels, checked, onChosen);
    }

    private void choose(int title, CharSequence[] labels, int checked, IntConsumer onChosen) {
        new MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                dialog.dismiss();
                onChosen.accept(which);
            })
            .setNegativeButton(android.R.string.cancel, null)
            .show();
    }

    private static int languageIndex() {
        LocaleListCompat locales = AppCompatDelegate.getApplicationLocales();
        String language = locales.isEmpty() ? "" : locales.get(0).getLanguage();
        for (int i = 1; i < LANGUAGE_TAGS.length; i++) {
            if (LANGUAGE_TAGS[i].equals(language)) {
                return i;
            }
        }
        return 0;
    }

    /** System default also names the language showing, English if the app doesn't have the phone's. */
    private CharSequence languageSummary(int index) {
        if (index > 0) {
            return getText(LANGUAGE_LABELS[index]);
        }
        int showing = List.of(LANGUAGE_TAGS).indexOf(getString(R.string.language_tag));
        return getString(R.string.system_default_showing, getString(LANGUAGE_LABELS[showing]));
    }

    private CharSequence themeSummary(int index) {
        if (index > 0) {
            return getText(THEME_LABELS[index]);
        }
        boolean dark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        return getString(R.string.system_default_showing, getString(dark ? R.string.theme_dark : R.string.theme_light));
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private void addAccentRow(LinearLayout list) {
        View row = addRow(list, R.drawable.ic_palette, R.string.accent, accentLabel(accentIndex()));
        // The seed, then this screen's colors, which are built from it
        int[] ids = { R.id.end_seed, R.id.end_primary, R.id.end_secondary, R.id.end_tertiary };
        int[] colors = {
            accentColor(accentIndex()),
            MaterialColors.getColor(row, androidx.appcompat.R.attr.colorPrimary),
            MaterialColors.getColor(row, com.google.android.material.R.attr.colorSecondary),
            MaterialColors.getColor(row, com.google.android.material.R.attr.colorTertiary),
        };
        MorphingShape[] shapes = new MorphingShape[ids.length];
        for (int i = 0; i < ids.length; i++) {
            shapes[i] = row.findViewById(ids[i]);
            shapes[i].setColor(colors[i]);
            shapes[i].setVisibility(View.VISIBLE);
        }
        MorphingShape.takeTurns(shapes);
        // A new accent recreates the screen, which rebuilds the row.
        row.setOnClickListener(view -> showAccentDialog());
    }

    /**
     * Like choose, with each seed and the primary, secondary and tertiary colors it gives in its row, as morphing
     * shapes from M3's shape library, all of them taking turns.
     */
    @RequiresApi(Build.VERSION_CODES.S)
    private void showAccentDialog() {
        int count = ACCENT_SEEDS.length + 2;
        int checked = accentIndex();
        // Up front, since the wallpaper's colors are slow to read
        int[][] roles = new int[count][];
        for (int i = 0; i < count; i++) {
            roles[i] = rolesFrom(i == 0 ? null : accentColor(i));
        }
        // Each row is made once and kept, not reused for another as the list scrolls, so it keeps its shapes. They
        // all take turns, joining as their rows are made.
        View[] rows = new View[count];
        List<MorphingShape> shapes = new ArrayList<>();
        BaseAdapter choices = new BaseAdapter() {
            @Override
            public int getCount() {
                return count;
            }

            @Override
            public Object getItem(int position) {
                return accentLabel(position);
            }

            @Override
            public long getItemId(int position) {
                return position;
            }

            @SuppressLint("ViewHolder")
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                if (rows[position] != null) {
                    return rows[position];
                }
                View item = getLayoutInflater().inflate(R.layout.dialog_accent_item, parent, false);
                ((CompoundButton) item.findViewById(R.id.radio)).setChecked(position == checked);
                TextView name = item.findViewById(R.id.name);
                name.setText(position == 0 ? getText(R.string.accent_system) : accentLabel(position));
                name.setTextColor(roles[position][0]);
                int[] ids = { R.id.seed, R.id.primary, R.id.secondary, R.id.tertiary };
                int[] colors = { accentColor(position), roles[position][0], roles[position][1], roles[position][2] };
                for (int i = 0; i < ids.length; i++) {
                    MorphingShape shape = item.findViewById(ids[i]);
                    shape.setColor(colors[i]);
                    shapes.add(shape);
                }
                // The first row starts the turns.
                if (shapes.size() == ids.length) {
                    MorphingShape.takeTurns(shapes);
                }
                rows[position] = item;
                return item;
            }
        };
        new MaterialAlertDialogBuilder(this)
            .setTitle(R.string.accent)
            .setSingleChoiceItems(choices, checked, (dialog, which) -> {
                dialog.dismiss();
                if (which == count - 1) {
                    showCustomAccentSheet();
                } else {
                    App.setAccent(this, which == 0 ? null : ACCENT_SEEDS[which - 1]);
                }
            })
            .setNegativeButton(android.R.string.cancel, null)
            .show();
    }

    /**
     * The primary, secondary and tertiary colors Material builds from a seed, or from the wallpaper for null, in this
     * screen's light or dark. A seed's are worked out the way DynamicColors does it (a content scheme at the system's
     * contrast), quick enough for every step of a drag; Material's color utilities are restricted in Views. The
     * wallpaper's are read from a theme built on the app, not this screen, whose colors may come from a seed.
     */
    @SuppressLint("RestrictedApi")
    @RequiresApi(Build.VERSION_CODES.S)
    private int[] rolesFrom(Integer seed) {
        if (seed != null) {
            DynamicScheme scheme = schemeFrom(seed);
            MaterialDynamicColors roles = new MaterialDynamicColors();
            return new int[] { roles.primary().getArgb(scheme), roles.secondary().getArgb(scheme), roles.tertiary().getArgb(scheme) };
        }
        Context base = new ContextThemeWrapper(getApplicationContext().createConfigurationContext(getResources().getConfiguration()), R.style.AppTheme);
        Context colors = DynamicColors.wrapContextIfAvailable(base);
        return new int[] {
            MaterialColors.getColor(colors, androidx.appcompat.R.attr.colorPrimary, Color.TRANSPARENT),
            MaterialColors.getColor(colors, com.google.android.material.R.attr.colorSecondary, Color.TRANSPARENT),
            MaterialColors.getColor(colors, com.google.android.material.R.attr.colorTertiary, Color.TRANSPARENT),
        };
    }

    /** Material's scheme for a seed, as DynamicColors builds it: a content scheme at the system's contrast */
    @SuppressLint("RestrictedApi")
    @RequiresApi(Build.VERSION_CODES.S)
    private DynamicScheme schemeFrom(int seed) {
        UiModeManager uiMode = (UiModeManager) getSystemService(Context.UI_MODE_SERVICE);
        double contrast = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE ? uiMode.getContrast() : 0;
        boolean dark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        return new SchemeContent(Hct.fromInt(seed), dark, contrast);
    }

    /** System default, then the seeds, then Custom */
    private int accentIndex() {
        Integer accent = App.accent(this);
        if (accent == null) {
            return 0;
        }
        for (int i = 0; i < ACCENT_SEEDS.length; i++) {
            if (ACCENT_SEEDS[i] == accent) {
                return i + 1;
            }
        }
        return ACCENT_SEEDS.length + 1;
    }

    private CharSequence accentLabel(int index) {
        if (index == 0) {
            return getText(R.string.system_default);
        }
        return getText(index <= ACCENT_SEEDS.length ? ACCENT_LABELS[index - 1] : R.string.accent_custom);
    }

    /** System default shows the wallpaper's accent, Custom the color it opens on. */
    @RequiresApi(Build.VERSION_CODES.S)
    private int accentColor(int index) {
        if (index == 0) {
            return getColor(android.R.color.system_accent1_500);
        }
        return index <= ACCENT_SEEDS.length ? ACCENT_SEEDS[index - 1] : customAccentStart();
    }

    /** The custom accent picked, else the last one, else the accent showing */
    @RequiresApi(Build.VERSION_CODES.S)
    private int customAccentStart() {
        if (accentIndex() == ACCENT_SEEDS.length + 1) {
            return App.accent(this);
        }
        Integer last = App.customAccent(this);
        return last != null ? last : accentColor(accentIndex());
    }

    /** Material's color utilities, for HCT, are restricted in Views. Holding the shapes does nothing to click. */
    @SuppressLint({ "RestrictedApi", "ClickableViewAccessibility" })
    @RequiresApi(Build.VERSION_CODES.S)
    private void showCustomAccentSheet() {
        // The sheet inflates it, in its own theme.
        BottomSheetDialog sheet = new BottomSheetDialog(this);
        sheet.setContentView(R.layout.sheet_accent);
        View content = sheet.findViewById(R.id.sheet_scroll);
        Slider[] sliders = { content.findViewById(R.id.hue), content.findViewById(R.id.chroma), content.findViewById(R.id.tone) };
        View[] minus = { content.findViewById(R.id.hue_minus), content.findViewById(R.id.chroma_minus), content.findViewById(R.id.tone_minus) };
        View[] plus = { content.findViewById(R.id.hue_plus), content.findViewById(R.id.chroma_plus), content.findViewById(R.id.tone_plus) };
        int[] labels = { R.string.hue, R.string.chroma, R.string.tone };
        TextInputLayout[] fields = { content.findViewById(R.id.hue_layout), content.findViewById(R.id.chroma_layout), content.findViewById(R.id.tone_layout) };
        EditText hex = ((TextInputLayout) content.findViewById(R.id.hex_layout)).getEditText();
        MorphingShape[] shapes = {
            content.findViewById(R.id.seed),
            content.findViewById(R.id.primary),
            content.findViewById(R.id.secondary),
            content.findViewById(R.id.tertiary),
        };
        // Livelier than elsewhere: each on its own, morphing 2.5 times as fast
        MorphingShape.morphOnTheirOwn(2.5f, 500, 5500, shapes);
        // Held, they hardly rest. A scroll or the sheet's drag cancels the hold.
        content.findViewById(R.id.shapes).setOnTouchListener((view, event) -> {
            int action = event.getActionMasked();
            for (MorphingShape shape : shapes) {
                if (action == MotionEvent.ACTION_DOWN) {
                    shape.hurry(24, 96);
                } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                    shape.calmDown();
                }
            }
            return true;
        });
        int start = customAccentStart();
        int[] color = { start };
        // Open all the way, since it's taller than half the screen
        sheet.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        sheet.getBehavior().setSkipCollapsed(true);
        View save = content.findViewById(R.id.save);
        content.findViewById(R.id.cancel).setOnClickListener(view -> sheet.cancel());
        save.setOnClickListener(view -> {
            sheet.dismiss();
            App.setCustomAccent(this, color[0]);
            App.setAccent(this, color[0]);
        });
        sheet.show();
        new TapOutside(sheet.getWindow(), content.findViewById(R.id.dialog_content), null).install();
        // Hue, chroma and tone, kept here while sliding: the hex rounds them, and a hue and tone may not reach the
        // chroma, which would pull the sliders around under the finger.
        float[] hct = new float[3];
        boolean[] sliding = { false };
        // Chroma's and tone's tracks show what each value gives with the other two; hue's is in the color.
        GradientTrack[] tracks = { null, GradientTrack.install(sliders[1]), GradientTrack.install(sliders[2]) };
        Runnable showSlid = () -> {
            sliding[0] = true;
            hex.setText(hexOf(Hct.from(hct[0], hct[1], hct[2]).toInt()));
            sliding[0] = false;
        };
        // All but the one being typed in
        Runnable showNumbers = () -> {
            for (int i = 0; i < fields.length; i++) {
                EditText number = fields[i].getEditText();
                if (!number.hasFocus()) {
                    number.setText(String.valueOf(Math.round(hct[i])));
                }
            }
        };
        for (int i = 0; i < sliders.length; i++) {
            int part = i;
            Slider slider = sliders[i];
            slider.addOnChangeListener((s, value, fromUser) -> {
                if (fromUser) {
                    hct[part] = value;
                    showSlid.run();
                }
            });
            // A step from where the slider is, within its ends
            IntConsumer step = by -> {
                hct[part] = Math.max(slider.getValueFrom(), Math.min(hct[part] + by, slider.getValueTo()));
                slider.setValue(hct[part]);
                showSlid.run();
            };
            String label = getString(labels[i]);
            minus[i].setContentDescription(getString(R.string.decrease, label));
            minus[i].setTooltipText(getString(R.string.decrease, label));
            minus[i].setOnClickListener(view -> step.accept(-1));
            plus[i].setContentDescription(getString(R.string.increase, label));
            plus[i].setTooltipText(getString(R.string.increase, label));
            plus[i].setOnClickListener(view -> step.accept(1));
            // Typed, it moves the slider. Past the slider's end it shows the most and waits; left bad or empty, it
            // goes back to the slider's value.
            TextInputLayout field = fields[i];
            EditText number = field.getEditText();
            number.addTextChangedListener(
                afterTextChanged(text -> {
                    if (!number.hasFocus()) {
                        return;
                    }
                    boolean over = !text.isEmpty() && Integer.parseInt(text) > slider.getValueTo();
                    field.setError(over ? getString(R.string.up_to, Math.round(slider.getValueTo())) : null);
                    if (text.isEmpty() || over) {
                        return;
                    }
                    hct[part] = Integer.parseInt(text);
                    slider.setValue(hct[part]);
                    showSlid.run();
                })
            );
            number.setOnFocusChangeListener((view, hasFocus) -> {
                if (!hasFocus) {
                    field.setError(null);
                    showNumbers.run();
                }
            });
        }
        hex.addTextChangedListener(
            afterTextChanged(text -> {
                save.setEnabled(text.length() == 6);
                if (text.length() != 6) {
                    return;
                }
                color[0] = 0xFF000000 | Integer.parseInt(text, 16);
                ColorStateList tint = ColorStateList.valueOf(color[0]);
                for (Slider slider : sliders) {
                    slider.setThumbTintList(tint);
                }
                sliders[0].setTrackActiveTintList(tint);
                shapes[0].setColor(color[0]);
                int[] roles = rolesFrom(color[0]);
                for (int i = 0; i < roles.length; i++) {
                    shapes[i + 1].setColor(roles[i]);
                }
                if (!sliding[0]) {
                    Hct typed = Hct.fromInt(color[0]);
                    hct[0] = (float) typed.getHue();
                    hct[1] = (float) typed.getChroma();
                    hct[2] = (float) typed.getTone();
                    for (int i = 0; i < sliders.length; i++) {
                        sliders[i].setValue(Math.max(sliders[i].getValueFrom(), Math.min(hct[i], sliders[i].getValueTo())));
                    }
                }
                for (int part = 1; part < tracks.length; part++) {
                    tracks[part].setColors(gradient(hct, part, sliders[part]));
                }
                showNumbers.run();
            })
        );
        // Back to the color it opened on: the saved custom accent, or what it started from without one. Filled in
        // that color's primary, so it shows which.
        MaterialButton reset = content.findViewById(R.id.reset);
        DynamicScheme startScheme = schemeFrom(start);
        MaterialDynamicColors startRoles = new MaterialDynamicColors();
        reset.setBackgroundTintList(ColorStateList.valueOf(startRoles.primary().getArgb(startScheme)));
        reset.setIconTint(ColorStateList.valueOf(startRoles.onPrimary().getArgb(startScheme)));
        reset.setOnClickListener(view -> {
            // Out of any field, so the typed numbers are rewritten too
            content.findViewById(R.id.dialog_content).requestFocus();
            for (TextInputLayout field : fields) {
                field.setError(null);
            }
            hex.setText(hexOf(start));
        });
        hex.setText(hexOf(color[0]));
    }

    /** The colors along a slider for one part of an HCT color, the other parts held */
    @SuppressLint("RestrictedApi")
    private static int[] gradient(float[] hct, int part, Slider slider) {
        // Enough that the steps don't show
        int[] colors = new int[16];
        float[] along = hct.clone();
        for (int i = 0; i < colors.length; i++) {
            along[part] = slider.getValueFrom() + (slider.getValueTo() - slider.getValueFrom()) * i / (colors.length - 1);
            colors[i] = Hct.from(along[0], along[1], along[2]).toInt();
        }
        return colors;
    }

    private static String hexOf(int color) {
        return String.format(Locale.ROOT, "%06X", color & 0xFFFFFF);
    }

    private static int themeIndex() {
        for (int i = 0; i < THEME_MODES.length; i++) {
            if (THEME_MODES[i] == AppCompatDelegate.getDefaultNightMode()) {
                return i;
            }
        }
        return 0;
    }

    private void confirm(int title, int message, int action, Runnable onConfirm) {
        confirm(getText(title), message, action, onConfirm);
    }

    private void confirm(CharSequence title, int message, int action, Runnable onConfirm) {
        new MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setMessage(message)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(action, (dialog, which) -> onConfirm.run())
            .show();
    }

    private void reloadLater(int message) {
        App.requestReload();
        Snackbars.make(services, message, Snackbar.LENGTH_SHORT).show();
    }

    private void checkConnection(Service service) {
        String address = service.address(this);
        showUnderName(service, getString(R.string.checking), secondaryText);
        background.execute(() -> check(service, address));
    }

    private void check(Service service, String address) {
        ConnectionCheck.Result result = ConnectionCheck.run(this, address);
        int colorAttr = result.reachable() ? androidx.appcompat.R.attr.colorPrimary : androidx.appcompat.R.attr.colorError;
        runOnUiThread(() -> {
            // Dropped if the tab was edited, turned off or deleted since
            if (!isDestroyed() && toggles.containsKey(service) && toggles.get(service).isChecked() && address.equals(service.address(this))) {
                showUnderName(service, result.message(), ColorStateList.valueOf(MaterialColors.getColor(checkConnection, colorAttr)));
            }
        });
    }

    /** A second line under the tab's name. color is a state list, so it grays out with the switch. */
    private void showUnderName(Service service, String message, ColorStateList color) {
        SpannableStringBuilder label = new SpannableStringBuilder(service.label(this)).append('\n');
        int start = label.length();
        label.append(message);
        label.setSpan(new TextAppearanceSpan(this, com.google.android.material.R.style.TextAppearance_Material3_BodyMedium), start, label.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        label.setSpan(new TextAppearanceSpan(null, 0, 0, color, null), start, label.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        toggles.get(service).setText(label);
    }

    private void resetLabel(Service service) {
        MaterialSwitch toggle = toggles.get(service);
        String host = service.shownHost(this);
        if (!toggle.isChecked()) {
            showUnderName(service, service.portLabel(this), secondaryText);
        } else if (host != null) {
            showUnderName(service, host, secondaryText);
        } else {
            toggle.setText(service.label(this));
        }
    }

    private void resetLabels() {
        for (Service service : toggles.keySet()) {
            resetLabel(service);
        }
    }

    /** An icon in both states, so the off thumb is drawn large too. */
    private static void showHttps(MaterialSwitch https, TextInputLayout layout) {
        int lock = https.isChecked() ? R.drawable.ic_lock : R.drawable.ic_lock_open_right;
        https.setThumbIconDrawable(AppCompatResources.getDrawable(https.getContext(), lock));
        layout.setPrefixText(https.isChecked() ? "https://" : "http://");
    }

    private void showTabIcon(MaterialSwitch toggle, Service service) {
        showIconWhenOn(toggle, App.https(this, service.server(this)) ? R.drawable.ic_lock : R.drawable.ic_check);
    }

    /** In code, since any thumb icon, even one empty when off, makes MaterialSwitch draw the off thumb large. */
    static void showIconWhenOn(MaterialSwitch view, int icon) {
        view.setThumbIconDrawable(view.isChecked() ? AppCompatResources.getDrawable(view.getContext(), icon) : null);
    }

    private static float centerIn(View view, View ancestor) {
        return topIn(view, ancestor) + view.getHeight() / 2f;
    }

    private static float topIn(View view, View ancestor) {
        float y = 0;
        for (View v = view; v != ancestor; v = (View) v.getParent()) {
            y += v.getTop();
        }
        return y;
    }

    /** Null if the port is free for this tab on the server */
    private String portError(int port, int server, Service service) {
        if (port == 0) {
            return getString(R.string.port_invalid);
        }
        Service owner = Service.usingPort(this, server, port, service);
        return owner == null ? null : getString(R.string.port_in_use, owner.label(this));
    }

    /** 0 if it isn't a port */
    private static int parsePort(String text) {
        try {
            int port = Integer.parseInt(text);
            return port >= 1 && port <= 65535 ? port : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static TextWatcher afterTextChanged(Consumer<String> action) {
        return new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence text, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence text, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable text) {
                action.accept(text.toString());
            }
        };
    }
}
