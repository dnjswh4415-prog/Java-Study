package com.example.reservation;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.mockito.invocation.Invocation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.MethodArgumentNotValidException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class HttpJourneyTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired DataSource source;
    @MockitoSpyBean ReservationController controller;
    @MockitoSpyBean ReservationService service;
    @MockitoSpyBean ProductRepository products;
    @MockitoSpyBean ReservationRepository reservations;

    record Example(int quantity, int status, int stock, int rows, String code, List<String> calls) {}

    // Real beans and transactions. Compare only the five calls drawn in the diagram.
    private List<String> observed() {
        var labels = Map.of("create", "controller", "reserve", "service", "lockById", "lock",
                "findByProductIdAndRequestKey", "lookup", "saveAndFlush", "save");
        return Stream.of(controller, service, products, reservations)
                .flatMap(bean -> mockingDetails(bean).getInvocations().stream())
                .sorted(Comparator.comparingInt(Invocation::getSequenceNumber))
                .map(call -> call.getMethod().getName())
                .filter(labels::containsKey).map(labels::get).toList();
    }

    @Test void verifyHttpJourney() throws Exception {
        EngineVerification.require(source);
        try (var in = getClass().getResourceAsStream("/httpJourney.json")) {
            var examples = mapper.readValue(in, Example[].class);
            assertEquals(List.of(2, 0, 6), Stream.of(examples).map(Example::quantity).toList());
            for (var example : examples) {
                reservations.deleteAll();
                products.deleteAll();
                long id = products.save(new Product(5)).getId();
                clearInvocations(controller, service, products, reservations);
                var payload = new ReservationController.Request(id, example.quantity(), "order-1");
                var result = mvc.perform(post("/api/reservations").contentType(MediaType.APPLICATION_JSON)
                                .content(mapper.writeValueAsBytes(payload)))
                        .andExpect(handler().methodName("create"))
                        .andExpect(status().is(example.status()));
                assertEquals(example.calls(), observed());
                var exception = result.andReturn().getResolvedException();
                if (example.quantity() == 2) {
                    assertNull(exception);
                    assertNull(example.code());
                    result.andExpect(jsonPath("$.id").isNumber())
                            .andExpect(jsonPath("$.productId").value(id))
                            .andExpect(jsonPath("$.quantity").value(2))
                            .andExpect(jsonPath("$.requestKey").value("order-1"));
                } else {
                    if (example.quantity() == 0) assertInstanceOf(MethodArgumentNotValidException.class, exception);
                    else assertInstanceOf(ReservationError.class, exception);
                    result.andExpect(jsonPath("$.code").value(example.code()));
                }
                assertEquals(example.stock(), products.findById(id).orElseThrow().getStock());
                assertEquals(example.rows(), reservations.count());
            }
        }
    }
}
