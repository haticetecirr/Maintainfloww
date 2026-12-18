package com.maintainflow.equipment;

import java.util.Locale;

import org.springframework.data.jpa.domain.Specification;

/**
 * Search and filter conditions of the equipment list (FR-6).
 * Every condition is optional: a {@code null} value means "no filter".
 */
public final class EquipmentSpecifications {

    private EquipmentSpecifications() {
    }

    /** Code or name contains the text, ignoring upper and lower case. */
    public static Specification<Equipment> codeOrNameContains(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String pattern = "%" + text.trim().toLowerCase(Locale.ROOT) + "%";
        return (root, query, cb) -> cb.or(
                cb.like(cb.lower(root.get("code")), pattern),
                cb.like(cb.lower(root.get("name")), pattern));
    }

    public static Specification<Equipment> hasCategory(EquipmentCategory category) {
        return category == null ? null : (root, query, cb) -> cb.equal(root.get("category"), category);
    }

    public static Specification<Equipment> hasStatus(EquipmentStatus status) {
        return status == null ? null : (root, query, cb) -> cb.equal(root.get("status"), status);
    }

    public static Specification<Equipment> isActive(Boolean active) {
        return active == null ? null : (root, query, cb) -> cb.equal(root.get("active"), active);
    }
}
