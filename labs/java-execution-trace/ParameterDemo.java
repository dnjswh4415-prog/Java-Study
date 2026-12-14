public class ParameterDemo {
    static final class Order {
        int quantity;
        Order(int quantity) { this.quantity = quantity; }
    }

    static Order replace(Order target) {
        target = new Order(5); // @rebind
        return target; // @returnCopy
    }

    static void update(Order target) {
        target.quantity = 5; // @mutate
    }

    public static void main(String[] args) {
        Order order = new Order(2); // @create
        Order receipt = order; // @alias
        switch (args[0]) {
            case "ignore" -> replace(order); // @ignore
            case "assign" -> order = replace(order); // @assign
            case "update" -> update(order); // @update
            default -> throw new IllegalArgumentException();
        }
        System.out.println(order.quantity + ":" + receipt.quantity); // @print
    }
}
