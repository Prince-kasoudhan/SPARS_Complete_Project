import json
from datetime import datetime, timezone
from pathlib import Path

import joblib
import numpy as np
import pandas as pd
from sklearn.ensemble import RandomForestClassifier
from sklearn.metrics import accuracy_score, precision_score, recall_score
from sklearn.model_selection import train_test_split
from sklearn.pipeline import Pipeline
from sklearn.preprocessing import StandardScaler

FEATURE_COLUMNS = (
    "study_hours",
    "attendance",
    "sleep_hours",
    "internet_usage",
    "assignments_completed",
    "previous_score",
)
DATASET_FILE = Path(__file__).resolve().parents[1] / "student_dataset_10000_rows.csv"
MODEL_FILE = Path(__file__).resolve().parent / "placement_model.joblib"
METADATA_FILE = Path(__file__).resolve().parent / "placement_model_metadata.json"


def load_placement_model():
    if not MODEL_FILE.exists():
        return None, None
    if not METADATA_FILE.exists():
        raise FileNotFoundError(f"Placement model metadata is missing: {METADATA_FILE}")
    model = joblib.load(MODEL_FILE)
    metadata = json.loads(METADATA_FILE.read_text(encoding="utf-8"))
    return model, metadata


def train_placement_model(dataset_path=DATASET_FILE):
    dataset_path = Path(dataset_path)
    if not dataset_path.is_file():
        raise FileNotFoundError(f"Placement training dataset was not found: {dataset_path}")

    dataframe = pd.read_csv(dataset_path)
    required_columns = {*FEATURE_COLUMNS, "placement_status"}
    missing_columns = sorted(required_columns.difference(dataframe.columns))
    if missing_columns:
        raise ValueError(f"Dataset is missing required columns: {', '.join(missing_columns)}")
    if dataframe.empty:
        raise ValueError("Placement training dataset has no rows")

    features = dataframe.loc[:, FEATURE_COLUMNS].apply(pd.to_numeric, errors="coerce")
    if features.isna().any().any():
        raise ValueError("Placement training features contain missing or non-numeric values")

    labels = dataframe["placement_status"].astype(str).str.strip().str.lower().map({
        "placed": 0,
        "not placed": 1,
        "not_placed": 1,
        "not-placed": 1,
    })
    if labels.isna().any():
        invalid_labels = sorted(dataframe.loc[labels.isna(), "placement_status"].astype(str).unique())
        raise ValueError(f"Dataset contains unsupported placement labels: {', '.join(invalid_labels)}")
    if labels.nunique() != 2:
        raise ValueError("Placement training data must contain both Placed and Not Placed outcomes")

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
        "training_source": dataset_path.name,
        "target": "placement_status",
        "training_samples": int(len(train_features)),
        "test_samples": int(len(test_features)),
        "accuracy": round(float(accuracy_score(test_labels, predictions)), 4),
        "precision": round(float(precision_score(test_labels, predictions, zero_division=0)), 4),
        "recall": round(float(recall_score(test_labels, predictions, zero_division=0)), 4),
        "trained_at": datetime.now(timezone.utc).isoformat(),
        "notice": "The supplied dataset's placement labels are perfectly separated by exam_score, so exam_score is excluded to avoid target leakage. Holdout metrics may still reflect dataset-specific label construction and do not guarantee real placement outcomes.",
        "feature_columns": list(FEATURE_COLUMNS),
        "label_mapping": {"0": "PLACED", "1": "NOT_PLACED"},
    }

    MODEL_FILE.parent.mkdir(parents=True, exist_ok=True)
    joblib.dump(pipeline, MODEL_FILE)
    METADATA_FILE.write_text(json.dumps(metadata, indent=2), encoding="utf-8")
    return pipeline, metadata
