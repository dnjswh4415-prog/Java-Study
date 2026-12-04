package com.example.inventory;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.dao.DuplicateKeyException;

import java.sql.PreparedStatement;
import java.util.List;

/** Self-contained reference solution: no execution of students' source code or network calls. */
@RestController
@RequestMapping("/items")
public class InventoryController {
    private final InventoryService service;
    public InventoryController(InventoryService service) { this.service = service; }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Item create(@Valid @RequestBody CreateItem request) { return service.create(request); }

    @GetMapping("/{id}")
    public Item get(@PathVariable long id) { return service.get(id); }

    @PostMapping("/{id}/reserve")
    public Item reserve(@PathVariable long id, @Valid @RequestBody Reserve request) {
        return service.reserve(id, request.amount());
    }

    public record CreateItem(@NotBlank @Size(max=40) String sku,
                             @NotBlank @Size(max=120) String name,
                             @NotNull @PositiveOrZero Integer quantity) {}
    public record Reserve(@NotNull @Positive Integer amount) {}
    public record Item(long id, String sku, String name, int quantity) {}
}

@Service
class InventoryService {
    private final JdbcTemplate jdbc;
    private final InventoryEvents events;
    InventoryService(JdbcTemplate jdbc, InventoryEvents events) {
        this.jdbc = jdbc; this.events = events;
    }

    @Transactional
    public InventoryController.Item create(InventoryController.CreateItem input) {
        GeneratedKeyHolder key = new GeneratedKeyHolder();
        try {
            jdbc.update(connection -> {
                PreparedStatement ps = connection.prepareStatement(
                        "INSERT INTO items(sku,name,quantity) VALUES (?,?,?)", new String[]{"ID"});
                ps.setString(1, input.sku().strip());
                ps.setString(2, input.name().strip());
                ps.setInt(3, input.quantity());
                return ps;
            }, key);
        } catch (DuplicateKeyException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "이미 등록된 SKU입니다.");
        }
        if (key.getKey() == null) throw new IllegalStateException("ID를 생성하지 못했습니다.");
        return get(key.getKey().longValue());
    }

    public InventoryController.Item get(long id) {
        List<InventoryController.Item> rows = jdbc.query(
                "SELECT id,sku,name,quantity FROM items WHERE id=?",
                (rs, n) -> new InventoryController.Item(rs.getLong("id"), rs.getString("sku"),
                        rs.getString("name"), rs.getInt("quantity")), id);
        if (rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "상품이 없습니다.");
        return rows.getFirst();
    }

    @Transactional
    public InventoryController.Item reserve(long id, int amount) {
        if (amount <= 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "예약 수량은 양수여야 합니다.");
        int updated = jdbc.update("UPDATE items SET quantity=quantity-? WHERE id=? AND quantity>=?",
                amount, id, amount);
        if (updated == 0) {
            get(id); // distinguish nonexistent item from insufficient stock
            throw new ResponseStatusException(HttpStatus.CONFLICT, "재고가 부족합니다.");
        }
        events.record(id, amount); // failure rolls back the preceding UPDATE in the same transaction
        return get(id);
    }
}

interface InventoryEvents { void record(long itemId, int amount); }

@Repository
class JdbcInventoryEvents implements InventoryEvents {
    private final JdbcTemplate jdbc;
    JdbcInventoryEvents(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    public void record(long itemId, int amount) {
        jdbc.update("INSERT INTO inventory_events(item_id,amount) VALUES (?,?)", itemId, amount);
    }
}
