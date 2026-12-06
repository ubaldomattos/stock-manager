package br.com.stockmanager.report;

import static br.com.stockmanager.report.CsvWriter.date;
import static br.com.stockmanager.report.CsvWriter.dateTime;
import static br.com.stockmanager.report.CsvWriter.integer;
import static br.com.stockmanager.report.CsvWriter.money;
import static br.com.stockmanager.report.CsvWriter.text;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.stockmanager.category.CategoryService;
import br.com.stockmanager.common.text.PortugueseOrder;
import br.com.stockmanager.movement.MovementSpecifications;
import br.com.stockmanager.movement.MovementType;
import br.com.stockmanager.movement.StockMovement;
import br.com.stockmanager.movement.StockMovementRepository;
import br.com.stockmanager.movement.StockMovementService;
import br.com.stockmanager.movement.dto.MovementSummaryResponse;
import br.com.stockmanager.product.Product;
import br.com.stockmanager.product.ProductService;
import br.com.stockmanager.product.dto.ProductResponse;
import br.com.stockmanager.report.dto.CategoryStockResponse;

@Service
public class ReportService {

    private static final String[] PRODUCT_HEADER = {
            "ID", "SKU", "Nome", "Descrição", "Categoria", "Quantidade", "Estoque mínimo", "Preço de custo",
            "Preço de venda", "Valor em estoque (custo)", "Situação", "Estoque baixo", "Criado em", "Atualizado em"};

    private static final String[] MOVEMENT_HEADER = {
            "ID", "Data", "Registrado em", "Tipo", "SKU", "Produto", "Categoria", "Quantidade", "Saldo após",
            "Observação", "Estorno de"};

    /** Exportação em ordem cronológica, como um extrato. */
    private static final Sort CHRONOLOGICAL = Sort.by(Sort.Order.asc("movementDate"), Sort.Order.asc("id"));

    private final ProductService productService;
    private final CategoryService categories;
    private final StockMovementRepository movements;

    public ReportService(ProductService productService, CategoryService categories,
            StockMovementRepository movements) {
        this.productService = productService;
        this.categories = categories;
        this.movements = movements;
    }

    @Transactional(readOnly = true)
    public List<MovementSummaryResponse> movementSummary(Long productId, Long categoryId, LocalDate from,
            LocalDate to) {
        StockMovementService.validatePeriod(from, to);
        return movements.summarize(productId, categoryId, from, to).stream()
                .sorted(PortugueseOrder.by(MovementSummaryResponse::productName))
                .toList();
    }

    /** Todas as categorias, inclusive as sem produtos ativos, em ordem alfabética. */
    @Transactional(readOnly = true)
    public List<CategoryStockResponse> stockByCategory() {
        Map<Long, List<ProductResponse>> byCategory = productService.search(null, null, true, false).stream()
                .collect(Collectors.groupingBy(ProductResponse::categoryId));

        return categories.findAllSorted().stream()
                .map(category -> {
                    List<ProductResponse> items = byCategory.getOrDefault(category.getId(), List.of());
                    long units = items.stream().mapToLong(ProductResponse::quantity).sum();
                    BigDecimal value = items.stream()
                            .map(ReportService::stockValue)
                            .reduce(BigDecimal.ZERO, BigDecimal::add)
                            .setScale(2);
                    return new CategoryStockResponse(category.getId(), category.getName(), items.size(), units, value);
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public byte[] productsCsv(String search, Long categoryId, Boolean active, boolean lowStock) {
        CsvWriter csv = new CsvWriter().row(PRODUCT_HEADER);
        for (ProductResponse p : productService.search(search, categoryId, active, lowStock)) {
            csv.row(integer(p.id()), text(p.sku()), text(p.name()), text(p.description()), text(p.categoryName()),
                    integer(p.quantity()), integer(p.minStock()), money(p.costPrice()), money(p.salePrice()),
                    money(stockValue(p)), p.active() ? "Ativo" : "Inativo", p.lowStock() ? "Sim" : "Não",
                    dateTime(p.createdAt()), dateTime(p.updatedAt()));
        }
        return csv.toBytes();
    }

    @Transactional(readOnly = true)
    public byte[] movementsCsv(Long productId, Long categoryId, MovementType type, LocalDate from, LocalDate to) {
        StockMovementService.validatePeriod(from, to);
        CsvWriter csv = new CsvWriter().row(MOVEMENT_HEADER);
        List<StockMovement> rows = movements.findAll(
                MovementSpecifications.filter(productId, categoryId, type, from, to), CHRONOLOGICAL);
        for (StockMovement m : rows) {
            Product product = m.getProduct();
            csv.row(integer(m.getId()), date(m.getMovementDate()), dateTime(m.getCreatedAt()), m.getType().label(),
                    text(product.getSku()), text(product.getName()), text(product.getCategory().getName()),
                    integer(m.getQuantity()), integer(m.getBalanceAfter()), text(m.getNote()),
                    m.getReversesId() == null ? "" : integer(m.getReversesId()));
        }
        return csv.toBytes();
    }

    private static BigDecimal stockValue(ProductResponse product) {
        return product.costPrice().multiply(BigDecimal.valueOf(product.quantity()));
    }
}
