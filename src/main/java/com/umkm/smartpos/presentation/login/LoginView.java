package com.umkm.smartpos.presentation.login;

import com.umkm.smartpos.app.AppContext;
import com.umkm.smartpos.presentation.common.IconFactory;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/** Tampilan login dua panel: brand di kiri, form di kanan. */
public final class LoginView {

    private final AppContext context;
    private final LoginViewModel viewModel;
    private final Stage stage;
    private final BorderPane root = new BorderPane();

    final TextField usernameField = new TextField();
    final PasswordField passwordField = new PasswordField();
    final TextField visiblePasswordField = new TextField();
    final Label messageLabel = new Label();
    final Button loginButton = new Button("Masuk");
    final Button themeButton = new Button();
    final Button eyeButton = new Button();
    final CheckBox rememberBox = new CheckBox("Ingat username");
    final Hyperlink helpLink = new Hyperlink("Lupa password?");

    public LoginView(AppContext context, Stage stage) {
        this.context = context;
        this.stage = stage;
        this.viewModel = new LoginViewModel(context);
        build();
        new LoginController(viewModel, this, context).bind();
    }

    private void build() {
        root.getStyleClass().add("login-root");
        root.setLeft(buildBrandPanel());
        root.setCenter(buildFormPanel());
    }

    private Parent buildBrandPanel() {
        VBox brand = new VBox(18);
        brand.getStyleClass().add("login-brand");
        brand.setAlignment(Pos.CENTER_LEFT);
        brand.setPadding(new Insets(48, 40, 40, 48));
        brand.setPrefWidth(430);
        brand.setMinWidth(360);

        Label logo = new Label("S");
        logo.getStyleClass().add("login-logo");

        Label title = new Label("UMKM SmartPOS");
        title.getStyleClass().add("login-brand-title");

        Label tagline = new Label("Point of Sale desktop yang cepat, aman, dan siap dipakai setiap hari.");
        tagline.getStyleClass().add("login-brand-tagline");
        tagline.setWrapText(true);
        tagline.setMaxWidth(340);

        VBox features = new VBox(10);
        features.getChildren().addAll(
                feature("Transaksi real-time dengan stok terhubung"),
                feature("Laporan keuangan dari data sebenarnya"),
                feature("Tema terang & gelap, ramah 1366x768"));
        features.getStyleClass().add("login-features");

        Label version = new Label("Versi 1.0 — Tahap 2: Master Data");
        version.getStyleClass().add("login-version");

        VBox spacer = new VBox();
        VBox.setVgrow(spacer, javafx.scene.layout.Priority.ALWAYS);
        brand.getChildren().addAll(logo, title, tagline, features, spacer, version);
        return brand;
    }

    private Label feature(String text) {
        Label label = new Label("•  " + text);
        label.getStyleClass().add("login-feature");
        label.setWrapText(true);
        return label;
    }

    private Parent buildFormPanel() {
        VBox formWrapper = new VBox();
        formWrapper.getStyleClass().add("login-form-wrapper");
        formWrapper.setAlignment(Pos.CENTER);
        formWrapper.setPadding(new Insets(32));

        VBox card = new VBox(16);
        card.getStyleClass().add("login-card");
        card.setAlignment(Pos.CENTER_LEFT);
        card.setMaxWidth(420);
        card.setPadding(new Insets(32, 34, 28, 34));

        HBox cardHeader = new HBox();
        cardHeader.setAlignment(Pos.CENTER_RIGHT);
        themeButton.setGraphic(IconFactory.moon(18));
        themeButton.getStyleClass().add("icon-button");
        themeButton.setTooltip(new Tooltip("Ganti tema terang/gelap"));
        cardHeader.getChildren().add(themeButton);

        Label welcome = new Label("Selamat datang kembali");
        welcome.getStyleClass().add("login-title");
        Label store = new Label();
        store.textProperty().bind(viewModel.storeNameProperty());
        store.getStyleClass().add("login-subtitle");

        Label usernameLabel = new Label("Username");
        usernameLabel.getStyleClass().add("field-label");
        usernameField.setPromptText("masukkan username");
        usernameField.getStyleClass().add("appTextField");

        Label passwordLabel = new Label("Password");
        passwordLabel.getStyleClass().add("field-label");

        eyeButton.setGraphic(IconFactory.eye(18));
        eyeButton.getStyleClass().add("icon-button");
        HBox passwordInput = new HBox(6);
        passwordInput.getStyleClass().add("password-input");
        StackPane passwordStack = new StackPane(passwordField, visiblePasswordField);
        passwordField.setPromptText("masukkan password");
        visiblePasswordField.setPromptText("masukkan password");
        visiblePasswordField.setVisible(false);
        visiblePasswordField.setManaged(false);
        HBox.setHgrow(passwordStack, javafx.scene.layout.Priority.ALWAYS);
        passwordInput.getChildren().addAll(passwordStack, eyeButton);

        HBox options = new HBox();
        options.setAlignment(Pos.CENTER_LEFT);
        options.getChildren().addAll(rememberBox, helpLink);

        messageLabel.setWrapText(true);
        messageLabel.getStyleClass().add("login-message");

        loginButton.setMaxWidth(Double.MAX_VALUE);
        loginButton.getStyleClass().add("primaryButton");
        loginButton.setDefaultButton(true);

        Label securityNote = new Label("Sesi otomatis berakhir setelah 15 menit tidak aktif.");
        securityNote.getStyleClass().add("login-note");
        securityNote.setWrapText(true);

        card.getChildren().addAll(cardHeader, welcome, store,
                usernameLabel, usernameField,
                passwordLabel, passwordInput,
                options, messageLabel, loginButton, securityNote);
        formWrapper.getChildren().add(card);
        return formWrapper;
    }

    public Parent root() {
        return root;
    }

    public LoginViewModel viewModel() {
        return viewModel;
    }

    public Stage stage() {
        return stage;
    }
}
