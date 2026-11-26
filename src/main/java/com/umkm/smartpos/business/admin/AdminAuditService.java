package com.umkm.smartpos.business.admin;

import com.umkm.smartpos.business.auth.PermissionService;
import com.umkm.smartpos.data.repository.AuditRepository;
import com.umkm.smartpos.domain.enums.PermissionCode;
import com.umkm.smartpos.domain.model.AuditLogRow;
import com.umkm.smartpos.domain.model.AuthenticatedUser;
import com.umkm.smartpos.util.DateTimeUtil;
import com.umkm.smartpos.util.ValidationUtil;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Pencarian audit log untuk administrator dengan pembatasan permission. */
public final class AdminAuditService {

    private final AuditRepository repository;
    private final PermissionService permissions;

    public AdminAuditService(AuditRepository repository, PermissionService permissions) {
        this.repository = repository;
        this.permissions = permissions;
    }

    public List<AuditLogRow> search(AuthenticatedUser user, String fromText, String toText,
                                    String username, String action, int limit) {
        permissions.require(user, PermissionCode.AUDIT_VIEW);
        String fromIso = "";
        String toIso = "";
        if (fromText != null && !fromText.isBlank()) {
            fromIso = parse(fromText, "Tanggal awal").format(DateTimeFormatter.ISO_LOCAL_DATE);
        }
        if (toText != null && !toText.isBlank()) {
            toIso = parse(toText, "Tanggal akhir").format(DateTimeFormatter.ISO_LOCAL_DATE);
        }
        if (!fromIso.isEmpty() && !toIso.isEmpty() && fromIso.compareTo(toIso) > 0) {
            throw new IllegalArgumentException("Tanggal awal tidak boleh setelah tanggal akhir.");
        }
        return repository.search(fromIso, toIso, username, action, limit);
    }

    private static LocalDate parse(String value, String field) {
        String text = ValidationUtil.requireText(value, field, 10);
        try {
            return LocalDate.parse(text, DateTimeUtil.DISPLAY_DATE);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException(field + " harus DD/MM/YYYY.");
        }
    }
}
