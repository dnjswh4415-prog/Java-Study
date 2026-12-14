import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

public class CounterDemo {
    private static volatile int count;
    private static final AtomicInteger atomic = new AtomicInteger();

    public static void main(String[] args) throws Exception {
        boolean safe = switch (args[0]) {
            case "split" -> false;
            case "atomic" -> true;
            default -> throw new IllegalArgumentException();
        };
        var aRead = new CountDownLatch(1);
        var bRead = new CountDownLatch(1);
        var aDone = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var a = pool.submit(() -> {
                int old = safe ? atomic.get() : count;
                System.out.println("A\tread\t" + old);
                aRead.countDown();
                bRead.await();
                int updated = safe ? atomic.incrementAndGet() : (count = old + 1);
                System.out.println("A\twrite\t" + updated);
                aDone.countDown();
                return updated;
            });
            var b = pool.submit(() -> {
                aRead.await();
                int old = safe ? atomic.get() : count;
                System.out.println("B\tread\t" + old);
                bRead.countDown();
                aDone.await();
                int updated = safe ? atomic.incrementAndGet() : (count = old + 1);
                System.out.println("B\twrite\t" + updated);
                return updated;
            });
            a.get();
            b.get();
            System.out.println("main\tresult\t" + (safe ? atomic.get() : count));
        }
    }
}
