import React, { useEffect, useState } from 'react';

function ToastItem({ toast, onDismiss }) {
  const [isPaused, setIsPaused] = useState(false);
  const [progress, setProgress] = useState(100);

  useEffect(() => {
    if (isPaused) return;

    const intervalTime = 50;
    const step = (intervalTime / toast.duration) * 100;

    const timer = setInterval(() => {
      setProgress(prev => {
        if (prev <= step) {
          clearInterval(timer);
          onDismiss(toast.id);
          return 0;
        }
        return prev - step;
      });
    }, intervalTime);

    return () => clearInterval(timer);
  }, [isPaused, toast.duration, toast.id, onDismiss]);

  const icons = {
    success: '✅',
    error: '⚠️',
    warning: '⚡',
    info: 'ℹ️'
  };

  return (
    <div
      className={`spars-toast-item ${toast.type}`}
      role={toast.type === 'error' ? 'alert' : 'status'}
      aria-live={toast.type === 'error' ? 'assertive' : 'polite'}
      onMouseEnter={() => setIsPaused(true)}
      onMouseLeave={() => setIsPaused(false)}
      id={`toast-${toast.id}`}
    >
      <div className="toast-icon-wrapper" aria-hidden="true">
        {icons[toast.type] || 'ℹ️'}
      </div>
      <div className="toast-content-wrapper">
        {toast.title && <strong className="toast-title">{toast.title}</strong>}
        <div className="toast-message">{toast.text}</div>
        {toast.details && typeof toast.details === 'object' && Object.keys(toast.details).length > 0 && (
          <ul className="toast-details-list">
            {Object.entries(toast.details).map(([field, msg]) => (
              <li key={field}>
                <strong>{field}:</strong> {msg}
              </li>
            ))}
          </ul>
        )}
      </div>
      <button
        type="button"
        className="toast-close-btn"
        onClick={() => onDismiss(toast.id)}
        aria-label="Close notification"
        title="Dismiss"
      >
        ✕
      </button>
      <div
        className="toast-progress-bar"
        style={{ width: `${progress}%` }}
        aria-hidden="true"
      />
    </div>
  );
}

export default function ToastContainer({ toasts, onDismiss }) {
  if (!toasts || toasts.length === 0) return null;

  return (
    <aside className="spars-toast-container" aria-label="Notifications" id="toast-container">
      {toasts.map(toast => (
        <ToastItem key={toast.id} toast={toast} onDismiss={onDismiss} />
      ))}
    </aside>
  );
}
