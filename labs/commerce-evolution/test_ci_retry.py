import unittest
from ci_retry import retryable

ERROR = "[FATAL] Non-resolvable parent POM: Could not transfer artifact from/to central (https://repo.maven.apache.org/maven2): HTTP Status: 429"

class RetryTest(unittest.TestCase):
    def test_actual_central_dependency_failure(self):
        self.assertTrue(retryable(ERROR))
        self.assertTrue(retryable("#9 12.5 " + ERROR))

    def test_does_not_retry_compilation_or_test_failures(self):
        self.assertFalse(retryable(ERROR + "\n[ERROR] COMPILATION ERROR"))
        self.assertFalse(retryable(ERROR + "\nTests run: 18, Failures: 1, Errors: 0"))
        self.assertFalse(retryable(ERROR + "\nThere are test failures"))
        self.assertFalse(retryable("[WARNING] GET request failed due to status 429"))

    def test_other_hosts_and_errors_fail_without_retry(self):
        self.assertFalse(retryable(ERROR.replace("repo.maven.apache.org", "other.example")))
        self.assertFalse(retryable(ERROR.replace("429", "401")))
        self.assertFalse(retryable("AssertionFailedError: expected 200 but was 429"))

if __name__ == "__main__":
    unittest.main()
