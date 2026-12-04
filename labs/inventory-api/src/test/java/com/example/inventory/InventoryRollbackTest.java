package com.example.inventory;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;

@SpringBootTest
@ActiveProfiles("test")
class InventoryRollbackTest {
    @Autowired InventoryService service;
    @Autowired JdbcTemplate jdbc;
    @MockitoBean InventoryEvents events;

    @BeforeEach void reset() {
        jdbc.update("DELETE FROM inventory_events");
        jdbc.update("DELETE FROM items");
    }

    @Test void failedEventRollsBackQuantityUpdate() {
        long id = service.create(new InventoryController.CreateItem("ROLLBACK-1", "연습", 3)).id();
        doThrow(new IllegalStateException("simulated event failure")).when(events).record(id, 2);
        assertThrows(IllegalStateException.class, () -> service.reserve(id, 2));
        assertEquals(3, service.get(id).quantity());
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM inventory_events", Integer.class));
    }
}
