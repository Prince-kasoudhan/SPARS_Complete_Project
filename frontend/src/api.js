const API_BASE = import.meta.env.VITE_API_BASE_URL || '/api';

export const authStorage = {
  getToken: () => localStorage.getItem('spars_token'),
  setToken: (token) => localStorage.setItem('spars_token', token),
  getStudent: () => {
    try {
      return JSON.parse(localStorage.getItem('spars_student') || 'null');
    } catch {
      return null;
    }
  },
  setStudent: (student) => localStorage.setItem('spars_student', JSON.stringify(student)),
  clear: () => {
    localStorage.removeItem('spars_token');
    localStorage.removeItem('spars_student');
  }
};

async function request(url, options = {}) {
  const token = authStorage.getToken();
  const headers = {
    ...options.headers,
  };

  // If not uploading form data (which sets boundary automatically), add json content-type
  if (!(options.body instanceof FormData)) {
    headers['Content-Type'] = headers['Content-Type'] || 'application/json';
  }

  if (token) {
    headers['Authorization'] = `Bearer ${token}`;
  }

  let response;
  try {
    response = await fetch(`${API_BASE}${url}`, {
      ...options,
      headers,
    });
  } catch (networkErr) {
    const isConnFailure = !networkErr.status && (
      !networkErr.message ||
      networkErr.message.includes('Failed to fetch') ||
      networkErr.message.includes('NetworkError') ||
      networkErr.message.includes('Network request failed') ||
      networkErr.name === 'TypeError'
    );
    const message = isConnFailure
      ? 'Unable to connect to the SPARS server. Please check your network connection or verify that the backend is running.'
      : (networkErr.message || 'Network communication failure');
    const err = new Error(message);
    err.status = 0;
    err.isNetworkError = true;
    throw err;
  }

  if (response.status === 204) {
    return null;
  }

  const contentType = response.headers.get('content-type') || '';
  let data;
  if (contentType.includes('application/json')) {
    data = await response.json().catch(() => ({}));
  } else if (contentType.includes('text/')) {
    data = await response.text();
  } else {
    data = await response.blob();
  }

  if (!response.ok) {
    if (response.status === 401) {
      authStorage.clear();
      if (typeof window !== 'undefined') {
        window.dispatchEvent(new CustomEvent('spars:unauthorized', {
          detail: {
            status: 401,
            message: (data && (data.message || data.error)) || 'Session expired or invalidated. Please sign in again.'
          }
        }));
      }
    }
    let message = (data && (data.message || data.error));
    if (!message) {
      if (typeof data === 'string' && (data.includes('ECONNREFUSED') || data.includes('connect ECONNREFUSED'))) {
        message = 'Unable to connect to the backend server (port 8080 is not running). Please start the backend.';
      } else {
        message = `HTTP ${response.status}: Request failed`;
      }
    }
    if (data && data.details && typeof data.details === 'object') {
      const fieldEntries = Object.entries(data.details).filter(([, v]) => Boolean(v));
      if (fieldEntries.length > 0) {
        const fieldMsgs = fieldEntries
          .map(([k, v]) => `${k.replace(/([A-Z])/g, ' $1').replace(/^./, str => str.toUpperCase())}: ${v}`)
          .join(' • ');
        message = fieldMsgs;
      }
    }
    const err = new Error(message);
    err.status = response.status;
    err.details = data && data.details;
    err.data = data;
    throw err;
  }

  return data;
}

export function resolveAvatarUrl(url) {
  if (!url) return null;
  if (url.startsWith('http://') || url.startsWith('https://') || url.startsWith('blob:') || url.startsWith('data:')) {
    return url;
  }
  const apiRoot = (import.meta.env.VITE_API_BASE_URL || '').replace(/\/api\/?$/, '');
  return `${apiRoot}${url.startsWith('/') ? '' : '/'}${url}`;
}

export const api = {
  // Auth
  register: (payload) => request('/auth/register', { method: 'POST', body: JSON.stringify(payload) }),
  login: (payload) => request('/auth/login', { method: 'POST', body: JSON.stringify(payload) }),
  logout: async () => {
    try {
      await request('/auth/logout', { method: 'POST' });
    } catch (err) {
      console.warn('Logout API call failed or session already invalidated:', err);
    } finally {
      authStorage.clear();
    }
  },
  getMe: () => request('/auth/me'),
  getHealth: () => request('/health'),

  // Student Self-Service (/api/students/me/**)
  getMyProfile: () => request('/students/me'),
  updateMyProfile: (payload) => request('/students/me', { method: 'PUT', body: JSON.stringify(payload) }),
  requestContactChangeOtp: (payload) => request('/students/me/contact-change/request-otp', { method: 'POST', body: JSON.stringify(payload) }),
  verifyContactChangeOtp: (payload) => request('/students/me/contact-change/verify-otp', { method: 'POST', body: JSON.stringify(payload) }),
  uploadMyAvatar: (file) => {
    const formData = new FormData();
    formData.append('file', file);
    return request('/students/me/avatar', {
      method: 'POST',
      body: formData,
    });
  },
  deleteMyAvatar: () => request('/students/me/avatar', { method: 'DELETE' }),
  getMyAcademic: () => request('/students/me/academic'),
  updateMyAcademic: (payload) => request('/students/me/academic', { method: 'PUT', body: JSON.stringify(payload) }),
  getMySkills: () => request('/students/me/skills'),
  updateMySkills: (payload) => request('/students/me/skills', { method: 'PUT', body: JSON.stringify(payload) }),
  getMyProjects: () => request('/students/me/projects'),
  createMyProject: (payload) => request('/students/me/projects', { method: 'POST', body: JSON.stringify(payload) }),
  updateMyProject: (projectId, payload) => request(`/students/me/projects/${projectId}`, { method: 'PUT', body: JSON.stringify(payload) }),
  deleteMyProject: (projectId) => request(`/students/me/projects/${projectId}`, { method: 'DELETE' }),
  getMyInternships: () => request('/students/me/internships'),
  createMyInternship: (payload) => request('/students/me/internships', { method: 'POST', body: JSON.stringify(payload) }),
  updateMyInternship: (internshipId, payload) => request(`/students/me/internships/${internshipId}`, { method: 'PUT', body: JSON.stringify(payload) }),
  deleteMyInternship: (internshipId) => request(`/students/me/internships/${internshipId}`, { method: 'DELETE' }),
  uploadMyCertificate: (internshipId, file) => {
    const formData = new FormData();
    formData.append('file', file);
    return request(`/students/me/internships/${internshipId}/certificate`, {
      method: 'POST',
      body: formData,
    });
  },
  getMyCertificateUrl: (internshipId) => `${API_BASE}/students/me/internships/${internshipId}/certificate`,
  getMyDashboard: () => request('/students/me/dashboard'),
  getMyRecommendations: () => request('/students/me/recommendations'),
  getRiskModelStatus: () => request('/ml/risk/status'),
  predictAcademicRisk: (payload) => request('/ml/risk/predict', { method: 'POST', body: JSON.stringify(payload) }),
  getPlacementModelStatus: () => request('/ml/placement/status'),
  predictPlacement: (payload) => request('/ml/placement/predict', { method: 'POST', body: JSON.stringify(payload) }),
  trainDemoRiskModel: () => request('/admin/ml/risk/train-demo', { method: 'POST' }),
  trainPlacementModel: () => request('/admin/ml/placement/train', { method: 'POST' }),

  // Evidence-based Skills & Assessments (/api/students/me/skills/** & /api/assessments/**)
  getMySkillItems: () => request('/students/me/skills/items'),
  updateMySkillItems: (payload) => request('/students/me/skills/items', { method: 'PUT', body: JSON.stringify(payload) }),
  getSkillCatalog: () => request('/students/me/skills/catalog'),
  getMyAssessments: () => request('/students/me/assessments'),
  getAssessmentCatalog: () => request('/assessments/catalog'),
  getAssessmentQuestions: (skillId) => request(`/assessments/questions/${skillId}`),
  submitAssessment: (payload) => request('/assessments', { method: 'POST', body: JSON.stringify(payload) }),

  // External Profiles & Anti-Fraud Verification (/api/students/me/external-profiles/**)
  getMyExternalProfiles: () => request('/students/me/external-profiles'),
  createExternalProfile: (payload) => request('/students/me/external-profiles', { method: 'POST', body: JSON.stringify(payload) }),
  verifyExternalProfile: (profileId) => request(`/students/me/external-profiles/${profileId}/verify`, { method: 'POST' }),
  deleteExternalProfile: (profileId) => request(`/students/me/external-profiles/${profileId}`, { method: 'DELETE' }),

  // Admin APIs (/api/admin/**)
  adminGetDashboard: () => request('/admin/dashboard'),
  adminGetDataQuality: () => request('/admin/data-quality'),
  adminGetStudents: (page = 0, size = 10, q = '', status = '', profileCompleted = '', assessmentStatus = '', dataQualityFilter = '', domainFilter = '') => {
    const params = new URLSearchParams();
    params.set('page', page);
    params.set('size', size);
    if (q) params.set('q', q);
    if (status && status !== 'ALL') params.set('status', status);
    if (profileCompleted !== '' && profileCompleted !== 'ALL' && profileCompleted !== undefined && profileCompleted !== null) {
      params.set('profileCompleted', profileCompleted);
    }
    if (assessmentStatus && assessmentStatus !== 'ALL') params.set('assessmentStatus', assessmentStatus);
    if (dataQualityFilter && dataQualityFilter !== 'ALL') params.set('dataQualityFilter', dataQualityFilter);
    if (domainFilter && domainFilter !== 'ALL') params.set('domainFilter', domainFilter);
    return request(`/admin/students?${params.toString()}`);
  },
  adminGetStudent: (studentId) => request(`/admin/students/${studentId}`),
  adminUpdateStudent: (studentId, payload) => request(`/admin/students/${studentId}`, { method: 'PUT', body: JSON.stringify(payload) }),
  adminUpdateStatus: (studentId, status) => request(`/admin/students/${studentId}/status`, { method: 'PATCH', body: JSON.stringify({ status }) }),
  adminGetVerificationIssues: (page = 0, size = 15) => request(`/admin/verification-issues?page=${page}&size=${size}`),
  adminGetAuditLogs: (page = 0, size = 20) => request(`/admin/audit-logs?page=${page}&size=${size}`),

  // Backward compatibility aliases
  getDashboard: (studentId) => request(`/students/${studentId}/dashboard`),
  analyzeProfile: (studentId) => request(`/students/${studentId}/analyze`, { method: 'POST' }),
  getRecommendations: (studentId) => request(`/students/${studentId}/recommendations`),
  getAcademic: (studentId) => request(`/students/${studentId}/academic`),
  updateAcademic: (studentId, payload) => request(`/students/${studentId}/academic`, { method: 'PUT', body: JSON.stringify(payload) }),
  getSkills: (studentId) => request(`/students/${studentId}/skills`),
  updateSkills: (studentId, payload) => request(`/students/${studentId}/skills`, { method: 'PUT', body: JSON.stringify(payload) }),
  getProjects: (studentId) => request(`/students/${studentId}/projects`),
  createProject: (studentId, payload) => request(`/students/${studentId}/projects`, { method: 'POST', body: JSON.stringify(payload) }),
  deleteProject: (projectId) => request(`/projects/${projectId}`, { method: 'DELETE' }),
  getInternships: (studentId) => request(`/students/${studentId}/internships`),
  createInternship: (studentId, payload) => request(`/students/${studentId}/internships`, { method: 'POST', body: JSON.stringify(payload) }),
  uploadCertificate: (internshipId, file) => {
    const formData = new FormData();
    formData.append('file', file);
    return request(`/internships/${internshipId}/certificate`, { method: 'POST', body: formData });
  },
  getCertificateUrl: (internshipId) => `${API_BASE}/internships/${internshipId}/certificate`,
};
