package br.com.stockmanager.movement;

import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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
}
