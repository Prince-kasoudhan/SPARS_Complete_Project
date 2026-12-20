import os
from datetime import datetime, timezone
from typing import List, Optional
from fastapi import FastAPI, HTTPException
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel, Field
import numpy as np
import pandas as pd
from sklearn.ensemble import RandomForestClassifier, RandomForestRegressor
from sklearn.metrics import accuracy_score, precision_score, recall_score
from sklearn.model_selection import train_test_split
from sklearn.preprocessing import StandardScaler
from sklearn.pipeline import Pipeline
import joblib
from app.placement_model import DATASET_FILE as PLACEMENT_DATASET_FILE
from app.placement_model import FEATURE_COLUMNS as PLACEMENT_FEATURE_COLUMNS
from app.placement_model import load_placement_model, train_placement_model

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

READINESS_MODEL_FILE = os.path.join(os.path.dirname(__file__), "readiness_model_pipeline.joblib")

class StudentFeatures(BaseModel):
    last_semester_sgpa: Optional[float] = Field(default=0.0, ge=0, le=10)
    last_academic_year_cgpa: Optional[float] = Field(default=0.0, ge=0, le=10)
    attendance_percentage: Optional[float] = Field(default=85.0, ge=0, le=100)
    active_backlogs: int = Field(default=0, ge=0)
    leetcode_questions_solved: int = Field(default=0, ge=0)
    technical_skills: List[str] = Field(default_factory=list)
    project_count: int = Field(default=0, ge=0)
    internship_count: int = Field(default=0, ge=0)

class RiskPredictionFeatures(BaseModel):
    last_semester_sgpa: float = Field(ge=0, le=10)
    last_academic_year_cgpa: float = Field(ge=0, le=10)
    attendance_percentage: float = Field(ge=0, le=100)
    active_backlogs: int = Field(ge=0)

class PlacementPredictionFeatures(BaseModel):
    study_hours: float = Field(ge=0, le=24)
    attendance: float = Field(ge=0, le=100)
    sleep_hours: float = Field(ge=0, le=24)
    internet_usage: float = Field(ge=0, le=24)
    assignments_completed: int = Field(ge=0, le=100)
    previous_score: float = Field(ge=0, le=100)

def init_or_load_model() -> Pipeline:
    if os.path.exists(READINESS_MODEL_FILE):
        pipeline = joblib.load(READINESS_MODEL_FILE)
        if "regressor" not in pipeline.named_steps:
            raise ValueError(f"Expected a readiness regressor in {READINESS_MODEL_FILE}")
        return pipeline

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
    joblib.dump(pipeline, READINESS_MODEL_FILE)
    return pipeline

ml_pipeline = init_or_load_model()

# --- Risk Model ko automatically initialize aur train karne ke liye ---
def init_risk_model_automatically():
    sample_count = 600
    random = np.random.default_rng(42)
    cgpa = random.uniform(4.0, 10.0, sample_count)
    sgpa = random.uniform(4.0, 10.0, sample_count)
    attendance = random.uniform(45.0, 100.0, sample_count)
    backlogs = np.clip(random.poisson(0.5, sample_count), 0, 5)
    features = np.column_stack((sgpa, cgpa, attendance, backlogs))

    labels = (
        (sgpa < 6.0)
        | (cgpa < 6.5)
        | (attendance < 75.0)
        | (backlogs > 0)
    ).astype(int)

    train_features, test_features, train_labels, test_labels = train_test_split(
        features,
        labels,
        test_size=0.2,
        random_state=42,
        stratify=labels,
    )
    pipeline = Pipeline([
        ("scaler", StandardScaler()),
        ("classifier", RandomForestClassifier(
            n_estimators=100,
            random_state=42,
            class_weight="balanced",
        )),
    ])
    pipeline.fit(train_features, train_labels)
    predictions = pipeline.predict(test_features)

    metadata = {
        "status": "trained",
        "model_name": "Random Forest Classifier",
        "training_source": "synthetic_demo",
        "target": "academic_risk",
        "training_samples": int(len(train_features)),
        "test_samples": int(len(test_features)),
        "accuracy": round(float(accuracy_score(test_labels, predictions)), 4),
        "precision": round(float(precision_score(test_labels, predictions, zero_division=0)), 4),
        "recall": round(float(recall_score(test_labels, predictions, zero_division=0)), 4),
        "trained_at": datetime.now(timezone.utc).isoformat(),
        "notice": "Metrics use synthetic demo data labeled at SGPA < 6.0, CGPA < 6.5, attendance < 75%, or any active backlog. They do not measure real-world predictive performance."
    }
    return pipeline, metadata

# Server start hote hi dono variables mein trained model aur metadata set ho jayega
risk_model, risk_model_metadata = init_risk_model_automatically()
placement_model, placement_model_metadata = load_placement_model()

@app.get("/health")
def health():
    return {
        "status": "ok",
        "service": "spars-ml-service",
        "model_loaded": ml_pipeline is not None
    }

@app.get("/risk-model/status")
def get_risk_model_status():
    if risk_model is None or risk_model_metadata is None:
        return {
            "status": "untrained",
            "model_name": "Random Forest Classifier",
            "training_source": "synthetic_demo",
            "target": "academic_risk",
            "training_samples": None,
            "test_samples": None,
            "accuracy": None,
            "precision": None,
            "recall": None,
            "trained_at": None,
            "notice": "Train the demo model to enable predictions. Synthetic labels use illustrative cutoffs: SGPA < 6.0, CGPA < 6.5, attendance < 75%, or any active backlog."
        }
    return risk_model_metadata

@app.post("/risk-model/train-demo")
def train_demo_risk_model():
    global risk_model, risk_model_metadata

    sample_count = 600
    random = np.random.default_rng(42)
    cgpa = random.uniform(4.0, 10.0, sample_count)
    sgpa = random.uniform(4.0, 10.0, sample_count)
    attendance = random.uniform(45.0, 100.0, sample_count)
    backlogs = np.clip(random.poisson(0.5, sample_count), 0, 5)
    features = np.column_stack((sgpa, cgpa, attendance, backlogs))

    # Demo labels are generated from these illustrative cutoffs, not real outcomes.
    labels = (
        (sgpa < 6.0)
        | (cgpa < 6.5)
        | (attendance < 75.0)
        | (backlogs > 0)
    ).astype(int)
    train_features, test_features, train_labels, test_labels = train_test_split(
        features,
        labels,
        test_size=0.2,
        random_state=42,
        stratify=labels,
    )
    pipeline = Pipeline([
        ("scaler", StandardScaler()),
        ("classifier", RandomForestClassifier(
            n_estimators=100,
            random_state=42,
            class_weight="balanced",
        )),
    ])
    pipeline.fit(train_features, train_labels)
    predictions = pipeline.predict(test_features)
    risk_model = pipeline
    risk_model_metadata = {
        "status": "trained",
        "model_name": "Random Forest Classifier",
        "training_source": "synthetic_demo",
        "target": "academic_risk",
        "training_samples": int(len(train_features)),
        "test_samples": int(len(test_features)),
        "accuracy": round(float(accuracy_score(test_labels, predictions)), 4),
        "precision": round(float(precision_score(test_labels, predictions, zero_division=0)), 4),
        "recall": round(float(recall_score(test_labels, predictions, zero_division=0)), 4),
        "trained_at": datetime.now(timezone.utc).isoformat(),
        "notice": "Metrics use synthetic demo data labeled at SGPA < 6.0, CGPA < 6.5, attendance < 75%, or any active backlog. They do not measure real-world predictive performance."
    }
    return risk_model_metadata

@app.post("/risk-model/predict")
def predict_academic_risk(features: RiskPredictionFeatures):
    if risk_model is None:
        raise HTTPException(
            status_code=409,
            detail="The demo risk model has not been trained. Ask an administrator to train it first."
        )

    feature_vector = np.array([[
        features.last_semester_sgpa,
        features.last_academic_year_cgpa,
        features.attendance_percentage,
        features.active_backlogs,
    ]])
    prediction = int(risk_model.predict(feature_vector)[0])
    risk_probability = float(risk_model.predict_proba(feature_vector)[0][1])
    return {
        "prediction": "AT_RISK" if prediction == 1 else "NOT_AT_RISK",
        "at_risk_probability": round(risk_probability, 4),
        "recommendation": (
            "Consider a supportive academic check-in and review attendance, coursework, and backlog support."
            if prediction == 1
            else "Continue monitoring progress and offer support if the student's circumstances change."
        ),
        "notice": "Demo prediction from synthetic training data only; do not use for academic decisions."
    }

@app.get("/placement-model/status")
def get_placement_model_status():
    if placement_model is None or placement_model_metadata is None:
        return {
            "status": "untrained",
            "model_name": "Random Forest Classifier",
            "training_source": PLACEMENT_DATASET_FILE.name,
            "target": "placement_status",
            "training_samples": None,
            "test_samples": None,
            "accuracy": None,
            "precision": None,
            "recall": None,
            "trained_at": None,
            "feature_columns": list(PLACEMENT_FEATURE_COLUMNS),
            "notice": "Train the placement model with the configured dataset before making predictions."
        }
    return placement_model_metadata

@app.post("/placement-model/train")
def train_placement_dataset_model():
    global placement_model, placement_model_metadata
    try:
        placement_model, placement_model_metadata = train_placement_model()
    except FileNotFoundError as error:
        raise HTTPException(status_code=503, detail=str(error)) from error
    except ValueError as error:
        raise HTTPException(status_code=422, detail=str(error)) from error
    return placement_model_metadata


@app.post("/placement-model/predict")
def predict_placement(features: PlacementPredictionFeatures):
    if placement_model is None:
        raise HTTPException(
            status_code=409,
            detail="The placement model has not been trained. Ask an administrator to train it first."
        )

    feature_vector = pd.DataFrame([{
        column: getattr(features, column) for column in PLACEMENT_FEATURE_COLUMNS
    }], columns=PLACEMENT_FEATURE_COLUMNS)
    prediction = int(placement_model.predict(feature_vector)[0])
    class_probabilities = placement_model.predict_proba(feature_vector)[0]
    classes = list(placement_model.classes_)
    at_risk_probability = float(class_probabilities[classes.index(1)])
    return {
        "prediction": "NOT_PLACED" if prediction == 1 else "PLACED",
        "at_risk_probability": round(at_risk_probability, 4),
        "placement_probability": round(1.0 - at_risk_probability, 4),
        "recommendation": (
            "The model predicts a not-placed outcome. Review the student's inputs and offer supportive academic or career guidance."
            if prediction == 1
            else "The model predicts a placed outcome. Continue supporting the student's preparation and progress."
        ),
        "notice": "This is a statistical estimate based on the configured training dataset, not a guarantee of placement."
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
