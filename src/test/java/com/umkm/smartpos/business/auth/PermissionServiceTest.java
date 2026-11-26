package com.umkm.smartpos.business.auth;

import com.umkm.smartpos.domain.enums.PermissionCode;
import com.umkm.smartpos.domain.model.AuthenticatedUser;
import com.umkm.smartpos.domain.model.User;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class PermissionServiceTest {

    private final PermissionService service = new PermissionService();

    private final User user = new User(1, "kasir", "Kasir", null, null, "hash",
            true, false, 0, null, null);

    @Test
    void userTanpaPermissionDitolak() {
        AuthenticatedUser authenticated = new AuthenticatedUser(user, Set.of("kasir"),
                Set.of(PermissionCode.POS_ACCESS));
        assertTrue(service.has(authenticated, PermissionCode.POS_ACCESS));
        assertFalse(service.has(authenticated, PermissionCode.REPORT_PROFIT_VIEW));
        assertThrows(AccessDeniedException.class,
                () -> service.require(authenticated, PermissionCode.REPORT_PROFIT_VIEW));
    }

    @Test
    void userNullSelaluDitolak() {
        assertFalse(service.has(null, PermissionCode.DASHBOARD_VIEW));
        assertThrows(AccessDeniedException.class,
                () -> service.require(null, PermissionCode.DASHBOARD_VIEW));
    }
}
