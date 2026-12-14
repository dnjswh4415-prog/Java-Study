import java.util.HashMap;

public class OrderKeyDemo {
    static final class Order {
        final int id = 7;
        int status = 1;

        public int hashCode() { return 31 * id + status; }
        public boolean equals(Object obj) {
            return obj instanceof Order o && id == o.id && status == o.status;
        }
    }

    public static void main(String[] args) {
        final Order order = new Order();
        switch (args[0]) {
            case "mutable" -> observe(order, order);
            case "id" -> observe(order, order.id);
            default -> throw new IllegalArgumentException();
        }
    }

    static <K> void observe(Order order, K key) {
        var quantities = new HashMap<K, Integer>();
        quantities.put(key, 3);
        report(order, key, quantities);
        order.status = 2;
        report(order, key, quantities);
    }

    static <K> void report(Order order, K key, HashMap<K, Integer> quantities) {
        System.out.printf("%d\t%d\t%d\t%s%n", order.status, key.hashCode(),
                quantities.size(), quantities.get(key));
    }
}
