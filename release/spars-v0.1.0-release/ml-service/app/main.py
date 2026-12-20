import os
from typing import List, Optional
from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel, Field
import numpy as np
import pandas as pd
from sklearn.ensemble import RandomForestRegressor
from sklearn.preprocessing import StandardScaler
from sklearn.pipeline import Pipeline
import joblib

app = FastAPI(
    title="SPARS ML Service",
    version="1.0.0",
    description="Student Performance Analyzer & Explainable Recommendation Engine"
)

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

MODEL_FILE = os.path.join(os.path.dirname(__file__), "model_pipeline.joblib")

class StudentFeatures(BaseModel):
    last_semester_sgpa: Optional[float] = Field(default=0.0, ge=0, le=10)
    last_academic_year_cgpa: Optional[float] = Field(default=0.0, ge=0, le=10)
    attendance_percentage: Optional[float] = Field(default=85.0, ge=0, le=100)
    active_backlogs: int = Field(default=0, ge=0)
    leetcode_questions_solved: int = Field(default=0, ge=0)
    technical_skills: List[str] = Field(default_factory=list)
    project_count: int = Field(default=0, ge=0)
    internship_count: int = Field(default=0, ge=0)

def init_or_load_model() -> Pipeline:
    if os.path.exists(MODEL_FILE):
        try:
            return joblib.load(MODEL_FILE)
        except Exception:
            pass

    # Synthetic baseline training dataset reflecting academic, practical, and skilling distributions
    # Features: [cgpa, sgpa, backlogs, leetcode, project_count, internship_count, skill_count]
    X_sample = np.array([
        [9.5, 9.4, 0, 350, 4, 2, 8],
        [9.0, 8.8, 0, 220, 3, 1, 6],
        [8.5, 8.3, 0, 160, 2, 1, 5],
        [8.0, 7.8, 0, 110, 2, 0, 4],
        [7.5, 7.2, 0, 75,  1, 1, 4],
        [7.0, 6.8, 1, 40,  1, 0, 3],
        [6.5, 6.0, 1, 20,  1, 0, 2],
        [6.0, 5.8, 2, 10,  0, 0, 1],
        [5.5, 5.0, 3, 0,   0, 0, 1],
        [4.8, 4.5, 4, 0,   0, 0, 0],
    ])
    # Target: Readiness & Performance Index (0 - 100)
    y_sample = np.array([96.0, 89.0, 81.0, 74.0, 68.0, 57.0, 48.0, 38.0, 27.0, 15.0])

    pipeline = Pipeline([
        ('scaler', StandardScaler()),
        ('regressor', RandomForestRegressor(n_estimators=30, random_state=42))
    ])
    pipeline.fit(X_sample, y_sample)
    joblib.dump(pipeline, MODEL_FILE)
    return pipeline

ml_pipeline = init_or_load_model()

@app.get("/health")
def health():
    return {
        "status": "ok",
        "service": "spars-ml-service",
        "model_loaded": ml_pipeline is not None
    }

@app.post("/analyze")
def analyze(features: StudentFeatures):
    cgpa = features.last_academic_year_cgpa or 0.0
    sgpa = features.last_semester_sgpa or 0.0
    backlogs = features.active_backlogs
    leetcode = features.leetcode_questions_solved
    proj_cnt = features.project_count
    intern_cnt = features.internship_count
    skill_cnt = len(features.technical_skills)

    # Feature vector for trained ML Pipeline
    feature_vector = np.array([[cgpa, sgpa, backlogs, leetcode, proj_cnt, intern_cnt, skill_cnt]])
    predicted_score = float(ml_pipeline.predict(feature_vector)[0])
    predicted_score = max(5.0, min(99.0, round(predicted_score, 1)))

    attendance = features.attendance_percentage if features.attendance_percentage is not None else 85.0

    # Explainable Risk Level Classification
    if backlogs > 0 or predicted_score < 50.0 or attendance < 75.0:
        risk_level = "HIGH"
        outcome = "Needs Focused Academic & Skilling Remediation"
    elif predicted_score < 72.0 or attendance < 80.0:
        risk_level = "MODERATE"
        outcome = "Progressing; Strengthen Problem-Solving & Portfolio Breadth"
    else:
        risk_level = "LOW"
        outcome = "Strong Academic Standing & Placement Preparedness"

    # Actionable and Explainable Recommendations (Never promising false outcomes)
    recommendations = []
    if backlogs > 0:
        recommendations.append(f"Focus on clearing {backlogs} active backlog(s) before enrolling in elective certifications.")
    if attendance < 75.0:
        recommendations.append(f"Attendance is critically low at {attendance:.1f}% (< 75% university requirement); attend upcoming lectures regularly to prevent exam disqualification.")
    elif attendance < 80.0:
        recommendations.append(f"Attendance is currently {attendance:.1f}%; target 85%+ to secure internal assessment performance marks.")
    if sgpa < cgpa and cgpa > 0:
        recommendations.append(f"SGPA ({sgpa}) dipped below cumulative CGPA ({cgpa}); review core subject difficulties with faculty mentors.")
    elif cgpa < 6.5 and cgpa > 0:
        recommendations.append("Establish a consistent study regimen targeting foundational semester courses.")

    if leetcode < 50:
        recommendations.append("Begin solving foundational data structure problems (Arrays, Strings, Hash Maps) on coding platforms.")
    elif leetcode < 150:
        recommendations.append("Advance to intermediate algorithmic topics (Trees, Recursion, Two Pointers) to improve technical assessment readiness.")
    else:
        recommendations.append("Maintain problem-solving momentum: Participate in weekly coding contests and explore advanced system design patterns.")

    if proj_cnt == 0:
        recommendations.append("Build at least one practical project showcasing database integration and web technologies.")
    elif proj_cnt == 1:
        recommendations.append("Expand your portfolio with a second project demonstrating asynchronous processing or API integration.")

    if intern_cnt == 0:
        recommendations.append("Target a virtual or physical internship to gain direct software development workflow exposure.")

    if skill_cnt == 0:
        recommendations.append("Document your current technical skills and programming languages in your profile.")

    if not recommendations:
        recommendations.append("Maintain technical excellence: Explore distributed systems, open-source repository contributions, and mock technical interviews to sustain placement preparedness.")

    # Domain Skill Gap Analysis
    skill_str = " ".join(features.technical_skills).lower()
    skill_gaps = []
    if not any(k in skill_str for k in ["java", "python", "node", "sql", "database", "spring", "c++"]):
        skill_gaps.append("Core Backend / Systems Language & Database Fundamentals")
    if not any(k in skill_str for k in ["react", "html", "css", "javascript", "typescript", "frontend"]):
        skill_gaps.append("Interactive Web UI Development")
    if not any(k in skill_str for k in ["git", "docker", "linux", "cloud", "aws"]):
        skill_gaps.append("Version Control (Git) and Modern Deployment Workflows")

    return {
        "status": "success",
        "performance_index": predicted_score,
        "risk_level": risk_level,
        "predicted_outcome": outcome,
        "recommendations": recommendations,
        "skill_gap_analysis": skill_gaps,
        "notice": "Analysis generated via Scikit-Learn Random Forest Pipeline."
    }
