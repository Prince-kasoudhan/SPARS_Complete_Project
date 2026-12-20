import unittest

from fastapi import HTTPException

from app import main


class RiskModelTests(unittest.TestCase):
    def setUp(self):
        main.risk_model = None
        main.risk_model_metadata = None

    def test_prediction_requires_training(self):
        features = main.RiskPredictionFeatures(
            last_semester_sgpa=7.0,
            last_academic_year_cgpa=7.0,
            attendance_percentage=85.0,
            active_backlogs=0,
        )
        with self.assertRaises(HTTPException) as error:
            main.predict_academic_risk(features)
        self.assertEqual(error.exception.status_code, 409)
        self.assertEqual(main.get_risk_model_status()["status"], "untrained")

    def test_train_and_predict_demo_risk_model(self):
        trained = main.train_demo_risk_model()

        self.assertEqual(trained["status"], "trained")
        self.assertEqual(trained["training_source"], "synthetic_demo")
        self.assertEqual(trained["training_samples"] + trained["test_samples"], 600)
        self.assertGreaterEqual(trained["accuracy"], 0.0)
        self.assertLessEqual(trained["accuracy"], 1.0)
        self.assertEqual(main.get_risk_model_status()["status"], "trained")

        prediction = main.predict_academic_risk(main.RiskPredictionFeatures(
            last_semester_sgpa=5.0,
            last_academic_year_cgpa=5.5,
            attendance_percentage=65.0,
            active_backlogs=2,
        ))
        self.assertEqual(prediction["prediction"], "AT_RISK")
        self.assertGreaterEqual(prediction["at_risk_probability"], 0.0)
        self.assertLessEqual(prediction["at_risk_probability"], 1.0)

        low_risk_prediction = main.predict_academic_risk(main.RiskPredictionFeatures(
            last_semester_sgpa=9.0,
            last_academic_year_cgpa=9.0,
            attendance_percentage=95.0,
            active_backlogs=0,
        ))
        self.assertEqual(low_risk_prediction["prediction"], "NOT_AT_RISK")


if __name__ == "__main__":
    unittest.main()
