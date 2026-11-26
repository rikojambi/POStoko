package com.umkm.smartpos.domain.enums;

/** Kode permission yang dipakai service layer. Harus sinkron dengan migration V002. */
public final class PermissionCode {

    public static final String DASHBOARD_VIEW = "dashboard.view";
    public static final String POS_ACCESS = "pos.access";
    public static final String SALE_CREATE = "sale.create";
    public static final String SALE_VOID = "sale.void";
    public static final String SALE_DELETE = "sale.delete";
    public static final String SALE_RECEIPT_PRINT = "sale.receipt.print";
    public static final String PRODUCT_VIEW = "product.view";
    public static final String PRODUCT_CREATE = "product.create";
    public static final String PRODUCT_EDIT = "product.edit";
    public static final String PRODUCT_DELETE = "product.delete";
    public static final String PRODUCT_IMPORT = "product.import";
    public static final String CATEGORY_MANAGE = "category.manage";
    public static final String SUPPLIER_MANAGE = "supplier.manage";
    public static final String CUSTOMER_VIEW = "customer.view";
    public static final String CUSTOMER_MANAGE = "customer.manage";
    public static final String STOCK_VIEW = "stock.view";
    public static final String STOCK_EDIT = "stock.edit";
    public static final String STOCK_OPNAME = "stock.opname";
    public static final String PURCHASE_VIEW = "purchase.view";
    public static final String PURCHASE_EDIT = "purchase.edit";
    public static final String RETURN_VIEW = "return.view";
    public static final String RETURN_CREATE = "return.create";
    public static final String RETURN_APPROVE = "return.approve";
    public static final String CASH_SHIFT = "cash.shift";
    public static final String CASH_VIEW = "cash.view";
    public static final String EXPENSE_MANAGE = "expense.manage";
    public static final String REPORT_SALES_VIEW = "report.sales.view";
    public static final String REPORT_PROFIT_VIEW = "report.profit.view";
    public static final String REPORT_EXPORT = "report.export";
    public static final String SETTINGS_VIEW = "settings.view";
    public static final String SETTINGS_EDIT = "settings.edit";
    public static final String USER_MANAGE = "user.manage";
    public static final String AUDIT_VIEW = "audit.view";
    public static final String BACKUP_RUN = "backup.run";
    public static final String ANALYTICS_VIEW = "analytics.view";

    private PermissionCode() {
    }
}
