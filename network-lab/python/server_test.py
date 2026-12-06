import http.client
import threading
import unittest
from http.server import HTTPServer

from server import Handler


class NetworkLabTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.server = HTTPServer(("127.0.0.1", 0), Handler)
        cls.server.slow_complete_event = threading.Event()
        cls.thread = threading.Thread(target=cls.server.serve_forever, daemon=True)
        cls.thread.start()
        cls.port = cls.server.server_address[1]

    @classmethod
    def tearDownClass(cls):
        cls.server.shutdown()
        cls.server.server_close()
        cls.thread.join(timeout=2)

    def test_health_returns_200(self):
        connection = http.client.HTTPConnection("127.0.0.1", self.port, timeout=2)
        connection.request("GET", "/health")
        response = connection.getresponse()
        self.assertEqual((response.status, response.read()), (200, b"local-ok\n"))
        connection.close()

    def test_unknown_path_returns_404(self):
        connection = http.client.HTTPConnection("127.0.0.1", self.port, timeout=2)
        connection.request("GET", "/missing")
        response = connection.getresponse()
        self.assertEqual(response.status, 404)
        connection.close()

    def test_client_timeout_does_not_stop_server_handler(self):
        connection = http.client.HTTPConnection("127.0.0.1", self.port, timeout=0.1)
        connection.request("GET", "/slow")
        with self.assertRaises(TimeoutError):
            connection.getresponse()
        connection.close()
        self.assertTrue(self.server.slow_complete_event.wait(timeout=2))

        health = http.client.HTTPConnection("127.0.0.1", self.port, timeout=2)
        health.request("GET", "/health")
        response = health.getresponse()
        self.assertEqual((response.status, response.read()), (200, b"local-ok\n"))
        health.close()


if __name__ == "__main__":
    unittest.main()
