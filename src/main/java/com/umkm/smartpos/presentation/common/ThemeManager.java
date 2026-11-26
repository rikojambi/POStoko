package com.umkm.smartpos.presentation.common;

import com.umkm.smartpos.data.repository.AppSettingsRepository;
import javafx.scene.Scene;

import java.lang.ref.WeakReference;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/** Mengelola tema terang/gelap dan menyimpannya ke app_settings. */
public final class ThemeManager {

    public static final String COMMON_CSS = "/css/common.css";
    private static final String LIGHT_CSS = "/css/theme-light.css";
    private static final String DARK_CSS = "/css/theme-dark.css";

    private final AppSettingsRepository settings;
    private final List<WeakReference<Scene>> scenes = new CopyOnWriteArrayList<>();
    private volatile String currentTheme;
    private final List<Consumer<String>> changeListeners = new CopyOnWriteArrayList<>();

    public ThemeManager(AppSettingsRepository settings) {
        this.settings = settings;
        String stored = settings.get("theme", "light");
        this.currentTheme = "dark".equalsIgnoreCase(stored) ? "dark" : "light";
    }

    public String currentTheme() {
        return currentTheme;
    }

    public boolean isDark() {
        return "dark".equals(currentTheme);
    }

    public void toggle() {
        setTheme(isDark() ? "light" : "dark");
    }

    public void setTheme(String theme) {
        String normalized = "dark".equalsIgnoreCase(theme) ? "dark" : "light";
        if (normalized.equals(currentTheme)) {
            return;
        }
        currentTheme = normalized;
        settings.set("theme", normalized);
        changeListeners.forEach(listener -> listener.accept(normalized));
        refreshAll();
    }

    public void setOnChangeListener(Consumer<String> listener) {
        changeListeners.clear();
        addOnChangeListener(listener);
    }

    public void addOnChangeListener(Consumer<String> listener) {
        if (listener != null) {
            changeListeners.add(listener);
        }
    }

    public void apply(Scene scene) {
        scenes.removeIf(ref -> ref.get() == null || ref.get() == scene);
        scenes.add(new WeakReference<>(scene));
        refreshScene(scene);
    }

    private void refreshAll() {
        scenes.removeIf(ref -> ref.get() == null);
        scenes.forEach(ref -> refreshScene(ref.get()));
    }

    private void refreshScene(Scene scene) {
        if (scene == null) {
            return;
        }
        var stylesheets = scene.getStylesheets();
        stylesheets.remove(LIGHT_CSS);
        stylesheets.remove(DARK_CSS);
        if (!stylesheets.contains(COMMON_CSS)) {
            stylesheets.add(COMMON_CSS);
        }
        stylesheets.add(isDark() ? DARK_CSS : LIGHT_CSS);
    }
}
