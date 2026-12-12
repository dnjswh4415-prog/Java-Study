package com.example.evolution;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import static org.springframework.http.HttpStatus.NOT_IMPLEMENTED;
@Service
public class ProductService {
 private final ProductRepository repository;
 public ProductService(ProductRepository repository){this.repository=repository;}
 public List<Item> list(int page,int size){throw new ResponseStatusException(NOT_IMPLEMENTED,"TODO V1");}
 public Item find(long id){throw new ResponseStatusException(NOT_IMPLEMENTED,"TODO V1");}
 public record Item(long id,String name,long price){}
}
