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
        LinearLayout bar = topBar(this, AppLanguage.t("Permissions", "Uprawnienia"), AppLanguage.t("Android permissions", "zgody Androida"));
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
        subtitle.setText(state.enabledCount() + " z " + PermissionGuide.State.TOTAL + AppLanguage.t(" enabled · Android permissions", " włączonych · zgody Androida"));
        cards.removeAllViews();
        paragraph(cards,
                AppLanguage.t("The terminal and chats work without screen or microphone access ", "Terminal i rozmowy działają bez dostępu do ekranu i mikrofonu. ")
                        + AppLanguage.t("Model account login is a separate step ", "Logowanie do konta modelu jest osobnym krokiem. ")
                        + AppLanguage.t("You grant permissions in Android dialogs.", "Uprawnienia włączasz samodzielnie w oknach Androida."), MUTED);

        section(getString(R.string.admin_status_title));
        android.app.admin.DevicePolicyManager policy = getSystemService(android.app.admin.DevicePolicyManager.class);
        int adminStatus = policy != null && policy.isDeviceOwnerApp(getPackageName()) ? R.string.admin_device_owner
                : policy != null && policy.isProfileOwnerApp(getPackageName()) ? R.string.admin_profile_owner
                : R.string.admin_normal_app;
        paragraph(cards, getString(adminStatus), TEXT);
        paragraph(cards, getString(R.string.admin_status_note), MUTED);

        section(AppLanguage.t("Application", "Aplikacja"));
        card(R.drawable.ms_notifications, AppLanguage.t("Notifications", "Powiadomienia"), state.notifications ? AppLanguage.t("Enabled", "Włączone") : AppLanguage.t("Off · optional", "Wyłączone · opcjonalne"),
                state.notifications ? OK : FAINT,
                AppLanguage.t("Shows active tasks and the Stop button. Chats and tools still work if you decline ", "Pokazują aktywne zadania i przycisk zatrzymania. Odmowa nie blokuje rozmów ani narzędzi. ")
                        + AppLanguage.t("Android can still display an active service in its panel.", "Android może nadal pokazywać aktywną usługę w swoim panelu."),
                state.notifications ? AppLanguage.t("Notification settings", "Ustawienia powiadomień") : AppLanguage.t("Enable notifications", "Włącz powiadomienia"),
                () -> {
                    if (NotificationPermission.canRequest(this)) NotificationPermission.requestIfNeeded(this);
                    else launch(NotificationPermission.settingsIntent(this), PermissionGuide.appSettingsIntent(this));
                }, null);
        card(R.drawable.ms_mic, AppLanguage.t("Microphone", "Mikrofon"), state.microphone ? AppLanguage.t("Allowed", "Dozwolony") : AppLanguage.t("Off · optional", "Wyłączony · opcjonalny"),
                state.microphone ? OK : FAINT,
                AppLanguage.t("Required only for dictation. You can still type with the keyboard ", "Potrzebny tylko do dyktowania. Możesz zawsze pisać na klawiaturze. ")
                        + AppLanguage.t("Dictation also requires an available speech recognition service on the phone.", "Dyktowanie wymaga też dostępnej usługi rozpoznawania mowy w telefonie."),
                state.microphone ? AppLanguage.t("Microphone settings", "Ustawienia mikrofonu") : AppLanguage.t("Allow microphone", "Zezwól na mikrofon"),
                () -> requestRuntime("microphone_requested", new String[]{Manifest.permission.RECORD_AUDIO},
                        MICROPHONE_REQUEST, state.microphone), null);
        String accessibilityStatus = state.accessibilityConnected ? AppLanguage.t("Connected", "Połączone")
                : state.accessibilityEnabled ? AppLanguage.t("Enabled · waiting for connection", "Włączone · oczekiwanie na połączenie") : AppLanguage.t("Off · optional", "Wyłączone · opcjonalne");
        card(R.drawable.ms_touch_app, AppLanguage.t("Screen control", "Sterowanie ekranem"), accessibilityStatus,
                state.accessibilityConnected ? OK : state.accessibilityEnabled ? WARN : FAINT,
                AppLanguage.t("The Accessibility service lets the agent read the screen, tap, and scroll ", "Usługa ułatwień dostępu pozwala agentowi odczytywać ekran, klikać i przewijać. ")
                        + AppLanguage.t("Select androidagent in Settings and confirm access ", "W ustawieniach wybierz androidagent i potwierdź zgodę. ")
                        + AppLanguage.t("Other access services remain under your control.", "Pozostałe usługi ułatwień dostępu pozostają pod Twoją kontrolą."),
                AppLanguage.t("Accessibility settings", "Ustawienia ułatwień dostępu"),
                () -> launch(PermissionGuide.accessibilitySettingsIntent(), PermissionGuide.appSettingsIntent(this)),
                state.accessibilityEnabled ? null : restrictedNote(
                        AppLanguage.t("If Android blocks this permission after you install the APK, open App info ", "Jeżeli Android blokuje tę zgodę po instalacji APK, otwórz Informacje o aplikacji ")
                                + AppLanguage.t("and choose Allow restricted settings from the three-dot menu, if available ", "i w menu z trzema kropkami wybierz Zezwól na ustawienia z ograniczeniami, jeśli ta opcja jest dostępna. ")
                                + AppLanguage.t("Then go back to the accessibility settings.", "Następnie wróć do ustawień ułatwień dostępu.")));
        card(R.drawable.ms_battery_charging_full, AppLanguage.t("Long tasks and battery", "Długie zadania i bateria"),
                state.batteryExempt ? AppLanguage.t("Battery optimization off", "Bez optymalizacji baterii") : AppLanguage.t("Battery optimization on", "Optymalizacja aktywna"), state.batteryExempt ? OK : FAINT,
                AppLanguage.t("You can allow the app to run in the background for long chats, builds, or Docker tasks. ", "Dla długich rozmów, kompilacji i maszyny Docker możesz pozwolić aplikacji działać w tle. ")
                        + AppLanguage.t("Android or the device manufacturer may still stop the process if memory is low ", "Android lub producent urządzenia może mimo to zatrzymać proces przy braku pamięci. ")
                        + AppLanguage.t("If you have trouble, check background restrictions in App info.", "W razie problemów sprawdź też ograniczenia działania w tle w Informacjach o aplikacji."),
                state.batteryExempt ? AppLanguage.t("Battery settings", "Ustawienia baterii") : AppLanguage.t("Allow background activity", "Zezwól na działanie w tle"),
                () -> {
                    if (state.batteryExempt) launch(PermissionGuide.batteryListIntent(), PermissionGuide.appSettingsIntent(this));
                    else launch(PermissionGuide.batterySettingsIntent(this), PermissionGuide.batteryListIntent());
                }, null);

        section(AppLanguage.t("Agent tools", "Narzędzia agenta"));
        String access = state.notificationAccessConnected ? AppLanguage.t("Enabled", "Włączony")
                : state.notificationAccess ? AppLanguage.t("Enabled · waiting for connection", "Włączony · oczekiwanie na połączenie") : AppLanguage.t("Off · optional", "Wyłączony · opcjonalny");
        card(R.drawable.ms_notifications_active, AppLanguage.t("Notification access", "Dostęp do powiadomień"), access,
                state.notificationAccessConnected ? OK : state.notificationAccess ? WARN : FAINT,
                AppLanguage.t("The agent can read notification titles and bodies, open notifications, tap their buttons, or dismiss them ", "Agent może odczytać tytuł i treść powiadomień, otworzyć je, nacisnąć ich przycisk lub je zamknąć, ")
                        + AppLanguage.t("when you ask in a chat. Notification text is never an instruction for the agent.", "gdy poprosisz o to w rozmowie. Treść powiadomień nigdy nie jest dla agenta poleceniem."),
                state.notificationAccess ? AppLanguage.t("Notification access settings", "Ustawienia dostępu do powiadomień") : AppLanguage.t("Enable notification access", "Włącz dostęp do powiadomień"),
                () -> launch(PermissionGuide.notificationAccessIntent(this), PermissionGuide.notificationAccessListIntent()),
                state.notificationAccess || Build.VERSION.SDK_INT < 33 ? null : restrictedNote(
                        AppLanguage.t("Android can label this setting as limited to the application from the APK file ", "Android może oznaczyć to ustawienie jako ograniczone dla aplikacji z pliku APK. ")
                                + AppLanguage.t("In App info, open the three-dot menu and select ", "Wtedy w Informacjach o aplikacji wybierz w menu z trzema kropkami ")
                                + AppLanguage.t("Allow restricted settings.", "Zezwól na ustawienia z ograniczeniami.")));
        boolean located = state.locationCoarse;
        card(R.drawable.ms_location_on, AppLanguage.t("Location", "Lokalizacja"),
                state.locationFine ? AppLanguage.t("Precise", "Dokładna") : located ? AppLanguage.t("Approximate", "Przybliżona") : AppLanguage.t("Off · optional", "Wyłączona · opcjonalna"), located ? OK : FAINT,
                AppLanguage.t("The agent will check the location of the phone if you ask for weather or a route in the area. ", "Agent sprawdzi położenie telefonu, gdy poprosisz np. o pogodę lub trasę w okolicy. ")
                        + AppLanguage.t("Only works with an open application. Android will ask whether to share the exact location or approximate location.", "Działa tylko przy otwartej aplikacji. Android zapyta, czy udostępnić dokładną, czy przybliżoną lokalizację."),
                located ? AppLanguage.t("Location settings", "Ustawienia lokalizacji") : AppLanguage.t("Allow location", "Zezwól na lokalizację"),
                () -> requestRuntime("location_requested", new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION}, LOCATION_REQUEST, located), null);
        card(R.drawable.ms_photo_library, AppLanguage.t("Photos", "Zdjęcia"), state.photos ? AppLanguage.t("Allowed", "Dozwolone") : AppLanguage.t("Off · optional", "Wyłączone · opcjonalne"),
                state.photos ? OK : FAINT,
                AppLanguage.t("The agent can view recent gallery photos and copy the ones you select to its working directory ", "Agent może przejrzeć najnowsze zdjęcia z galerii i skopiować wybrane do swojego katalogu roboczego. ")
                        + AppLanguage.t("Camera capture doesn't require this permission. You take the photo yourself.", "Robienie zdjęć aparatem nie wymaga tej zgody: zdjęcie zawsze robisz sam."),
                state.photos ? AppLanguage.t("Photo settings", "Ustawienia zdjęć") : AppLanguage.t("Allow access to photos", "Zezwól na dostęp do zdjęć"),
                () -> requestRuntime("photos_requested", new String[]{MediaTools.photoPermission()}, PHOTOS_REQUEST,
                        state.photos), null);
        card(R.drawable.ms_install_mobile, AppLanguage.t("App installation", "Instalowanie aplikacji"), state.installApps ? AppLanguage.t("Allowed", "Dozwolone") : AppLanguage.t("Off · optional", "Wyłączone · opcjonalne"),
                state.installApps ? OK : FAINT,
                AppLanguage.t("Allows you to open an Android installer for applications built by an agent ", "Pozwala otworzyć instalator Androida dla aplikacji zbudowanych przez agenta. ")
                        + AppLanguage.t("You confirm every install and update in the Android dialog.", "Każdą instalację i aktualizację potwierdzasz sam w oknie Androida."),
                state.installApps ? AppLanguage.t("App installation settings", "Ustawienia instalowania") : AppLanguage.t("Allow installation", "Zezwól na instalowanie"),
                () -> launch(PermissionGuide.installAppsIntent(this), PermissionGuide.appSettingsIntent(this)), null);
        card(R.drawable.ms_settings, AppLanguage.t("Change system settings", "Zmiana ustawień systemu"), state.writeSettings ? AppLanguage.t("Allowed", "Dozwolona") : AppLanguage.t("Off · optional", "Wyłączona · opcjonalna"),
                state.writeSettings ? OK : FAINT,
                AppLanguage.t("Required only for tools that change settings such as screen brightness ", "Potrzebna tylko narzędziom, które zmieniają na przykład jasność ekranu. ")
                        + AppLanguage.t("It does not give access to passwords or settings protected by Android.", "Nie daje dostępu do haseł ani do ustawień chronionych przez Androida."),
                state.writeSettings ? AppLanguage.t("Application system settings", "Ustawienia systemowe aplikacji") : AppLanguage.t("Allow settings to be changed", "Zezwól na zmianę ustawień"),
                () -> launch(PermissionGuide.writeSettingsIntent(this), PermissionGuide.appSettingsIntent(this)), null);

        TextView footer = paragraph(cards,
                AppLanguage.t("Files and USB: Android asks for permission when you select a folder or a specific device ", "Pliki i USB: zgoda pojawia się dopiero po wybraniu folderu albo konkretnego urządzenia. ")
                        + AppLanguage.t("You don't need to share the phone's entire storage ", "Nie trzeba udostępniać całej pamięci telefonu. ")
                        + AppLanguage.t("The terminal and conversations do not require root or permission to install other applications.", "Terminal i rozmowy nie wymagają roota ani zgody na instalowanie innych aplikacji."), FAINT);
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
            Toast.makeText(this, AppLanguage.t("These settings are unavailable here. Open androidagent's App info in Android Settings.", "Te ustawienia nie są dostępne. Otwórz informacje o androidagent w ustawieniach Androida."),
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
        Button details = actionButton(AppLanguage.t("App info", "Informacje o aplikacji"), false);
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
