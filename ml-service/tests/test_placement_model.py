import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

from app import main, placement_model


class PlacementModelTests(unittest.TestCase):
    def setUp(self):
        self.previous_model = main.placement_model
        self.previous_metadata = main.placement_model_metadata
        main.placement_model = None
        main.placement_model_metadata = None

    def tearDown(self):
        main.placement_model = self.previous_model
        main.placement_model_metadata = self.previous_metadata

    def test_status_reports_untrained_placement_model(self):
        status = main.get_placement_model_status()
        self.assertEqual(status["status"], "untrained")
        self.assertEqual(status["target"], "placement_status")
        self.assertIn("study_hours", status["feature_columns"])

    def test_train_and_predict_using_training_dataset(self):
        with tempfile.TemporaryDirectory() as directory:
            model_path = Path(directory) / "placement_model.joblib"
            metadata_path = Path(directory) / "placement_model_metadata.json"
            with (
                patch.object(placement_model, "MODEL_FILE", model_path),
                patch.object(placement_model, "METADATA_FILE", metadata_path),
            ):
                model, metadata = placement_model.train_placement_model()
                loaded_model, loaded_metadata = placement_model.load_placement_model()

        self.assertEqual(metadata["status"], "trained")
        self.assertEqual(metadata["training_samples"] + metadata["test_samples"], 10000)
        self.assertNotIn("exam_score", metadata["feature_columns"])
        self.assertEqual(loaded_metadata["target"], "placement_status")
        self.assertIsNotNone(loaded_model)
        for metric in ("accuracy", "precision", "recall"):
            self.assertGreaterEqual(metadata[metric], 0.0)
            self.assertLessEqual(metadata[metric], 1.0)

        main.placement_model = model
        main.placement_model_metadata = metadata
        prediction = main.predict_placement(main.PlacementPredictionFeatures(
            study_hours=6,
            attendance=70,
            sleep_hours=7,
            internet_usage=5,
            assignments_completed=10,
            previous_score=65,
        ))
        self.assertIn(prediction["prediction"], {"PLACED", "NOT_PLACED"})
        self.assertAlmostEqual(
            prediction["at_risk_probability"] + prediction["placement_probability"],
            1.0,
            places=4,
        )
        self.assertEqual(main.get_placement_model_status()["status"], "trained")

    def test_dataset_with_missing_columns_is_rejected(self):
        with tempfile.TemporaryDirectory() as directory:
            dataset = Path(directory) / "invalid.csv"
            dataset.write_text("placement_status\nPlaced\nNot Placed\n", encoding="utf-8")
            with self.assertRaisesRegex(ValueError, "missing required columns"):
                placement_model.train_placement_model(dataset)


if __name__ == "__main__":
    unittest.main()
