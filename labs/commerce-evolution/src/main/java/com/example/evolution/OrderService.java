package com.example.evolution;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import static org.springframework.http.HttpStatus.*;
@Service
public class OrderService {
 private final MemberRepository members;private final ProductRepository products;private final InventoryRepository inventory;private final PurchaseOrderRepository orders;
 public OrderService(MemberRepository members,ProductRepository products,InventoryRepository inventory,PurchaseOrderRepository orders){this.members=members;this.products=products;this.inventory=inventory;this.orders=orders;}
 public record Item(Long productId,Integer quantity){}
 public record Line(long productId,int quantity,long unitPrice){}
 public record View(long id,long total,List<Line> items){}
 @Transactional public View create(String email,List<Item> items){return create(email,items,null);}
 @Transactional public View create(String email,List<Item> items,String requestKey){
  if(requestKey!=null&&!requestKey.matches("[A-Za-z0-9_-]{1,64}"))throw new ResponseStatusException(BAD_REQUEST,"Invalid idempotency key");
  if(requestKey!=null)requestKey=keyDigest(requestKey);
  if(items==null||items.isEmpty()||items.size()>10)throw new ResponseStatusException(BAD_REQUEST);
  var sorted=new TreeMap<Long,Integer>();
  for(var item:items){
   if(item==null||item.productId()==null||item.productId()<1||item.quantity()==null||item.quantity()<1||item.quantity()>100||sorted.putIfAbsent(item.productId(),item.quantity())!=null)throw new ResponseStatusException(BAD_REQUEST);
  }
  // Keyed requests acquire the member lock before any non-locking database read.
  // This serializes a member\u0027s retries and avoids a stale MySQL repeatable-read snapshot.
  var member=(requestKey==null?members.findByEmail(email):members.lockByEmail(email)).orElseThrow(()->new ResponseStatusException(UNAUTHORIZED));
  if(requestKey!=null){
   var previous=orders.findByMember_EmailAndRequestKey(email,requestKey);
   if(previous.isPresent()){
    var existing=new TreeMap<Long,Integer>();
    for(var line:previous.get().getLines())existing.put(line.getProductId(),line.getQuantity());
    if(!existing.equals(sorted))throw new ResponseStatusException(CONFLICT,"Idempotency key already used for another request");
    return view(previous.get());
   }
  }
  var order=new PurchaseOrder(member,requestKey);
  for(var item:sorted.entrySet()){
   var product=products.findByIdAndActiveTrue(item.getKey()).orElseThrow(()->new ResponseStatusException(NOT_FOUND));
   var stock=inventory.lockStock(item.getKey()).orElseThrow(()->new ResponseStatusException(CONFLICT,"Stock unavailable"));
   if(stock.getStock()<item.getValue())throw new ResponseStatusException(CONFLICT,"Insufficient stock");
   stock.deduct(item.getValue());
   try{order.add(product,item.getValue());}catch(ArithmeticException e){throw new ResponseStatusException(BAD_REQUEST,"Total overflow");}
  }
  return view(orders.saveAndFlush(order));
 }
 @Transactional(readOnly=true) public View find(String email,long id){return orders.findByIdAndMember_Email(id,email).map(OrderService::view).orElseThrow(()->new ResponseStatusException(NOT_FOUND));}
 private static String keyDigest(String key){
  try{return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(key.getBytes(java.nio.charset.StandardCharsets.US_ASCII)));}
  catch(java.security.NoSuchAlgorithmException e){throw new IllegalStateException(e);}
 }
 private static View view(PurchaseOrder order){return new View(order.getId(),order.getTotal(),order.getLines().stream().map(l->new Line(l.getProductId(),l.getQuantity(),l.getUnitPrice())).toList());}
}
