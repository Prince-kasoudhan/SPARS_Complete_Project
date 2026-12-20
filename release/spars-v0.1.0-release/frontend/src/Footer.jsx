import React, { useState, useEffect } from 'react';

export default function Footer({ currentUser, onNavigateHome, onNavigateDashboard, onSwitchToLogin }) {
  const currentYear = new Date().getFullYear();

  // Active modal dialog: null | 'about' | 'contact' | 'faq' | 'privacy' | 'terms'
  const [activeModal, setActiveModal] = useState(null);

  // Feedback Column State
  const [feedbackCategory, setFeedbackCategory] = useState('GENERAL');
  const [feedbackRating, setFeedbackRating] = useState(5);
  const [feedbackMessageText, setFeedbackMessageText] = useState('');
  const [feedbackEmail, setFeedbackEmail] = useState('');
  const [feedbackSubmitting, setFeedbackSubmitting] = useState(false);
  const [feedbackSuccess, setFeedbackSuccess] = useState(false);
  const [feedbackError, setFeedbackError] = useState('');

  // Pre-fill user email in feedback if logged in
  useEffect(() => {
    if (currentUser?.email) {
      setFeedbackEmail(currentUser.email);
    }
  }, [currentUser]);

  // Handle ESC key to close any active modal
  useEffect(() => {
    function handleKeyDown(e) {
      if (e.key === 'Escape' && activeModal) {
        setActiveModal(null);
      }
    }
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [activeModal]);

  // Feedback submission handler (functional, validated, saved to localStorage)
  function handleFeedbackSubmit(e) {
    e.preventDefault();
    const msg = feedbackMessageText.trim();
    if (!msg || msg.length < 10) {
      setFeedbackError('Please enter at least 10 characters of detailed feedback.');
      return;
    }

    setFeedbackSubmitting(true);
    setFeedbackError('');

    try {
      const feedbackEntry = {
        id: 'fb_' + Date.now(),
        category: feedbackCategory,
        rating: Number(feedbackRating),
        message: msg,
        email: feedbackEmail.trim() || (currentUser?.email || 'anonymous'),
        userId: currentUser?.id || null,
        submittedAt: new Date().toISOString()
      };

      // Store in browser local storage feedback repository
      const existing = JSON.parse(localStorage.getItem('spars_feedback_log') || '[]');
      existing.unshift(feedbackEntry);
      localStorage.setItem('spars_feedback_log', JSON.stringify(existing.slice(0, 100)));

      setFeedbackSuccess(true);
      setFeedbackMessageText('');
      setTimeout(() => {
        setFeedbackSuccess(false);
      }, 4000);
    } catch (err) {
      setFeedbackError('Failed to record feedback. Please try again.');
    } finally {
      setFeedbackSubmitting(false);
    }
  }

  return (
    <footer className="spars-footer-dark" role="contentinfo" aria-label="SPARS Site Footer">
      <div className="footer-container">
        {/* Main Columns Grid: Brand, Explore, Support, Connect, Legal, Feedback */}
        <div className="footer-columns-grid">
          {/* Column 1: SPARS Logo & Project Meaning */}
          <div className="footer-col footer-col-brand" id="footer-col-brand">
            <div className="footer-brand-header">
              <span className="footer-brand-badge" aria-hidden="true">S</span>
              <span className="footer-brand-title">SPARS</span>
            </div>
            <div className="footer-brand-fulltitle">
              Student Performance Analyzer &amp; Recommendation System
            </div>
            <p className="footer-brand-desc">
              An intelligent academic advisory and career readiness platform delivering data-driven performance analytics, verified skill assessments, and AI-powered career recommendations.
            </p>
          </div>

          {/* Column 2: EXPLORE */}
          <div className="footer-col" id="footer-col-explore">
            <h4 className="footer-col-heading">EXPLORE</h4>
            <ul className="footer-nav-list" role="list">
              <li>
                <button
                  type="button"
                  className="footer-nav-link"
                  onClick={onNavigateHome}
                  id="footer-link-home"
                >
                  Home
                </button>
              </li>
              <li>
                <button
                  type="button"
                  className="footer-nav-link"
                  onClick={() => setActiveModal('about')}
                  id="footer-link-about"
                >
                  About SPARS
                </button>
              </li>
              <li>
                <button
                  type="button"
                  className="footer-nav-link"
                  onClick={onNavigateDashboard}
                  id="footer-link-dashboard"
                >
                  Dashboard
                </button>
              </li>
            </ul>
          </div>

          {/* Column 3: SUPPORT */}
          <div className="footer-col" id="footer-col-support">
            <h4 className="footer-col-heading">SUPPORT</h4>
            <ul className="footer-nav-list" role="list">
              <li>
                <button
                  type="button"
                  className="footer-nav-link"
                  onClick={() => setActiveModal('contact')}
                  id="footer-link-contact"
                >
                  Contact Us
                </button>
              </li>
              <li>
                <button
                  type="button"
                  className="footer-nav-link"
                  onClick={() => setActiveModal('faq')}
                  id="footer-link-faq"
                >
                  Help / FAQ
                </button>
              </li>
            </ul>
          </div>

          {/* Column 4: CONNECT */}
          <div className="footer-col" id="footer-col-connect">
            <h4 className="footer-col-heading">CONNECT</h4>
            <ul className="footer-nav-list" role="list">
              <li>
                <a
                  href="https://github.com"
                  target="_blank"
                  rel="noopener noreferrer"
                  className="footer-nav-link"
                  id="footer-link-github"
                  aria-label="GitHub (opens in a new tab)"
                >
                  GitHub
                </a>
              </li>
              <li>
                <a
                  href="https://linkedin.com"
                  target="_blank"
                  rel="noopener noreferrer"
                  className="footer-nav-link"
                  id="footer-link-linkedin"
                  aria-label="LinkedIn (opens in a new tab)"
                >
                  LinkedIn
                </a>
              </li>
            </ul>
          </div>

          {/* Column 5: LEGAL */}
          <div className="footer-col" id="footer-col-legal">
            <h4 className="footer-col-heading">LEGAL</h4>
            <ul className="footer-nav-list" role="list">
              <li>
                <button
                  type="button"
                  className="footer-nav-link"
                  onClick={() => setActiveModal('privacy')}
                  id="footer-link-privacy"
                >
                  Privacy Policy
                </button>
              </li>
              <li>
                <button
                  type="button"
                  className="footer-nav-link"
                  onClick={() => setActiveModal('terms')}
                  id="footer-link-terms"
                >
                  Terms &amp; Conditions
                </button>
              </li>
            </ul>
          </div>

          {/* Column 6: FEEDBACK (Next to Legal Section) */}
          <div className="footer-col footer-col-feedback" id="footer-col-feedback">
            <h4 className="footer-col-heading">FEEDBACK</h4>
            <p className="footer-feedback-col-desc">
              Share your suggestions to help improve SPARS.
            </p>

            {feedbackSuccess ? (
              <div className="footer-feedback-col-success" role="status" id="footer-feedback-col-success">
                <span>✅ Thank you! Your feedback has been recorded.</span>
              </div>
            ) : (
              <form onSubmit={handleFeedbackSubmit} className="footer-feedback-col-form" id="footer-feedback-col-form">
                <div className="footer-feedback-col-selectors">
                  <select
                    id="footer-feedback-category"
                    className="footer-feedback-col-select"
                    value={feedbackCategory}
                    onChange={e => setFeedbackCategory(e.target.value)}
                    aria-label="Feedback Category"
                  >
                    <option value="GENERAL">General</option>
                    <option value="ACADEMICS">Academics</option>
                    <option value="SKILLS">Skills</option>
                    <option value="RECOMMENDATIONS">Recommendations</option>
                    <option value="BUG">Bug Report</option>
                  </select>

                  <select
                    id="footer-feedback-rating"
                    className="footer-feedback-col-select"
                    value={feedbackRating}
                    onChange={e => setFeedbackRating(Number(e.target.value))}
                    aria-label="Platform Rating"
                  >
                    <option value="5">⭐⭐⭐⭐⭐ 5/5</option>
                    <option value="4">⭐⭐⭐⭐ 4/5</option>
                    <option value="3">⭐⭐⭐ 3/5</option>
                    <option value="2">⭐⭐ 2/5</option>
                    <option value="1">⭐ 1/5</option>
                  </select>
                </div>

                <div className="footer-feedback-col-input-group">
                  <input
                    type="text"
                    id="footer-feedback-input"
                    className="footer-feedback-col-input"
                    placeholder="Enter suggestions (min 10 chars)..."
                    value={feedbackMessageText}
                    onChange={e => {
                      setFeedbackMessageText(e.target.value);
                      if (feedbackError) setFeedbackError('');
                    }}
                    aria-label="Feedback Message"
                    maxLength={500}
                  />
                  <button
                    type="submit"
                    className="footer-feedback-col-submit-btn"
                    id="footer-feedback-submit-btn"
                    disabled={feedbackSubmitting}
                    aria-label="Submit Feedback"
                    title="Submit"
                  >
                    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
                      <line x1="5" y1="12" x2="19" y2="12"></line>
                      <polyline points="12 5 19 12 12 19"></polyline>
                    </svg>
                  </button>
                </div>

                {feedbackError && (
                  <div className="footer-feedback-col-error" role="alert" id="footer-feedback-error-msg">
                    <span>⚠️ {feedbackError}</span>
                  </div>
                )}
              </form>
            )}
          </div>
        </div>

        {/* Bottom Footer Bar */}
        <div className="footer-bottom-bar">
          {/* Left: Legal Quick Links */}
          <div className="footer-bottom-left" role="navigation" aria-label="Legal quick links">
            <button
              type="button"
              className="footer-bottom-link"
              onClick={() => setActiveModal('privacy')}
              id="footer-bottom-privacy"
            >
              Privacy Policy
            </button>
            <span className="footer-bottom-sep" aria-hidden="true">·</span>
            <button
              type="button"
              className="footer-bottom-link"
              onClick={() => setActiveModal('terms')}
              id="footer-bottom-terms"
            >
              Terms of Service
            </button>
          </div>

          {/* Center: Dynamic Copyright Year */}
          <div className="footer-bottom-center">
            <span className="footer-copyright" id="footer-copyright-text">
              &copy; {currentYear} SPARS. All rights reserved.
            </span>
          </div>

          {/* Right: Compact Social Icons */}
          <div className="footer-bottom-right">
            <div className="footer-social-icons" aria-label="Social and developer links">
              <a
                href="https://github.com"
                target="_blank"
                rel="noopener noreferrer"
                className="footer-social-icon-btn"
                aria-label="SPARS on GitHub"
                id="footer-social-github"
              >
                <svg width="16" height="16" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
                  <path d="M12 0C5.37 0 0 5.37 0 12c0 5.31 3.435 9.795 8.205 11.385.6.105.825-.255.825-.57 0-.285-.015-1.23-.015-2.235-3.015.555-3.795-.735-4.035-1.41-.135-.345-.72-1.41-1.23-1.695-.42-.225-1.02-.78-.015-.795.945-.015 1.62.87 1.845 1.23 1.08 1.815 2.805 1.305 3.495.99.105-.78.42-1.305.765-1.605-2.67-.3-5.46-1.335-5.46-5.925 0-1.305.465-2.385 1.23-3.225-.12-.3-.54-1.53.12-3.18 0 0 1.005-.315 3.3 1.23.96-.27 1.98-.405 3-.405s2.04.135 3 .405c2.295-1.56 3.3-1.23 3.3-1.23.66 1.65.24 2.88.12 3.18.765.84 1.23 1.905 1.23 3.225 0 4.605-2.805 5.625-5.475 5.925.435.375.81 1.095.81 2.22 0 1.605-.015 2.895-.015 3.3 0 .315.225.69.825.57A12.02 12.02 0 0024 12c0-6.63-5.37-12-12-12z" />
                </svg>
              </a>

              <a
                href="https://linkedin.com"
                target="_blank"
                rel="noopener noreferrer"
                className="footer-social-icon-btn"
                aria-label="SPARS on LinkedIn"
                id="footer-social-linkedin"
              >
                <svg width="16" height="16" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
                  <path d="M19 0h-14c-2.761 0-5 2.239-5 5v14c0 2.761 2.239 5 5 5h14c2.762 0 5-2.239 5-5v-14c0-2.761-2.238-5-5-5zm-11 19h-3v-11h3v11zm-1.5-12.268c-.966 0-1.75-.79-1.75-1.764s.784-1.764 1.75-1.764 1.75.79 1.75 1.764-.783 1.764-1.75 1.764zm13.5 12.268h-3v-5.604c0-3.368-4-3.113-4 0v5.604h-3v-11h3v1.765c1.396-2.586 7-2.777 7 2.476v6.759z" />
                </svg>
              </a>

              <a
                href="https://twitter.com"
                target="_blank"
                rel="noopener noreferrer"
                className="footer-social-icon-btn"
                aria-label="SPARS on X (Twitter)"
                id="footer-social-twitter"
              >
                <svg width="15" height="15" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
                  <path d="M18.244 2.25h3.308l-7.227 8.26 8.502 11.24H16.17l-5.214-6.817L4.99 21.75H1.68l7.73-8.835L1.254 2.25H8.08l4.713 6.231zm-1.161 17.52h1.833L7.084 4.126H5.117z" />
                </svg>
              </a>
            </div>
          </div>
        </div>
      </div>

      {/* =========================================================================
          ACCESSIBLE MODAL DIALOGS FOR FOOTER ACTIONS
          ========================================================================= */}

      {/* 1. About SPARS Modal */}
      {activeModal === 'about' && (
        <div
          className="confirm-modal-overlay"
          role="dialog"
          aria-modal="true"
          aria-labelledby="footer-about-title"
          onClick={() => setActiveModal(null)}
        >
          <div
            className="confirm-modal-card"
            style={{ maxWidth: '560px', textAlign: 'left' }}
            onClick={e => e.stopPropagation()}
          >
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '16px' }}>
              <h3 className="confirm-modal-title" id="footer-about-title" style={{ margin: 0 }}>
                🎓 About SPARS
              </h3>
              <button
                type="button"
                className="modal-close-btn"
                onClick={() => setActiveModal(null)}
                aria-label="Close dialog"
                style={{ background: 'transparent', border: 'none', fontSize: '18px', cursor: 'pointer', color: 'var(--text-muted)' }}
              >
                ✕
              </button>
            </div>
            <p style={{ fontSize: '13.5px', color: 'var(--text-muted)', lineHeight: '1.6', marginBottom: '14px' }}>
              <strong>SPARS</strong> (Student Performance Analyzer &amp; Recommendation System) is an enterprise-grade academic intelligence and career readiness platform designed for university students, faculty evaluators, and placement officers.
            </p>
            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '10px', marginBottom: '16px' }}>
              <div style={{ background: 'var(--bg-card-subtle)', padding: '10px 12px', borderRadius: 'var(--radius-sm)', border: '1px solid var(--border)' }}>
                <strong style={{ fontSize: '12.5px', color: 'var(--primary)', display: 'block', marginBottom: '4px' }}>📈 Academic Tracking</strong>
                <span style={{ fontSize: '11.5px', color: 'var(--text-muted)' }}>Transparent CGPA, semester SGPA, and backlog clearance tracking.</span>
              </div>
              <div style={{ background: 'var(--bg-card-subtle)', padding: '10px 12px', borderRadius: 'var(--radius-sm)', border: '1px solid var(--border)' }}>
                <strong style={{ fontSize: '12.5px', color: 'var(--primary)', display: 'block', marginBottom: '4px' }}>⚡ Skill Verification</strong>
                <span style={{ fontSize: '11.5px', color: 'var(--text-muted)' }}>Algorithmic milestones, LeetCode profiles, and timed MCQ assessments.</span>
              </div>
              <div style={{ background: 'var(--bg-card-subtle)', padding: '10px 12px', borderRadius: 'var(--radius-sm)', border: '1px solid var(--border)' }}>
                <strong style={{ fontSize: '12.5px', color: 'var(--primary)', display: 'block', marginBottom: '4px' }}>🎯 ML Career Readiness</strong>
                <span style={{ fontSize: '11.5px', color: 'var(--text-muted)' }}>Explainable readiness scores and role recommendations.</span>
              </div>
              <div style={{ background: 'var(--bg-card-subtle)', padding: '10px 12px', borderRadius: 'var(--radius-sm)', border: '1px solid var(--border)' }}>
                <strong style={{ fontSize: '12.5px', color: 'var(--primary)', display: 'block', marginBottom: '4px' }}>🛡️ Anti-Fraud Audit</strong>
                <span style={{ fontSize: '11.5px', color: 'var(--text-muted)' }}>Automated profile link checks and administrative review dossiers.</span>
              </div>
            </div>
            <div style={{ textAlign: 'right' }}>
              <button
                type="button"
                className="btn-primary"
                onClick={() => setActiveModal(null)}
                style={{ padding: '8px 18px', fontSize: '13px' }}
              >
                Close
              </button>
            </div>
          </div>
        </div>
      )}

      {/* 2. Contact Us Modal */}
      {activeModal === 'contact' && (
        <div
          className="confirm-modal-overlay"
          role="dialog"
          aria-modal="true"
          aria-labelledby="footer-contact-title"
          onClick={() => setActiveModal(null)}
        >
          <div
            className="confirm-modal-card"
            style={{ maxWidth: '480px', textAlign: 'left' }}
            onClick={e => e.stopPropagation()}
          >
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '16px' }}>
              <h3 className="confirm-modal-title" id="footer-contact-title" style={{ margin: 0 }}>
                📬 Contact Institutional Support
              </h3>
              <button
                type="button"
                className="modal-close-btn"
                onClick={() => setActiveModal(null)}
                aria-label="Close dialog"
                style={{ background: 'transparent', border: 'none', fontSize: '18px', cursor: 'pointer', color: 'var(--text-muted)' }}
              >
                ✕
              </button>
            </div>
            <p style={{ fontSize: '13.5px', color: 'var(--text-muted)', lineHeight: '1.6', marginBottom: '16px' }}>
              Need assistance with your academic dossier, account credentials, or skill verifications? Our campus operations team is here to help.
            </p>
            <div style={{ background: 'var(--bg-card-subtle)', padding: '14px', borderRadius: 'var(--radius-sm)', border: '1px solid var(--border)', marginBottom: '16px', display: 'flex', flexDirection: 'column', gap: '10px' }}>
              <div style={{ fontSize: '13px', color: 'var(--text-main)' }}>
                <strong>Institutional Email:</strong>{' '}
                <a href="mailto:admin@spars.edu" style={{ color: 'var(--primary)', fontWeight: 600 }}>
                  admin@spars.edu
                </a>
              </div>
              <div style={{ fontSize: '13px', color: 'var(--text-main)' }}>
                <strong>Campus Helpdesk:</strong> Academic Planning &amp; Career Placement Cell
              </div>
              <div style={{ fontSize: '13px', color: 'var(--text-main)' }}>
                <strong>Office Hours:</strong> Monday – Friday, 9:00 AM – 5:00 PM IST
              </div>
              <div style={{ fontSize: '13px', color: 'var(--text-main)' }}>
                <strong>Location:</strong> Main Administration Building, Room 204
              </div>
            </div>
            <div style={{ textAlign: 'right' }}>
              <button
                type="button"
                className="btn-primary"
                onClick={() => setActiveModal(null)}
                style={{ padding: '8px 18px', fontSize: '13px' }}
              >
                Close
              </button>
            </div>
          </div>
        </div>
      )}

      {/* 3. Help / FAQ Modal */}
      {activeModal === 'faq' && (
        <div
          className="confirm-modal-overlay"
          role="dialog"
          aria-modal="true"
          aria-labelledby="footer-faq-title"
          onClick={() => setActiveModal(null)}
        >
          <div
            className="confirm-modal-card"
            style={{ maxWidth: '600px', textAlign: 'left', maxHeight: '85vh', overflowY: 'auto' }}
            onClick={e => e.stopPropagation()}
          >
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '16px' }}>
              <h3 className="confirm-modal-title" id="footer-faq-title" style={{ margin: 0 }}>
                💡 SPARS Help &amp; FAQ
              </h3>
              <button
                type="button"
                className="modal-close-btn"
                onClick={() => setActiveModal(null)}
                aria-label="Close dialog"
                style={{ background: 'transparent', border: 'none', fontSize: '18px', cursor: 'pointer', color: 'var(--text-muted)' }}
              >
                ✕
              </button>
            </div>
            <div style={{ display: 'flex', flexDirection: 'column', gap: '14px', marginBottom: '18px' }}>
              <div style={{ background: 'var(--bg-card-subtle)', padding: '12px 14px', borderRadius: 'var(--radius-sm)', border: '1px solid var(--border)' }}>
                <strong style={{ fontSize: '13px', color: 'var(--text-main)', display: 'block', marginBottom: '4px' }}>
                  Q: How is my SPARS Career Readiness score computed?
                </strong>
                <p style={{ fontSize: '12.5px', color: 'var(--text-muted)', margin: 0, lineHeight: '1.5' }}>
                  The readiness score is generated by our ML service by evaluating semester academic performance (CGPA/SGPA, backlogs), algorithmic problem-solving milestones, verified skills assessments, and practical internships. Profiles that have not completed an assessment show <code>0.0 (NOT_ASSESSED)</code> without data fabrication.
                </p>
              </div>

              <div style={{ background: 'var(--bg-card-subtle)', padding: '12px 14px', borderRadius: 'var(--radius-sm)', border: '1px solid var(--border)' }}>
                <strong style={{ fontSize: '13px', color: 'var(--text-main)', display: 'block', marginBottom: '4px' }}>
                  Q: How do skill assessment quizzes work?
                </strong>
                <p style={{ fontSize: '12.5px', color: 'var(--text-muted)', margin: 0, lineHeight: '1.5' }}>
                  Timed quizzes cover core Computer Science disciplines. Scoring 70% or higher grants the <strong>ASSESSED</strong> tier to your profile with permanent cryptographic verification in your student dossier.
                </p>
              </div>

              <div style={{ background: 'var(--bg-card-subtle)', padding: '12px 14px', borderRadius: 'var(--radius-sm)', border: '1px solid var(--border)' }}>
                <strong style={{ fontSize: '13px', color: 'var(--text-main)', display: 'block', marginBottom: '4px' }}>
                  Q: What should I do if I forgot my login credentials?
                </strong>
                <p style={{ fontSize: '12.5px', color: 'var(--text-muted)', margin: 0, lineHeight: '1.5' }}>
                  Contact your department faculty coordinator or university system administrator at <code>admin@spars.edu</code> to initiate a password reset or contact verification OTP.
                </p>
              </div>
            </div>
            <div style={{ textAlign: 'right' }}>
              <button
                type="button"
                className="btn-primary"
                onClick={() => setActiveModal(null)}
                style={{ padding: '8px 18px', fontSize: '13px' }}
              >
                Close
              </button>
            </div>
          </div>
        </div>
      )}

      {/* 4. Privacy Policy Modal */}
      {activeModal === 'privacy' && (
        <div
          className="confirm-modal-overlay"
          role="dialog"
          aria-modal="true"
          aria-labelledby="footer-privacy-title"
          onClick={() => setActiveModal(null)}
        >
          <div
            className="confirm-modal-card"
            style={{ maxWidth: '580px', textAlign: 'left', maxHeight: '85vh', overflowY: 'auto' }}
            onClick={e => e.stopPropagation()}
          >
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '16px' }}>
              <h3 className="confirm-modal-title" id="footer-privacy-title" style={{ margin: 0 }}>
                🔒 SPARS Privacy Policy
              </h3>
              <button
                type="button"
                className="modal-close-btn"
                onClick={() => setActiveModal(null)}
                aria-label="Close dialog"
                style={{ background: 'transparent', border: 'none', fontSize: '18px', cursor: 'pointer', color: 'var(--text-muted)' }}
              >
                ✕
              </button>
            </div>
            <p style={{ fontSize: '13px', color: 'var(--text-muted)', lineHeight: '1.6', marginBottom: '12px' }}>
              SPARS is governed by institutional educational privacy standards. Your academic dossier, problem-solving telemetry, and assessment logs are safeguarded under university cybersecurity protocols:
            </p>
            <ul style={{ fontSize: '12.5px', color: 'var(--text-main)', lineHeight: '1.6', paddingLeft: '20px', marginBottom: '16px' }}>
              <li><strong>Zero Commercial Monetization:</strong> Student records and skills telemetry are never shared with third-party advertisers.</li>
              <li><strong>Secure Credential Storage:</strong> Passwords are encrypted using BCrypt salted hashing. Active sessions utilize signed JWT tokens with server-side revocation on sign out.</li>
              <li><strong>Audit Logging:</strong> All administrative reviews and profile changes trigger immutable audit trails accessible to authorized university registrars.</li>
            </ul>
            <div style={{ textAlign: 'right' }}>
              <button
                type="button"
                className="btn-primary"
                onClick={() => setActiveModal(null)}
                style={{ padding: '8px 18px', fontSize: '13px' }}
              >
                Close
              </button>
            </div>
          </div>
        </div>
      )}

      {/* 5. Terms & Conditions Modal */}
      {activeModal === 'terms' && (
        <div
          className="confirm-modal-overlay"
          role="dialog"
          aria-modal="true"
          aria-labelledby="footer-terms-title"
          onClick={() => setActiveModal(null)}
        >
          <div
            className="confirm-modal-card"
            style={{ maxWidth: '580px', textAlign: 'left', maxHeight: '85vh', overflowY: 'auto' }}
            onClick={e => e.stopPropagation()}
          >
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '16px' }}>
              <h3 className="confirm-modal-title" id="footer-terms-title" style={{ margin: 0 }}>
                📜 Terms &amp; Conditions
              </h3>
              <button
                type="button"
                className="modal-close-btn"
                onClick={() => setActiveModal(null)}
                aria-label="Close dialog"
                style={{ background: 'transparent', border: 'none', fontSize: '18px', cursor: 'pointer', color: 'var(--text-muted)' }}
              >
                ✕
              </button>
            </div>
            <p style={{ fontSize: '13px', color: 'var(--text-muted)', lineHeight: '1.6', marginBottom: '12px' }}>
              By accessing the SPARS institutional platform, students and authorized personnel agree to the following conditions:
            </p>
            <ul style={{ fontSize: '12.5px', color: 'var(--text-main)', lineHeight: '1.6', paddingLeft: '20px', marginBottom: '16px' }}>
              <li><strong>Academic Integrity:</strong> All self-reported technical profiles (LeetCode, GitHub), project repositories, and certificate credentials must reflect genuine individual student achievement.</li>
              <li><strong>Prohibited Actions:</strong> Automated scraping, credential sharing, and submission of fraudulent external profile URLs will result in dossier flagging and administrative review.</li>
              <li><strong>Role-Based Access:</strong> Access to administrative controls is restricted to authorized university personnel and protected by security tokens.</li>
            </ul>
            <div style={{ textAlign: 'right' }}>
              <button
                type="button"
                className="btn-primary"
                onClick={() => setActiveModal(null)}
                style={{ padding: '8px 18px', fontSize: '13px' }}
              >
                Close
              </button>
            </div>
          </div>
        </div>
      )}
    </footer>
  );
}
