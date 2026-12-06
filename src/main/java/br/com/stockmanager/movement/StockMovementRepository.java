package br.com.stockmanager.movement;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import br.com.stockmanager.movement.dto.MovementSummaryResponse;

public interface StockMovementRepository
        extends JpaRepository<StockMovement, Long>, JpaSpecificationExecutor<StockMovement> {

    long countByProductId(Long productId);

    boolean existsByReversesId(Long reversesId);

    /** Dentre os ids informados, devolve os que já foram estornados. */
    @Query("SELECT m.reversesId FROM StockMovement m WHERE m.reversesId IN :ids")
    List<Long> findReversedIds(@Param("ids") Collection<Long> ids);

    /** Carrega o produto junto, evitando uma consulta extra por movimentação no histórico. */
    @Override
    @EntityGraph(attributePaths = "product")
    Page<StockMovement> findAll(Specification<StockMovement> spec, Pageable pageable);

    /** Lista completa (sem paginação) para exportação, com produto e categoria já carregados. */
    @Override
    @EntityGraph(attributePaths = {"product", "product.category"})
    List<StockMovement> findAll(Specification<StockMovement> spec, Sort sort);

    /** Totais de entrada e saída por produto no período. Filtros nulos são ignorados. */
    @Query("""
            SELECT new br.com.stockmanager.movement.dto.MovementSummaryResponse(
                   p.id, p.name, p.sku, c.name,
                   SUM(CASE WHEN m.type = br.com.stockmanager.movement.MovementType.IN THEN m.quantity ELSE 0 END),
                   SUM(CASE WHEN m.type = br.com.stockmanager.movement.MovementType.OUT THEN m.quantity ELSE 0 END),
                   COUNT(m), p.quantity)
              FROM StockMovement m JOIN m.product p JOIN p.category c
             WHERE (:productId IS NULL OR p.id = :productId)
               AND (:categoryId IS NULL OR c.id = :categoryId)
               AND (:from IS NULL OR m.movementDate >= :from)
               AND (:to IS NULL OR m.movementDate <= :to)
             GROUP BY p.id, p.name, p.sku, c.name, p.quantity
             ORDER BY p.name
            """)
    List<MovementSummaryResponse> summarize(@Param("productId") Long productId,
            @Param("categoryId") Long categoryId, @Param("from") LocalDate from, @Param("to") LocalDate to);
}
