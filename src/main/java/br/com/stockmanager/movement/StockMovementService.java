package br.com.stockmanager.movement;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.stockmanager.common.dto.PageResponse;
import br.com.stockmanager.common.exception.BusinessRuleException;
import br.com.stockmanager.common.exception.ConflictException;
import br.com.stockmanager.common.exception.ResourceNotFoundException;
import br.com.stockmanager.movement.dto.MovementRequest;
import br.com.stockmanager.movement.dto.MovementResponse;
import br.com.stockmanager.product.Product;
import br.com.stockmanager.product.ProductRepository;

/**
 * Regras de entrada, saída e estorno de estoque.
 *
 * <p>Consistência: cada operação roda em uma única transação que (1) altera o saldo com um UPDATE
 * condicional e atômico e (2) grava a movimentação com o saldo resultante. Se qualquer passo falhar,
 * a transação inteira é desfeita. O UPDATE da saída só afeta a linha se houver saldo suficiente
 * ({@code quantity >= :qty}), então duas saídas simultâneas nunca deixam o estoque negativo,
 * mesmo que ambas tenham lido o mesmo saldo antes. O CHECK do banco é a última barreira.
 */
@Service
public class StockMovementService {

    /** Limite de saldo por produto, bem abaixo do máximo de um int, para evitar estouro na soma. */
    static final int MAX_BALANCE = 999_999_999;

    private static final int MAX_PAGE_SIZE = 200;
    private static final Sort HISTORY_ORDER = Sort.by(Sort.Order.desc("movementDate"), Sort.Order.desc("id"));

    private final StockMovementRepository movements;
    private final ProductRepository products;

    public StockMovementService(StockMovementRepository movements, ProductRepository products) {
        this.movements = movements;
        this.products = products;
    }

    @Transactional
    public MovementResponse registerEntry(MovementRequest request) {
        return register(MovementType.IN, request);
    }

    @Transactional
    public MovementResponse registerExit(MovementRequest request) {
        return register(MovementType.OUT, request);
    }

    /**
     * Cria a movimentação compensatória de outra: a entrada vira saída e vice-versa, com a mesma
     * quantidade. A original permanece intacta no histórico, e cada uma só pode ser estornada uma vez.
     */
    @Transactional
    public MovementResponse reverse(Long movementId, String note) {
        StockMovement original = getOrThrow(movementId);
        if (original.getReversesId() != null) {
            throw new BusinessRuleException(
                    "Não é possível estornar um estorno. Registre uma nova movimentação, se necessário.");
        }
        if (movements.existsByReversesId(movementId)) {
            throw new ConflictException("Esta movimentação já foi estornada.");
        }
        Long productId = original.getProduct().getId();
        MovementType opposite = original.getType() == MovementType.IN ? MovementType.OUT : MovementType.IN;
        String cleanNote = normalizeNote(note);
        String reversalNote = "Estorno da movimentação #" + movementId + (cleanNote == null ? "" : " - " + cleanNote);

        StockMovement reversal = apply(productId, opposite, original.getQuantity(), LocalDate.now(),
                reversalNote, movementId);
        return MovementResponse.from(reversal, false);
    }

    @Transactional(readOnly = true)
    public MovementResponse findById(Long id) {
        return MovementResponse.from(getOrThrow(id), movements.existsByReversesId(id));
    }

    @Transactional(readOnly = true)
    public PageResponse<MovementResponse> search(Long productId, Long categoryId, MovementType type,
            LocalDate from, LocalDate to, int page, int size) {
        validatePeriod(from, to);
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE), HISTORY_ORDER);
        Page<StockMovement> result = movements.findAll(
                MovementSpecifications.filter(productId, categoryId, type, from, to), pageable);
        Set<Long> reversed = reversedIds(result.getContent());
        return PageResponse.of(result, m -> MovementResponse.from(m, reversed.contains(m.getId())));
    }

    /** Últimas movimentações pela ordem real de registro (não pela data informada). */
    @Transactional(readOnly = true)
    public List<MovementResponse> recent(int limit) {
        Page<StockMovement> result = movements.findAll(MovementSpecifications.all(),
                PageRequest.of(0, limit, Sort.by(Sort.Order.desc("id"))));
        Set<Long> reversed = reversedIds(result.getContent());
        return result.getContent().stream()
                .map(m -> MovementResponse.from(m, reversed.contains(m.getId())))
                .toList();
    }

    /** Valida que o período informado é coerente. Público para ser reutilizado por relatórios. */
    public static void validatePeriod(LocalDate from, LocalDate to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new BusinessRuleException("A data inicial não pode ser posterior à data final.");
        }
    }

    private MovementResponse register(MovementType type, MovementRequest request) {
        StockMovement movement = apply(request.productId(), type, request.quantity(), request.movementDate(),
                normalizeNote(request.note()), null);
        return MovementResponse.from(movement, false);
    }

    /** Atualiza o saldo e registra a movimentação. Deve ser chamado dentro de uma transação. */
    private StockMovement apply(Long productId, MovementType type, int quantity, LocalDate date, String note,
            Long reversesId) {
        LocalDateTime now = LocalDateTime.now();
        int updated = type == MovementType.IN
                ? products.increaseQuantity(productId, quantity, MAX_BALANCE - quantity, now)
                : products.decreaseQuantity(productId, quantity, now);
        if (updated == 0) {
            throw rejection(productId, type, quantity);
        }
        // Lido após o UPDATE, ainda na mesma transação: é o saldo resultante desta operação.
        Product product = products.findById(productId).orElseThrow();
        return movements.save(new StockMovement(product, type, quantity, product.getQuantity(), date, note,
                reversesId));
    }

    /** O UPDATE não afetou nenhuma linha: descobre o motivo para dar uma mensagem clara. */
    private RuntimeException rejection(Long productId, MovementType type, int quantity) {
        Product product = products.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Produto não encontrado."));
        if (!product.isActive()) {
            return new BusinessRuleException(
                    "O produto '" + product.getName() + "' está inativo e não pode receber movimentações.");
        }
        if (type == MovementType.OUT) {
            return new BusinessRuleException("Saldo insuficiente para '" + product.getName() + "': disponível "
                    + product.getQuantity() + ", solicitado " + quantity + ".");
        }
        return new BusinessRuleException(
                "A entrada excede o saldo máximo permitido de " + MAX_BALANCE + " unidades por produto.");
    }

    private Set<Long> reversedIds(List<StockMovement> page) {
        if (page.isEmpty()) {
            return Set.of();
        }
        return new HashSet<>(movements.findReversedIds(page.stream().map(StockMovement::getId).toList()));
    }

    private StockMovement getOrThrow(Long id) {
        return movements.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Movimentação não encontrada."));
    }

    private static String normalizeNote(String note) {
        return note == null || note.isBlank() ? null : note.trim();
    }
}
