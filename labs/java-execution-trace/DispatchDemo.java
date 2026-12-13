public class DispatchDemo {
    static class Parent {
        String speak(Object value) {
            return "Parent:Object"; // @parentObject
        }
        String speak(String value) {
            return "Parent:String"; // @parentString
        }
    }
    static class Child extends Parent {
        @Override
        String speak(Object value) {
            return "Child:Object"; // @childObject
        }
        @Override
        String speak(String value) {
            String base = super.speak(value); // @superCall
            return base + " -> Child:String"; // @childReturn
        }
    }
    public static void main(String[] args) {
        Parent ref = new Child(); // @create
        Object arg = "hello"; // @arg
        if (args[0].equals("overload")) {
            String result = ref.speak(arg); // @overloadCall
            System.out.println(result); // @overloadPrint
        } else if (args[0].equals("override")) {
            Parent other = new Parent(); // @parentCreate
            String first = other.speak(arg); // @parentCall
            System.out.println(first); // @parentPrint
            String second = ref.speak(arg); // @overrideCall
            System.out.println(second); // @overridePrint
        } else {
            String result = ref.speak("hello"); // @stringCall
            System.out.println(result); // @stringPrint
        }
    }
}
