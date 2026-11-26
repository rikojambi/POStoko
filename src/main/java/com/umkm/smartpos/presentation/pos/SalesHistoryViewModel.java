package com.umkm.smartpos.presentation.pos;

import com.umkm.smartpos.app.AppContext;
import com.umkm.smartpos.domain.model.Receipt;
import com.umkm.smartpos.domain.model.Sale;
import com.umkm.smartpos.domain.model.SaleDetail;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/** State riwayat transaksi dan struk cetak ulang. */
public final class SalesHistoryViewModel {

    private final AppContext context;
    private final ObservableList<Sale> sales = FXCollections.observableArrayList();
    private final StringProperty search = new SimpleStringProperty();
    private final StringProperty error = new SimpleStringProperty();

    public SalesHistoryViewModel(AppContext context) {
        this.context = context;
        refresh();
    }

    public void refresh() {
        try {
            sales.setAll(context.sales().history(context.session().user(), search.get())
                    .stream().map(SaleDetail::sale).toList());
            error.set("");
        } catch (RuntimeException e) {
            error.set(e.getMessage() == null ? "Gagal memuat riwayat." : e.getMessage());
        }
    }

    public Receipt receipt(long saleId) {
        try {
            Receipt receipt = context.receipts().build(context.session().user(), saleId);
            error.set("");
            return receipt;
        } catch (RuntimeException e) {
            error.set(e.getMessage() == null ? "Gagal membuat struk." : e.getMessage());
            return null;
        }
    }

    public ObservableList<Sale> sales() {
        return sales;
    }

    public StringProperty searchProperty() {
        return search;
    }

    public StringProperty errorProperty() {
        return error;
    }
}
