package com.example.springcourse;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.nio.file.Path;
import java.util.ArrayList;
import org.junit.jupiter.api.Test;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.context.event.ApplicationStartedEvent;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.event.ContextClosedEvent;

import static org.junit.jupiter.api.Assertions.*;

class BeanLifecycleTest {
    static class Events extends ArrayList<String> {}

    static class Gateway {
        final Events events;
        Gateway(Events events) {
            this.events = events;
            events.add("Gateway()");
        }
    }

    static class OrderService {
        final Gateway gateway;
        OrderService(Gateway gateway) {
            this.gateway = gateway;
            gateway.events.add("OrderService(Gateway)");
        }
        @PostConstruct void init() { gateway.events.add("@PostConstruct"); }
        @PreDestroy void stop() { gateway.events.add("@PreDestroy"); }
    }

    @TestConfiguration(proxyBeanMethods = false)
    @Import({OrderService.class, Gateway.class})
    static class Lab {
        @Bean ApplicationRunner runner(OrderService service) {
            return args -> service.gateway.events.add("ApplicationRunner.run");
        }
    }

    @Test void recordsDependencyInitializationStartupAndClose() throws Exception {
        var events = new Events();
        var app = new SpringApplicationBuilder(Lab.class)
                .web(WebApplicationType.NONE)
                .initializers(ctx -> ctx.getBeanFactory().registerSingleton("events", events))
                .listeners(event -> {
                    if (event instanceof ApplicationStartedEvent) events.add("ApplicationStartedEvent");
                    if (event instanceof ApplicationReadyEvent) events.add("ApplicationReadyEvent");
                    if (event instanceof ContextClosedEvent) events.add("ContextClosedEvent");
                });
        try (var context = app.run()) {
            var service = context.getBean(OrderService.class);
            assertSame(context.getBean(Gateway.class), service.gateway);
            assertSame(service, context.getBean(OrderService.class));
        }
        var mapper = new ObjectMapper();
        assertEquals(mapper.readTree(Path.of("../../frontend/src/beanTrace.json").toFile()),
                mapper.valueToTree(events));
    }
}
