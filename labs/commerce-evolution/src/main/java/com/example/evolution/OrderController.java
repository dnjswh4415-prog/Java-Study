package com.example.evolution;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/orders")
public class OrderController {
 private final OrderService service;
 public OrderController(OrderService service){this.service=service;}
 public record Request(List<OrderService.Item> items){}
 @PostMapping @ResponseStatus(HttpStatus.CREATED) public OrderService.View create(Authentication auth,@RequestBody Request request){return service.create(auth.getName(),request.items());}
 @GetMapping("/{id}") public OrderService.View find(Authentication auth,@PathVariable long id){return service.find(auth.getName(),id);}
}
