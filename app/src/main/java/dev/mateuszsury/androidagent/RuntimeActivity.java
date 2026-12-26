package dev.mateuszsury.androidagent;

import static dev.mateuszsury.androidagent.Ui.*;

import android.app.Dialog;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.util.Linkify;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** Installation is automatic; account authentication stays with the device owner. */
public final class RuntimeActivity extends Screen {
    private static final String[] BACKENDS = {"codex", "claude"}, NAMES = {"Codex", "Claude Code"};
    private static String[] META() { return new String[]{
            "openai · 0.162.1 · ~155 MB",
            "anthropic · 2.1.296 · ~108 MB",
    }; }
    private EmbeddedRuntime runtime;
    private TextView state, details, percent;
    private Dot stateDot;
    private ToolUi.Meter progress;
    private LinearLayout progressRow;
    private Button prepare, cancel;
    private ToolUi.Row terminal, files;
    private final Button[] installs = new Button[2], logins = new Button[2];
    private final TextView[] badges = new TextView[2];
    private final CheckBox[] picks = new CheckBox[2];
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable refresh = new Runnable() {
        public void run() {
            render();
            handler.postDelayed(this, 750);
        }
    };

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        runtime = EmbeddedRuntime.get(this);
        LinearLayout root = column(this);
        root.setBackgroundColor(BG);
        root.setFitsSystemWindows(true);
        root.addView(topBar(this, AppLanguage.t("Environment and accounts", "Środowisko i konta"), "~/runtime · bash · python · node · git"), full());
        ScrollView scroll = new ScrollView(this);
        LinearLayout body = ToolUi.body(this);
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        TextView intro = ToolUi.note(this, AppLanguage.t("This app includes a terminal, Python, Node.js, Git, and the tool bridge. The environment ", "Terminal, Python, Node.js, Git i most narzędzi są w tej aplikacji. Środowisko ")
                + AppLanguage.t("sets itself up automatically. The official clients download separately over the internet. Sign in with your own account.", "przygotowuje się automatycznie. Oficjalni klienci pobierają się osobno przez internet; logujesz się własnym kontem."), 14);
        intro.setPadding(dp(this, 20), dp(this, 10), dp(this, 20), dp(this, 14));
        body.addView(intro, full());

        // ------------------------------------------------------------ hero: environment status
        LinearLayout hero = terminalBox(this, AppLanguage.t("environment", "środowisko"), ACCENT);
        LinearLayout head = row(this);
        head.setGravity(Gravity.TOP);
        stateDot = toolDot(this, FAINT);
        LinearLayout.LayoutParams dotP = new LinearLayout.LayoutParams(dp(this, 16), dp(this, 16));
        dotP.topMargin = dp(this, 3);
        head.addView(stateDot, dotP);
        state = title(this, "", 16);
        state.setPadding(dp(this, 8), 0, 0, 0);
        head.addView(state, weight1());
        hero.addView(head, full());
        progressRow = row(this);
        progress = new ToolUi.Meter(this, ACCENT);
        progressRow.addView(progress, new LinearLayout.LayoutParams(0, dp(this, 6), 1));
        percent = monoText(this, "", 12, ACCENT_TEXT);
        percent.setTypeface(mono(this, 600));
        percent.setGravity(Gravity.END);
        percent.setMinWidth(dp(this, 44));
        progressRow.addView(percent, wrap());
        LinearLayout.LayoutParams pp = full();
        pp.topMargin = dp(this, 12);
        hero.addView(progressRow, pp);
        details = text(this, "", 13, MUTED);
        details.setLineSpacing(dp(this, 2), 1f);
        details.setPadding(0, dp(this, 10), 0, 0);
        hero.addView(details, full());
        prepare = button(this, AppLanguage.t("Prepare selected agents", "Przygotuj wybranych agentów"), true);
        prepare.setOnClickListener(v -> {
            try { runtime.prepare(); } catch (Exception e) { error(e); }
            render();
        });
        hero.addView(prepare, ToolUi.buttonParams(this, 14));
        cancel = button(this, AppLanguage.t("Cancel preparation", "Anuluj przygotowanie"), false);
        cancel.setOnClickListener(v -> {
            runtime.cancelSetup();
            render();
        });
        hero.addView(cancel, ToolUi.buttonParams(this, 8));
        LinearLayout.LayoutParams heroP = cardParams(this);
        heroP.topMargin = dp(this, 4);
        body.addView(hero, heroP);

        // ------------------------------------------------------------ clients
        body.addView(sectionLabel(this, AppLanguage.t("Agent clients", "Klienci agentów")), full());
        String wanted = Prefs.agents(this);
        for (int i = 0; i < BACKENDS.length; i++) {
            final int index = i;
            final String backend = BACKENDS[i];
            LinearLayout card = card(this);
            LinearLayout top = row(this);
            top.addView(agentTile(this, backend));
            LinearLayout texts = column(this);
            texts.setPadding(dp(this, 12), 0, dp(this, 8), 0);
            TextView name = single(title(this, NAMES[i], 16));
            texts.addView(name);
            TextView meta = single(monoText(this, META()[i], 11, FAINT));
            meta.setPadding(0, dp(this, 3), 0, 0);
            texts.addView(meta);
            top.addView(texts, weight1());
            badges[i] = badge(this, "", FAINT);
            top.addView(badges[i], wrap());
            card.addView(top, full());
            picks[i] = ToolUi.checkBox(this, AppLanguage.t("Include in preparation", "Uwzględnij w przygotowaniu"));
            picks[i].setTextColor(MUTED);
            picks[i].setTextSize(13);
            picks[i].setChecked("both".equals(wanted) || backend.equals(wanted));
            picks[i].setOnCheckedChangeListener((b, on) -> pick(index, on));
            LinearLayout.LayoutParams cp = full();
            cp.topMargin = dp(this, 8);
            card.addView(picks[i], cp);
            installs[i] = button(this, AppLanguage.t("Install ", "Zainstaluj ") + NAMES[i], false);
            installs[i].setOnClickListener(v -> {
                try { runtime.installClient(backend); } catch (Exception e) { error(e); }
                render();
            });
            logins[i] = button(this, AppLanguage.t("Sign in to ", "Zaloguj ") + NAMES[i], false);
            logins[i].setOnClickListener(v -> {
                try { TerminalActivity.openLogin(this, backend); } catch (Exception e) { error(e); }
            });
            // One action at a time: install first, then the official login.
            card.addView(installs[i], ToolUi.buttonParams(this, 8));
            card.addView(logins[i], ToolUi.buttonParams(this, 8));
            body.addView(card, cardParams(this));
        }

        // ------------------------------------------------------------ tools
        body.addView(sectionLabel(this, AppLanguage.t("Tools", "Narzędzia")), full());
        LinearLayout tools = ToolUi.group(this);
        terminal = new ToolUi.Row(this, R.drawable.ms_terminal, AppLanguage.t("Open terminal", "Otwórz terminal"), AppLanguage.t("bash · full session with keyboard", "bash · pełna sesja z klawiaturą"), true)
                .onClick(v -> TerminalActivity.openShell(this));
        files = new ToolUi.Row(this, R.drawable.ms_folder, AppLanguage.t("Environment files", "Pliki środowiska"), AppLanguage.t("~/ · projects and home directory", "~/ · projekty i katalog domowy"), true)
                .onClick(v -> startActivity(new Intent(this, RuntimeFilesActivity.class)));
        ToolUi.Row permissions = new ToolUi.Row(this, R.drawable.ms_shield_person, AppLanguage.t("Phone permissions", "Uprawnienia telefonu"), AppLanguage.t("Android permissions for agents", "zgody Androida dla agentów"), true)
                .onClick(v -> PermissionGuide.open(this));
        ToolUi.Row log = new ToolUi.Row(this, R.drawable.ms_menu, AppLanguage.t("Setup log", "Dziennik przygotowania"), "setup.log", true)
                .onClick(v -> showLog());
        ToolUi.Row sources = new ToolUi.Row(this, R.drawable.ms_description, AppLanguage.t("Environment sources and licenses", "Źródła i licencje środowiska"), "SOURCES.txt", true)
                .onClick(v -> showSources());
        ToolUi.add(tools, terminal.view);
        ToolUi.add(tools, files.view);
        ToolUi.add(tools, permissions.view);
        ToolUi.add(tools, log.view);
        ToolUi.add(tools, sources.view);
        body.addView(tools, cardParams(this));
        TextView foot = ToolUi.note(this, AppLanguage.t("Automatic setup doesn't sign you in. Grant system permissions in ", "Automatyczna konfiguracja nie loguje Cię do konta. Zgody systemowe udzielasz w ")
                + AppLanguage.t("Android Settings. The terminal runs with androidagent's permissions and has no root access.", "ustawieniach Androida. Terminal działa z uprawnieniami androidagent; nie ma roota."), 12);
        foot.setTextColor(FAINT);
        foot.setPadding(dp(this, 20), dp(this, 6), dp(this, 20), 0);
        body.addView(foot, full());
        setContentView(root);
        render();
        Motion.stagger(body, 30, 35);
    }

    /** Keep at least one client selected; "both" when both are checked. */
    private void pick(int index, boolean on) {
        boolean codex = picks[0].isChecked(), claude = picks[1].isChecked();
        if (!codex && !claude) {
            picks[index].setChecked(true);
            Motion.shake(picks[index]);
            Toast.makeText(this, AppLanguage.t("Choose at least one agent", "Wybierz co najmniej jednego agenta"), Toast.LENGTH_SHORT).show();
            return;
        }
        Prefs.setAgents(this, codex && claude ? "both" : codex ? "codex" : "claude");
    }

    @Override protected void onResume() {
        super.onResume();
        handler.removeCallbacksAndMessages(null);
        handler.post(refresh);
        if (!runtime.ready() && !runtime.busy() && runtime.error().isEmpty()) runtime.bootstrap();
        else if (runtime.ready()) withToolHost(() -> runtime.refreshAccounts());
    }

    @Override protected void onPause() {
        handler.removeCallbacksAndMessages(null);
        super.onPause();
    }

    private void render() {
        boolean busy = runtime.busy(), ready = runtime.ready();
        String error = runtime.error();
        ToolUi.setText(state, runtime.status());
        int color = !error.isEmpty() ? ERR : busy ? ACCENT : ready ? OK : FAINT;
        stateDot.setColor(color);
        stateDot.setPulsing(busy);
        ToolUi.setText(details, error.isEmpty()
                ? (busy ? AppLanguage.t("You can return to your chats. Setup continues in the background.", "Możesz wrócić do rozmów. Przygotowanie trwa w tle.") : "Terminal: " + (ready ? AppLanguage.t("ready", "gotowy") : AppLanguage.t("preparation required", "przygotowanie wymagane")))
                : error);
        details.setTextColor(error.isEmpty() ? MUTED : ERR);
        int value = runtime.progress();
        progress.set(busy ? Math.max(0.02f, value / 100f) : 0f, ACCENT);
        ToolUi.setText(percent, value + "%");
        ToolUi.setVisible(progressRow, busy);
        ToolUi.setEnabled(prepare, !busy);
        ToolUi.setText(prepare, error.isEmpty() ? AppLanguage.t("Prepare selected agents", "Przygotuj wybranych agentów") : AppLanguage.t("Retry setup", "Ponów przygotowanie"));
        ToolUi.setVisible(cancel, busy);
        for (int i = 0; i < 2; i++) {
            boolean installed = runtime.agentInstalled(BACKENDS[i]);
            boolean signed = installed && SetupState.agentReady(this, BACKENDS[i]);
            ToolUi.setVisible(installs[i], !installed);
            ToolUi.setVisible(logins[i], installed);
            ToolUi.setEnabled(installs[i], ready && !busy && !installed);
            ToolUi.setText(installs[i], installed ? AppLanguage.t("Client installed", "Klient zainstalowany") : AppLanguage.t("Install ", "Zainstaluj ") + NAMES[i]);
            ToolUi.setEnabled(logins[i], installed && !busy);
            ToolUi.setText(logins[i], signed ? AppLanguage.t("Open sign-in · account connected", "Otwórz logowanie · konto połączone") : AppLanguage.t("Sign in to ", "Zaloguj ") + NAMES[i]);
            int badgeColor = signed ? OK : installed ? ACCENT_TEXT : FAINT;
            ToolUi.setText(badges[i], signed ? AppLanguage.t("connected", "połączone") : installed ? AppLanguage.t("installed", "zainstalowany") : AppLanguage.t("none", "brak"));
            if (badges[i].getCurrentTextColor() != badgeColor) {
                badges[i].setTextColor(badgeColor);
                badges[i].setBackground(rounded(this, Theme.withAlpha(badgeColor, 0x22), 6));
            }
        }
        terminal.setEnabled(ready);
        files.setEnabled(ready);
    }

    private void error(Exception e) {
        Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
    }

    private void showLog() {
        LinearLayout content = column(this);
        String log = runtime.setupLog();
        ToolUi.logPanel(content, log.isEmpty() ? AppLanguage.t("No entries.", "Brak wpisów.") : log, ToolUi.screenDp(this, 0.55f), true);
        Button close = button(this, AppLanguage.t("Close", "Zamknij"), false);
        content.addView(close, ToolUi.buttonParams(this, 14));
        Dialog d = ToolUi.sheet(this, AppLanguage.t("Environment setup", "Przygotowanie środowiska"), AppLanguage.t("Log of the most recent setup steps.", "Dziennik ostatnich kroków konfiguracji."), content);
        close.setOnClickListener(v -> d.dismiss());
        d.show();
    }

    private void showSources() {
        try (java.io.InputStream input = getAssets().open("terminal/SOURCES.txt")) {
            java.io.ByteArrayOutputStream content = new java.io.ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) {
                if (content.size() + count > 256 * 1024) throw new java.io.IOException(AppLanguage.t("The source document exceeds the limit", "Dokument źródeł przekracza limit"));
                content.write(buffer, 0, count);
            }
            LinearLayout box = column(this);
            TextView text = ToolUi.logPanel(box, new String(content.toByteArray(), java.nio.charset.StandardCharsets.UTF_8),
                    ToolUi.screenDp(this, 0.55f), false);
            Linkify.addLinks(text, Linkify.WEB_URLS);
            Button close = button(this, AppLanguage.t("Close", "Zamknij"), false);
            box.addView(close, ToolUi.buttonParams(this, 14));
            Dialog d = ToolUi.sheet(this, AppLanguage.t("Sources and licences", "Źródła i licencje"), null, box);
            close.setOnClickListener(v -> d.dismiss());
            d.show();
        } catch (Exception exception) {
            error(exception);
        }
    }
}
