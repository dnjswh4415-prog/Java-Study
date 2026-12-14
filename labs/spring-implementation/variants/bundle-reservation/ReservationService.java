package com.example.reservation;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReservationService {
    private final ProductRepository products;
    private final ReservationRepository reservations;
    private final AuditProbe audit;

    public ReservationService(ProductRepository products, ReservationRepository reservations, AuditProbe audit) {
        this.products = products;
        this.reservations = reservations;
        this.audit = audit;
    }

    public record Bundle(long lowerReservationId, long higherReservationId) {}

    @Transactional
    public Bundle reserve(long firstId, long secondId, int quantity, String key) {
        if (firstId == secondId || firstId < 1 || secondId < 1 || quantity < 1 || quantity > 1000
                || key == null || !key.matches("[a-z0-9_-]{1,32}")) {
            throw new ReservationError(400, "INVALID_INPUT");
        }
        long low = Math.min(firstId, secondId), high = Math.max(firstId, secondId);
        Product left = products.lockById(low).orElseThrow(() -> new ReservationError(404, "PRODUCT_MISSING"));
        Product right = products.lockById(high).orElseThrow(() -> new ReservationError(404, "PRODUCT_MISSING"));

        String leftKey = key + ":" + high, rightKey = key + ":" + low;
        var a = reservations.findByProductIdAndRequestKey(low, leftKey);
        var b = reservations.findByProductIdAndRequestKey(high, rightKey);
        if (a.isPresent() || b.isPresent()) {
            if (a.isEmpty() || b.isEmpty() || a.get().getQuantity() != quantity || b.get().getQuantity() != quantity) {
                throw new ReservationError(409, "KEY_CONFLICT");
            }
            return new Bundle(a.get().getId(), b.get().getId());
        }
        left.take(quantity);
        right.take(quantity);
        var first = reservations.saveAndFlush(new Reservation(low, leftKey, quantity));
        var second = reservations.saveAndFlush(new Reservation(high, rightKey, quantity));
        audit.record();
        return new Bundle(first.getId(), second.getId());
    }
}
