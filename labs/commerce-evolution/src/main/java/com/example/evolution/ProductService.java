package com.example.evolution;
import org.springframework.stereotype.Service;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import static org.springframework.http.HttpStatus.*;
@Service @Transactional(readOnly=true)
public class ProductService {
 private final ProductRepository repository;
 public ProductService(ProductRepository repository){this.repository=repository;}
 public List<Item> list(int page,int size){
  if(page<0||page>10000||size<1||size>100)throw new ResponseStatusException(BAD_REQUEST);
  return repository.findByActiveTrueOrderByIdAsc(PageRequest.of(page,size)).stream().map(ProductService::item).toList();
 }
 public Item find(long id){return repository.findByIdAndActiveTrue(id).map(ProductService::item).orElseThrow(()->new ResponseStatusException(NOT_FOUND));}
 private static Item item(Product p){return new Item(p.getId(),p.getName(),p.getPrice());}
 public record Item(long id,String name,long price){}
}
