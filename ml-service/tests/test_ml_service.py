import unittest
import sys
import os

# Add ml-service root to python path
sys.path.insert(0, os.path.abspath(os.path.join(os.path.dirname(__file__), "..")))

from app.main import health, analyze, StudentFeatures, init_or_load_model
from pydantic import ValidationError

class TestMLService(unittest.TestCase):

    def test_model_loading(self):
        pipeline = init_or_load_model()
        self.assertIsNotNone(pipeline)
        self.assertTrue(hasattr(pipeline, "predict"))

    def test_health_endpoint(self):
        res = health()
        self.assertEqual(res.get("status"), "ok")
        self.assertEqual(res.get("service"), "spars-ml-service")
        self.assertTrue(res.get("model_loaded"))

    def test_analyze_high_performer(self):
        features = StudentFeatures(
            last_academic_year_cgpa=9.5,
            last_semester_sgpa=9.8,
            attendance_percentage=95.0,
            active_backlogs=0,
            leetcode_questions_solved=250,
            technical_skills=["Java", "Python", "React", "Docker", "SQL"],
            project_count=3,
            internship_count=2
        )
        res = analyze(features)
        self.assertEqual(res.get("status"), "success")
        self.assertEqual(res.get("risk_level"), "LOW")
        self.assertGreaterEqual(res.get("performance_index"), 75.0)
        recs = res.get("recommendations", [])
        self.assertTrue(any("problem-solving momentum" in r for r in recs))
        self.assertEqual(len(res.get("skill_gap_analysis")), 0)

    def test_analyze_at_risk_student(self):
        features = StudentFeatures(
            last_academic_year_cgpa=5.2,
            last_semester_sgpa=4.8,
            attendance_percentage=68.0,
            active_backlogs=3,
            leetcode_questions_solved=15,
            technical_skills=[],
            project_count=0,
            internship_count=0
        )
        res = analyze(features)
        self.assertEqual(res.get("status"), "success")
        self.assertEqual(res.get("risk_level"), "HIGH")
        recs = res.get("recommendations", [])
        self.assertTrue(any("active backlog" in r for r in recs))
        self.assertTrue(any("Attendance is critically low" in r for r in recs))
        self.assertGreater(len(res.get("skill_gap_analysis")), 0)

    def test_analyze_defaults_and_boundaries(self):
        features = StudentFeatures()
        res = analyze(features)
        self.assertEqual(res.get("status"), "success")
        self.assertIn("performance_index", res)
        self.assertGreaterEqual(res["performance_index"], 5.0)
        self.assertLessEqual(res["performance_index"], 99.0)

    def test_invalid_cgpa_validation(self):
        with self.assertRaises(ValidationError):
            StudentFeatures(last_academic_year_cgpa=11.5)

    def test_negative_backlogs_validation(self):
        with self.assertRaises(ValidationError):
            StudentFeatures(active_backlogs=-1)

if __name__ == "__main__":
    unittest.main()
