package com.example.springcourse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/items")
public class ItemController {
    private final ItemService service;
    public ItemController(ItemService service){this.service=service;}
    @GetMapping("/{id}") public ItemView get(@PathVariable long id){return service.get(id);}
    @GetMapping public ItemPage list(@RequestParam(defaultValue="0") int page,@RequestParam(required=false) Integer size){return service.list(page,size);}
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public ItemView create(@Valid @RequestBody CreateItem input){return service.create(input.name(),input.quantity());}
    @PostMapping("/{id}/reserve")
    public ItemView reserve(@PathVariable long id,@Valid @RequestBody Reserve input){return service.reserve(id,input.amount());}
    public record CreateItem(@NotBlank @Size(max=100) String name,@NotNull @PositiveOrZero Integer quantity){}
    public record Reserve(@NotNull @Positive Integer amount){}
}
