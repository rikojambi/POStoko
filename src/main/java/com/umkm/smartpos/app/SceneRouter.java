package com.umkm.smartpos.app;

import com.umkm.smartpos.presentation.login.LoginView;
import com.umkm.smartpos.presentation.shell.MainShellView;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.scene.Scene;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.stage.Stage;
import javafx.util.Duration;

/** Mengelola pergantian scene dan auto logout berdasarkan idle time. */
public final class SceneRouter {

    private final Stage stage;
    private final AppContext context;
    private final Timeline idleWatcher;

    public SceneRouter(Stage stage, AppContext context) {
        this.stage = stage;
        this.context = context;
        this.idleWatcher = new Timeline(new KeyFrame(Duration.seconds(1), event -> checkIdle()));
        this.idleWatcher.setCycleCount(Animation.INDEFINITE);
        this.idleWatcher.play();

        stage.setMinWidth(1024);
        stage.setMinHeight(640);
        stage.setOnCloseRequest(event -> {
            if (context.session().isLoggedIn()) {
                UserSession.LogoutInfo info = context.session().logout();
                context.auth().logout(info.user(), info.historyId(), "APP_CLOSED");
            }
        });
    }

    public void showLogin() {
        LoginView view = new LoginView(context, stage);
        view.viewModel().setOnLoginSuccess(this::showMainShell);
        install(new Scene(view.root(), 1200, 760));
        stage.setTitle(context.storeName() + " — Login");
    }

    public void showMainShell() {
        MainShellView view = new MainShellView(context, this);
        install(new Scene(view.root(), 1280, 780));
        stage.setTitle(context.storeName() + " — Dashboard");
    }

    public void logout() {
        UserSession.LogoutInfo info = context.session().logout();
        context.auth().logout(info.user(), info.historyId(), "MANUAL");
        showLogin();
    }

    public void shutdown() {
        idleWatcher.stop();
        if (context.session().isLoggedIn()) {
            UserSession.LogoutInfo info = context.session().logout();
            context.auth().logout(info.user(), info.historyId(), "APP_STOPPED");
        }
    }

    private void install(Scene scene) {
        context.theme().apply(scene);
        scene.addEventFilter(MouseEvent.ANY, event -> context.session().touch());
        scene.addEventFilter(KeyEvent.ANY, event -> context.session().touch());
        stage.setScene(scene);
        if (!stage.isShowing()) {
            stage.show();
        }
    }

    private void checkIdle() {
        if (!context.session().isLoggedIn()) {
            return;
        }
        long limit = Math.max(1, context.idleMinutes()) * 60_000L;
        if (context.session().idleMillis() >= limit) {
            UserSession.LogoutInfo info = context.session().logout();
            context.auth().logout(info.user(), info.historyId(), "IDLE_TIMEOUT");
            showLogin();
        }
    }
}
