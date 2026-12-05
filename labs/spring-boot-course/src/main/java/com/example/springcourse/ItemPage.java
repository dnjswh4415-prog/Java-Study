package com.example.springcourse;
import java.util.List;
public record ItemPage(List<ItemView> items,int page,long total){}
