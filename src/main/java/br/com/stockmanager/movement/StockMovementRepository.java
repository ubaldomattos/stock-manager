package br.com.stockmanager.movement;

import org.springframework.data.jpa.repository.JpaRepository;

public interface StockMovementRepository extends JpaRepository<StockMovement, Long> {

    long countByProductId(Long productId);
}
