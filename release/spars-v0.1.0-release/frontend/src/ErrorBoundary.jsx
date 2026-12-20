import React from 'react';
import { authStorage } from './api';

export default class ErrorBoundary extends React.Component {
  constructor(props) {
    super(props);
    this.state = { hasError: false, error: null };
  }

  static getDerivedStateFromError(error) {
    return { hasError: true, error };
  }

  componentDidCatch(error, errorInfo) {
    console.error('SPARS Uncaught UI Error Boundary caught an exception:', error, errorInfo);
  }

  handleReload = () => {
    window.location.reload();
  };

  handleReset = () => {
    authStorage.clear();
    window.location.href = '/';
  };

  render() {
    if (this.state.hasError) {
      return (
        <main className="spars-error-boundary-wrapper" role="alert">
          <div className="spars-error-card">
            <div className="spars-error-icon" aria-hidden="true">⚠️</div>
            <h1 className="spars-error-title">Application Display Error</h1>
            <p className="spars-error-desc">
              An unexpected display issue occurred in the interface. Your stored data on the server is safe.
            </p>
            {this.state.error?.message && (
              <div className="spars-error-diagnostic">
                <code>{this.state.error.message}</code>
              </div>
            )}
            <div className="spars-error-btn-group">
              <button
                type="button"
                onClick={this.handleReload}
                className="btn-action primary"
                id="btn-reload-app"
              >
                🔄 Reload Application
              </button>
              <button
                type="button"
                onClick={this.handleReset}
                className="btn-action secondary"
                id="btn-reset-session"
              >
                🚪 Reset Session & Return to Login
              </button>
            </div>
          </div>
        </main>
      );
    }
    return this.props.children;
  }
}
