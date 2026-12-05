package com.example.springcourse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.aop.support.AopUtils;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
@SpringBootTest
class RollbackLabTest {
    @Autowired ItemService service;
    @Autowired ItemRepository repository;
    @MockitoBean ReservationAudit audit;
    @Test void failureRollsBackManagedEntityChange(){
        long id=service.create("rollback",5).id();
        assertTrue(AopUtils.isAopProxy(service));
        doThrow(new IllegalStateException("simulated audit failure")).when(audit).record(id,2);
        assertThrows(IllegalStateException.class,()->service.reserve(id,2));
        assertEquals(5,repository.findById(id).orElseThrow().getQuantity());
    }
}
