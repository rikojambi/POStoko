package com.umkm.smartpos.business.audit;

import com.umkm.smartpos.data.repository.AuditRepository;
import com.umkm.smartpos.domain.model.ActivityItem;
import com.umkm.smartpos.domain.model.AuthenticatedUser;

import java.util.List;
import java.util.Map;

/** Facade audit agar service lain tidak berbicara langsung ke repository audit. */
public final class AuditService {

    private final AuditRepository repository;

    public AuditService(AuditRepository repository) {
        this.repository = repository;
    }

    public void record(AuthenticatedUser user, String action, String module, Map<String, Object> details) {
        record(user, action, module, "AUTH", null, details);
    }

    public void record(AuthenticatedUser user, String action, String module,
                       String entityType, String entityId, Map<String, Object> details) {
        Long userId = user == null ? null : user.user().id();
        String username = user == null ? "sistem" : user.user().username();
        repository.record(userId, username, action, module, entityType, entityId, details);
    }

    public void recordSystem(String action, String module, Map<String, Object> details) {
        repository.record(null, "sistem", action, module, "SYSTEM", null, details);
    }

    public void recordSystem(String action, String module,
                             String entityType, String entityId, Map<String, Object> details) {
        repository.record(null, "sistem", action, module, entityType, entityId, details);
    }

    public List<ActivityItem> recentActivity(int limit) {
        return repository.findRecent(limit);
    }
}
