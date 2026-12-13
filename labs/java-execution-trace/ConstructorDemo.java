public class ConstructorDemo {
    static class Parent {
        int parentValue;
        Parent(int value) {
            this.parentValue = value; // @parentAssign
        }
    }
    static class Child extends Parent {
        int childValue = 7; // @fieldInit
        Child() {
            this(10); // @thisCall
            childValue += 1; // @defaultBody
        }
        Child(int value) {
            super(value); // @superCall
            this.childValue += value; // @childBody
        }
    }
    public static void main(String[] args) {
        Child first = new Child(); // @newObject
        Parent alias = first; // @alias
        alias.parentValue = 20; // @mutate
        Child second = new Child(3); // @secondObject
        System.out.println(first.parentValue + ":" + first.childValue); // @printFirst
        System.out.println(second.parentValue + ":" + second.childValue); // @printSecond
    }
}
