package com.example.reservation;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ReservationChecksTest extends PublicContractTest {
    @Test void verifyPracticeFixtures() throws Exception {
        try (var stream = getClass().getResourceAsStream("/reservationChecks.json")) {
            var examples = mapper.readTree(stream);
            assertEquals(2, examples.size());
            assertEquals(2, examples.get(0).required("quantity").intValue());
            assertEquals(3, examples.get(1).required("quantity").intValue());
            for (var example : examples) {
                reservations.deleteAll();
                products.deleteAll();
                long id = products.save(new Product(7)).getId();
                var first = mvc.perform(post("/api/reservations").contentType(MediaType.APPLICATION_JSON)
                        .content(payload(id, 2, "order-1")))
                        .andExpect(status().isCreated()).andReturn().getResponse();
                long firstId = mapper.readTree(first.getContentAsString()).required("id").longValue();
                assertTrue(firstId > 0);
                assertEquals(5, products.findById(id).orElseThrow().getStock());
                assertEquals(1, reservations.count());

                int quantity = example.required("quantity").intValue();
                var second = mvc.perform(post("/api/reservations").contentType(MediaType.APPLICATION_JSON)
                        .content(payload(id, quantity, "order-1")));
                second.andExpect(status().is(example.required("status").intValue()));
                if (quantity == 2) {
                    assertEquals("SAME_ID", example.required("response").asText());
                    second.andExpect(jsonPath("$.id").value(firstId));
                } else {
                    assertEquals("KEY_CONFLICT", example.required("response").asText());
                    second.andExpect(jsonPath("$.code").value("KEY_CONFLICT"));
                }
                assertEquals(example.required("stock").intValue(), products.findById(id).orElseThrow().getStock());
                assertEquals(example.required("rows").longValue(), reservations.count());
            }
        }
    }
}
