package br.com.stockmanager.product;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {

    boolean existsBySkuIgnoreCase(String sku);

    boolean existsBySkuIgnoreCaseAndIdNot(String sku, Long id);

    /** Carrega a categoria junto, evitando uma consulta extra por produto na listagem. */
    @Override
    @EntityGraph(attributePaths = "category")
    List<Product> findAll(Specification<Product> spec, Sort sort);

    long countByActiveTrue();

    /** Saldo e custo dos produtos ativos com estoque, para o cálculo do valor total. */
    @Query("""
            SELECT new br.com.stockmanager.product.StockCost(p.quantity, p.costPrice)
              FROM Product p
             WHERE p.active = true AND p.quantity > 0
            """)
    List<StockCost> findActiveStockCosts();

    /*
     * Alterações de saldo são feitas por UPDATE atômico no banco, e não lendo o saldo, somando em Java
     * e gravando. Assim a verificação e a alteração acontecem no mesmo comando, sem janela para
     * condição de corrida. Retornam o número de linhas afetadas: 0 indica que a condição falhou.
     * A versão é incrementada para invalidar edições concorrentes baseadas em dados antigos.
     */

    /** Soma ao saldo de um produto ativo, desde que o resultado não passe do limite. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE Product p
               SET p.quantity = p.quantity + :qty, p.version = p.version + 1, p.updatedAt = :now
             WHERE p.id = :id AND p.active = true AND p.quantity <= :maxBefore
            """)
    int increaseQuantity(@Param("id") Long id, @Param("qty") int qty, @Param("maxBefore") int maxBefore,
            @Param("now") LocalDateTime now);

    /** Subtrai do saldo de um produto ativo somente se houver saldo suficiente. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE Product p
               SET p.quantity = p.quantity - :qty, p.version = p.version + 1, p.updatedAt = :now
             WHERE p.id = :id AND p.active = true AND p.quantity >= :qty
            """)
    int decreaseQuantity(@Param("id") Long id, @Param("qty") int qty, @Param("now") LocalDateTime now);
}
