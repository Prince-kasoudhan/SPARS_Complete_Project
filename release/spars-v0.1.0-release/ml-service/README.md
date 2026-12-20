# SPARS ML Service

FastAPI integration scaffold. `/analyze` currently returns rule-based starter recommendations and does not make GPA predictions.

## Run
```bash
python -m venv .venv
# Windows: .venv\Scripts\activate
pip install -r requirements.txt
uvicorn app.main:app --reload --port 8000
```

Before using a trained model, define the target label, check dataset quality and leakage, split train/validation/test data, evaluate metrics, save the preprocessing pipeline with the model, and document limitations.
