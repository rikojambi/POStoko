package com.umkm.smartpos.presentation.login;

import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.layout.GridPane;
import javafx.stage.Stage;

/** Dialog wajib ganti password saat login pertama kali. */
public final class ChangePasswordDialog {

    private ChangePasswordDialog() {
    }

    public static void show(Stage owner, LoginViewModel viewModel) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle("Ganti password");
        dialog.setHeaderText("Password bawaan harus diganti sebelum melanjutkan.");
        dialog.setContentText("Minimal 8 karakter.");

        PasswordField oldPassword = new PasswordField();
        PasswordField newPassword = new PasswordField();
        PasswordField confirmation = new PasswordField();
        Label error = new Label();
        error.getStyleClass().add("login-message-error");
        error.setWrapText(true);

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));
        grid.add(new Label("Password lama"), 0, 0);
        grid.add(oldPassword, 1, 0);
        grid.add(new Label("Password baru"), 0, 1);
        grid.add(newPassword, 1, 1);
        grid.add(new Label("Ulangi password baru"), 0, 2);
        grid.add(confirmation, 1, 2);
        grid.add(error, 0, 3, 2, 1);

        dialog.getDialogPane().setContent(grid);
        ButtonType save = new ButtonType("Simpan & Masuk", ButtonType.OK.getButtonData());
        dialog.getDialogPane().getButtonTypes().addAll(save, ButtonType.CANCEL);

        Button saveButton = (Button) dialog.getDialogPane().lookupButton(save);
        saveButton.disableProperty().bind(
                oldPassword.textProperty().isEmpty().or(newPassword.textProperty().isEmpty()));

        viewModel.messageProperty().addListener((obs, before, value) -> error.setText(value));

        var result = dialog.showAndWait();
        if (result.isPresent() && result.get() == save) {
            viewModel.changePasswordAndContinue(
                    oldPassword.getText(), newPassword.getText(), confirmation.getText());
        } else {
            viewModel.cancelPasswordChange();
        }
    }
}
