package com.example.reservation;
import java.util.HashSet;

public class Locker {
    private final HashSet<String> parcels = new HashSet<>();
    public boolean put(String id) { return parcels.add(id); }
    public boolean take(String id) { return parcels.remove(id); }
    public int size() { return parcels.size(); }
}
