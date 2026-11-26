package com.umkm.smartpos.business.pos;

import com.umkm.smartpos.domain.model.Receipt;
import com.umkm.smartpos.domain.model.SaleItem;
import com.umkm.smartpos.domain.model.SalePayment;
import com.umkm.smartpos.domain.enums.PaymentMethod;
import com.umkm.smartpos.util.DateTimeUtil;
import com.umkm.smartpos.util.MoneyUtil;

import java.util.ArrayList;
import java.util.List;

/** Menyusun teks struk untuk kertas 58 mm, 80 mm, dan A4. */
public final class ReceiptFormatter {

    private ReceiptFormatter() {
    }

    public static int widthOf(int paperSize) {
        return switch (paperSize) {
            case 58 -> 32;
            case 80 -> 48;
            case 210, 297 -> 72;
            default -> 48;
        };
    }

    public static List<String> format(Receipt receipt) {
        int width = widthOf(receipt.paperSize());
        List<String> lines = new ArrayList<>();
        lines.add(center(receipt.storeName(), width));
        if (receipt.storeAddress() != null && !receipt.storeAddress().isBlank()) {
            lines.add(center(receipt.storeAddress(), width));
        }
        if (receipt.storePhone() != null && !receipt.storePhone().isBlank()) {
            lines.add(center("Telp " + receipt.storePhone(), width));
        }
        lines.add(repeat('-', width));
        lines.add(center("STRUK PENJUALAN", width));
        lines.add(repeat('-', width));
        lines.add(twoColumn("No", receipt.invoiceNo(), width));
        lines.add(twoColumn("Waktu", receipt.createdAt(), width));
        lines.add(twoColumn("Kasir", receipt.cashierName(), width));
        if (receipt.customerName() != null && !receipt.customerName().isBlank()) {
            lines.add(twoColumn("Pelanggan", receipt.customerName(), width));
        }
        lines.add(repeat('-', width));
        for (SaleItem item : receipt.items()) {
            lines.add(fit(item.quantity() + "x " + item.productNameSnapshot(), width));
            lines.add(twoColumn("  " + MoneyUtil.format(item.unitPrice()),
                    MoneyUtil.format(item.subtotal()), width));
        }
        lines.add(repeat('-', width));
        lines.add(twoColumn("Subtotal", MoneyUtil.format(receipt.subtotal()), width));
        if (receipt.discountAmount() > 0) {
            lines.add(twoColumn("Diskon", "-" + MoneyUtil.format(receipt.discountAmount()), width));
        }
        if (receipt.taxAmount() > 0) {
            lines.add(twoColumn("Pajak", MoneyUtil.format(receipt.taxAmount()), width));
        }
        if (receipt.roundingAmount() != 0) {
            lines.add(twoColumn("Pembulatan", MoneyUtil.format(receipt.roundingAmount()), width));
        }
        lines.add(twoColumn("TOTAL", MoneyUtil.format(receipt.totalAmount()), width));
        lines.add(repeat('-', width));
        for (SalePayment payment : receipt.payments()) {
            lines.add(twoColumn(PaymentMethod.labelOf(payment.method()),
                    MoneyUtil.format(payment.amount()), width));
            if (payment.referenceNo() != null && !payment.referenceNo().isBlank()) {
                lines.add(twoColumn("  Ref", payment.referenceNo(), width));
            }
        }
        lines.add(repeat(' ', width));
        lines.add(center("Terima kasih telah berbelanja", width));
        lines.add(center(DateTimeUtil.DISPLAY_DATE.format(DateTimeUtil.parseIso(receipt.createdAt())), width));
        return lines;
    }

    private static String center(String text, int width) {
        String value = ascii(fit(text == null ? "" : text, width));
        int spaces = Math.max(0, width - value.length());
        int left = spaces / 2;
        return " ".repeat(left) + value + " ".repeat(spaces - left);
    }

    private static String twoColumn(String left, String right, int width) {
        String first = ascii(fit(left == null ? "" : left, Math.max(6, width / 2)));
        String second = ascii(fit(right == null ? "" : right, width - first.length()));
        return first + " ".repeat(Math.max(1, width - first.length() - second.length())) + second;
    }

    private static String fit(String text, int width) {
        String value = text == null ? "" : text.replace('\n', ' ').trim();
        return value.length() <= width ? value : value.substring(0, width);
    }

    private static String repeat(char value, int count) {
        return String.valueOf(value).repeat(Math.max(0, count));
    }

    /** Standard PDF Type1 font hanya mendukung ASCII; karakter lokal diganti equivalennya. */
    private static String ascii(String text) {
        return text.replace("—", "-").replace("–", "-").replace("Rp ", "Rp")
                .replaceAll("[^\\x20-\\x7E]", "?");
    }
}
