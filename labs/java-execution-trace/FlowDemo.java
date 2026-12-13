public class FlowDemo {
    static int factorial(int n) {
        if (n <= 1) { // @baseCheck
            return 1; // @baseReturn
        }
        int smaller = factorial(n - 1); // @recursiveCall
        return n * smaller; // @recursiveReturn
    }
    static int divide(int divisor) {
        int result = 12 / divisor; // @divide
        return result; // @divideReturn
    }
    public static void main(String[] args) {
        if (args[0].equals("loop")) {
            int[] values = {2, 5, 4}; // @arrayCreate
            int sum = 0; // @sumInit
            for (int i = 0; i < values.length; i++) { // @loopHeader
                if (values[i] % 2 != 0) { // @oddCheck
                    continue; // @skip
                }
                values[i] *= 2; // @doubleValue
                sum += values[i]; // @add
            }
            System.out.println(sum); // @sumPrint
        } else if (args[0].equals("recursion")) {
            int result = factorial(3); // @factorialCall
            System.out.println(result); // @factorialPrint
        } else {
            int result = -1; // @resultInit
            try {
                result = divide(0); // @tryCall
                System.out.println("unreachable"); // @unreachable
            } catch (ArithmeticException ex) {
                result = 99; // @catchBody
            } finally {
                result += 1; // @finallyBody
            }
            System.out.println(result); // @exceptionPrint
        }
    }
}
