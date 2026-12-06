package br.com.stockmanager.product;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.data.jpa.domain.Specification;

import jakarta.persistence.criteria.Predicate;

/** Filtros combináveis da listagem de produtos. Parâmetros nulos ou vazios são ignorados. */
public final class ProductSpecifications {

    private ProductSpecifications() {
    }

    public static Specification<Product> filter(String search, Long categoryId, Boolean active, boolean lowStock) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (search != null && !search.isBlank()) {
                String pattern = "%" + escapeLike(search.trim().toLowerCase(Locale.ROOT)) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("name")), pattern, '\\'),
                        cb.like(cb.lower(root.get("sku")), pattern, '\\')));
            }
            if (categoryId != null) {
                predicates.add(cb.equal(root.get("category").get("id"), categoryId));
            }
            if (active != null) {
                predicates.add(cb.equal(root.get("active"), active));
            }
            if (lowStock) {
                // Mesma regra de Product#isLowStock: ativo e saldo <= estoque mínimo.
                predicates.add(cb.isTrue(root.get("active")));
                predicates.add(cb.lessThanOrEqualTo(root.<Integer>get("quantity"), root.<Integer>get("minStock")));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    /** Impede que % e _ digitados pelo usuário funcionem como curingas do LIKE. */
    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
