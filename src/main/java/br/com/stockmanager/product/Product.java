package br.com.stockmanager.product;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import br.com.stockmanager.category.Category;
import br.com.stockmanager.common.persistence.MoneyConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "product")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String sku;

    private String description;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    /**
     * Saldo atual. Só muda por movimentações de estoque (UPDATE atômico em ProductRepository).
     * {@code updatable = false} impede que uma edição do produto regrave um saldo lido antes.
     */
    @Column(nullable = false, updatable = false)
    private int quantity;

    @Column(name = "min_stock", nullable = false)
    private int minStock;

    @Convert(converter = MoneyConverter.class)
    @Column(name = "cost_price_cents", nullable = false)
    private BigDecimal costPrice;

    @Convert(converter = MoneyConverter.class)
    @Column(name = "sale_price_cents", nullable = false)
    private BigDecimal salePrice;

    @Column(nullable = false)
    private boolean active = true;

    /** Bloqueio otimista: detecta duas alterações simultâneas no mesmo produto. */
    @Version
    private long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    protected Product() {
        // exigido pelo JPA
    }

    public Product(String name, String sku, String description, Category category, int initialQuantity,
            int minStock, BigDecimal costPrice, BigDecimal salePrice) {
        this.name = name;
        this.sku = sku;
        this.description = description;
        this.category = category;
        this.quantity = initialQuantity;
        this.minStock = minStock;
        this.costPrice = costPrice;
        this.salePrice = salePrice;
    }

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    /** Atualiza os dados cadastrais. O saldo não é alterado aqui. */
    public void updateDetails(String name, String sku, String description, Category category, int minStock,
            BigDecimal costPrice, BigDecimal salePrice) {
        this.name = name;
        this.sku = sku;
        this.description = description;
        this.category = category;
        this.minStock = minStock;
        this.costPrice = costPrice;
        this.salePrice = salePrice;
    }

    /** Produto ativo com saldo igual ou inferior ao estoque mínimo. Produtos inativos não geram alerta. */
    public boolean isLowStock() {
        return active && quantity <= minStock;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getSku() {
        return sku;
    }

    public String getDescription() {
        return description;
    }

    public Category getCategory() {
        return category;
    }

    public int getQuantity() {
        return quantity;
    }

    public int getMinStock() {
        return minStock;
    }

    public BigDecimal getCostPrice() {
        return costPrice;
    }

    public BigDecimal getSalePrice() {
        return salePrice;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
