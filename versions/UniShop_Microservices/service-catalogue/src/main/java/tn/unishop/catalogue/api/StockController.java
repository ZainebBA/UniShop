package tn.unishop.catalogue.api;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.unishop.catalogue.service.StockService;

/**
 * API INTERNE (non routée par la passerelle) : réservée aux autres microservices.
 * <pre>
 * POST /api/stock/reservations                        réserver (tout ou rien, idempotent)  → 200 | 400 | 404 | 409
 * GET  /api/stock/reservations/{reference}            consulter                             → 200 | 404
 * POST /api/stock/reservations/{reference}/liberation libérer (compensation, idempotent)    → 200 | 404
 * </pre>
 */
@RestController
@RequestMapping("/api/stock/reservations")
public class StockController {
    private final StockService stock;

    public StockController(StockService stock) {
        this.stock = stock;
    }

    @PostMapping
    public ReservationResponse reserver(@Valid @RequestBody ReservationRequest demande) {
        return ReservationResponse.de(stock.reserver(demande));
    }

    @GetMapping("/{reference}")
    public ReservationResponse obtenir(@PathVariable String reference) {
        return ReservationResponse.de(stock.obtenir(reference));
    }

    @PostMapping("/{reference}/liberation")
    public ReservationResponse liberer(@PathVariable String reference) {
        return ReservationResponse.de(stock.liberer(reference));
    }
}
