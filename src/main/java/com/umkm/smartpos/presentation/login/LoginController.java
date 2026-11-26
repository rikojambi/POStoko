package com.umkm.smartpos.presentation.login;

import com.umkm.smartpos.app.AppContext;
import com.umkm.smartpos.presentation.common.IconFactory;
import javafx.beans.binding.Bindings;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.StackPane;

/** Event handler untuk LoginView. Tidak berisi logika autentikasi. */
public final class LoginController {

    private final LoginViewModel viewModel;
    private final LoginView view;
    private final AppContext context;

    public LoginController(LoginViewModel viewModel, LoginView view, AppContext context) {
        this.viewModel = viewModel;
        this.view = view;
        this.context = context;
    }

    public void bind() {
        Bindings.bindBidirectional(view.usernameField.textProperty(), viewModel.usernameProperty());
        Bindings.bindBidirectional(view.passwordField.textProperty(), viewModel.passwordProperty());
        Bindings.bindBidirectional(view.visiblePasswordField.textProperty(), viewModel.passwordProperty());
        view.rememberBox.selectedProperty().bindBidirectional(viewModel.rememberUsernameProperty());
        view.messageLabel.textProperty().bind(viewModel.messageProperty());

        view.loginButton.disableProperty().bind(
                viewModel.busyProperty()
                        .or(Bindings.createBooleanBinding(
                                () -> isBlank(viewModel.usernameProperty().get())
                                        || isBlank(viewModel.passwordProperty().get()),
                                viewModel.usernameProperty(), viewModel.passwordProperty())));

        viewModel.messageProperty().addListener((obs, old, value) ->
                view.messageLabel.getStyleClass().removeAll("login-message-error"));
        viewModel.messageProperty().addListener((obs, old, value) -> {
            if (value != null && !value.isBlank()) {
                view.messageLabel.getStyleClass().add("login-message-error");
            }
        });

        view.loginButton.setOnAction(event -> viewModel.login());
        view.usernameField.setOnKeyPressed(event -> submitOnEnter(event.getCode()));
        view.passwordField.setOnKeyPressed(event -> submitOnEnter(event.getCode()));
        view.visiblePasswordField.setOnKeyPressed(event -> submitOnEnter(event.getCode()));

        view.eyeButton.setOnAction(event -> {
            boolean show = !viewModel.passwordVisibleProperty().get();
            viewModel.passwordVisibleProperty().set(show);
            view.eyeButton.setTooltip(new Tooltip(show ? "Sembunyikan password" : "Tampilkan password"));
            StackPane stack = (StackPane) view.visiblePasswordField.getParent();
            view.visiblePasswordField.setVisible(show);
            view.visiblePasswordField.setManaged(show);
            view.passwordField.setVisible(!show);
            view.passwordField.setManaged(!show);
            if (show) {
                view.visiblePasswordField.requestFocus();
            } else {
                view.passwordField.requestFocus();
            }
            if (stack != null) {
                stack.requestLayout();
            }
        });

        updateThemeIcon();
        view.themeButton.setOnAction(event -> context.theme().toggle());
        context.theme().addOnChangeListener(theme -> updateThemeIcon());

        view.helpLink.setOnAction(event -> new Alert(Alert.AlertType.INFORMATION,
                "Hubungi owner atau administrator untuk melakukan reset password.",
                ButtonType.OK).showAndWait());

        viewModel.pendingUserProperty().addListener((obs, oldUser, user) -> {
            if (user != null) {
                ChangePasswordDialog.show(view.stage(), viewModel);
            }
        });
    }

    private void submitOnEnter(KeyCode code) {
        if (code == KeyCode.ENTER) {
            viewModel.login();
        }
    }

    private void updateThemeIcon() {
        view.themeButton.setGraphic(context.theme().isDark()
                ? IconFactory.sun(18) : IconFactory.moon(18));
        view.themeButton.setTooltip(new Tooltip(context.theme().isDark()
                ? "Aktifkan tema terang" : "Aktifkan tema gelap"));
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
