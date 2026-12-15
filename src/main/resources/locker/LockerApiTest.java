package com.example.reservation;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes=LockerApiTest.App.class)
@AutoConfigureMockMvc
@org.springframework.test.annotation.DirtiesContext(classMode=org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class LockerApiTest {
    @Configuration @EnableAutoConfiguration @Import(LockerController.class)
    static class App {}
    @Autowired MockMvc mvc;

    void count(int expected) throws Exception {
        mvc.perform(get("/lockers/count")).andExpect(status().isOk())
           .andExpect(content().string(Integer.toString(expected)));
    }
    void store(String id) throws Exception {
        mvc.perform(put("/lockers/{id}", id)).andExpect(status().isCreated());
    }
    void collect(String id) throws Exception {
        mvc.perform(delete("/lockers/{id}", id)).andExpect(status().isNoContent());
    }
    @Test void create() throws Exception {
        count(0); store("Parcel"); count(1); collect("Parcel"); count(0);
    }
    @Test void repeat() throws Exception {
        store("Box");
        mvc.perform(put("/lockers/Box")).andExpect(status().isConflict());
        count(1); collect("Box"); count(0);
    }
    @Test void absent() throws Exception {
        store("Sun");
        mvc.perform(delete("/lockers/Moon")).andExpect(status().isNotFound());
        count(1); collect("Sun"); count(0);
    }
    @Test void reuse() throws Exception {
        store("Bag"); collect("Bag");
        mvc.perform(delete("/lockers/Bag")).andExpect(status().isNotFound());
        store("Bag"); count(1); collect("Bag"); count(0);
    }
    @Test void caseSensitive() throws Exception {
        store("abc"); store("ABC"); count(2);
        collect("abc"); count(1); collect("ABC"); count(0);
    }
}
