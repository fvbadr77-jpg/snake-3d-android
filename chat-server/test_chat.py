import io
import json
import os
import tempfile
import unittest
from chat import application, reserve, validate_messages


class ChatTests(unittest.TestCase):
    def test_validation(self):
        self.assertEqual(validate_messages([{"role": "user", "content": " hi "}])[0]["content"], "hi")
        for value in ([], [{"role": "system", "content": "x"}],
                      [{"role": "assistant", "content": "x"}],
                      [{"role": "user", "content": "x" * 601}]):
            with self.assertRaises(ValueError):
                validate_messages(value)

    def test_rate_limit(self):
        with tempfile.TemporaryDirectory() as directory:
            path = os.path.join(directory, "limits.sqlite3")
            for _ in range(12):
                self.assertTrue(reserve("test", "test-secret", path, now=1000))
            self.assertFalse(reserve("test", "test-secret", path, now=1000))
            self.assertTrue(reserve("test", "test-secret", path, now=1060))

    def test_bad_request(self):
        body = json.dumps({"messages": []}).encode()
        statuses = []
        application({"REQUEST_METHOD": "POST", "PATH_INFO": "/chat", "CONTENT_LENGTH": str(len(body)),
                     "wsgi.input": io.BytesIO(body)}, lambda status, headers: statuses.append(status))
        self.assertEqual(statuses, ["400 Bad Request"])


if __name__ == "__main__":
    unittest.main()
