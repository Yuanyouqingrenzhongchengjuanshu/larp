import json
from pathlib import Path
import tempfile
import unittest

from scripts.measure_local_demo_latency import EndpointSpec, run_measurement


class LocalLatencyReportTest(unittest.TestCase):

    def test_run_measurement_should_write_latency_summary(self) -> None:
        durations = iter([0.10, 0.20, 0.30, 0.40])

        def request_fn(endpoint: EndpointSpec) -> int:
            self.assertIn(endpoint.method, ["GET", "POST"])
            return 200

        def timer_fn() -> float:
            return next(durations)

        with tempfile.TemporaryDirectory() as temp_dir:
            output_path = Path(temp_dir) / "latency.json"
            result = run_measurement(
                endpoints=[
                    EndpointSpec(name="ai_consistency", method="POST", url="http://127.0.0.1:8001/test"),
                    EndpointSpec(name="web_home", method="GET", url="http://127.0.0.1:7200"),
                ],
                samples=1,
                output_path=output_path,
                request_fn=request_fn,
                timer_fn=timer_fn,
            )

            saved = json.loads(output_path.read_text(encoding="utf-8"))
            self.assertEqual(result, saved)
            self.assertEqual("PASS", saved["status"])
            self.assertEqual(2, saved["sampleCount"])
            self.assertEqual(1.0, saved["overallSuccessRate"])
            self.assertEqual(100.0, saved["endpoints"][0]["p50Ms"])
            self.assertEqual(100.0, saved["endpoints"][0]["p95Ms"])
            self.assertEqual(100.0, saved["endpoints"][1]["p50Ms"])
            self.assertEqual(100.0, saved["endpoints"][1]["p95Ms"])


if __name__ == "__main__":
    unittest.main()
