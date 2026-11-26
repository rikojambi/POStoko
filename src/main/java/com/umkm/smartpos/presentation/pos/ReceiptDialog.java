package com.umkm.smartpos.presentation.pos;

import com.umkm.smartpos.business.pos.ReceiptFormatter;
import com.umkm.smartpos.domain.model.Receipt;
import com.umkm.smartpos.util.PdfUtil;
import javafx.geometry.Insets;
import javafx.print.PrinterJob;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.TextArea;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/** Preview struk, cetak ke printer default, dan simpan PDF. */
public final class ReceiptDialog {

    private ReceiptDialog() {
    }

    public static void show(Window owner, Receipt receipt) {
        List<String> lines = ReceiptFormatter.format(receipt);
        TextArea preview = new TextArea(String.join(System.lineSeparator(), lines));
        preview.setEditable(false);
        preview.setPrefRowCount(22);
        preview.setPrefColumnCount(ReceiptFormatter.widthOf(receipt.paperSize()));
        preview.getStyleClass().add("appTextField");

        Button printButton = new Button("Cetak");
        Button pdfButton = new Button("Simpan PDF");
        printButton.getStyleClass().add("primaryButton");
        pdfButton.getStyleClass().add("secondaryButton");
        printButton.setOnAction(event -> print(owner, receipt, lines));
        pdfButton.setOnAction(event -> savePdf(owner, receipt, lines));

        VBox content = new VBox(10, preview, pdfButton);
        content.setPadding(new Insets(12));
        Dialog<Void> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle("Struk " + receipt.invoiceNo());
        dialog.setHeaderText("Transaksi tersimpan — pilih tindakan struk");
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.CLOSE);
        dialog.getDialogPane().lookupButton(ButtonType.CLOSE).setOnMouseClicked(event -> dialog.close());
        ((Button) dialog.getDialogPane().lookupButton(ButtonType.CLOSE)).setText("Tutup");
        dialog.setResizable(true);
        dialog.showAndWait();
    }

    private static void print(Window owner, Receipt receipt, List<String> lines) {
        PrinterJob job = PrinterJob.createPrinterJob();
        if (job == null) {
            error(owner, "Tidak ada printer yang tersedia. Gunakan Simpan PDF sebagai alternatif.");
            return;
        }
        Text text = new Text(String.join("\n", lines));
        text.setFont(Font.font("Courier New", receipt.paperSize() == 58 ? 8 : 10));
        try {
            boolean printed = job.printPage((Node) text);
            if (printed) {
                job.endJob();
            } else {
                job.cancelJob();
                error(owner, "Pencetakan dibatalkan.");
            }
        } catch (RuntimeException e) {
            job.cancelJob();
            error(owner, "Gagal mencetak: " + e.getMessage());
        }
    }

    private static void savePdf(Window owner, Receipt receipt, List<String> lines) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Simpan struk PDF");
        chooser.setInitialFileName("struk-" + receipt.invoiceNo().replace('/', '-') + ".pdf");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF", "*.pdf"));
        File file = chooser.showSaveDialog(owner);
        if (file == null) {
            return;
        }
        Path target = file.toPath();
        if (!target.toString().toLowerCase().endsWith(".pdf")) {
            target = target.resolveSibling(target.getFileName() + ".pdf");
        }
        try {
            PdfUtil.writeReceipt(target, lines, receipt.paperSize());
            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.initOwner(owner);
            alert.setTitle("Struk tersimpan");
            alert.setHeaderText(null);
            alert.setContentText("PDF disimpan di " + target);
            alert.showAndWait();
        } catch (IOException e) {
            error(owner, "Gagal menyimpan PDF: " + e.getMessage());
        }
    }

    private static void error(Window owner, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.initOwner(owner);
        alert.setTitle("Struk");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}
