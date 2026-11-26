package com.umkm.smartpos.presentation.finance;

import com.umkm.smartpos.app.AppContext;
import javafx.beans.binding.Bindings;
import javafx.scene.control.Button;
import javafx.scene.control.Label;

/** Mengikat input layar keuangan ke ViewModel tanpa logika bisnis. */
public final class FinanceController {

    private final AppContext context;
    private final FinanceViewModel viewModel;
    private final FinanceView view;

    public FinanceController(AppContext context, FinanceViewModel viewModel, FinanceView view) {
        this.context = context;
        this.viewModel = viewModel;
        this.view = view;
    }

    public void bind() {
        for (Button button : view.refreshButtons) {
            button.setOnAction(event -> viewModel.refresh());
        }
        for (Label label : view.statusLabels) {
            label.textProperty().bind(viewModel.statusProperty());
        }
        for (Label label : view.errorLabels) {
            label.textProperty().bind(viewModel.errorProperty());
        }

        view.sessionTable.setItems(viewModel.sessions());
        view.movementTable.setItems(viewModel.movements());
        view.summaryLabel.textProperty().bind(viewModel.summaryTextProperty());
        view.sessionTable.getSelectionModel().selectedItemProperty().addListener(
                (obs, old, value) -> viewModel.selectSession(value));
        view.openShiftButton.setOnAction(event -> viewModel.openShift(
                view.openingField.getText(), view.shiftNotesField.getText()));
        view.closeShiftButton.setOnAction(event -> viewModel.closeShift(
                view.actualField.getText(), view.shiftNotesField.getText()));
        view.recordMovementButton.setOnAction(event -> viewModel.recordMovement(
                view.movementTypeCombo.getValue(), view.movementAmountField.getText(),
                view.movementNotesField.getText()));
        view.openShiftButton.disableProperty().bind(viewModel.canShiftProperty().not());
        view.closeShiftButton.disableProperty().bind(Bindings.createBooleanBinding(
                () -> !viewModel.canShiftProperty().get()
                        || viewModel.sessions().stream().noneMatch(
                                session -> "open".equals(session.status())),
                viewModel.sessions(), viewModel.canShiftProperty()));
        view.recordMovementButton.disableProperty().bind(viewModel.canShiftProperty().not());

        view.expenseTable.setItems(viewModel.expenses());
        view.saveExpenseButton.setOnAction(event -> viewModel.createExpense(
                view.categoryField.getText(), view.expenseDescriptionField.getText(),
                view.expenseAmountField.getText(), view.expenseDateField.getText(),
                view.methodCombo.getValue(), view.referenceField.getText(),
                view.attachShiftCheck.isSelected()));
        view.filterExpenseButton.setOnAction(event -> {
            viewModel.setExpenseFilter(view.expenseFromField.getText(), view.expenseToField.getText());
        });
        view.saveExpenseButton.disableProperty().bind(viewModel.canExpenseProperty().not());
        view.filterExpenseButton.disableProperty().bind(viewModel.canExpenseProperty().not());

        view.cashFlowTable.setItems(viewModel.cashFlow());
        view.profitLabel.textProperty().bind(viewModel.profitTextProperty());
        view.calculateButton.setOnAction(event -> viewModel.calculateReport(
                view.reportFromField.getText(), view.reportToField.getText()));
        view.calculateButton.disableProperty().bind(viewModel.canReportProperty().not());
    }
}
