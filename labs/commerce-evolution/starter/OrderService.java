package com.example.evolution;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import static org.springframework.http.HttpStatus.NOT_IMPLEMENTED;
@Service
public class OrderService {
 public OrderService(MemberRepository members,ProductRepository products,InventoryRepository inventory,PurchaseOrderRepository orders){}
 public record Item(Long productId,Integer quantity){}
 public record Line(long productId,int quantity,long unitPrice){}
 public record View(long id,long total,List<Line> items){}
 public View create(String email,List<Item> items){throw new ResponseStatusException(NOT_IMPLEMENTED,"TODO V4");}
 public View create(String email,List<Item> items,String key){throw new ResponseStatusException(NOT_IMPLEMENTED,"TODO V5");}
 public View find(String email,long id){throw new ResponseStatusException(NOT_IMPLEMENTED,"TODO V4");}
}
