package com.wodtracker.wods.service;

import com.wodtracker.wods.exception.BadRequestException;
import java.util.Set;
import java.util.TreeSet;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/** Restricts {@code sort} to known fields, so clients get a 400 instead of a query error. */
final class PageableGuard {

    private PageableGuard() {
    }

    static void requireSortable(Pageable pageable, Set<String> allowed) {
        for (Sort.Order order : pageable.getSort()) {
            if (!allowed.contains(order.getProperty())) {
                throw new BadRequestException("No se puede ordenar por '" + order.getProperty()
                        + "'. Campos permitidos: " + String.join(", ", new TreeSet<>(allowed)));
            }
        }
    }
}
