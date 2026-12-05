package com.example.springcourse;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
@Service
public class ItemService {
    private final ItemRepository repository;
    private final ReservationAudit audit;
    private final LabSettings settings;
    public ItemService(ItemRepository repository,ReservationAudit audit,LabSettings settings){
        this.repository=repository;this.audit=audit;this.settings=settings;
    }
    @Transactional public ItemView create(String name,int quantity){return ItemView.from(repository.save(new Item(name,quantity)));}
    @Transactional(readOnly=true) public ItemView get(long id){return ItemView.from(find(id));}
    @Transactional(readOnly=true) public ItemPage list(int page,Integer size){
        int limit=size==null?Math.min(10,settings.maxPageSize()):size;
        if(page<0||limit<1||limit>settings.maxPageSize())throw new IllegalArgumentException("Invalid page");
        var p=repository.findAll(PageRequest.of(page,limit,Sort.by("id")));
        return new ItemPage(p.getContent().stream().map(ItemView::from).toList(),p.getNumber(),p.getTotalElements());
    }
    @Transactional public ItemView rename(long id,String name){
        Item item=find(id);item.rename(name);return ItemView.from(item);
    }
    @Transactional public ItemView reserve(long id,int amount){
        Item item=find(id);item.reserve(amount);audit.record(id,amount);return ItemView.from(item);
    }
    private Item find(long id){return repository.findById(id).orElseThrow(ItemMissing::new);}
}
