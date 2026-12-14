import java.util.function.IntPredicate;

public class CaptureDemo {
    static class Policy {
        int minimum = 10;
    }

    public static void main(String[] args) {
        Policy policy = new Policy();
        int minimum = policy.minimum;
        IntPredicate fixed = price -> price >= minimum;
        IntPredicate live = price -> price >= policy.minimum;
        System.out.println("before\t" + fixed.test(15) + "\t" + live.test(15));
        policy.minimum = 20;
        System.out.println("after\t" + fixed.test(15) + "\t" + live.test(15));
    }
}
