import java.util.List;

public class StreamDemo {
    static boolean filter(int n) {
        boolean keep = n % 2 == 0;
        System.out.println("filter\t" + n + "\t" + keep);
        return keep;
    }
    static int map(int n) {
        int value = n * 10;
        System.out.println("map\t" + n + "\t" + value);
        return value;
    }
    public static void main(String[] args) {
        List<Integer> input = List.of(1, 2, 3, 4, 5);
        if (args[0].equals("loop")) {
            System.out.println("terminal\t-\tloop");
            for (int n : input) {
                if (filter(n)) {
                    System.out.println("result\t-\t" + map(n));
                    return;
                }
            }
        } else {
            var pipeline = input.stream().filter(StreamDemo::filter).map(StreamDemo::map);
            System.out.println("ready\t-\tno terminal yet");
            System.out.println("terminal\t-\t" + args[0]);
            if (args[0].equals("first")) {
                System.out.println("result\t-\t" + pipeline.findFirst().orElseThrow());
            } else if (args[0].equals("all")) {
                System.out.println("result\t-\t" + pipeline.toList());
            } else {
                throw new IllegalArgumentException("unknown mode");
            }
        }
    }
}
