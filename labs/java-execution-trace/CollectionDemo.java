import java.lang.reflect.Field;
import java.util.*;

public class CollectionDemo {
    static final IdentityHashMap<Object,String> ids = new IdentityHashMap<>();
    static final List<String> events = new ArrayList<>();
    static Object field(Object obj, String name) throws Exception {
        Field f = obj.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(obj);
    }
    static String nodeId(Object node) {
        return node == null ? "-" : ids.computeIfAbsent(node, n -> "N" + (ids.size()+1));
    }
    static void listState(String mark, List<Integer> list) throws Exception {
        if (list instanceof ArrayList<?>) {
            Object[] slots = (Object[]) field(list,"elementData");
            System.out.println(mark+"\t"+list.size()+"\t"+slots.length+"\t"+String.join(",",Arrays.stream(slots).map(String::valueOf).toList())+"\t-");
        } else {
            var nodes = new ArrayList<String>();
            for (Object n=field(list,"first"); n!=null; n=field(n,"next")) {
                nodes.add(nodeId(n)+":"+field(n,"item")+":"+nodeId(field(n,"prev"))+":"+nodeId(field(n,"next")));
            }
            System.out.println(mark+"\t"+list.size()+"\t-\t"+String.join(",",nodes)+"\t-");
        }
    }
    static void lists(List<Integer> list) throws Exception {
        listState("empty",list); // @empty
        list.add(10); listState("add10",list); // @add10
        list.add(20); listState("add20",list); // @add20
        list.add(30); listState("add30",list); // @add30
        list.add(40); listState("add40",list); // @add40
        list.add(1,99); listState("insert",list); // @insert
        list.remove(2); listState("remove",list); // @remove
        int found=list.get(2); listState("get",list); // @get
        System.out.println("OUT\t"+list+";get(2)="+found);
    }
    record Key(String name,int hash) {
        @Override public int hashCode() { events.add("hashCode("+name+")="+hash); return hash; }
        @Override public boolean equals(Object other) {
            boolean same=other instanceof Key k && name.equals(k.name) && hash==k.hash;
            events.add("equals("+name+","+(other instanceof Key k?k.name:"?")+")="+same);
            return same;
        }
    }
    static void mapState(String mark, HashMap<Key,Integer> map, String result) throws Exception {
        Object[] table=(Object[])field(map,"table");
        var buckets=new ArrayList<String>();
        if(table!=null)for(int i=0;i<table.length;i++){
            var chain=new ArrayList<String>();
            for(Object n=table[i];n!=null;n=field(n,"next")){
                Key k=(Key)field(n,"key");
                chain.add(k.name()+"="+field(n,"value"));
            }
            buckets.add(i+":"+String.join(">",chain));
        }
        System.out.println(mark+"\t"+map.size()+"\t"+(table==null?0:table.length)+"\t"+String.join(",",buckets)+"\t"+result+";"+String.join(";",events));
        events.clear();
    }
    static void maps() throws Exception {
        var map=new HashMap<Key,Integer>(4); mapState("mapEmpty",map,"-"); // @mapEmpty
        map.put(new Key("A",1),10); mapState("putA",map,"-"); // @putA
        map.put(new Key("B",1),20); mapState("putB",map,"-"); // @putB
        int old=map.put(new Key("A",1),99); mapState("replaceA",map,"old="+old); // @replaceA
        int found=map.get(new Key("B",1)); mapState("getB",map,"found="+found); // @getB
        map.remove(new Key("A",1)); mapState("removeA",map,"-"); // @removeA
        map.put(new Key("C",2),30); mapState("putC",map,"-"); // @putC
        map.put(new Key("D",3),40); mapState("putD",map,"-"); // @putD
        map.put(new Key("E",5),50); mapState("putE",map,"-"); // @putE
        System.out.println("OUT\tsize="+map.size()+";old="+old+";found="+found);
    }
    public static void main(String[] args) throws Exception {
        switch(args[0]) {
            case "array" -> lists(new ArrayList<>(3));
            case "linked" -> lists(new LinkedList<>());
            case "hash" -> maps();
            default -> throw new IllegalArgumentException("fixed example only");
        }
    }
}
