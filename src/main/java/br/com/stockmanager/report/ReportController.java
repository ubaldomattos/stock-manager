package br.com.stockmanager.report;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.stockmanager.movement.MovementType;
import br.com.stockmanager.movement.dto.MovementSummaryResponse;
import br.com.stockmanager.report.dto.CategoryStockResponse;

@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private static final MediaType CSV = MediaType.parseMediaType("text/csv;charset=UTF-8");

    private final ReportService service;

    public ReportController(ReportService service) {
        this.service = service;
    }

    @GetMapping("/movement-summary")
    public List<MovementSummaryResponse> movementSummary(
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.movementSummary(productId, categoryId, from, to);
    }

    @GetMapping("/stock-by-category")
    public List<CategoryStockResponse> stockByCategory() {
        return service.stockByCategory();
    }

    @GetMapping("/products.csv")
    public ResponseEntity<byte[]> productsCsv(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Boolean active,
            @RequestParam(defaultValue = "false") boolean lowStock) {
        return csv("produtos", service.productsCsv(search, categoryId, active, lowStock));
    }

    @GetMapping("/movements.csv")
    public ResponseEntity<byte[]> movementsCsv(
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) MovementType type,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return csv("movimentacoes", service.movementsCsv(productId, categoryId, type, from, to));
    }

    private static ResponseEntity<byte[]> csv(String baseName, byte[] body) {
        String filename = baseName + "-" + LocalDate.now() + ".csv";
        return ResponseEntity.ok()
                .contentType(CSV)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(filename).build().toString())
                .body(body);
    }
}
