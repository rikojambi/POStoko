package com.umkm.smartpos.presentation.shell;

import com.umkm.smartpos.app.AppContext;
import com.umkm.smartpos.app.SceneRouter;
import com.umkm.smartpos.presentation.common.IconFactory;
import javafx.scene.control.Tooltip;

/** Event handler shell: tema, logout, dan identitas toko. */
public final class MainShellController {

    private final AppContext context;
    private final SceneRouter router;
    private final MainShellView view;

    public MainShellController(AppContext context, SceneRouter router, MainShellView view) {
        this.context = context;
        this.router = router;
        this.view = view;
    }

    public void bind() {
        view.storeLabel.setText(context.storeName());
        view.logoutButton.setOnAction(event -> router.logout());
        updateThemeIcon();
        view.themeButton.setOnAction(event -> context.theme().toggle());
        context.theme().addOnChangeListener(theme -> updateThemeIcon());
    }

    private void updateThemeIcon() {
        view.themeButton.setGraphic(context.theme().isDark()
                ? IconFactory.sun(18) : IconFactory.moon(18));
        view.themeButton.setTooltip(new Tooltip(context.theme().isDark()
                ? "Aktifkan tema terang" : "Aktifkan tema gelap"));
    }
}
