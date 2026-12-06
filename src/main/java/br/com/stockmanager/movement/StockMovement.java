package br.com.stockmanager.movement;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.hibernate.annotations.Immutable;

import br.com.stockmanager.product.Product;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

/**
 * Registro imutável de uma entrada ou saída de estoque. Não há setters, o Hibernate ignora
 * alterações ({@link Immutable}) e o banco rejeita UPDATE e DELETE. Correções são feitas
 * com novas movimentações compensatórias.
 */
@Entity
@Immutable
@Table(name = "stock_movement")
public class StockMovement {

    public static final String INITIAL_BALANCE_NOTE = "Saldo inicial";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false, updatable = false)
    private Product product;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private MovementType type;

    @Column(nullable = false, updatable = false)
    private int quantity;

    /** Saldo do produto logo após esta movimentação. */
    @Column(name = "balance_after", nullable = false, updatable = false)
    private int balanceAfter;

    /** Data informada pelo usuário (pode ser retroativa). */
    @Column(name = "movement_date", nullable = false, updatable = false)
    private LocalDate movementDate;

    /** Momento real do registro no sistema. */
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(updatable = false)
    private String note;

    /** Id da movimentação estornada, quando esta é um estorno. */
    @Column(name = "reverses_id", updatable = false)
    private Long reversesId;

    protected StockMovement() {
        // exigido pelo JPA
    }

    public StockMovement(Product product, MovementType type, int quantity, int balanceAfter,
            LocalDate movementDate, String note, Long reversesId) {
        this.product = product;
        this.type = type;
        this.quantity = quantity;
        this.balanceAfter = balanceAfter;
        this.movementDate = movementDate;
        this.note = note;
        this.reversesId = reversesId;
    }

    /** Entrada gerada automaticamente quando um produto é cadastrado já com saldo. */
    public static StockMovement initialBalance(Product product, int quantity, LocalDate date) {
        return new StockMovement(product, MovementType.IN, quantity, quantity, date, INITIAL_BALANCE_NOTE, null);
    }

    @PrePersist
    void onCreate() {
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Product getProduct() {
        return product;
    }

    public MovementType getType() {
        return type;
    }

    public int getQuantity() {
        return quantity;
    }

    public int getBalanceAfter() {
        return balanceAfter;
    }

    public LocalDate getMovementDate() {
        return movementDate;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public String getNote() {
        return note;
    }

    public Long getReversesId() {
        return reversesId;
    }
}
