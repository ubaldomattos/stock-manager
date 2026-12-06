package br.com.stockmanager.movement;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.springframework.data.jpa.domain.Specification;

import jakarta.persistence.criteria.Predicate;

/** Filtros combináveis do histórico. Parâmetros nulos são ignorados; o período é inclusivo. */
public final class MovementSpecifications {

    private MovementSpecifications() {
    }

    public static Specification<StockMovement> filter(Long productId, Long categoryId, MovementType type,
            LocalDate from, LocalDate to) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (productId != null) {
                predicates.add(cb.equal(root.get("product").get("id"), productId));
            }
            if (categoryId != null) {
                predicates.add(cb.equal(root.get("product").get("category").get("id"), categoryId));
            }
            if (type != null) {
                predicates.add(cb.equal(root.get("type"), type));
            }
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.<LocalDate>get("movementDate"), from));
            }
            if (to != null) {
                predicates.add(cb.lessThanOrEqualTo(root.<LocalDate>get("movementDate"), to));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    public static Specification<StockMovement> all() {
        return filter(null, null, null, null, null);
    }
}
