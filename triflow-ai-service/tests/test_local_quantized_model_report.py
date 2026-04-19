import json
from pathlib import Path
import tempfile
import unittest

from scripts.measure_local_quantized_model import (
    LocalModelExperimentConfig,
    QuantizedModelTask,
    run_experiment,
)


class LocalQuantizedModelReportTest(unittest.TestCase):

    def test_run_experiment_should_write_skipped_report_when_local_endpoint_is_unavailable(self) -> None:
        def chat_fn(_task: QuantizedModelTask, _config: LocalModelExperimentConfig) -> tuple[int, str]:
            raise ConnectionError("connection refused")

        with tempfile.TemporaryDirectory() as temp_dir:
            output_path = Path(temp_dir) / "quantized-model.json"
            result = run_experiment(
                config=LocalModelExperimentConfig(
                    base_url="http://127.0.0.1:11434/v1",
                    api_key="ollama",
                    model="qwen2.5:7b",
                    quantization="Q4_K_M",
                    samples=1,
                    output_path=output_path,
                ),
                chat_fn=chat_fn,
            )

            saved = json.loads(output_path.read_text(encoding="utf-8"))
            self.assertEqual(result, saved)
            self.assertEqual("SKIPPED", saved["status"])
            self.assertEqual("local_model_endpoint_unavailable", saved["skipReason"])
            self.assertEqual(0, saved["successCount"])
            self.assertEqual(2, saved["sampleCount"])

    def test_run_experiment_should_summarize_json_success_and_latency(self) -> None:
        durations = iter([1.0, 1.25, 2.0, 2.50])

        def timer_fn() -> float:
            return next(durations)

        def chat_fn(task: QuantizedModelTask, _config: LocalModelExperimentConfig) -> tuple[int, str]:
            if task.name == "creator_plot_json":
                return 200, '{"nodes":[{"summary":"旧契残页现身","nodeType":"INVESTIGATION"}],"branches":[]}'
            return 200, '{"reply_text":"此事要从账册残页查起。","scene_action":{"actionType":"ANSWER_INVESTIGATION"},"memory_candidates":[],"risk_flag":"LOW","confidence_level":"MEDIUM"}'

        with tempfile.TemporaryDirectory() as temp_dir:
            output_path = Path(temp_dir) / "quantized-model.json"
            result = run_experiment(
                config=LocalModelExperimentConfig(
                    base_url="http://127.0.0.1:11434/v1",
                    api_key="ollama",
                    model="qwen2.5:7b",
                    quantization="Q4_K_M",
                    samples=1,
                    output_path=output_path,
                ),
                chat_fn=chat_fn,
                timer_fn=timer_fn,
            )

            self.assertEqual("PASS", result["status"])
            self.assertEqual(2, result["sampleCount"])
            self.assertEqual(2, result["successCount"])
            self.assertEqual(2, result["jsonParseSuccessCount"])
            self.assertEqual(2, result["schemaValidationSuccessCount"])
            self.assertEqual(250.0, result["latency"]["p50Ms"])
            self.assertEqual(500.0, result["latency"]["p95Ms"])
            self.assertEqual("qwen2.5:7b", result["model"])

    def test_run_experiment_should_fail_when_required_fields_have_wrong_types(self) -> None:
        def chat_fn(task: QuantizedModelTask, _config: LocalModelExperimentConfig) -> tuple[int, str]:
            if task.name == "creator_plot_json":
                return 200, '{"nodes":[{"summary":"旧契残页现身","nodeType":"INVESTIGATION"}],"branches":[]}'
            return 200, '{"reply_text":"","scene_action":"","memory_candidates":[],"risk_flag":false,"confidence_level":100}'

        with tempfile.TemporaryDirectory() as temp_dir:
            output_path = Path(temp_dir) / "quantized-model.json"
            result = run_experiment(
                config=LocalModelExperimentConfig(
                    base_url="http://127.0.0.1:11434/v1",
                    api_key="ollama",
                    model="qwen2.5:7b",
                    quantization="Q4_K_M",
                    samples=1,
                    output_path=output_path,
                ),
                chat_fn=chat_fn,
            )

            self.assertEqual("FAIL", result["status"])
            self.assertEqual(2, result["jsonParseSuccessCount"])
            self.assertEqual(1, result["schemaValidationSuccessCount"])
            npc_sample = result["tasks"][1]["samples"][0]
            self.assertFalse(npc_sample["schemaValid"])
            self.assertIn("reply_text_non_empty_string", npc_sample["validationIssues"])
            self.assertIn("scene_action_object", npc_sample["validationIssues"])

    def test_run_experiment_should_fail_when_model_reply_is_not_valid_json(self) -> None:
        def chat_fn(_task: QuantizedModelTask, _config: LocalModelExperimentConfig) -> tuple[int, str]:
            return 200, "这是一段普通文本，不是 JSON。"

        with tempfile.TemporaryDirectory() as temp_dir:
            output_path = Path(temp_dir) / "quantized-model.json"
            result = run_experiment(
                config=LocalModelExperimentConfig(
                    base_url="http://127.0.0.1:11434/v1",
                    api_key="ollama",
                    model="qwen2.5:7b",
                    quantization="Q4_K_M",
                    samples=1,
                    output_path=output_path,
                ),
                chat_fn=chat_fn,
            )

            self.assertEqual("FAIL", result["status"])
            self.assertEqual(2, result["successCount"])
            self.assertEqual(0, result["jsonParseSuccessCount"])
            self.assertEqual(0, result["schemaValidationSuccessCount"])
            self.assertEqual(2, len(result["tasks"]))
            self.assertFalse(result["tasks"][0]["samples"][0]["jsonValid"])


if __name__ == "__main__":
    unittest.main()
