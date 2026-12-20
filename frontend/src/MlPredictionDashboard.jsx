import React, { useEffect, useState } from 'react';
import { api } from './api';
import './MlPredictionDashboard.css';

const initialForm = {
  lastSemesterSgpa: '7',
  lastAcademicYearCgpa: '7',
  attendancePercentage: '85',
  activeBacklogs: '0',
};

const initialPlacementForm = {
  studyHours: '6',
  attendance: '70',
  sleepHours: '7',
  internetUsage: '6',
  assignmentsCompleted: '10',
  previousScore: '65',
};

function formatMetric(value) {
  return Number.isFinite(value) ? `${(value * 100).toFixed(1)}%` : 'Not reported';
}

function formatTrainingSource(source) {
  if (source === 'synthetic_demo') return 'Synthetic academic-risk demo';
  return source || 'Not reported by API';
}

export default function MlPredictionDashboard({ isAdmin }) {
  const [modelStatus, setModelStatus] = useState(null);
  const [placementModelStatus, setPlacementModelStatus] = useState(null);
  const [form, setForm] = useState(initialForm);
  const [placementForm, setPlacementForm] = useState(initialPlacementForm);
  const [prediction, setPrediction] = useState(null);
  const [placementPrediction, setPlacementPrediction] = useState(null);
  const [loadingStatus, setLoadingStatus] = useState(true);
  const [training, setTraining] = useState(false);
  const [predicting, setPredicting] = useState(false);
  const [trainingPlacement, setTrainingPlacement] = useState(false);
  const [predictingPlacement, setPredictingPlacement] = useState(false);
  const [error, setError] = useState('');

  async function loadModelStatus() {
    setLoadingStatus(true);
    setError('');
    try {
      setModelStatus(await api.getRiskModelStatus());
    } catch (requestError) {
      setError(requestError.message || 'Unable to load model status.');
    } finally {
      setLoadingStatus(false);
    }
  }

  async function loadPlacementModelStatus() {
    try {
      setPlacementModelStatus(await api.getPlacementModelStatus());
    } catch (requestError) {
      setError(requestError.message || 'Unable to load placement model status.');
    }
  }

  useEffect(() => {
    loadModelStatus();
    loadPlacementModelStatus();
  }, []);

  async function trainDemoModel() {
    setTraining(true);
    setError('');
    setPrediction(null);
    try {
      setModelStatus(await api.trainDemoRiskModel());
    } catch (requestError) {
      setError(requestError.message || 'Unable to train the demo model.');
    } finally {
      setTraining(false);
    }
  }

  async function submitPrediction(event) {
    event.preventDefault();
    setPredicting(true);
    setError('');
    setPrediction(null);
    try {
      const request = {
        last_semester_sgpa: Number(form.lastSemesterSgpa),
        last_academic_year_cgpa: Number(form.lastAcademicYearCgpa),
        attendance_percentage: Number(form.attendancePercentage),
        active_backlogs: Number(form.activeBacklogs),
      };
      setPrediction(await api.predictAcademicRisk(request));
    } catch (requestError) {
      setError(requestError.message || 'Unable to generate a prediction.');
    } finally {
      setPredicting(false);
    }
  }

  async function trainPlacementModel() {
    setTrainingPlacement(true);
    setError('');
    setPlacementPrediction(null);
    try {
      setPlacementModelStatus(await api.trainPlacementModel());
    } catch (requestError) {
      setError(requestError.message || 'Unable to train the placement model.');
    } finally {
      setTrainingPlacement(false);
    }
  }

  async function submitPlacementPrediction(event) {
    event.preventDefault();
    setPredictingPlacement(true);
    setError('');
    setPlacementPrediction(null);
    try {
      setPlacementPrediction(await api.predictPlacement({
        study_hours: Number(placementForm.studyHours),
        attendance: Number(placementForm.attendance),
        sleep_hours: Number(placementForm.sleepHours),
        internet_usage: Number(placementForm.internetUsage),
        assignments_completed: Number(placementForm.assignmentsCompleted),
        previous_score: Number(placementForm.previousScore),
      }));
    } catch (requestError) {
      setError(requestError.message || 'Unable to generate a placement prediction.');
    } finally {
      setPredictingPlacement(false);
    }
  }

  function updateField(event) {
    setForm(current => ({ ...current, [event.target.name]: event.target.value }));
  }

  function updatePlacementField(event) {
    setPlacementForm(current => ({ ...current, [event.target.name]: event.target.value }));
  }

  return (
    <section className="ml-dashboard tab-pane" aria-labelledby="ml-risk-dashboard-title">
      <header className="ml-dashboard-header">
        <div>
          <p className="ml-eyebrow">MACHINE LEARNING WORKSPACE</p>
          <h3 id="ml-risk-dashboard-title">Academic Risk API Dashboard</h3>
          <p>Run a single prediction through the backend academic-risk endpoint.</p>
        </div>
        <span className={`ml-status-pill ${modelStatus?.status === 'trained' ? 'is-trained' : 'is-untrained'}`}>
          {loadingStatus ? 'Checking model…' : modelStatus?.status === 'trained' ? 'API model ready' : 'Model not trained'}
        </span>
      </header>

      <div className="ml-demo-notice" role="note">
        <strong>Model/API distinction:</strong> this screen submits SGPA, CGPA, attendance, and active backlogs to the academic-risk API.
        The separate <code>ml-service/train.py</code> script trains a placement model from seven different dataset fields; the current backend prediction endpoint does not accept those fields or call that placement model.
        The academic-risk API reports its training source and available metrics below. Do not treat demo predictions as real academic decisions.
      </div>

      {error && <div className="ml-error" role="alert">{error}</div>}

      <div className="ml-dashboard-grid">
        <section className="ml-panel">
          <div className="ml-panel-heading">
            <div>
              <h4>Student input</h4>
              <p>These are the four fields accepted by the current academic-risk API.</p>
            </div>
          </div>
          <form onSubmit={submitPrediction}>
            <div className="ml-input-grid">
              <label>
                Last semester SGPA
                <input
                  type="number"
                  name="lastSemesterSgpa"
                  min="0"
                  max="10"
                  step="0.01"
                  required
                  value={form.lastSemesterSgpa}
                  onChange={updateField}
                />
              </label>
              <label>
                Cumulative CGPA
                <input
                  type="number"
                  name="lastAcademicYearCgpa"
                  min="0"
                  max="10"
                  step="0.01"
                  required
                  value={form.lastAcademicYearCgpa}
                  onChange={updateField}
                />
              </label>
              <label>
                Attendance percentage
                <input
                  type="number"
                  name="attendancePercentage"
                  min="0"
                  max="100"
                  step="0.1"
                  required
                  value={form.attendancePercentage}
                  onChange={updateField}
                />
              </label>
              <label>
                Active backlogs
                <input
                  type="number"
                  name="activeBacklogs"
                  min="0"
                  step="1"
                  required
                  value={form.activeBacklogs}
                  onChange={updateField}
                />
              </label>
            </div>
            <button
              type="submit"
              className="btn-primary"
              disabled={loadingStatus || predicting || modelStatus?.status !== 'trained'}
            >
              {predicting ? 'Predicting…' : 'Predict academic risk'}
            </button>
            {modelStatus?.status !== 'trained' && !loadingStatus && (
              <p className="ml-help-text">
                {isAdmin ? 'Train the demo model below to enable predictions.' : 'An administrator must train the demo model before predictions are available.'}
              </p>
            )}
          </form>

          {prediction && (
            <div className={`ml-prediction-result ${prediction.prediction === 'AT_RISK' ? 'risk-result' : 'not-risk-result'}`} role="status">
              <span className="ml-result-label">Demo prediction</span>
              <strong>{prediction.prediction === 'AT_RISK' ? 'At risk' : 'Not at risk'}</strong>
              <span>Estimated demo risk probability: {(prediction.at_risk_probability * 100).toFixed(1)}%</span>
              <p>{prediction.recommendation}</p>
              <small>{prediction.notice}</small>
            </div>
          )}
        </section>

        <section className="ml-panel">
          <div className="ml-panel-heading">
            <div>
            <h4>API model status</h4>
            <p>{modelStatus?.model_name || 'Model metadata is not available'}</p>
            </div>
            {isAdmin && (
              <button
                type="button"
                className="btn-secondary btn-sm"
                onClick={trainDemoModel}
                disabled={training}
              >
                {training ? 'Training…' : modelStatus?.status === 'trained' ? 'Train API demo model' : 'Train API demo model'}
              </button>
            )}
          </div>

          {loadingStatus ? (
            <p className="ml-muted">Loading model status…</p>
          ) : modelStatus?.status === 'trained' ? (
            <>
              <dl className="ml-model-details">
                <div><dt>Training source</dt><dd>{formatTrainingSource(modelStatus.training_source)}</dd></div>
                <div><dt>Prediction target</dt><dd>{modelStatus.target || 'Not reported'}</dd></div>
                <div><dt>Training samples</dt><dd>{modelStatus.training_samples ?? 'Not reported'}</dd></div>
                <div><dt>Evaluation samples</dt><dd>{modelStatus.test_samples ?? 'Not reported'}</dd></div>
              </dl>
              <h5 className="ml-metrics-title">Metrics reported by the API</h5>
              <div className="ml-metric-grid">
                <div><span>Accuracy</span><strong>{formatMetric(modelStatus.accuracy)}</strong></div>
                <div><span>Precision</span><strong>{formatMetric(modelStatus.precision)}</strong></div>
                <div><span>Recall</span><strong>{formatMetric(modelStatus.recall)}</strong></div>
              </div>
              {modelStatus.notice && <p className="ml-help-text">{modelStatus.notice}</p>}
            </>
          ) : (
            <div className="ml-empty-state">
              <strong>No model is trained yet.</strong>
              <p>{isAdmin ? 'Train the synthetic demo model to enable the prediction form.' : 'Ask an administrator to train the synthetic demo model.'}</p>
            </div>
          )}
        </section>
      </div>

      <section className="ml-placement-section">
        <header className="ml-dashboard-header">
          <div>
            <p className="ml-eyebrow">DATASET-TRAINED MODEL</p>
            <h3>Placement Outcome Prediction</h3>
            <p>Separate Random Forest model trained from the configured placement dataset.</p>
          </div>
          <span className={`ml-status-pill ${placementModelStatus?.status === 'trained' ? 'is-trained' : 'is-untrained'}`}>
            {placementModelStatus?.status === 'trained' ? 'Placement model ready' : 'Placement model not trained'}
          </span>
        </header>

        <div className="ml-demo-notice" role="note">
          <strong>Important:</strong> this model estimates the dataset label <code>placement_status</code> from study hours, attendance, sleep, internet usage, completed assignments, previous score, and exam score.
          Confirm the dataset's source, consent, label definition, and suitability before using it beyond a demo. Predictions are estimates, not placement guarantees.
        </div>

        <div className="ml-dashboard-grid">
          <section className="ml-panel">
            <div className="ml-panel-heading">
              <div>
                <h4>Placement model inputs</h4>
                <p>Enter the non-leaky features used by the placement model.</p>
              </div>
            </div>
            <form onSubmit={submitPlacementPrediction}>
              <div className="ml-input-grid">
                <label>
                  Study hours per day
                  <input type="number" name="studyHours" min="0" max="24" step="0.1" required value={placementForm.studyHours} onChange={updatePlacementField} />
                </label>
                <label>
                  Attendance percentage
                  <input type="number" name="attendance" min="0" max="100" step="0.1" required value={placementForm.attendance} onChange={updatePlacementField} />
                </label>
                <label>
                  Sleep hours per day
                  <input type="number" name="sleepHours" min="0" max="24" step="0.1" required value={placementForm.sleepHours} onChange={updatePlacementField} />
                </label>
                <label>
                  Internet usage hours per day
                  <input type="number" name="internetUsage" min="0" max="24" step="0.1" required value={placementForm.internetUsage} onChange={updatePlacementField} />
                </label>
                <label>
                  Assignments completed
                  <input type="number" name="assignmentsCompleted" min="0" max="100" step="1" required value={placementForm.assignmentsCompleted} onChange={updatePlacementField} />
                </label>
                <label>
                  Previous score
                  <input type="number" name="previousScore" min="0" max="100" step="0.1" required value={placementForm.previousScore} onChange={updatePlacementField} />
                </label>
              </div>
              <button type="submit" className="btn-primary" disabled={predictingPlacement || placementModelStatus?.status !== 'trained'}>
                {predictingPlacement ? 'Predicting…' : 'Predict placement outcome'}
              </button>
              {placementModelStatus?.status !== 'trained' && (
                <p className="ml-help-text">
                  {isAdmin ? 'Train the placement model from its configured CSV to enable predictions.' : 'An administrator must train the placement model before predictions are available.'}
                </p>
              )}
            </form>

            {placementPrediction && (
              <div className={`ml-prediction-result ${placementPrediction.prediction === 'NOT_PLACED' ? 'risk-result' : 'not-risk-result'}`} role="status">
                <span className="ml-result-label">Placement model prediction</span>
                <strong>{placementPrediction.prediction === 'NOT_PLACED' ? 'Not placed' : 'Placed'}</strong>
                <span>Estimated not-placed probability: {(placementPrediction.at_risk_probability * 100).toFixed(1)}%</span>
                <p>{placementPrediction.recommendation}</p>
                <small>{placementPrediction.notice}</small>
              </div>
            )}
          </section>

          <section className="ml-panel">
            <div className="ml-panel-heading">
              <div>
                <h4>Placement model status</h4>
                <p>{placementModelStatus?.model_name || 'Model metadata is not available'}</p>
              </div>
              {isAdmin && (
                <button type="button" className="btn-secondary btn-sm" onClick={trainPlacementModel} disabled={trainingPlacement}>
                  {trainingPlacement ? 'Training…' : 'Train from dataset'}
                </button>
              )}
            </div>
            {placementModelStatus?.status === 'trained' ? (
              <>
                <dl className="ml-model-details">
                  <div><dt>Training source</dt><dd>{placementModelStatus.training_source}</dd></div>
                  <div><dt>Target</dt><dd>{placementModelStatus.target}</dd></div>
                  <div><dt>Training samples</dt><dd>{placementModelStatus.training_samples}</dd></div>
                  <div><dt>Test samples</dt><dd>{placementModelStatus.test_samples}</dd></div>
                </dl>
                <h5 className="ml-metrics-title">Holdout metrics</h5>
                <div className="ml-metric-grid">
                  <div><span>Accuracy</span><strong>{formatMetric(placementModelStatus.accuracy)}</strong></div>
                  <div><span>Precision</span><strong>{formatMetric(placementModelStatus.precision)}</strong></div>
                  <div><span>Recall</span><strong>{formatMetric(placementModelStatus.recall)}</strong></div>
                </div>
                {placementModelStatus.notice && <p className="ml-help-text">{placementModelStatus.notice}</p>}
              </>
            ) : (
              <div className="ml-empty-state">
                <strong>No dataset-trained placement model found.</strong>
                <p>{isAdmin ? 'Train the configured dataset model to enable placement predictions.' : 'Ask an administrator to train the placement model.'}</p>
              </div>
            )}
          </section>
        </div>
      </section>
    </section>
  );
}
