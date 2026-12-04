package com.example.inventory;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class InventoryControllerTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired InventoryService service;

    @BeforeEach void reset() {
        jdbc.update("DELETE FROM inventory_events");
        jdbc.update("DELETE FROM items");
    }

    private long create(String sku, int quantity) throws Exception {
        String response = mvc.perform(post("/items").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(new InventoryController.CreateItem(sku, "연습 상품", quantity))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return json.readTree(response).path("id").asLong();
    }

    @Test void validatesCreatesReadsAndReservesWithEvent() throws Exception {
        long id = create("SKU-1", 5);
        mvc.perform(get("/items/{id}", id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(5));
        mvc.perform(post("/items/{id}/reserve", id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\":2}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.quantity").value(3));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM inventory_events WHERE item_id=?", Integer.class, id));
        mvc.perform(post("/items").contentType(MediaType.APPLICATION_JSON)
                .content("{\"sku\":\"SKU-1\",\"name\":\"중복\",\"quantity\":3}"))
                .andExpect(status().isConflict());
        mvc.perform(post("/items").contentType(MediaType.APPLICATION_JSON)
                .content("{\"sku\":\"  \",\"name\":\"빈 코드\",\"quantity\":0}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/items").contentType(MediaType.APPLICATION_JSON)
                .content("{\"sku\":\"SKU-2\",\"name\":\"음수\",\"quantity\":-1}"))
                .andExpect(status().isBadRequest());
    }

    @Test void insufficientStockAndUnknownIdDoNotWriteEvent() throws Exception {
        long id = create("SKU-3", 1);
        mvc.perform(post("/items/{id}/reserve", id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\":2}"))
                .andExpect(status().isConflict());
        mvc.perform(post("/items/{id}/reserve", id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\":0}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/items/999999")).andExpect(status().isNotFound());
        mvc.perform(post("/items/999999/reserve").contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\":1}"))
                .andExpect(status().isNotFound());
        assertEquals(1, service.get(id).quantity());
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM inventory_events", Integer.class));
    }

    @Test void concurrentReservationsCannotOverdrawSingleRow() throws Exception {
        long id = create("SKU-4", 3);
        CountDownLatch start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            List<java.util.concurrent.Future<Boolean>> futures = new java.util.ArrayList<>();
            for (int i = 0; i < 2; i++) futures.add(pool.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                try { service.reserve(id, 2); return true; }
                catch (ResponseStatusException ex) { return false; }
            }));
            start.countDown();
            int success = (futures.get(0).get(5, TimeUnit.SECONDS) ? 1 : 0)
                    + (futures.get(1).get(5, TimeUnit.SECONDS) ? 1 : 0);
            assertEquals(1, success);
        }
        assertEquals(1, service.get(id).quantity());
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM inventory_events", Integer.class));
    }
}
