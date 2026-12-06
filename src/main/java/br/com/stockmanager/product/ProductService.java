package br.com.stockmanager.product;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.stockmanager.category.Category;
import br.com.stockmanager.category.CategoryRepository;
import br.com.stockmanager.common.exception.BusinessRuleException;
import br.com.stockmanager.common.exception.ConflictException;
import br.com.stockmanager.common.exception.ResourceNotFoundException;
import br.com.stockmanager.common.text.PortugueseOrder;
import br.com.stockmanager.movement.StockMovement;
import br.com.stockmanager.movement.StockMovementRepository;
import br.com.stockmanager.product.dto.ProductRequest;
import br.com.stockmanager.product.dto.ProductResponse;

@Service
public class ProductService {

    /** Mais crítico primeiro: menor diferença entre saldo e mínimo; empate resolvido pelo nome. */
    private static final Comparator<ProductResponse> LOW_STOCK_ORDER = Comparator
            .comparingInt((ProductResponse p) -> p.quantity() - p.minStock())
            .thenComparing(ProductResponse::name, PortugueseOrder.TEXT);

    private final ProductRepository products;
    private final CategoryRepository categories;
    private final StockMovementRepository movements;

    public ProductService(ProductRepository products, CategoryRepository categories,
            StockMovementRepository movements) {
        this.products = products;
        this.categories = categories;
        this.movements = movements;
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> search(String search, Long categoryId, Boolean active, boolean lowStock) {
        // Ordenado em Java: a ordem do SQLite não respeita acentos ("Água" iria para o fim).
        return products.findAll(ProductSpecifications.filter(search, categoryId, active, lowStock), Sort.by("id"))
                .stream().map(ProductResponse::from).sorted(PortugueseOrder.by(ProductResponse::name)).toList();
    }

    /**
     * Produtos ativos com saldo igual ou inferior ao mínimo, mais críticos primeiro:
     * ordenados pela diferença entre saldo e mínimo (mais negativa primeiro) e depois pelo nome.
     */
    @Transactional(readOnly = true)
    public List<ProductResponse> findLowStock() {
        return search(null, null, null, true).stream()
                .sorted(LOW_STOCK_ORDER)
                .toList();
    }

    @Transactional(readOnly = true)
    public ProductResponse findById(Long id) {
        return ProductResponse.from(getOrThrow(id));
    }

    /**
     * Cadastra o produto. Se houver quantidade inicial, registra uma entrada "Saldo inicial"
     * na mesma transação, para que todo saldo tenha origem rastreável no histórico.
     */
    @Transactional
    public ProductResponse create(ProductRequest request) {
        String sku = normalizeSku(request.sku());
        if (products.existsBySkuIgnoreCase(sku)) {
            throw duplicateSku(sku);
        }
        int initialQuantity = request.initialQuantity() == null ? 0 : request.initialQuantity();

        Product product = new Product(request.name().trim(), sku, normalizeDescription(request.description()),
                getCategoryOrThrow(request.categoryId()), initialQuantity, request.minStock(),
                request.costPrice(), request.salePrice());
        products.save(product);

        if (initialQuantity > 0) {
            movements.save(StockMovement.initialBalance(product, initialQuantity, LocalDate.now()));
        }
        return ProductResponse.from(product);
    }

    @Transactional
    public ProductResponse update(Long id, ProductRequest request) {
        if (request.initialQuantity() != null) {
            throw new BusinessRuleException(
                    "A quantidade não pode ser alterada na edição. Use as entradas e saídas de estoque.");
        }
        Product product = getOrThrow(id);
        String sku = normalizeSku(request.sku());
        if (products.existsBySkuIgnoreCaseAndIdNot(sku, id)) {
            throw duplicateSku(sku);
        }
        product.updateDetails(request.name().trim(), sku, normalizeDescription(request.description()),
                getCategoryOrThrow(request.categoryId()), request.minStock(),
                request.costPrice(), request.salePrice());
        // Força o UPDATE agora para que um conflito de versão apareça dentro desta requisição.
        products.flush();
        return ProductResponse.from(product);
    }

    @Transactional
    public ProductResponse changeStatus(Long id, boolean active) {
        Product product = getOrThrow(id);
        product.setActive(active);
        products.flush();
        return ProductResponse.from(product);
    }

    @Transactional
    public void delete(Long id) {
        Product product = getOrThrow(id);
        if (movements.countByProductId(id) > 0) {
            throw new ConflictException("Não é possível excluir o produto '" + product.getName()
                    + "': ele possui movimentações de estoque. Inative-o em vez de excluí-lo.");
        }
        products.delete(product);
    }

    private Product getOrThrow(Long id) {
        return products.findById(id).orElseThrow(() -> new ResourceNotFoundException("Produto não encontrado."));
    }

    private Category getCategoryOrThrow(Long categoryId) {
        return categories.findById(categoryId)
                .orElseThrow(() -> new BusinessRuleException("A categoria informada não existe."));
    }

    /** O SKU é guardado em maiúsculas para que "abc-1" e "ABC-1" sejam o mesmo código. */
    private static String normalizeSku(String sku) {
        return sku.trim().toUpperCase(Locale.ROOT);
    }

    private static String normalizeDescription(String description) {
        return description == null || description.isBlank() ? null : description.trim();
    }

    private static ConflictException duplicateSku(String sku) {
        return new ConflictException("Já existe um produto com o SKU '" + sku + "'.");
    }
}
