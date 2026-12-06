package br.com.stockmanager.movement;

import java.net.URI;
import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.stockmanager.common.dto.PageResponse;
import br.com.stockmanager.movement.dto.MovementRequest;
import br.com.stockmanager.movement.dto.MovementResponse;
import br.com.stockmanager.movement.dto.ReversalRequest;
import jakarta.validation.Valid;

/** Movimentações são somente inclusão e consulta: não há edição nem exclusão. */
@RestController
@RequestMapping("/api/movements")
public class StockMovementController {

    private final StockMovementService service;

    public StockMovementController(StockMovementService service) {
        this.service = service;
    }

    @GetMapping
    public PageResponse<MovementResponse> list(
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) MovementType type,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.search(productId, categoryId, type, from, to, page, size);
    }

    @GetMapping("/{id}")
    public MovementResponse get(@PathVariable Long id) {
        return service.findById(id);
    }

    @PostMapping("/entries")
    public ResponseEntity<MovementResponse> registerEntry(@Valid @RequestBody MovementRequest request) {
        return created(service.registerEntry(request));
    }

    @PostMapping("/exits")
    public ResponseEntity<MovementResponse> registerExit(@Valid @RequestBody MovementRequest request) {
        return created(service.registerExit(request));
    }

    @PostMapping("/{id}/reversal")
    public ResponseEntity<MovementResponse> reverse(@PathVariable Long id,
            @Valid @RequestBody(required = false) ReversalRequest request) {
        return created(service.reverse(id, request == null ? null : request.note()));
    }

    private static ResponseEntity<MovementResponse> created(MovementResponse movement) {
        return ResponseEntity.created(URI.create("/api/movements/" + movement.id())).body(movement);
    }
}
