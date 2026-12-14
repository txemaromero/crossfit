package com.wodtracker.wods.repository;

import com.wodtracker.wods.domain.Wod;
import com.wodtracker.wods.domain.WodType;
import com.wodtracker.wods.dto.WodFilter;
import java.time.LocalDate;
import org.springframework.data.jpa.domain.Specification;

/** Composable criteria for the WOD catalogue. */
public final class WodSpecifications {

    private WodSpecifications() {
    }

    /** All the filters that are present; athletes ({@code approvedOnly}) never see unapproved WODs. */
    public static Specification<Wod> matching(WodFilter filter, boolean approvedOnly) {
        Specification<Wod> specification = Specification.allOf();
        if (filter.from() != null) {
            specification = specification.and(dateFrom(filter.from()));
        }
        if (filter.to() != null) {
            specification = specification.and(dateTo(filter.to()));
        }
        if (filter.type() != null) {
            specification = specification.and(hasType(filter.type()));
        }
        if (approvedOnly) {
            specification = specification.and(approved());
        }
        return specification;
    }

    static Specification<Wod> dateFrom(LocalDate from) {
        return (root, query, cb) -> cb.greaterThanOrEqualTo(root.get("date"), from);
    }

    static Specification<Wod> dateTo(LocalDate to) {
        return (root, query, cb) -> cb.lessThanOrEqualTo(root.get("date"), to);
    }

    static Specification<Wod> hasType(WodType type) {
        return (root, query, cb) -> cb.equal(root.get("type"), type);
    }

    static Specification<Wod> approved() {
        return (root, query, cb) -> cb.isTrue(root.get("approved"));
    }
}
