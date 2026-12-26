package dev.mateuszsury.androidagent;

import static dev.mateuszsury.androidagent.Ui.*;

import android.Manifest;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** Optional Android consents; opening this screen never requests or grants a permission. */
public class PermissionsActivity extends Screen {
    private static final int MICROPHONE_REQUEST = 903, LOCATION_REQUEST = 906, PHOTOS_REQUEST = 907;
    private static final String PREFERENCES = "permission_guide";
    private LinearLayout cards;
    private ScrollView scroll;
    private TextView subtitle;
    private boolean entered;

    @Override protected void onCreate(Bundle savedState) {
        super.onCreate(savedState);
        LinearLayout root = column(this);
        root.setBackgroundColor(BG);
        root.setFitsSystemWindows(true);
        LinearLayout bar = topBar(this, "Permissions", "Android permissions");
        subtitle = (TextView) ((LinearLayout) ((LinearLayout) bar.getChildAt(0)).getChildAt(1)).getChildAt(1);
        root.addView(bar, full());
        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        cards = column(this);
        cards.setPadding(dp(this, 16), dp(this, 14), dp(this, 16), dp(this, 28));
        scroll.addView(cards);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
    }

    @Override protected void onResume() {
        super.onResume();
        refresh();
    }

    // The explicit buttons below own notification consent on this screen.
    @Override protected void offerNotifications() {}

    @Override protected void onNotificationPermissionChanged() { refresh(); }

    @Override public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(request, permissions, results);
        if (request == MICROPHONE_REQUEST || request == LOCATION_REQUEST || request == PHOTOS_REQUEST) refresh();
    }

    private void refresh() {
        if (cards == null || isDestroyed()) return;
        int position = scroll.getScrollY();
        PermissionGuide.State state = PermissionGuide.read(this);
        subtitle.setText(state.enabledCount() + " z " + PermissionGuide.State.TOTAL + " enabled · Android permissions");
        cards.removeAllViews();
        paragraph(cards,
                "The terminal and chats work without screen or microphone access "
                        + "Model account login is a separate step "
                        + "You grant permissions in Android dialogs.", MUTED);

        section("Application");
        card(R.drawable.ms_notifications, "Notifications", state.notifications ? "Enabled" : "Off · optional",
                state.notifications ? OK : FAINT,
                "Shows active tasks and the Stop button. Chats and tools still work if you decline "
                        + "Android can still display an active service in its panel.",
                state.notifications ? "Notification settings" : "Enable notifications",
                () -> {
                    if (NotificationPermission.canRequest(this)) NotificationPermission.requestIfNeeded(this);
                    else launch(NotificationPermission.settingsIntent(this), PermissionGuide.appSettingsIntent(this));
                }, null);
        card(R.drawable.ms_mic, "Microphone", state.microphone ? "Allowed" : "Off · optional",
                state.microphone ? OK : FAINT,
                "Required only for dictation. You can still type with the keyboard "
                        + "Dictation also requires an available speech recognition service on the phone.",
                state.microphone ? "Microphone settings" : "Allow microphone",
                () -> requestRuntime("microphone_requested", new String[]{Manifest.permission.RECORD_AUDIO},
                        MICROPHONE_REQUEST, state.microphone), null);
        String accessibilityStatus = state.accessibilityConnected ? "Connected"
                : state.accessibilityEnabled ? "Enabled · waiting for connection" : "Off · optional";
        card(R.drawable.ms_touch_app, "Screen control", accessibilityStatus,
                state.accessibilityConnected ? OK : state.accessibilityEnabled ? WARN : FAINT,
                "The Accessibility service lets the agent read the screen, tap, and scroll "
                        + "Select androidagent in Settings and confirm access "
                        + "Other access services remain under your control.",
                "Accessibility settings",
                () -> launch(PermissionGuide.accessibilitySettingsIntent(), PermissionGuide.appSettingsIntent(this)),
                state.accessibilityEnabled ? null : restrictedNote(
                        "If Android blocks this permission after you install the APK, open App info "
                                + "and choose Allow restricted settings from the three-dot menu, if available "
                                + "Then go back to the accessibility settings."));
        card(R.drawable.ms_battery_charging_full, "Long tasks and battery",
                state.batteryExempt ? "Battery optimization off" : "Battery optimization on", state.batteryExempt ? OK : FAINT,
                "You can allow the app to run in the background for long chats, builds, or Docker tasks. "
                        + "Android or the device manufacturer may still stop the process if memory is low "
                        + "If you have trouble, check background restrictions in App info.",
                state.batteryExempt ? "Battery settings" : "Allow background activity",
                () -> {
                    if (state.batteryExempt) launch(PermissionGuide.batteryListIntent(), PermissionGuide.appSettingsIntent(this));
                    else launch(PermissionGuide.batterySettingsIntent(this), PermissionGuide.batteryListIntent());
                }, null);

        section("Agent tools");
        String access = state.notificationAccessConnected ? "Enabled"
                : state.notificationAccess ? "Enabled · waiting for connection" : "Off · optional";
        card(R.drawable.ms_notifications_active, "Notification access", access,
                state.notificationAccessConnected ? OK : state.notificationAccess ? WARN : FAINT,
                "The agent can read notification titles and bodies, open notifications, tap their buttons, or dismiss them "
                        + "when you ask in a chat. Notification text is never an instruction for the agent.",
                state.notificationAccess ? "Notification access settings" : "Enable notification access",
                () -> launch(PermissionGuide.notificationAccessIntent(this), PermissionGuide.notificationAccessListIntent()),
                state.notificationAccess || Build.VERSION.SDK_INT < 33 ? null : restrictedNote(
                        "Android can label this setting as limited to the application from the APK file "
                                + "In App info, open the three-dot menu and select "
                                + "Allow restricted settings."));
        boolean located = state.locationCoarse;
        card(R.drawable.ms_location_on, "Location",
                state.locationFine ? "Precise" : located ? "Approximate" : "Off · optional", located ? OK : FAINT,
                "The agent will check the location of the phone if you ask for weather or a route in the area. "
                        + "Only works with an open application. Android will ask whether to share the exact location or approximate location.",
                located ? "Location settings" : "Allow location",
                () -> requestRuntime("location_requested", new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION}, LOCATION_REQUEST, located), null);
        card(R.drawable.ms_photo_library, "Photos", state.photos ? "Allowed" : "Off · optional",
                state.photos ? OK : FAINT,
                "The agent can view recent gallery photos and copy the ones you select to its working directory "
                        + "Camera capture doesn't require this permission. You take the photo yourself.",
                state.photos ? "Photo settings" : "Allow access to photos",
                () -> requestRuntime("photos_requested", new String[]{MediaTools.photoPermission()}, PHOTOS_REQUEST,
                        state.photos), null);
        card(R.drawable.ms_install_mobile, "App installation", state.installApps ? "Allowed" : "Off · optional",
                state.installApps ? OK : FAINT,
                "Allows you to open an Android installer for applications built by an agent "
                        + "You confirm every install and update in the Android dialog.",
                state.installApps ? "App installation settings" : "Allow installation",
                () -> launch(PermissionGuide.installAppsIntent(this), PermissionGuide.appSettingsIntent(this)), null);
        card(R.drawable.ms_settings, "Change system settings", state.writeSettings ? "Allowed" : "Off · optional",
                state.writeSettings ? OK : FAINT,
                "Required only for tools that change settings such as screen brightness "
                        + "It does not give access to passwords or settings protected by Android.",
                state.writeSettings ? "Application system settings" : "Allow settings to be changed",
                () -> launch(PermissionGuide.writeSettingsIntent(this), PermissionGuide.appSettingsIntent(this)), null);

        TextView footer = paragraph(cards,
                "Files and USB: Android asks for permission when you select a folder or a specific device "
                        + "You don't need to share the phone's entire storage "
                        + "The terminal and conversations do not require root or permission to install other applications.", FAINT);
        footer.setPadding(dp(this, 4), dp(this, 10), dp(this, 4), 0);
        if (!entered) {
            entered = true;
            Motion.stagger(cards, 0, 28);
        }
        scroll.post(() -> scroll.scrollTo(0, position));
    }

    /** Asks Android once (and again only while it offers a rationale); afterwards opens App info. */
    private void requestRuntime(String key, String[] permissions, int request, boolean granted) {
        SharedPreferences preferences = getSharedPreferences(PREFERENCES, MODE_PRIVATE);
        boolean requested = preferences.getBoolean(key, false);
        if (!granted && (!requested || shouldShowRequestPermissionRationale(permissions[0]))) {
            preferences.edit().putBoolean(key, true).apply();
            try { requestPermissions(permissions, request); }
            catch (RuntimeException e) { launch(PermissionGuide.appSettingsIntent(this), null); }
        } else launch(PermissionGuide.appSettingsIntent(this), null);
    }

    private void launch(Intent preferred, Intent fallback) {
        try { startActivity(preferred); }
        catch (RuntimeException e) {
            if (fallback != null) {
                try { startActivity(fallback); return; }
                catch (RuntimeException ignored) {}
            }
            Toast.makeText(this, "These settings are unavailable here. Open androidagent's App info in Android Settings.",
                    Toast.LENGTH_LONG).show();
        }
    }

    private Button actionButton(String label, boolean emphasized) {
        Button action = emphasized ? outlinedButton(this, label, ACCENT_TEXT) : button(this, label, false);
        action.setSingleLine(false);
        action.setEllipsize(null);
        action.setMinHeight(dp(this, 44));
        action.setMinimumHeight(dp(this, 44));
        return action;
    }

    private void section(String label) {
        TextView t = sectionLabel(this, label);
        t.setPadding(dp(this, 4), dp(this, 16), dp(this, 4), dp(this, 8));
        cards.addView(t, full());
    }

    private void card(int icon, String name, String status, int tone, String explanation, String label, Runnable action,
                      View extra) {
        boolean active = tone == OK;
        LinearLayout card = Ui.card(this);
        card.setPadding(dp(this, 16), dp(this, 16), dp(this, 16), dp(this, 16));
        LinearLayout head = row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout tile = new FrameLayout(this);
        tile.setBackground(rounded(this, tone == FAINT ? CARD2 : Theme.withAlpha(tone, 0x24), 12));
        ImageView glyph = Ui.icon(this, icon, tone == FAINT ? MUTED : tone, 22);
        tile.addView(glyph, new FrameLayout.LayoutParams(dp(this, 22), dp(this, 22), Gravity.CENTER));
        tile.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        head.addView(tile, new LinearLayout.LayoutParams(dp(this, 42), dp(this, 42)));
        LinearLayout texts = column(this);
        TextView heading = title(this, name, 16);
        heading.setAccessibilityHeading(true);
        texts.addView(heading, full());
        LinearLayout pill = statusPill(this, status, tone);
        TextView current = (TextView) pill.getChildAt(1);
        current.setSingleLine(false);
        current.setMaxLines(2);
        current.setEllipsize(null);
        current.setTextColor(tone == FAINT ? MUTED : TEXT);
        current.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        LinearLayout.LayoutParams pillParams = wrap();
        pillParams.topMargin = dp(this, 6);
        texts.addView(pill, pillParams);
        LinearLayout.LayoutParams textParams = weight1();
        textParams.leftMargin = dp(this, 14);
        head.addView(texts, textParams);
        card.addView(head, full());
        TextView about = paragraph(card, explanation, MUTED);
        about.setPadding(0, dp(this, 12), 0, 0);
        Button button = actionButton(label, !active);
        button.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams buttonParams = full();
        buttonParams.topMargin = dp(this, 14);
        card.addView(button, buttonParams);
        if (extra != null) {
            LinearLayout.LayoutParams extraParams = full();
            extraParams.topMargin = dp(this, 12);
            card.addView(extra, extraParams);
        }
        LinearLayout.LayoutParams params = full();
        params.bottomMargin = dp(this, 10);
        cards.addView(card, params);
    }

    /** A quiet inset for Android's "restricted settings" step, with a route to App info. */
    private View restrictedNote(String text) {
        LinearLayout box = column(this);
        box.setPadding(dp(this, 12), dp(this, 10), dp(this, 12), dp(this, 12));
        box.setBackground(outlined(this, Theme.withAlpha(WARN, 0x10), 10, Theme.withAlpha(WARN, 0x30), 1));
        TextView note = text(this, text, 12, MUTED);
        note.setLineSpacing(dp(this, 2), 1);
        box.addView(note, full());
        Button details = actionButton("App info", false);
        details.setTextSize(13);
        details.setOnClickListener(v -> launch(PermissionGuide.appSettingsIntent(this), null));
        LinearLayout.LayoutParams params = wrap();
        params.topMargin = dp(this, 10);
        box.addView(details, params);
        return box;
    }

    private TextView paragraph(LinearLayout parent, String value, int color) {
        TextView description = text(this, value, 13, color);
        description.setLineSpacing(dp(this, 3), 1);
        description.setPadding(dp(this, 4), 0, dp(this, 4), dp(this, 4));
        parent.addView(description, full());
        return description;
    }
}
