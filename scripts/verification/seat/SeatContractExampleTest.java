package com.example.reservation;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class SeatContractExampleTest extends CancelPublicTest {
    @Test void sampleSequence() throws Exception {
        long product = stock(3);
        Long reservationId = null;
        try (var stream = getClass().getResourceAsStream("/seatSequence.json")) {
            var rows = mapper.readTree(stream);
            assertEquals(7, rows.size());
            for (var row : rows) {
                String key = row.required("key").asText();
                var result = switch (row.required("method").asText()) {
                    case "POST" -> claim(product, row.required("quantity").intValue(), key);
                    case "DELETE" -> cancel(product, key);
                    default -> throw new IllegalArgumentException();
                };
                int expected = row.required("status").intValue();
                result.andExpect(status().is(expected));
                assertEquals(row.required("stock").intValue(), remaining(product));
                if (expected == 201) {
                    result.andExpect(jsonPath("$.productId").value(product))
                            .andExpect(jsonPath("$.quantity").value(row.required("quantity").intValue()))
                            .andExpect(jsonPath("$.requestKey").value(key));
                    var body = mapper.readTree(result.andReturn().getResponse().getContentAsString());
                    long id = body.required("id").longValue();
                    assertTrue(id > 0);
                    if (reservationId == null) reservationId = id;
                    else assertEquals(reservationId.longValue(), id);
                } else if (expected == 204) {
                    result.andExpect(content().string(""));
                } else {
                    result.andExpect(jsonPath("$.code").value(row.required("code").asText()));
                }
            }
        }
    }

    @Test void inputBoundaries() throws Exception {
        long product = stock(1000);
        claim(product, 1001, "a").andExpect(status().isBadRequest());
        claim(product, 1, "x".repeat(65)).andExpect(status().isBadRequest());
        claim(product, 1, "bad!").andExpect(status().isBadRequest());
        claim(product, 1, "y".repeat(64)).andExpect(status().isCreated());
        cancel(product, "y".repeat(64)).andExpect(status().isNoContent());
        claim(product, 1000, "b").andExpect(status().isCreated());
        assertEquals(0, remaining(product));
    }
}
