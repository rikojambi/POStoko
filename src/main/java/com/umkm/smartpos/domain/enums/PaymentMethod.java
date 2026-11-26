package com.umkm.smartpos.domain.enums;

/** Metode pembayaran yang didukung sistem. */
public enum PaymentMethod {
    CASH("cash", "Tunai"),
    TRANSFER("transfer", "Transfer bank"),
    QRIS("qris", "QRIS"),
    DEBIT("debit", "Debit"),
    CREDIT("credit", "Kredit"),
    EWALLET("ewallet", "E-wallet");

    private final String code;
    private final String label;

    PaymentMethod(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String code() {
        return code;
    }

    public String label() {
        return label;
    }

    public static String labelOf(String code) {
        for (PaymentMethod method : values()) {
            if (method.code.equalsIgnoreCase(code == null ? "" : code)) {
                return method.label;
            }
        }
        return code == null ? "-" : code;
    }
}
