package com.example.springcourse;
public record ItemView(Long id,String name,int quantity){
    static ItemView from(Item i){return new ItemView(i.getId(),i.getName(),i.getQuantity());}
}
