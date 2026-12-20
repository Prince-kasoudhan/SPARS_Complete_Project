import React, { useState, useEffect, useRef } from 'react';
import { api, authStorage, resolveAvatarUrl } from './api';
import Footer from './Footer.jsx';
import MlPredictionDashboard from './MlPredictionDashboard.jsx';
import ToastContainer from './ToastNotification.jsx';

export default function App() {
  const [currentUser, setCurrentUser] = useState(authStorage.getStudent());
  const [authMode, setAuthMode] = useState('login'); // 'login' | 'register'
  const [authLoading, setAuthLoading] = useState(false);
  const [authError, setAuthError] = useState('');
  const [authFieldErrors, setAuthFieldErrors] = useState({});

  // Global Toast and Offline State
  const [toasts, setToasts] = useState([]);
  const [isOnline, setIsOnline] = useState(typeof navigator !== 'undefined' ? navigator.onLine : true);

  // Profile dropdown and logout confirmation state
  const [profileDropdownOpen, setProfileDropdownOpen] = useState(false);
  const [showLogoutConfirm, setShowLogoutConfirm] = useState(false);
  const [showAccountSecurityModal, setShowAccountSecurityModal] = useState(false);
  const profileDropdownRef = useRef(null);

  // Student Dashboard state
  const [dashboard, setDashboard] = useState(null);
  const [activeTab, setActiveTab] = useState('insights');
  const [dataLoading, setDataLoading] = useState(false);
  const [studentError, setStudentError] = useState('');
  const [statusMessage, setStatusMessage] = useState({ type: '', text: '' });
  const [academicFieldErrors, setAcademicFieldErrors] = useState({});

  // Admin Dashboard state
  const [adminSummary, setAdminSummary] = useState(null);
  const [adminDataQualityReport, setAdminDataQualityReport] = useState(null);
  const [adminStudents, setAdminStudents] = useState([]);
  const [adminAuditLogs, setAdminAuditLogs] = useState([]);
  const [adminTab, setAdminTab] = useState('students');
  const [adminSearch, setAdminSearch] = useState('');
  const [adminFilterStatus, setAdminFilterStatus] = useState('ALL'); // 'ALL' | 'ACTIVE' | 'SUSPENDED'
  const [adminFilterProfile, setAdminFilterProfile] = useState('ALL'); // 'ALL' | 'COMPLETE' | 'INCOMPLETE'
  const [adminFilterAssessment, setAdminFilterAssessment] = useState('ALL'); // 'ALL' | 'ASSESSED' | 'NOT_ASSESSED'
  const [adminFilterQuality, setAdminFilterQuality] = useState('ALL'); // 'ALL' | 'MISSING_ACADEMICS' | 'MISSING_SKILLS' | ...
  const [adminFilterDomain, setAdminFilterDomain] = useState('ALL'); // 'ALL' | domainName
  const [adminPage, setAdminPage] = useState(0);
  const [adminPageSize] = useState(10);
  const [adminTotalElements, setAdminTotalElements] = useState(0);
  const [adminTotalPages, setAdminTotalPages] = useState(1);
  const [adminError, setAdminError] = useState('');
  const [inspectingDossier, setInspectingDossier] = useState(null);
  const [adminDossierTab, setAdminDossierTab] = useState('personal'); // 'personal' | 'academic' | 'skills' | 'coding' | 'projects' | 'internships' | 'readiness'

  // Forms state
  const [loginForm, setLoginForm] = useState({ email: '', password: '' });
  const [regForm, setRegForm] = useState({ fullName: '', email: '', password: '', confirmPassword: '', phone: '' });

  const [academicForm, setAcademicForm] = useState({
    collegeEmail: '',
    isLateralStudent: false,
    class12Completed: true,
    class12Percentage: '',
    class12Stream: '',
    diplomaCompleted: false,
    diplomaBranch: '',
    diplomaCourse: '',
    lastSemesterSgpa: '',
    lastAcademicYearCgpa: '',
    attendancePercentage: '',
    activeBacklogs: 0
  });

  const [skillsForm, setSkillsForm] = useState({
    leetCodeProfile: false,
    leetCodeUrl: '',
    leetCodeQuestionsSolved: 0,
    technicalSkills: '',
    skillLevel: 'BEGINNER'
  });

  const [newProject, setNewProject] = useState({
    projectName: '',
    technologiesUsed: '',
    description: '',
    projectUrl: ''
  });
  const [showAddProject, setShowAddProject] = useState(false);

  const [newInternship, setNewInternship] = useState({
    internshipName: '',
    internshipType: 'VIRTUAL'
  });
  const [showAddInternship, setShowAddInternship] = useState(false);
  const [uploadingCertFor, setUploadingCertFor] = useState(null);

  // Anti-Fraud & External Profiles state
  const [newProfileForm, setNewProfileForm] = useState({
    platform: 'LEETCODE',
    profileUrl: '',
    selfReportedQuestionCount: ''
  });
  const [showAddProfile, setShowAddProfile] = useState(false);
  const [verifyingProfileId, setVerifyingProfileId] = useState(null);

  // Skill Assessments & Quiz Modal state
  const [availableQuizzes, setAvailableQuizzes] = useState([]);
  const [activeQuiz, setActiveQuiz] = useState(null);
  const [quizLoading, setQuizLoading] = useState(false);

  // Admin Verification Issues state
  const [adminVerificationIssues, setAdminVerificationIssues] = useState([]);

  // Theme state ('light' | 'dark' | 'system') with persistent localStorage preference
  const [themePreference, setThemePreference] = useState(() => {
    return localStorage.getItem('spars_theme') || 'system';
  });

  // Edit Personal Details in Account & Security modal state
  const [isEditingProfile, setIsEditingProfile] = useState(false);
  const [profileEditForm, setProfileEditForm] = useState({ fullName: '', phone: '', bio: '' });
  const [profileEditSaving, setProfileEditSaving] = useState(false);
  const [profileEditError, setProfileEditError] = useState('');

  // Contact verification (Email & Mobile change via OTP) state
  const [showContactModal, setShowContactModal] = useState(false);
  const [contactChangeType, setContactChangeType] = useState('EMAIL'); // 'EMAIL' | 'PHONE'
  const [contactStep, setContactStep] = useState('INPUT'); // 'INPUT' | 'OTP'
  const [newContactValue, setNewContactValue] = useState('');
  const [contactOtpCode, setContactOtpCode] = useState('');
  const [contactLoading, setContactLoading] = useState(false);
  const [contactError, setContactError] = useState('');
  const [contactInfo, setContactInfo] = useState(null);
  const [contactCooldownRemaining, setContactCooldownRemaining] = useState(0);

  // Avatar upload and management state
  const [avatarFile, setAvatarFile] = useState(null);
  const [avatarPreviewUrl, setAvatarPreviewUrl] = useState(null);
  const [avatarUploading, setAvatarUploading] = useState(false);
  const [avatarRemoving, setAvatarRemoving] = useState(false);
  const [avatarError, setAvatarError] = useState('');
  const avatarInputRef = useRef(null);

  // Synchronize theme changes to document and listen to OS theme changes when 'system'
  useEffect(() => {
    function applyTheme(pref) {
      let effective = pref;
      if (pref === 'system') {
        const prefersDark = window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches;
        effective = prefersDark ? 'dark' : 'light';
      }
      document.documentElement.setAttribute('data-theme', effective);
      document.documentElement.setAttribute('data-theme-preference', pref);
    }

    applyTheme(themePreference);

    if (themePreference === 'system' && window.matchMedia) {
      const mediaQuery = window.matchMedia('(prefers-color-scheme: dark)');
      const listener = () => applyTheme('system');
      if (mediaQuery.addEventListener) {
        mediaQuery.addEventListener('change', listener);
        return () => mediaQuery.removeEventListener('change', listener);
      } else if (mediaQuery.addListener) {
        mediaQuery.addListener(listener);
        return () => mediaQuery.removeListener(listener);
      }
    }
  }, [themePreference]);

  function handleThemeChange(pref) {
    setThemePreference(pref);
    localStorage.setItem('spars_theme', pref);
  }

  function handleStartEditProfile() {
    setProfileEditForm({
      fullName: currentUser?.fullName || '',
      phone: currentUser?.phone || '',
      bio: currentUser?.bio || ''
    });
    setProfileEditError('');
    setIsEditingProfile(true);
  }

  async function handleSavePersonalDetails(e) {
    e.preventDefault();
    if (!profileEditForm.fullName.trim()) {
      setProfileEditError('Full name is required.');
      return;
    }
    if (profileEditForm.bio && profileEditForm.bio.length > 500) {
      setProfileEditError('Bio cannot exceed 500 characters.');
      return;
    }

    setProfileEditSaving(true);
    setProfileEditError('');
    try {
      const updated = await api.updateMyProfile({
        fullName: profileEditForm.fullName.trim(),
        phone: profileEditForm.phone ? profileEditForm.phone.trim() : null,
        bio: profileEditForm.bio ? profileEditForm.bio.trim() : null
      });

      const updatedUser = {
        ...currentUser,
        fullName: updated.fullName,
        phone: updated.phone,
        bio: updated.bio,
        lastNameChangeAt: updated.lastNameChangeAt
      };
      authStorage.setStudent(updatedUser);
      setCurrentUser(updatedUser);

      setDashboard(prev => {
        if (!prev || !prev.student) return prev;
        return {
          ...prev,
          student: {
            ...prev.student,
            fullName: updated.fullName,
            phone: updated.phone,
            bio: updated.bio
          }
        };
      });

      setIsEditingProfile(false);
      showNotice('success', 'Personal details and bio updated successfully!');
    } catch (err) {
      setProfileEditError(err.message || 'Failed to update personal details.');
    } finally {
      setProfileEditSaving(false);
    }
  }

  useEffect(() => {
    if (contactCooldownRemaining <= 0) return;
    const interval = setInterval(() => {
      setContactCooldownRemaining(prev => Math.max(0, prev - 1));
    }, 1000);
    return () => clearInterval(interval);
  }, [contactCooldownRemaining]);

  function handleOpenContactModal(type) {
    setContactChangeType(type);
    setContactStep('INPUT');
    setNewContactValue('');
    setContactOtpCode('');
    setContactError('');
    setContactInfo(null);
    setContactCooldownRemaining(0);
    setShowContactModal(true);
  }

  async function handleRequestContactOtp(e) {
    if (e) e.preventDefault();
    if (!newContactValue.trim()) {
      setContactError(`Please enter a valid new ${contactChangeType === 'EMAIL' ? 'email address' : 'contact phone number'}.`);
      return;
    }
    setContactLoading(true);
    setContactError('');
    try {
      const res = await api.requestContactChangeOtp({
        contactType: contactChangeType,
        newContact: newContactValue.trim()
      });
      setContactInfo(res);
      setContactStep('OTP');
      setContactCooldownRemaining(res.resendCooldownSeconds || 60);
      showNotice('info', res.message || 'Verification code requested.');
    } catch (err) {
      setContactError(err.message || 'Failed to request verification code.');
    } finally {
      setContactLoading(false);
    }
  }

  async function handleVerifyContactOtp(e) {
    if (e) e.preventDefault();
    if (!contactOtpCode.trim() || contactOtpCode.trim().length !== 6) {
      setContactError('Please enter a valid 6-digit verification code.');
      return;
    }
    setContactLoading(true);
    setContactError('');
    try {
      const res = await api.verifyContactChangeOtp({
        contactType: contactChangeType,
        newContact: newContactValue.trim(),
        otpCode: contactOtpCode.trim()
      });

      if (res.newToken) {
        authStorage.setToken(res.newToken);
      }

      const updatedUser = {
        ...currentUser,
        ...(contactChangeType === 'EMAIL' ? { email: res.newContact } : { phone: res.newContact })
      };
      authStorage.setStudent(updatedUser);
      setCurrentUser(updatedUser);

      setDashboard(prev => {
        if (!prev || !prev.student) return prev;
        return {
          ...prev,
          student: {
            ...prev.student,
            ...(contactChangeType === 'EMAIL' ? { email: res.newContact } : { phone: res.newContact })
          }
        };
      });

      setShowContactModal(false);
      showNotice('success', res.message || 'Contact updated successfully!');
    } catch (err) {
      setContactError(err.message || 'Failed to verify verification code.');
    } finally {
      setContactLoading(false);
    }
  }

  function handleAvatarFileSelect(e) {
    const file = e.target.files?.[0];
    if (!file) return;

    setAvatarError('');
    if (file.size > 10 * 1024 * 1024) {
      setAvatarError('Image file exceeds the 10 MB maximum size limit.');
      e.target.value = '';
      return;
    }

    const validTypes = ['image/jpeg', 'image/png', 'image/webp'];
    if (!validTypes.includes(file.type)) {
      setAvatarError('Unsupported image format. Allowed formats: JPEG, PNG, WebP.');
      e.target.value = '';
      return;
    }

    setAvatarFile(file);
    if (avatarPreviewUrl) {
      URL.revokeObjectURL(avatarPreviewUrl);
    }
    const preview = URL.createObjectURL(file);
    setAvatarPreviewUrl(preview);
  }

  function handleCancelAvatarSelection() {
    if (avatarPreviewUrl) {
      URL.revokeObjectURL(avatarPreviewUrl);
    }
    setAvatarFile(null);
    setAvatarPreviewUrl(null);
    setAvatarError('');
    if (avatarInputRef.current) {
      avatarInputRef.current.value = '';
    }
  }

  async function handleConfirmAvatarUpload() {
    if (!avatarFile) return;
    setAvatarUploading(true);
    setAvatarError('');
    try {
      const res = await api.uploadMyAvatar(avatarFile);
      const newAvatarUrl = res.avatarUrl;

      if (avatarPreviewUrl) {
        URL.revokeObjectURL(avatarPreviewUrl);
      }
      setAvatarFile(null);
      setAvatarPreviewUrl(null);
      if (avatarInputRef.current) {
        avatarInputRef.current.value = '';
      }

      const updatedUser = {
        ...currentUser,
        avatarUrl: newAvatarUrl
      };
      setCurrentUser(updatedUser);
      authStorage.setStudent(updatedUser);

      setDashboard(prev => {
        if (!prev || !prev.student) return prev;
        return {
          ...prev,
          student: {
            ...prev.student,
            avatarUrl: newAvatarUrl
          }
        };
      });

      showNotice('success', 'Profile picture uploaded and updated successfully!');
    } catch (err) {
      setAvatarError(err.message || 'Failed to upload profile picture.');
    } finally {
      setAvatarUploading(false);
    }
  }

  async function handleRemoveAvatar() {
    setAvatarRemoving(true);
    setAvatarError('');
    try {
      await api.deleteMyAvatar();

      if (avatarPreviewUrl) {
        URL.revokeObjectURL(avatarPreviewUrl);
      }
      setAvatarFile(null);
      setAvatarPreviewUrl(null);
      if (avatarInputRef.current) {
        avatarInputRef.current.value = '';
      }

      const updatedUser = {
        ...currentUser,
        avatarUrl: null
      };
      setCurrentUser(updatedUser);
      authStorage.setStudent(updatedUser);

      setDashboard(prev => {
        if (!prev || !prev.student) return prev;
        return {
          ...prev,
          student: {
            ...prev.student,
            avatarUrl: null
          }
        };
      });

      showNotice('success', 'Profile picture removed successfully.');
    } catch (err) {
      setAvatarError(err.message || 'Failed to remove profile picture.');
    } finally {
      setAvatarRemoving(false);
    }
  }

  // Handle click outside to close profile dropdown
  useEffect(() => {
    function handleClickOutside(event) {
      if (profileDropdownRef.current && !profileDropdownRef.current.contains(event.target)) {
        setProfileDropdownOpen(false);
      }
    }
    document.addEventListener('mousedown', handleClickOutside);
    return () => document.removeEventListener('mousedown', handleClickOutside);
  }, []);



  // Load data based on user role when currentUser changes
  useEffect(() => {
    if (currentUser?.id) {
      if (currentUser.role === 'ADMIN') {
        loadAdminData();
      } else {
        loadStudentDashboard();
      }
    }
  }, [currentUser?.id, currentUser?.role]);

  // Session lifecycle and network awareness listeners
  useEffect(() => {
    const handleUnauthorized = (e) => {
      setCurrentUser(null);
      setProfileDropdownOpen(false);
      setShowLogoutConfirm(false);
      setShowAccountSecurityModal(false);
      showNotice('warning', e.detail?.message || 'Session expired or invalidated. Please sign in again.', {
        title: 'Authentication Required'
      });
    };

    const handleOnline = () => {
      setIsOnline(true);
      showNotice('success', 'Internet connection restored.');
    };

    const handleOffline = () => {
      setIsOnline(false);
      showNotice('warning', 'You are currently offline. Changes cannot be saved until network connectivity is restored.');
    };

    window.addEventListener('spars:unauthorized', handleUnauthorized);
    window.addEventListener('online', handleOnline);
    window.addEventListener('offline', handleOffline);

    return () => {
      window.removeEventListener('spars:unauthorized', handleUnauthorized);
      window.removeEventListener('online', handleOnline);
      window.removeEventListener('offline', handleOffline);
    };
  }, []);

  function showNotice(type, text, options = {}) {
    const id = Date.now() + Math.random().toString(36).substring(2, 7);
    const duration = options.duration || (type === 'error' ? 7000 : 4500);
    const toastObj = {
      id,
      type: type || 'info',
      text: typeof text === 'string' ? text : (text?.message || 'Status update'),
      title: options.title || (type === 'error' ? 'Validation Notice' : type === 'success' ? 'Success' : type === 'warning' ? 'Notice' : 'Information'),
      details: options.details || null,
      duration
    };
    setToasts(prev => [...prev.slice(-4), toastObj]);
    setStatusMessage({ type, text: typeof text === 'string' ? text : (text?.message || '') });
    setTimeout(() => {
      setStatusMessage({ type: '', text: '' });
    }, 4500);
  }

  // === STUDENT DATA HANDLING ===
  async function loadStudentDashboard() {
    setDataLoading(true);
    setStudentError('');
    try {
      const data = await api.getMyDashboard();
      setDashboard(data);
      if (data.student) {
        setCurrentUser(prev => {
          if (!prev) return prev;
          const updated = {
            ...prev,
            fullName: data.student.fullName || prev.fullName,
            phone: data.student.phone !== undefined ? data.student.phone : prev.phone,
            bio: data.student.bio !== undefined ? data.student.bio : prev.bio,
            avatarUrl: data.student.avatarUrl !== undefined ? data.student.avatarUrl : prev.avatarUrl
          };
          authStorage.setStudent(updated);
          return updated;
        });
      }
      if (data.academicRecord) {
        setAcademicForm({
          collegeEmail: data.academicRecord.collegeEmail || data.student?.email || '',
          isLateralStudent: !!data.academicRecord.isLateralStudent,
          class12Completed: data.academicRecord.class12Completed !== false,
          class12Percentage: data.academicRecord.class12Percentage ?? '',
          class12Stream: data.academicRecord.class12Stream || '',
          diplomaCompleted: !!data.academicRecord.diplomaCompleted,
          diplomaBranch: data.academicRecord.diplomaBranch || data.academicRecord.diplomaCourse || '',
          diplomaCourse: data.academicRecord.diplomaCourse || data.academicRecord.diplomaBranch || '',
          lastSemesterSgpa: data.academicRecord.lastSemesterSgpa ?? '',
          lastAcademicYearCgpa: data.academicRecord.lastAcademicYearCgpa ?? '',
          attendancePercentage: data.academicRecord.attendancePercentage ?? '',
          activeBacklogs: data.academicRecord.activeBacklogs ?? 0
        });
      }
      if (data.skillProfile) {
        setSkillsForm({
          leetCodeProfile: !!data.skillProfile.leetCodeProfile,
          leetCodeUrl: data.skillProfile.leetCodeUrl || '',
          leetCodeQuestionsSolved: data.skillProfile.leetCodeQuestionsSolved ?? 0,
          technicalSkills: data.skillProfile.technicalSkills || '',
          skillLevel: data.skillProfile.skillLevel || 'BEGINNER'
        });
      }
      // Load available quizzes in background
      api.getAssessmentCatalog().then(q => setAvailableQuizzes(q || [])).catch(() => {});
    } catch (err) {
      setStudentError(err.message || 'Failed to load dashboard data.');
      showNotice('error', err.message || 'Failed to load dashboard data.');
    } finally {
      setDataLoading(false);
    }
  }

  // === ADMIN DATA HANDLING ===
  async function loadAdminData(
    searchQuery = adminSearch,
    status = adminFilterStatus,
    profile = adminFilterProfile,
    assessment = adminFilterAssessment,
    page = adminPage,
    size = adminPageSize,
    quality = adminFilterQuality,
    domain = adminFilterDomain
  ) {
    setDataLoading(true);
    setAdminError('');
    try {
      // 1. Fetch dashboard summary and data-quality report in parallel
      api.adminGetDashboard()
        .then(summaryRes => setAdminSummary(summaryRes))
        .catch(err => console.warn('Admin summary fetch warning:', err));

      api.adminGetDataQuality()
        .then(qualityRes => setAdminDataQualityReport(qualityRes))
        .catch(err => console.warn('Data quality report fetch warning:', err));

      // 2. Fetch students directory with filters
      const profileCompletedParam = profile === 'COMPLETE' ? true : profile === 'INCOMPLETE' ? false : '';
      const studentsRes = await api.adminGetStudents(
        page,
        size,
        searchQuery,
        status,
        profileCompletedParam,
        assessment,
        quality,
        domain
      );

      const list = Array.isArray(studentsRes) ? studentsRes : (studentsRes?.content || []);
      setAdminStudents(list);
      setAdminTotalElements(studentsRes?.totalElements ?? list.length);
      setAdminTotalPages(studentsRes?.totalPages ?? 1);

      // 3. Fetch audit logs & verification issues in background
      api.adminGetAuditLogs(0, 50)
        .then(auditsRes => setAdminAuditLogs(auditsRes?.content || []))
        .catch(() => {});

      api.adminGetVerificationIssues(0, 50)
        .then(issuesRes => setAdminVerificationIssues(issuesRes?.content || []))
        .catch(() => {});
    } catch (err) {
      console.error('Failed to load administrator records:', err);
      setAdminError(err.message || 'Failed to load administrator records.');
      showNotice('error', err.message || 'Failed to load administrator records.');
    } finally {
      setDataLoading(false);
    }
  }

  // Handle browser popstate for clean back navigation from dossier
  useEffect(() => {
    function handlePopState(e) {
      if (inspectingDossier) {
        setInspectingDossier(null);
      }
    }
    window.addEventListener('popstate', handlePopState);
    return () => window.removeEventListener('popstate', handlePopState);
  }, [inspectingDossier]);

  async function handleAdminSearch(e) {
    if (e) e.preventDefault();
    setAdminPage(0);
    await loadAdminData(adminSearch, adminFilterStatus, adminFilterProfile, adminFilterAssessment, 0, adminPageSize, adminFilterQuality, adminFilterDomain);
  }

  async function handleClearSearch() {
    setAdminSearch('');
    setAdminPage(0);
    await loadAdminData('', adminFilterStatus, adminFilterProfile, adminFilterAssessment, 0, adminPageSize, adminFilterQuality, adminFilterDomain);
  }

  async function handleResetFilters() {
    setAdminSearch('');
    setAdminFilterStatus('ALL');
    setAdminFilterProfile('ALL');
    setAdminFilterAssessment('ALL');
    setAdminFilterQuality('ALL');
    setAdminFilterDomain('ALL');
    setAdminPage(0);
    await loadAdminData('', 'ALL', 'ALL', 'ALL', 0, adminPageSize, 'ALL', 'ALL');
  }

  async function handleBackToAllStudents() {
    setAdminSearch('');
    setAdminFilterStatus('ALL');
    setAdminFilterProfile('ALL');
    setAdminFilterAssessment('ALL');
    setAdminFilterQuality('ALL');
    setAdminFilterDomain('ALL');
    setAdminPage(0);
    setAdminTab('students');
    await loadAdminData('', 'ALL', 'ALL', 'ALL', 0, adminPageSize, 'ALL', 'ALL');
  }

  async function handleClearQualityFilter() {
    setAdminFilterQuality('ALL');
    setAdminFilterDomain('ALL');
    setAdminPage(0);
    await loadAdminData(adminSearch, adminFilterStatus, adminFilterProfile, adminFilterAssessment, 0, adminPageSize, 'ALL', 'ALL');
  }

  async function handlePageChange(newPage) {
    if (newPage < 0 || newPage >= adminTotalPages || newPage === adminPage) return;
    setAdminPage(newPage);
    await loadAdminData(adminSearch, adminFilterStatus, adminFilterProfile, adminFilterAssessment, newPage, adminPageSize, adminFilterQuality, adminFilterDomain);
  }

  // Dashboard KPI Navigational Shortcuts
  async function handleClickKpiTotal() {
    setAdminTab('students');
    setAdminSearch('');
    setAdminFilterStatus('ALL');
    setAdminFilterProfile('ALL');
    setAdminFilterAssessment('ALL');
    setAdminFilterQuality('ALL');
    setAdminFilterDomain('ALL');
    setAdminPage(0);
    await loadAdminData('', 'ALL', 'ALL', 'ALL', 0, adminPageSize, 'ALL', 'ALL');
  }

  async function handleClickKpiActive() {
    setAdminTab('students');
    setAdminFilterStatus('ACTIVE');
    setAdminFilterProfile('ALL');
    setAdminFilterAssessment('ALL');
    setAdminFilterQuality('ALL');
    setAdminFilterDomain('ALL');
    setAdminPage(0);
    await loadAdminData(adminSearch, 'ACTIVE', 'ALL', 'ALL', 0, adminPageSize, 'ALL', 'ALL');
  }

  async function handleClickKpiSuspended() {
    setAdminTab('students');
    setAdminFilterStatus('SUSPENDED');
    setAdminFilterProfile('ALL');
    setAdminFilterAssessment('ALL');
    setAdminFilterQuality('ALL');
    setAdminFilterDomain('ALL');
    setAdminPage(0);
    await loadAdminData(adminSearch, 'SUSPENDED', 'ALL', 'ALL', 0, adminPageSize, 'ALL', 'ALL');
  }

  async function handleClickKpiComplete() {
    setAdminTab('students');
    setAdminFilterStatus('ALL');
    setAdminFilterProfile('COMPLETE');
    setAdminFilterAssessment('ALL');
    setAdminFilterQuality('ALL');
    setAdminFilterDomain('ALL');
    setAdminPage(0);
    await loadAdminData(adminSearch, 'ALL', 'COMPLETE', 'ALL', 0, adminPageSize, 'ALL', 'ALL');
  }

  async function handleClickKpiIncomplete() {
    setAdminTab('students');
    setAdminFilterStatus('ALL');
    setAdminFilterProfile('INCOMPLETE');
    setAdminFilterAssessment('ALL');
    setAdminFilterQuality('ALL');
    setAdminFilterDomain('ALL');
    setAdminPage(0);
    await loadAdminData(adminSearch, 'ALL', 'INCOMPLETE', 'ALL', 0, adminPageSize, 'ALL', 'ALL');
  }

  async function handleClickKpiAssessed() {
    setAdminTab('students');
    setAdminFilterStatus('ALL');
    setAdminFilterProfile('ALL');
    setAdminFilterAssessment('ASSESSED');
    setAdminFilterQuality('ALL');
    setAdminFilterDomain('ALL');
    setAdminPage(0);
    await loadAdminData(adminSearch, 'ALL', 'ALL', 'ASSESSED', 0, adminPageSize, 'ALL', 'ALL');
  }

  async function handleClickKpiNotAssessed() {
    setAdminTab('students');
    setAdminFilterStatus('ALL');
    setAdminFilterProfile('ALL');
    setAdminFilterAssessment('NOT_ASSESSED');
    setAdminFilterQuality('ALL');
    setAdminFilterDomain('ALL');
    setAdminPage(0);
    await loadAdminData(adminSearch, 'ALL', 'ALL', 'NOT_ASSESSED', 0, adminPageSize, 'ALL', 'ALL');
  }

  async function handleClickQualityIssue(filterParam) {
    setAdminTab('students');
    setAdminFilterQuality(filterParam || 'ALL');
    setAdminFilterDomain('ALL');
    setAdminPage(0);
    await loadAdminData(adminSearch, adminFilterStatus, adminFilterProfile, adminFilterAssessment, 0, adminPageSize, filterParam, 'ALL');
  }

  async function handleClickScoreBand(bandKey) {
    setAdminTab('students');
    const qualityFilter = 'READINESS_' + bandKey;
    setAdminFilterQuality(qualityFilter);
    setAdminFilterDomain('ALL');
    setAdminPage(0);
    await loadAdminData(adminSearch, adminFilterStatus, adminFilterProfile, adminFilterAssessment, 0, adminPageSize, qualityFilter, 'ALL');
  }

  async function handleClickCareerDomain(domainName) {
    setAdminTab('students');
    setAdminFilterDomain(domainName);
    setAdminFilterQuality('ALL');
    setAdminPage(0);
    await loadAdminData(adminSearch, adminFilterStatus, adminFilterProfile, adminFilterAssessment, 0, adminPageSize, 'ALL', domainName);
  }

  function handleClickKpiVerification() {
    setAdminTab('verification');
  }

  async function handleToggleStatus(studentId, currentStatus) {
    const newStatus = currentStatus === 'ACTIVE' ? 'SUSPENDED' : 'ACTIVE';
    const actionDesc = newStatus === 'SUSPENDED' ? 'suspend' : 'reactivate';
    if (!window.confirm(`Are you sure you want to ${actionDesc} this student account?`)) return;

    setDataLoading(true);
    try {
      await api.adminUpdateStatus(studentId, newStatus);
      showNotice('success', `Account status transitioned to ${newStatus}.`);
      await loadAdminData(adminSearch, adminFilterStatus, adminFilterProfile, adminFilterAssessment, adminPage);
    } catch (err) {
      showNotice('error', err.message || 'Failed to update account status.');
    } finally {
      setDataLoading(false);
    }
  }

  async function handleInspectDossier(studentId) {
    setDataLoading(true);
    try {
      const dossier = await api.adminGetStudent(studentId);
      setInspectingDossier(dossier);
      setAdminDossierTab('personal');
      try {
        window.history.pushState({ sparsModal: 'dossier', studentId }, '');
      } catch {}
    } catch (err) {
      showNotice('error', err.message || 'Failed to retrieve student dossier.');
    } finally {
      setDataLoading(false);
    }
  }

  function handleCloseDossier() {
    setInspectingDossier(null);
    if (window.history.state && window.history.state.sparsModal === 'dossier') {
      window.history.back();
    }
  }

  // === AUTHENTICATION ===
  async function handleLogin(e) {
    e.preventDefault();
    setAuthLoading(true);
    setAuthError('');
    setAuthFieldErrors({});
    try {
      const res = await api.login({
        email: loginForm.email.trim().toLowerCase(),
        password: loginForm.password
      });
      authStorage.setToken(res.token);
      const userObj = {
        id: res.id,
        fullName: res.fullName,
        email: res.email,
        phone: res.phone,
        role: res.role,
        status: res.status,
        authProvider: res.authProvider || 'LOCAL',
        avatarUrl: res.avatarUrl || null
      };
      authStorage.setStudent(userObj);
      setCurrentUser(userObj);
      showNotice('success', `Welcome, ${res.fullName}! Role: ${res.role}`, { title: 'Signed In Successfully' });
    } catch (err) {
      if (err.details && typeof err.details === 'object') {
        setAuthFieldErrors(err.details);
      }
      setAuthError(err.message || 'Invalid credentials or account issue.');
      showNotice('error', err.message || 'Invalid credentials or account issue.', {
        title: 'Sign In Failed',
        details: err.details
      });
    } finally {
      setAuthLoading(false);
    }
  }

  async function handleRegister(e) {
    e.preventDefault();
    setAuthLoading(true);
    setAuthError('');
    setAuthFieldErrors({});

    if (regForm.password !== regForm.confirmPassword) {
      setAuthFieldErrors({ confirmPassword: 'Password and confirmation password do not match.' });
      setAuthError('Password and confirmation password do not match.');
      setAuthLoading(false);
      return;
    }

    try {
      const res = await api.register({
        fullName: regForm.fullName.trim(),
        email: regForm.email.trim().toLowerCase(),
        password: regForm.password,
        confirmPassword: regForm.confirmPassword,
        phone: regForm.phone?.trim() || null
      });
      authStorage.setToken(res.token);
      const userObj = {
        id: res.id,
        fullName: res.fullName,
        email: res.email,
        phone: res.phone,
        role: res.role,
        status: res.status,
        authProvider: res.authProvider || 'LOCAL',
        avatarUrl: res.avatarUrl || null
      };
      authStorage.setStudent(userObj);
      setCurrentUser(userObj);
      showNotice('success', `Registration complete! Welcome to SPARS, ${res.fullName}.`, { title: 'Registration Complete' });
    } catch (err) {
      if (err.details && typeof err.details === 'object') {
        setAuthFieldErrors(err.details);
      }
      setAuthError(err.message || 'Registration failed.');
      showNotice('error', err.message || 'Registration failed.', {
        title: 'Registration Failed',
        details: err.details
      });
    } finally {
      setAuthLoading(false);
    }
  }


  function handleLogoutRequest() {
    setProfileDropdownOpen(false);
    setShowLogoutConfirm(true);
  }

  async function handleLogoutConfirm() {
    setAuthLoading(true);
    try {
      await api.logout();
    } catch (err) {
      console.warn('Logout request warning:', err);
    } finally {
      authStorage.clear();
      setCurrentUser(null);
      setDashboard(null);
      setAdminSummary(null);
      setAdminStudents([]);
      setAdminAuditLogs([]);
      setInspectingDossier(null);
      setShowLogoutConfirm(false);
      setAuthLoading(false);
      showNotice('info', 'You have been securely signed out. Session invalidated.');
    }
  }

  // === STUDENT CRUD ACTIONS ===
  async function handleSaveAcademic(e) {
    e.preventDefault();
    if (!currentUser?.id) return;
    setAcademicFieldErrors({});

    const clientErrors = {};
    if (!academicForm.collegeEmail?.trim()) {
      clientErrors.collegeEmail = 'College / Institutional Email Address is required.';
    }
    if (academicForm.lastSemesterSgpa === '' || isNaN(Number(academicForm.lastSemesterSgpa))) {
      clientErrors.lastSemesterSgpa = 'Last Semester SGPA is required (0.00 – 10.00).';
    } else if (Number(academicForm.lastSemesterSgpa) < 0 || Number(academicForm.lastSemesterSgpa) > 10) {
      clientErrors.lastSemesterSgpa = 'SGPA must be between 0.00 and 10.00.';
    }

    if (academicForm.lastAcademicYearCgpa === '' || isNaN(Number(academicForm.lastAcademicYearCgpa))) {
      clientErrors.lastAcademicYearCgpa = 'Cumulative CGPA is required (0.00 – 10.00).';
    } else if (Number(academicForm.lastAcademicYearCgpa) < 0 || Number(academicForm.lastAcademicYearCgpa) > 10) {
      clientErrors.lastAcademicYearCgpa = 'CGPA must be between 0.00 and 10.00.';
    }

    if (academicForm.attendancePercentage === '' || isNaN(Number(academicForm.attendancePercentage))) {
      clientErrors.attendancePercentage = 'Attendance in % is required (0.00 – 100.00%).';
    } else if (Number(academicForm.attendancePercentage) < 0 || Number(academicForm.attendancePercentage) > 100) {
      clientErrors.attendancePercentage = 'Attendance percentage must be between 0.00% and 100.00%.';
    }

    if (academicForm.isLateralStudent) {
      if (!academicForm.diplomaBranch?.trim()) {
        clientErrors.diplomaBranch = 'Diploma Branch selection is required for lateral entry students.';
      }
    } else {
      if (academicForm.class12Percentage === '' || isNaN(Number(academicForm.class12Percentage))) {
        clientErrors.class12Percentage = 'Class 12 Percentage is required for regular entry students.';
      } else if (Number(academicForm.class12Percentage) < 0 || Number(academicForm.class12Percentage) > 100) {
        clientErrors.class12Percentage = 'Class 12 Percentage must be between 0.00% and 100.00%.';
      }
      if (!academicForm.class12Stream?.trim()) {
        clientErrors.class12Stream = 'Class 12 Stream is required for regular entry students.';
      }
    }

    if (Object.keys(clientErrors).length > 0) {
      setAcademicFieldErrors(clientErrors);
      showNotice('error', 'Please resolve the highlighted validation issues before submitting.', {
        title: 'Form Validation Error',
        details: clientErrors
      });
      return;
    }

    setDataLoading(true);
    try {
      const payload = {
        ...academicForm,
        collegeEmail: academicForm.collegeEmail.trim(),
        isLateralStudent: !!academicForm.isLateralStudent,
        diplomaCompleted: !!academicForm.isLateralStudent || !!academicForm.diplomaCompleted,
        diplomaBranch: academicForm.diplomaBranch || '',
        diplomaCourse: academicForm.diplomaBranch || academicForm.diplomaCourse || '',
        class12Completed: academicForm.isLateralStudent ? !!academicForm.class12Completed : true,
        class12Percentage: academicForm.class12Percentage !== '' ? Number(academicForm.class12Percentage) : 0,
        lastSemesterSgpa: Number(academicForm.lastSemesterSgpa),
        lastAcademicYearCgpa: Number(academicForm.lastAcademicYearCgpa),
        attendancePercentage: Number(academicForm.attendancePercentage),
        activeBacklogs: Number(academicForm.activeBacklogs || 0)
      };
      await api.updateMyAcademic(payload);
      setAcademicFieldErrors({});
      showNotice('success', 'Academic records updated successfully.', { title: 'Update Successful' });
      await loadStudentDashboard();
    } catch (err) {
      if (err.details && typeof err.details === 'object') {
        setAcademicFieldErrors(err.details);
      }
      showNotice('error', err.message || 'Failed to update academic records.', {
        title: 'Academic Update Failed',
        details: err.details
      });
    } finally {
      setDataLoading(false);
    }
  }

  async function handleSaveSkills(e) {
    e.preventDefault();
    if (!currentUser?.id) return;
    setDataLoading(true);
    try {
      const payload = {
        ...skillsForm,
        leetCodeQuestionsSolved: Number(skillsForm.leetCodeQuestionsSolved)
      };
      await api.updateMySkills(payload);
      showNotice('success', 'Skill profile updated successfully.');
      await loadStudentDashboard();
    } catch (err) {
      showNotice('error', err.message || 'Failed to update skills.');
    } finally {
      setDataLoading(false);
    }
  }

  async function handleAddProject(e) {
    e.preventDefault();
    if (!currentUser?.id) return;
    setDataLoading(true);
    try {
      await api.createMyProject(newProject);
      setNewProject({ projectName: '', technologiesUsed: '', description: '', projectUrl: '' });
      setShowAddProject(false);
      showNotice('success', 'Project added to portfolio.');
      await loadStudentDashboard();
    } catch (err) {
      showNotice('error', err.message || 'Failed to add project.');
    } finally {
      setDataLoading(false);
    }
  }

  async function handleDeleteProject(projectId) {
    if (!window.confirm('Are you sure you want to delete this project?')) return;
    setDataLoading(true);
    try {
      await api.deleteMyProject(projectId);
      showNotice('success', 'Project removed.');
      await loadStudentDashboard();
    } catch (err) {
      showNotice('error', err.message || 'Failed to delete project.');
    } finally {
      setDataLoading(false);
    }
  }

  async function handleAddInternship(e) {
    e.preventDefault();
    if (!currentUser?.id) return;
    setDataLoading(true);
    try {
      await api.createMyInternship(newInternship);
      setNewInternship({ internshipName: '', internshipType: 'VIRTUAL' });
      setShowAddInternship(false);
      showNotice('success', 'Internship record added.');
      await loadStudentDashboard();
    } catch (err) {
      showNotice('error', err.message || 'Failed to add internship.');
    } finally {
      setDataLoading(false);
    }
  }

  async function handleDeleteInternship(internshipId) {
    if (!window.confirm('Are you sure you want to delete this internship?')) return;
    setDataLoading(true);
    try {
      await api.deleteMyInternship(internshipId);
      showNotice('success', 'Internship record removed.');
      await loadStudentDashboard();
    } catch (err) {
      showNotice('error', err.message || 'Failed to delete internship.');
    } finally {
      setDataLoading(false);
    }
  }

  async function handleUploadCertificate(internshipId, e) {
    const file = e.target.files?.[0];
    if (!file) return;

    if (file.size > 5 * 1024 * 1024) {
      showNotice('error', 'File size exceeds maximum allowed 5 MB limit.');
      return;
    }

    const validExtensions = ['pdf', 'png', 'jpg', 'jpeg'];
    const ext = file.name.split('.').pop()?.toLowerCase();
    if (!validExtensions.includes(ext)) {
      showNotice('error', 'Allowed formats: PDF, PNG, JPG, JPEG only.');
      return;
    }

    setUploadingCertFor(internshipId);
    try {
      await api.uploadMyCertificate(internshipId, file);
      showNotice('success', 'Certificate uploaded and verified.');
      await loadStudentDashboard();
    } catch (err) {
      showNotice('error', err.message || 'Certificate upload failed.');
    } finally {
      setUploadingCertFor(null);
    }
  }

  async function handleReanalyze() {
    if (!currentUser?.id) return;
    setDataLoading(true);
    try {
      await loadStudentDashboard();
      showNotice('success', 'Dashboard & placement-readiness calculations refreshed!');
    } catch (err) {
      showNotice('error', err.message || 'Analysis failed.');
    } finally {
      setDataLoading(false);
    }
  }

  // === EXTERNAL PROFILES HANDLERS ===
  async function handleAddProfile(e) {
    e.preventDefault();
    if (!currentUser?.id) return;
    setDataLoading(true);
    try {
      if (!newProfileForm.profileUrl.startsWith('https://')) {
        throw new Error('Insecure URL: External profiles must use secure HTTPS protocol.');
      }
      const payload = {
        platform: newProfileForm.platform,
        profileUrl: newProfileForm.profileUrl.trim(),
        selfReportedQuestionCount: newProfileForm.selfReportedQuestionCount !== '' ? Number(newProfileForm.selfReportedQuestionCount) : null
      };
      await api.createExternalProfile(payload);
      setNewProfileForm({ platform: 'LEETCODE', profileUrl: '', selfReportedQuestionCount: '' });
      setShowAddProfile(false);
      showNotice('success', 'External profile linked successfully with anti-fraud verification check.');
      await loadStudentDashboard();
    } catch (err) {
      showNotice('error', err.message || 'Failed to link external profile.');
    } finally {
      setDataLoading(false);
    }
  }

  async function handleVerifyProfile(profileId) {
    setVerifyingProfileId(profileId);
    try {
      const res = await api.verifyExternalProfile(profileId);
      if (res.dataStatus === 'VERIFIED') {
        showNotice('success', `Verification successful! Verified count: ${res.verifiedQuestionCount}. Ownership: ${res.ownershipStatus}.`);
      } else {
        showNotice('info', `Verification completed: Data status is ${res.dataStatus}. Check profile requirements.`);
      }
      await loadStudentDashboard();
    } catch (err) {
      showNotice('error', err.message || 'Verification attempt failed.');
    } finally {
      setVerifyingProfileId(null);
    }
  }

  async function handleDeleteProfile(profileId) {
    if (!window.confirm('Are you sure you want to unlink this external profile?')) return;
    setDataLoading(true);
    try {
      await api.deleteExternalProfile(profileId);
      showNotice('success', 'External profile link removed.');
      await loadStudentDashboard();
    } catch (err) {
      showNotice('error', err.message || 'Failed to delete external profile.');
    } finally {
      setDataLoading(false);
    }
  }

  // === SKILL ASSESSMENT HANDLERS ===
  async function handleStartQuiz(skillId, skillName) {
    setQuizLoading(true);
    try {
      const questions = await api.getAssessmentQuestions(skillId);
      setActiveQuiz({
        skillId,
        skillName,
        questions: questions || [],
        answers: {},
        result: null
      });
    } catch (err) {
      showNotice('error', err.message || 'Failed to load assessment questions.');
    } finally {
      setQuizLoading(false);
    }
  }

  function handleSelectQuizAnswer(qIndex, optionIndex) {
    if (!activeQuiz || activeQuiz.result) return;
    setActiveQuiz({
      ...activeQuiz,
      answers: {
        ...activeQuiz.answers,
        [qIndex]: optionIndex
      }
    });
  }

  async function handleSubmitQuiz() {
    if (!activeQuiz) return;
    const answeredCount = Object.keys(activeQuiz.answers).length;
    if (answeredCount < activeQuiz.questions.length) {
      if (!window.confirm(`You answered ${answeredCount} of ${activeQuiz.questions.length} questions. Submit anyway?`)) {
        return;
      }
    }
    setQuizLoading(true);
    try {
      const result = await api.submitAssessment({
        skillId: activeQuiz.skillId,
        answers: activeQuiz.answers
      });
      setActiveQuiz({
        ...activeQuiz,
        result
      });
      showNotice('success', `Assessment complete! Score: ${result.percentage}%. Level: ${result.verifiedLevel}.`);
      await loadStudentDashboard();
    } catch (err) {
      showNotice('error', err.message || 'Assessment submission failed.');
    } finally {
      setQuizLoading(false);
    }
  }

  const passwordsMatch = regForm.confirmPassword === '' || regForm.password === regForm.confirmPassword;

  return (
    <div className="spars-container">
      {/* Top Navbar */}
      <header className="navbar" role="banner">
        <div className="nav-brand">
          <span className="brand-badge">S</span>
          <div>
            <h1 className="brand-title">SPARS</h1>
            <span className="brand-subtitle">Student Performance Analyzer & Recommendation System</span>
          </div>
        </div>
        <div className="nav-actions">
          {/* Theme switcher pill toggle (Light, Dark, System) */}
          <div className="theme-switcher-nav" role="radiogroup" aria-label="Theme mode selection">
            <button
              type="button"
              className={`theme-pill-btn ${themePreference === 'light' ? 'active' : ''}`}
              onClick={() => handleThemeChange('light')}
              title="Light theme"
              aria-label="Light theme"
              role="radio"
              aria-checked={themePreference === 'light'}
              id="theme-light-btn"
            >
              <span className="theme-btn-icon">☀️</span>
              <span className="theme-btn-label">Light</span>
            </button>
            <button
              type="button"
              className={`theme-pill-btn ${themePreference === 'dark' ? 'active' : ''}`}
              onClick={() => handleThemeChange('dark')}
              title="Dark theme"
              aria-label="Dark theme"
              role="radio"
              aria-checked={themePreference === 'dark'}
              id="theme-dark-btn"
            >
              <span className="theme-btn-icon">🌙</span>
              <span className="theme-btn-label">Dark</span>
            </button>
            <button
              type="button"
              className={`theme-pill-btn ${themePreference === 'system' ? 'active' : ''}`}
              onClick={() => handleThemeChange('system')}
              title="System default theme"
              aria-label="System default theme"
              role="radio"
              aria-checked={themePreference === 'system'}
              id="theme-system-btn"
            >
              <span className="theme-btn-icon">💻</span>
              <span className="theme-btn-label">System</span>
            </button>
          </div>

          {currentUser ? (
            <div className="profile-dropdown-container" ref={profileDropdownRef}>
              <button
                type="button"
                className={`profile-trigger-btn ${profileDropdownOpen ? 'active' : ''}`}
                onClick={() => setProfileDropdownOpen(prev => !prev)}
                id="user-profile-menu-trigger"
                aria-haspopup="true"
                aria-expanded={profileDropdownOpen}
              >
                <div className="profile-avatar-circle">
                  {resolveAvatarUrl(currentUser.avatarUrl) ? (
                    <img src={resolveAvatarUrl(currentUser.avatarUrl)} alt={currentUser.fullName} className="profile-avatar-img" />
                  ) : (
                    currentUser.fullName ? currentUser.fullName.split(' ').map(n => n[0]).slice(0, 2).join('').toUpperCase() : 'U'
                  )}
                </div>
                <div className="profile-trigger-info">
                  <span className="profile-trigger-name" id="user-display">
                    {currentUser.fullName}
                  </span>
                  <span className="profile-trigger-role">
                    {currentUser.role === 'ADMIN' ? '👑 Administrator' : '🎓 Student'}
                  </span>
                </div>
                <span className="profile-chevron-icon">▼</span>
              </button>

              {profileDropdownOpen && (
                <div className="profile-dropdown-menu" id="user-profile-dropdown" role="menu">
                  <div className="dropdown-header-card">
                    <div className="dropdown-header-avatar">
                      {resolveAvatarUrl(currentUser.avatarUrl) ? (
                        <img src={resolveAvatarUrl(currentUser.avatarUrl)} alt={currentUser.fullName} className="profile-avatar-img" />
                      ) : (
                        currentUser.fullName ? currentUser.fullName.split(' ').map(n => n[0]).slice(0, 2).join('').toUpperCase() : 'U'
                      )}
                    </div>
                    <div className="dropdown-header-details">
                      <span className="dropdown-header-name">{currentUser.fullName}</span>
                      <span className="dropdown-header-email">{currentUser.email}</span>
                      <div className="dropdown-pill-row">
                        <span className={`dropdown-pill ${currentUser.role === 'ADMIN' ? 'admin' : 'student'}`}>
                          {currentUser.role}
                        </span>
                        <span className="dropdown-pill local">
                          {currentUser.authProvider || 'Local'}
                        </span>
                      </div>
                    </div>
                  </div>

                  <div className="dropdown-nav-list">
                    {currentUser.role === 'STUDENT' ? (
                      <>
                        <button
                          type="button"
                          className="dropdown-item"
                          onClick={() => { setActiveTab('insights'); setProfileDropdownOpen(false); }}
                        >
                          <span className="dropdown-item-icon">📊</span> Student Dashboard
                        </button>
                        <button
                          type="button"
                          className="dropdown-item"
                          onClick={() => { setActiveTab('academic'); setProfileDropdownOpen(false); }}
                        >
                          <span className="dropdown-item-icon">🎓</span> Academic Performance
                        </button>
                        <button
                          type="button"
                          className="dropdown-item"
                          onClick={() => { setActiveTab('skills'); setProfileDropdownOpen(false); }}
                        >
                          <span className="dropdown-item-icon">⚡</span> Verified Skills & Assessments
                        </button>
                        <button
                          type="button"
                          className="dropdown-item"
                          onClick={() => { setActiveTab('ml-prediction'); setProfileDropdownOpen(false); }}
                        >
                          <span className="dropdown-item-icon">🧠</span> ML Risk Prediction
                        </button>
                        <button
                          type="button"
                          className="dropdown-item"
                          onClick={() => { setActiveTab('projects'); setProfileDropdownOpen(false); }}
                        >
                          <span className="dropdown-item-icon">💼</span> Projects & Internships
                        </button>
                      </>
                    ) : (
                      <>
                        <button
                          type="button"
                          className="dropdown-item"
                          onClick={() => { setAdminTab('students'); setProfileDropdownOpen(false); }}
                        >
                          <span className="dropdown-item-icon">🛡️</span> Student Governance
                        </button>
                        <button
                          type="button"
                          className="dropdown-item"
                          onClick={() => { setAdminTab('audit'); setProfileDropdownOpen(false); }}
                        >
                          <span className="dropdown-item-icon">📜</span> System Audit Logs
                        </button>
                        <button
                          type="button"
                          className="dropdown-item"
                          onClick={() => { setAdminTab('ml-model'); setProfileDropdownOpen(false); }}
                        >
                          <span className="dropdown-item-icon">🧠</span> ML Model Dashboard
                        </button>
                      </>
                    )}
                    <button
                      type="button"
                      className="dropdown-item"
                      onClick={() => { setShowAccountSecurityModal(true); setIsEditingProfile(false); setProfileEditError(''); setProfileDropdownOpen(false); }}
                      id="account-security-dropdown-btn"
                    >
                      <span className="dropdown-item-icon">⚙️</span> Account & Security
                    </button>
                  </div>

                  <div className="dropdown-divider"></div>

                  <div className="dropdown-theme-section">
                    <div className="dropdown-section-title">Theme Mode</div>
                    <div className="dropdown-theme-pills">
                      <button
                        type="button"
                        className={`dropdown-theme-btn ${themePreference === 'light' ? 'active' : ''}`}
                        onClick={() => handleThemeChange('light')}
                        id="dropdown-theme-light"
                      >
                        ☀️ Light
                      </button>
                      <button
                        type="button"
                        className={`dropdown-theme-btn ${themePreference === 'dark' ? 'active' : ''}`}
                        onClick={() => handleThemeChange('dark')}
                        id="dropdown-theme-dark"
                      >
                        🌙 Dark
                      </button>
                      <button
                        type="button"
                        className={`dropdown-theme-btn ${themePreference === 'system' ? 'active' : ''}`}
                        onClick={() => handleThemeChange('system')}
                        id="dropdown-theme-system"
                      >
                        💻 System
                      </button>
                    </div>
                  </div>

                  <div className="dropdown-divider"></div>

                  <button
                    type="button"
                    className="dropdown-logout-item"
                    onClick={handleLogoutRequest}
                    id="logout-btn"
                    role="menuitem"
                  >
                    <span className="dropdown-item-icon">🚪</span> Sign Out
                  </button>
                </div>
              )}
            </div>
          ) : (
            <div className="auth-switch-btns">
              <button
                type="button"
                className={`btn-tab ${authMode === 'login' ? 'active' : ''}`}
                onClick={() => setAuthMode('login')}
              >
                Sign In
              </button>
              <button
                type="button"
                className={`btn-tab ${authMode === 'register' ? 'active' : ''}`}
                onClick={() => setAuthMode('register')}
              >
                Register
              </button>
            </div>
          )}
        </div>
      </header>

      {/* Offline Connectivity Banner */}
      {!isOnline && (
        <aside className="spars-offline-banner" role="alert" id="spars-offline-banner">
          <span aria-hidden="true">⚡</span>
          <span>You are currently offline. Changes cannot be saved until network connection is restored.</span>
        </aside>
      )}

      {/* Stackable Persistent Toast Container */}
      <ToastContainer
        toasts={toasts}
        onDismiss={(id) => setToasts(prev => prev.filter(t => t.id !== id))}
      />

      {/* Global Status Banner */}
      {statusMessage.text && (
        <div className={`status-banner ${statusMessage.type}`} role="status">
          <span>{statusMessage.type === 'error' ? '⚠️' : '✅'}</span>
          <span>{statusMessage.text}</span>
        </div>
      )}

      {/* =========================================================
          VIEW 1: UNAUTHENTICATED LANDING & AUTHENTICATION
          ========================================================= */}
      {!currentUser ? (
        <main className="landing-layout">
          <section className="hero-section">
            <span className="pill-badge">ACADEMIC & SKILLING PLATFORM</span>
            <h2 className="hero-headline">
              Understand your performance.<br />
              <span className="gradient-text">Shape your future career.</span>
            </h2>
            <p className="hero-description">
              Bring your academic metrics, algorithmic problem-solving records, engineering projects,
              and verified internships into a single, comprehensive student dashboard.
            </p>
            <div className="highlights-row">
              <div className="highlight-card">
                <span className="hl-num">01</span>
                <h3>Academic Tracking</h3>
                <p>Track CGPA, semester SGPA, and monitor backlog clearance.</p>
              </div>
              <div className="highlight-card">
                <span className="hl-num">02</span>
                <h3>Skilling & LeetCode</h3>
                <p>Catalog technical stacks, practice milestones, and skill tiers.</p>
              </div>
              <div className="highlight-card">
                <span className="hl-num">03</span>
                <h3>AI Recommendations</h3>
                <p>Actionable, explainable guidance without deceptive promises.</p>
              </div>
            </div>
          </section>

          {/* Auth Card */}
          <section className="auth-card-wrapper">
            <div className="auth-card">
              <div className="auth-card-header">
                <h3>{authMode === 'login' ? 'Sign in to SPARS' : 'Create Student Profile'}</h3>
                <p className="muted">
                  {authMode === 'login'
                    ? 'Access your analytics dashboard and academic records.'
                    : 'Set up your credentials to begin tracking performance.'}
                </p>
              </div>

              {authError && <div className="form-error" role="alert">{authError}</div>}

              {authMode === 'login' ? (
                <form onSubmit={handleLogin} className="auth-form" id="login-form">
                  <div className="form-group">
                    <label htmlFor="login-email">Email Address</label>
                    <input
                      id="login-email"
                      type="email"
                      required
                      className={authFieldErrors.email ? 'input-has-error' : ''}
                      placeholder="student@university.edu or admin@spars.edu"
                      value={loginForm.email}
                      onChange={e => {
                        setLoginForm({ ...loginForm, email: e.target.value });
                        setAuthFieldErrors(prev => ({ ...prev, email: null }));
                      }}
                    />
                    {authFieldErrors.email && (
                      <span className="field-error-text" role="alert">⚠️ {authFieldErrors.email}</span>
                    )}
                  </div>
                  <div className="form-group">
                    <label htmlFor="login-password">Password</label>
                    <input
                      id="login-password"
                      type="password"
                      required
                      className={authFieldErrors.password ? 'input-has-error' : ''}
                      placeholder="••••••••"
                      value={loginForm.password}
                      onChange={e => {
                        setLoginForm({ ...loginForm, password: e.target.value });
                        setAuthFieldErrors(prev => ({ ...prev, password: null }));
                      }}
                    />
                    {authFieldErrors.password && (
                      <span className="field-error-text" role="alert">⚠️ {authFieldErrors.password}</span>
                    )}
                  </div>
                  <button type="submit" className="btn-primary" disabled={authLoading} id="login-submit">
                    {authLoading ? 'Signing In…' : 'Sign In →'}
                  </button>
                  <div className="auth-footer-toggle" id="login-signup-toggle">
                    <span>Don&apos;t have an account? </span>
                    <button
                      type="button"
                      className="auth-link-btn"
                      onClick={() => {
                        setAuthMode('register');
                        setAuthError('');
                        setAuthFieldErrors({});
                      }}
                      id="login-switch-to-signup"
                    >
                      Sign Up
                    </button>
                  </div>
                </form>
              ) : (
                <form onSubmit={handleRegister} className="auth-form" id="register-form">
                  <div className="form-group">
                    <label htmlFor="reg-name">Full Name</label>
                    <input
                      id="reg-name"
                      type="text"
                      required
                      maxLength="100"
                      className={authFieldErrors.fullName ? 'input-has-error' : ''}
                      placeholder="Full Name"
                      value={regForm.fullName}
                      onChange={e => {
                        setRegForm({ ...regForm, fullName: e.target.value });
                        setAuthFieldErrors(prev => ({ ...prev, fullName: null }));
                      }}
                    />
                    {authFieldErrors.fullName && (
                      <span className="field-error-text" role="alert">⚠️ {authFieldErrors.fullName}</span>
                    )}
                  </div>
                  <div className="form-group">
                    <label htmlFor="reg-email">Email Address</label>
                    <input
                      id="reg-email"
                      type="email"
                      required
                      maxLength="190"
                      className={authFieldErrors.email ? 'input-has-error' : ''}
                      placeholder="student@university.edu"
                      value={regForm.email}
                      onChange={e => {
                        setRegForm({ ...regForm, email: e.target.value });
                        setAuthFieldErrors(prev => ({ ...prev, email: null }));
                      }}
                    />
                    {authFieldErrors.email && (
                      <span className="field-error-text" role="alert">⚠️ {authFieldErrors.email}</span>
                    )}
                  </div>
                  <div className="form-group">
                    <label htmlFor="reg-password">Password (min 6 chars)</label>
                    <input
                      id="reg-password"
                      type="password"
                      required
                      minLength="6"
                      maxLength="100"
                      className={authFieldErrors.password ? 'input-has-error' : ''}
                      placeholder="••••••••"
                      value={regForm.password}
                      onChange={e => {
                        setRegForm({ ...regForm, password: e.target.value });
                        setAuthFieldErrors(prev => ({ ...prev, password: null }));
                      }}
                    />
                    {authFieldErrors.password && (
                      <span className="field-error-text" role="alert">⚠️ {authFieldErrors.password}</span>
                    )}
                  </div>
                  <div className="form-group">
                    <label htmlFor="reg-confirm-password">Confirm Password</label>
                    <input
                      id="reg-confirm-password"
                      type="password"
                      required
                      minLength="6"
                      maxLength="100"
                      className={authFieldErrors.confirmPassword ? 'input-has-error' : ''}
                      placeholder="••••••••"
                      value={regForm.confirmPassword}
                      onChange={e => {
                        setRegForm({ ...regForm, confirmPassword: e.target.value });
                        setAuthFieldErrors(prev => ({ ...prev, confirmPassword: null }));
                      }}
                    />
                    {authFieldErrors.confirmPassword && (
                      <span className="field-error-text" role="alert">⚠️ {authFieldErrors.confirmPassword}</span>
                    )}
                    {regForm.confirmPassword && (
                      <span className={`password-match-hint ${passwordsMatch ? 'valid' : 'invalid'}`}>
                        {passwordsMatch ? '✓ Passwords match' : '✗ Passwords do not match'}
                      </span>
                    )}
                  </div>
                  <div className="form-group">
                    <label htmlFor="reg-phone">Phone Number <span className="muted">(Optional)</span></label>
                    <input
                      id="reg-phone"
                      type="tel"
                      maxLength="30"
                      placeholder="+1 (555) 000-0000"
                      value={regForm.phone}
                      onChange={e => setRegForm({ ...regForm, phone: e.target.value })}
                    />
                  </div>
                  <button
                    type="submit"
                    className="btn-primary"
                    disabled={authLoading || !passwordsMatch}
                    id="register-submit"
                  >
                    {authLoading ? 'Registering…' : 'Create Student Account →'}
                  </button>
                  <div className="auth-footer-toggle" id="register-login-toggle">
                    <span>Already have an account? </span>
                    <button
                      type="button"
                      className="auth-link-btn"
                      onClick={() => {
                        setAuthMode('login');
                        setAuthError('');
                      }}
                      id="register-switch-to-login"
                    >
                      Sign In
                    </button>
                  </div>
                </form>
              )}
            </div>
          </section>
        </main>
      ) : currentUser.role === 'ADMIN' ? (
        /* =========================================================
           VIEW 2: DEDICATED ADMIN MANAGEMENT DASHBOARD
           ========================================================= */
        <main className="dashboard-layout">
          <section className="dashboard-header-card">
            <div className="dashboard-user-info">
              <h2>SPARS Administrative Operations & Governance</h2>
              <div className="user-meta-pills">
                <span>🛡️ System Controller: {currentUser.fullName}</span>
                <span>📧 {currentUser.email}</span>
                <span className="admin-badge">AUTHORIZED ROLE: ADMIN</span>
              </div>
            </div>
          </section>

          {/* Admin Interactive KPI Summary Grid */}
          <section className="admin-kpi-grid" aria-label="Administrative Metric Highlights">
            <div
              className={`admin-kpi-card clickable ${adminTab === 'students' && adminFilterStatus === 'ALL' && adminFilterProfile === 'ALL' && adminFilterAssessment === 'ALL' && !adminSearch ? 'active-filter' : ''}`}
              role="button"
              tabIndex={0}
              onClick={handleClickKpiTotal}
              onKeyDown={e => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); handleClickKpiTotal(); } }}
              title="Click to view all registered students in directory"
            >
              <span className="admin-kpi-title">Total Registered Students</span>
              <span className="admin-kpi-value">{adminSummary?.totalStudents ?? 0}</span>
              <span className="admin-kpi-sub">Total student accounts on SPARS</span>
              <span className="kpi-click-hint">View in Directory →</span>
            </div>

            <div
              className={`admin-kpi-card clickable ${adminFilterStatus === 'ACTIVE' ? 'active-filter' : ''}`}
              role="button"
              tabIndex={0}
              onClick={handleClickKpiActive}
              onKeyDown={e => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); handleClickKpiActive(); } }}
              title="Click to filter active accounts in directory"
            >
              <span className="admin-kpi-title">Active Student Accounts</span>
              <span className="admin-kpi-value" style={{ color: '#15803d' }}>
                {adminSummary?.activeStudents ?? 0}
              </span>
              <span className="admin-kpi-sub">Eligible for analysis & placement</span>
              <span className="kpi-click-hint">Filter Active Accounts →</span>
            </div>

            <div
              className={`admin-kpi-card clickable ${adminFilterStatus === 'SUSPENDED' ? 'active-filter' : ''}`}
              role="button"
              tabIndex={0}
              onClick={handleClickKpiSuspended}
              onKeyDown={e => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); handleClickKpiSuspended(); } }}
              title="Click to filter suspended accounts in directory"
            >
              <span className="admin-kpi-title">Suspended Accounts</span>
              <span className="admin-kpi-value" style={{ color: '#b91c1c' }}>
                {adminSummary?.suspendedStudents ?? 0}
              </span>
              <span className="admin-kpi-sub">Restricted access under policy</span>
              <span className="kpi-click-hint">Filter Suspended Accounts →</span>
            </div>

            <div
              className={`admin-kpi-card clickable ${adminFilterProfile === 'COMPLETE' ? 'active-filter' : ''}`}
              role="button"
              tabIndex={0}
              onClick={handleClickKpiComplete}
              onKeyDown={e => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); handleClickKpiComplete(); } }}
              title="Click to filter complete student profiles"
            >
              <span className="admin-kpi-title">Complete Profiles</span>
              <span className="admin-kpi-value" style={{ color: '#16a34a' }}>
                {adminSummary?.completeProfiles ?? 0}
              </span>
              <span className="admin-kpi-sub">
                {adminSummary?.completenessRatePercentage != null ? `${adminSummary.completenessRatePercentage}% core completeness` : 'Academic & skills verified'}
              </span>
              <span className="kpi-click-hint">Filter Complete Profiles →</span>
            </div>

            <div
              className={`admin-kpi-card clickable ${adminFilterProfile === 'INCOMPLETE' ? 'active-filter' : ''}`}
              role="button"
              tabIndex={0}
              onClick={handleClickKpiIncomplete}
              onKeyDown={e => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); handleClickKpiIncomplete(); } }}
              title="Click to filter incomplete student profiles"
            >
              <span className="admin-kpi-title">Incomplete Profiles</span>
              <span className="admin-kpi-value" style={{ color: '#d97706' }}>
                {adminSummary?.incompleteProfiles ?? 0}
              </span>
              <span className="admin-kpi-sub">Missing required student records</span>
              <span className="kpi-click-hint">Filter Incomplete Profiles →</span>
            </div>

            <div
              className={`admin-kpi-card clickable ${adminFilterAssessment === 'ASSESSED' ? 'active-filter' : ''}`}
              role="button"
              tabIndex={0}
              onClick={handleClickKpiAssessed}
              onKeyDown={e => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); handleClickKpiAssessed(); } }}
              title="Click to filter assessed profiles in directory"
            >
              <span className="admin-kpi-title">Assessed Students</span>
              <span className="admin-kpi-value" style={{ color: '#2563eb' }}>
                {adminSummary?.assessedStudents ?? 0}
              </span>
              <span className="admin-kpi-sub">
                Genuinely evaluated profiles
              </span>
              <span className="kpi-click-hint">Filter Assessed Students →</span>
            </div>

            <div
              className={`admin-kpi-card clickable ${adminFilterAssessment === 'NOT_ASSESSED' ? 'active-filter' : ''}`}
              role="button"
              tabIndex={0}
              onClick={handleClickKpiNotAssessed}
              onKeyDown={e => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); handleClickKpiNotAssessed(); } }}
              title="Click to filter unassessed profiles in directory"
            >
              <span className="admin-kpi-title">Not-Assessed Students</span>
              <span className="admin-kpi-value" style={{ color: '#64748b' }}>
                {adminSummary?.notAssessedStudents ?? 0}
              </span>
              <span className="admin-kpi-sub">Pending technical evaluation</span>
              <span className="kpi-click-hint">Filter Not-Assessed Students →</span>
            </div>

            <div
              className={`admin-kpi-card clickable ${adminTab === 'verification' ? 'active-filter' : ''}`}
              role="button"
              tabIndex={0}
              onClick={handleClickKpiVerification}
              onKeyDown={e => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); handleClickKpiVerification(); } }}
              title="Click to inspect verification & anti-fraud discrepancies"
            >
              <span className="admin-kpi-title">Verification Issues</span>
              <span className="admin-kpi-value" style={{ color: '#7c3aed' }}>
                {adminSummary?.verificationIssuesCount ?? 0}
              </span>
              <span className="admin-kpi-sub">Profiles with flagged evidence</span>
              <span className="kpi-click-hint">Inspect Flagged Issues →</span>
            </div>
          </section>

          {/* Admin Navigation Tabs */}
          <nav className="dashboard-tabs" role="tablist">
            <button
              type="button"
              className={`tab-btn ${adminTab === 'students' ? 'active' : ''}`}
              onClick={() => setAdminTab('students')}
              id="tab-admin-students"
            >
              👥 Student Directory ({adminTotalElements || adminStudents.length})
            </button>
            <button
              type="button"
              className={`tab-btn ${adminTab === 'analytics' ? 'active' : ''}`}
              onClick={() => setAdminTab('analytics')}
              id="tab-admin-analytics"
            >
              📊 Analytics & Distributions
            </button>
            <button
              type="button"
              className={`tab-btn ${adminTab === 'dataQuality' ? 'active' : ''}`}
              onClick={() => setAdminTab('dataQuality')}
              id="tab-admin-quality"
            >
              🔍 Data Quality Center ({adminDataQualityReport?.issues?.length || 8})
            </button>
            <button
              type="button"
              className={`tab-btn ${adminTab === 'verification' ? 'active' : ''}`}
              onClick={() => setAdminTab('verification')}
              id="tab-admin-verification"
            >
              ⚠️ Anti-Fraud & Verification Issues ({adminVerificationIssues.length})
            </button>
            <button
              type="button"
              className={`tab-btn ${adminTab === 'audit' ? 'active' : ''}`}
              onClick={() => setAdminTab('audit')}
              id="tab-admin-audit"
            >
              🛡️ Security & Audit Logs ({adminAuditLogs.length})
            </button>
            <button
              type="button"
              className={`tab-btn ${adminTab === 'ml-model' ? 'active' : ''}`}
              onClick={() => setAdminTab('ml-model')}
              id="tab-admin-ml-model"
            >
              🧠 ML Model Dashboard
            </button>
          </nav>

          {/* Admin Tab 1: Student Directory */}
          {adminTab === 'students' && (
            <div className="admin-table-wrapper">
              {/* Active Quality or Domain Filter Banner */}
              {(adminFilterQuality !== 'ALL' || adminFilterDomain !== 'ALL') && (
                <div className="active-quality-filter-banner">
                  <div className="filter-info">
                    <span>🔍 Filtered by:</span>
                    <span className="pill-badge pill-badge-info" style={{ fontSize: '13px', fontWeight: 700 }}>
                      {adminFilterQuality !== 'ALL'
                        ? (adminDataQualityReport?.issues?.find(i => i.directoryFilterParam === adminFilterQuality)?.title || adminFilterQuality)
                        : `Career Domain: ${adminFilterDomain}`}
                    </span>
                    <span style={{ fontSize: '12px', color: 'var(--text-muted)' }}>
                      ({adminTotalElements} {adminTotalElements === 1 ? 'student' : 'students'} matching)
                    </span>
                  </div>
                  <button type="button" className="btn-clear-quality-filter" onClick={handleClearQualityFilter}>
                    ✕ Clear Filter
                  </button>
                </div>
              )}

              {/* Filter & Search Toolbar */}
              <div className="admin-toolbar-row">
                <form onSubmit={handleAdminSearch} className="admin-search-form">
                  <input
                    type="search"
                    className="admin-search-input"
                    placeholder="Search by name, email, or ID…"
                    value={adminSearch}
                    onChange={e => setAdminSearch(e.target.value)}
                  />
                  <button type="submit" className="btn-secondary btn-sm" disabled={dataLoading}>
                    🔍 Search
                  </button>
                </form>

                <div className="admin-filters-group">
                  <select
                    className="admin-select"
                    value={adminFilterStatus}
                    onChange={e => {
                      const newStatus = e.target.value;
                      setAdminFilterStatus(newStatus);
                      setAdminPage(0);
                      loadAdminData(adminSearch, newStatus, adminFilterProfile, adminFilterAssessment, 0, adminPageSize, adminFilterQuality, adminFilterDomain);
                    }}
                    title="Filter by Account Status"
                  >
                    <option value="ALL">Status: All</option>
                    <option value="ACTIVE">Status: Active Only</option>
                    <option value="SUSPENDED">Status: Suspended Only</option>
                  </select>

                  <select
                    className="admin-select"
                    value={adminFilterProfile}
                    onChange={e => {
                      const newProf = e.target.value;
                      setAdminFilterProfile(newProf);
                      setAdminPage(0);
                      loadAdminData(adminSearch, adminFilterStatus, newProf, adminFilterAssessment, 0, adminPageSize, adminFilterQuality, adminFilterDomain);
                    }}
                    title="Filter by Profile Completeness"
                  >
                    <option value="ALL">Profile: All</option>
                    <option value="COMPLETE">Profile: Complete</option>
                    <option value="INCOMPLETE">Profile: Incomplete</option>
                  </select>

                  <select
                    className="admin-select"
                    value={adminFilterAssessment}
                    onChange={e => {
                      const newAss = e.target.value;
                      setAdminFilterAssessment(newAss);
                      setAdminPage(0);
                      loadAdminData(adminSearch, adminFilterStatus, adminFilterProfile, newAss, 0, adminPageSize, adminFilterQuality, adminFilterDomain);
                    }}
                    title="Filter by Assessment Status"
                  >
                    <option value="ALL">Assessment: All</option>
                    <option value="ASSESSED">Assessed Only</option>
                    <option value="NOT_ASSESSED">Not Assessed</option>
                  </select>

                  <select
                    className="admin-select"
                    value={adminFilterQuality}
                    onChange={e => {
                      const newQ = e.target.value;
                      setAdminFilterQuality(newQ);
                      setAdminFilterDomain('ALL');
                      setAdminPage(0);
                      loadAdminData(adminSearch, adminFilterStatus, adminFilterProfile, adminFilterAssessment, 0, adminPageSize, newQ, 'ALL');
                    }}
                    title="Filter by Data Quality Condition"
                  >
                    <option value="ALL">Data Quality: All</option>
                    <option value="MISSING_ACADEMICS">Missing Academic Record</option>
                    <option value="MISSING_SKILLS">Missing Technical Skills</option>
                    <option value="MISSING_PROJECTS">Missing Projects (Optional)</option>
                    <option value="MISSING_INTERNSHIPS">Missing Internships (Optional)</option>
                    <option value="INSUFFICIENT_DATA">Insufficient Assessment Evidence</option>
                    <option value="INVALID_ACADEMICS">Invalid Academic Records</option>
                    <option value="VERIFICATION_DISCREPANCIES">Verification Discrepancies</option>
                    <option value="READINESS_HIGH">High Placement Readiness</option>
                    <option value="READINESS_MODERATE">Moderate Placement Readiness</option>
                    <option value="READINESS_DEVELOPING">Developing Placement Readiness</option>
                  </select>

                  {(adminSearch || adminFilterStatus !== 'ALL' || adminFilterProfile !== 'ALL' || adminFilterAssessment !== 'ALL' || adminFilterQuality !== 'ALL' || adminFilterDomain !== 'ALL') && (
                    <button
                      type="button"
                      className="btn-filter-reset"
                      onClick={handleResetFilters}
                      title="Clear search and reset all filters"
                    >
                      ✕ Reset Filters
                    </button>
                  )}
                </div>
              </div>

              {/* Error State */}
              {adminError && !dataLoading ? (
                <div className="admin-error-state">
                  <div className="empty-state-icon">⚠️</div>
                  <h4>Unable to Retrieve Student Records</h4>
                  <p>{adminError}</p>
                  <div className="empty-actions">
                    <button
                      type="button"
                      className="btn-primary btn-sm"
                      onClick={() => loadAdminData(adminSearch, adminFilterStatus, adminFilterProfile, adminFilterAssessment, adminPage)}
                    >
                      🔄 Retry Request
                    </button>
                  </div>
                </div>
              ) : adminStudents.length === 0 && !dataLoading ? (
                /* Genuine Empty State */
                <div className="admin-empty-state">
                  <div className="empty-state-icon">
                    {adminSearch || adminFilterStatus !== 'ALL' || adminFilterProfile !== 'ALL' || adminFilterAssessment !== 'ALL' ? '🔍' : '👥'}
                  </div>
                  <h4>
                    {adminSearch || adminFilterStatus !== 'ALL' || adminFilterProfile !== 'ALL' || adminFilterAssessment !== 'ALL'
                      ? 'No students found'
                      : 'No students registered yet'}
                  </h4>
                  <p>
                    {adminSearch || adminFilterStatus !== 'ALL' || adminFilterProfile !== 'ALL' || adminFilterAssessment !== 'ALL'
                      ? `No student records matched "${adminSearch || 'applied criteria'}" with status: ${adminFilterStatus}, profile: ${adminFilterProfile}, assessment: ${adminFilterAssessment}.`
                      : 'No student accounts currently exist on the SPARS portal.'}
                  </p>
                  <div className="empty-actions">
                    {adminSearch && (
                      <button type="button" className="btn-secondary btn-sm" onClick={handleClearSearch}>
                        ✕ Clear Search
                      </button>
                    )}
                    {(adminFilterStatus !== 'ALL' || adminFilterProfile !== 'ALL' || adminFilterAssessment !== 'ALL') && (
                      <button type="button" className="btn-secondary btn-sm" onClick={handleResetFilters}>
                        🔄 Reset All Filters
                      </button>
                    )}
                    <button type="button" className="btn-primary btn-sm" onClick={handleBackToAllStudents}>
                      👥 Back to Student Directory
                    </button>
                  </div>
                </div>
              ) : (
                /* Student Table */
                <>
                  <div className="admin-table-scroll">
                    <table className="admin-table">
                    <thead>
                      <tr>
                        <th>ID</th>
                        <th>Student</th>
                        <th>Email Address</th>
                        <th>Mobile</th>
                        <th>Account Status</th>
                        <th>Profile Completeness</th>
                        <th>Actions</th>
                      </tr>
                    </thead>
                    <tbody>
                      {adminStudents.map(student => (
                        <tr key={student.id}>
                          <td><b>#{student.id}</b></td>
                          <td>
                            <div style={{ display: 'flex', alignItems: 'center', gap: '10px' }}>
                              <div
                                style={{
                                  width: '34px',
                                  height: '34px',
                                  borderRadius: '50%',
                                  background: student.avatarUrl ? 'transparent' : 'linear-gradient(135deg, #2563eb, #1d4ed8)',
                                  color: '#ffffff',
                                  display: 'flex',
                                  alignItems: 'center',
                                  justifyContent: 'center',
                                  fontWeight: 800,
                                  fontSize: '12px',
                                  overflow: 'hidden',
                                  flexShrink: 0
                                }}
                              >
                                {student.avatarUrl ? (
                                  <img
                                    src={resolveAvatarUrl(student.avatarUrl)}
                                    alt={student.fullName}
                                    style={{ width: '100%', height: '100%', objectFit: 'cover' }}
                                  />
                                ) : (
                                  student.fullName.charAt(0).toUpperCase()
                                )}
                              </div>
                              <div>
                                <div style={{ fontWeight: 700 }}>{student.fullName}</div>
                                {student.bio && (
                                  <div style={{ fontSize: '11px', color: 'var(--text-muted)', maxWidth: '240px', whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>
                                    {student.bio}
                                  </div>
                                )}
                              </div>
                            </div>
                          </td>
                          <td>{student.email}</td>
                          <td>{student.phone || <span className="muted">Not provided</span>}</td>
                          <td>
                            <span className={`status-badge ${(student.status || 'ACTIVE').toLowerCase()}`}>
                              {student.status || 'ACTIVE'}
                            </span>
                          </td>
                          <td>
                            <span className={`pill-badge ${student.profileCompleted ? 'pill-badge-success' : ''}`} style={{ fontSize: '11px' }}>
                              {student.profileCompleted ? 'Complete (100%)' : 'Incomplete'}
                            </span>
                          </td>
                          <td>
                            <div className="admin-btn-group">
                              <button
                                type="button"
                                className="btn-inspect"
                                onClick={() => handleInspectDossier(student.id)}
                                title="Inspect comprehensive student profile and dossiers"
                              >
                                🔍 View Profile
                              </button>
                              <button
                                type="button"
                                className={`btn-status-toggle ${student.status === 'SUSPENDED' ? 'btn-status-activate' : ''}`}
                                onClick={() => handleToggleStatus(student.id, student.status)}
                                title={student.status === 'SUSPENDED' ? 'Reactivate student account' : 'Suspend student account'}
                              >
                                {student.status === 'SUSPENDED' ? '✓ Activate' : '⛔ Suspend'}
                              </button>
                            </div>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                  </div>

                  {/* Pagination Bar */}
                  <div className="admin-pagination">
                    <span>
                      Showing {adminStudents.length} of {adminTotalElements} students (Page {adminPage + 1} of {adminTotalPages || 1})
                    </span>
                    <div className="pagination-controls">
                      <button
                        type="button"
                        className="btn-page"
                        disabled={adminPage <= 0 || dataLoading}
                        onClick={() => handlePageChange(adminPage - 1)}
                      >
                        ← Previous
                      </button>
                      <button
                        type="button"
                        className="btn-page"
                        disabled={adminPage >= adminTotalPages - 1 || dataLoading}
                        onClick={() => handlePageChange(adminPage + 1)}
                      >
                        Next →
                      </button>
                    </div>
                  </div>
                </>
              )}
            </div>
          )}

          {/* Admin Tab: Analytics & Distributions */}
          {adminTab === 'analytics' && (
            <div className="admin-table-wrapper">
              <div className="admin-table-header">
                <div>
                  <h3>Performance Telemetry & Distribution Analytics</h3>
                  <p className="muted" style={{ fontSize: '13px', margin: '4px 0 0 0' }}>
                    Distributions computed directly from persisted student profiles, genuine evaluation sessions, and AI recommendations.
                  </p>
                </div>
                <button type="button" className="btn-secondary btn-sm" onClick={() => loadAdminData()}>
                  🔄 Refresh Analytics
                </button>
              </div>

              <div className="admin-analytics-grid">
                {/* 1. Readiness Score Distribution */}
                <div className="analytics-card">
                  <div className="analytics-card-header">
                    <div>
                      <h4>🎯 Placement Readiness Distribution</h4>
                      <div className="analytics-card-sub">
                        Scores computed for genuinely assessed students ({adminSummary?.assessedStudents ?? 0} assessed of {adminSummary?.totalStudents ?? 0} total).
                      </div>
                    </div>
                    <span className="analytics-badge-tag">
                      {adminSummary?.assessedStudents ? `${adminSummary.assessedStudents} Evaluated` : 'No Evaluations'}
                    </span>
                  </div>

                  <div className="readiness-dist-list">
                    {(adminDataQualityReport?.readinessScoreDistribution || adminSummary?.readinessScoreDistribution || []).map(band => (
                      <div
                        key={band.bandKey}
                        className="dist-row"
                        role="button"
                        tabIndex={0}
                        onClick={() => band.bandKey === 'UNASSESSED' ? handleClickKpiNotAssessed() : handleClickScoreBand(band.bandKey)}
                        onKeyDown={e => {
                          if (e.key === 'Enter' || e.key === ' ') {
                            e.preventDefault();
                            band.bandKey === 'UNASSESSED' ? handleClickKpiNotAssessed() : handleClickScoreBand(band.bandKey);
                          }
                        }}
                        title={`Click to filter students in ${band.bandLabel} band`}
                      >
                        <div className="dist-row-top">
                          <div className="dist-label-area">
                            <span>{band.bandLabel}</span>
                            <span className="dist-range-hint">({band.rangeDescription})</span>
                          </div>
                          <div className="dist-count-badge">
                            <span>{band.count}</span>
                            <span style={{ fontSize: '11px', color: 'var(--text-muted)', fontWeight: 500, marginLeft: '4px' }}>
                              ({band.percentageOfAssessed}%)
                            </span>
                          </div>
                        </div>
                        <div className="dist-bar-track">
                          <div
                            className={`dist-bar-fill fill-${band.bandKey.toLowerCase()}`}
                            style={{ width: `${Math.min(100, Math.max(band.count > 0 ? 5 : 0, band.percentageOfAssessed))}%` }}
                          />
                        </div>
                      </div>
                    ))}
                  </div>

                  <div style={{ fontSize: '11px', color: 'var(--text-muted)', borderTop: '1px dashed var(--border)', paddingTop: '8px' }}>
                    💡 <i>Click any distribution row to filter matching students in the Student Directory. Zero counts show relevant empty states.</i>
                  </div>
                </div>

                {/* 2. Career Domain Distribution */}
                <div className="analytics-card">
                  <div className="analytics-card-header">
                    <div>
                      <h4>🚀 Career-Domain Pathways Distribution</h4>
                      <div className="analytics-card-sub">
                        Pathways recommended to students based on verified skill sets and academic strengths.
                      </div>
                    </div>
                    <span className="analytics-badge-tag">
                      {(adminDataQualityReport?.careerDomainDistribution || adminSummary?.careerDomainDistribution || []).length} Pathways
                    </span>
                  </div>

                  {(!adminSummary?.careerDomainDistribution || adminSummary.careerDomainDistribution.length === 0) ? (
                    <div className="admin-empty-state" style={{ padding: '24px 16px' }}>
                      <p className="muted" style={{ margin: 0 }}>
                        No career recommendation pathways generated yet. As students take skill assessments, pathways appear here.
                      </p>
                    </div>
                  ) : (
                    <div className="domain-chips-grid">
                      {(adminDataQualityReport?.careerDomainDistribution || adminSummary?.careerDomainDistribution || []).map(domain => (
                        <div
                          key={domain.domainName}
                          className="domain-chip"
                          role="button"
                          tabIndex={0}
                          onClick={() => handleClickCareerDomain(domain.domainName)}
                          onKeyDown={e => {
                            if (e.key === 'Enter' || e.key === ' ') {
                              e.preventDefault();
                              handleClickCareerDomain(domain.domainName);
                            }
                          }}
                          title={`Click to view students recommended for ${domain.domainName}`}
                        >
                          <span className="domain-chip-title">{domain.domainName}</span>
                          <div className="domain-chip-meta">
                            <span>{domain.studentCount} {domain.studentCount === 1 ? 'student' : 'students'}</span>
                            <span style={{ fontWeight: 700 }}>{domain.percentageOfRecommended}%</span>
                          </div>
                          <div className="dist-bar-track" style={{ height: '4px', marginTop: '4px' }}>
                            <div
                              className="dist-bar-fill fill-moderate"
                              style={{ width: `${Math.min(100, Math.max(5, domain.percentageOfRecommended))}%` }}
                            />
                          </div>
                        </div>
                      ))}
                    </div>
                  )}

                  <div style={{ fontSize: '11px', color: 'var(--text-muted)', borderTop: '1px dashed var(--border)', paddingTop: '8px' }}>
                    💡 <i>Click any career domain card to filter students who received that primary recommendation.</i>
                  </div>
                </div>

                {/* 3. Common Missing Data Categories */}
                <div className="analytics-card" style={{ gridColumn: '1 / -1' }}>
                  <div className="analytics-card-header">
                    <div>
                      <h4>📋 Common Missing Data Categories</h4>
                      <div className="analytics-card-sub">
                        Breakdown of data completeness gaps across the entire student population ({adminSummary?.totalStudents ?? 0} registered).
                      </div>
                    </div>
                    <span className="analytics-badge-tag" style={{ color: '#d97706' }}>
                      {adminSummary?.incompleteProfiles ?? 0} Incomplete Overall
                    </span>
                  </div>

                  <div className="missing-cat-list">
                    {(adminDataQualityReport?.missingCategories || adminSummary?.missingDataCategories || []).map(cat => (
                      <div
                        key={cat.categoryKey}
                        className="missing-cat-item"
                        role="button"
                        tabIndex={0}
                        onClick={() => handleClickQualityIssue(cat.directoryFilterParam)}
                        onKeyDown={e => {
                          if (e.key === 'Enter' || e.key === ' ') {
                            e.preventDefault();
                            handleClickQualityIssue(cat.directoryFilterParam);
                          }
                        }}
                        title={`Click to filter students missing ${cat.title}`}
                      >
                        <div className="missing-cat-title-group">
                          <span style={{ fontWeight: 700, fontSize: '13px' }}>{cat.title}</span>
                          <span className={`nature-pill ${cat.isOptionalField ? 'nature-optional' : 'nature-required'}`}>
                            {cat.isOptionalField ? 'Optional Enrichment' : 'Mandatory Core Field'}
                          </span>
                        </div>
                        <div style={{ display: 'flex', alignItems: 'center', gap: '14px' }}>
                          <span style={{ fontSize: '13px', fontWeight: 800, color: cat.isOptionalField ? 'var(--text-muted)' : '#ef4444' }}>
                            {cat.missingCount} {cat.missingCount === 1 ? 'student' : 'students'} ({cat.percentageOfTotal}%)
                          </span>
                          <span style={{ fontSize: '12px', color: 'var(--primary)', fontWeight: 600 }}>
                            Filter Students →
                          </span>
                        </div>
                      </div>
                    ))}
                  </div>

                  <div style={{ fontSize: '11px', color: 'var(--text-muted)', borderTop: '1px dashed var(--border)', paddingTop: '8px' }}>
                    💡 <i>Mandatory fields impact profile completeness. Optional fields (projects, internships) enrich readiness recommendations without blocking profile completion.</i>
                  </div>
                </div>
              </div>
            </div>
          )}

          {/* Admin Tab: Student Data Quality Center */}
          {adminTab === 'dataQuality' && (
            <div className="admin-table-wrapper">
              <div className="admin-table-header">
                <div>
                  <h3>Student Data Quality & Profile Completeness Center</h3>
                  <p className="muted" style={{ fontSize: '13px', margin: '4px 0 0 0' }}>
                    Continuous integrity monitoring, completeness auditing, and anomaly detection across all registered student profiles.
                  </p>
                </div>
                <button type="button" className="btn-secondary btn-sm" onClick={() => loadAdminData()}>
                  🔄 Re-scan Quality Audit
                </button>
              </div>

              {/* Data Quality KPI Summary Cards */}
              <div className="quality-overview-grid" style={{ marginBottom: '20px' }}>
                <div
                  className="quality-kpi-card clickable"
                  role="button"
                  tabIndex={0}
                  onClick={handleClickKpiComplete}
                  onKeyDown={e => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); handleClickKpiComplete(); } }}
                  title="Filter complete profiles in Student Directory"
                >
                  <span className="quality-kpi-title">Core Completeness Rate</span>
                  <div className="quality-kpi-number" style={{ color: '#16a34a' }}>
                    {adminDataQualityReport?.completenessRatePercentage ?? adminSummary?.completenessRatePercentage ?? 0}%
                  </div>
                  <span className="quality-kpi-hint">
                    {adminDataQualityReport?.completeProfiles ?? 2} of {adminDataQualityReport?.totalStudents ?? 8} students 100% complete
                  </span>
                </div>

                <div
                  className="quality-kpi-card clickable"
                  role="button"
                  tabIndex={0}
                  onClick={handleClickKpiIncomplete}
                  onKeyDown={e => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); handleClickKpiIncomplete(); } }}
                  title="Filter incomplete profiles in Student Directory"
                >
                  <span className="quality-kpi-title">Incomplete Profiles</span>
                  <div className="quality-kpi-number" style={{ color: '#d97706' }}>
                    {adminDataQualityReport?.incompleteProfiles ?? adminSummary?.incompleteProfiles ?? 0}
                  </div>
                  <span className="quality-kpi-hint">
                    Missing required contact, academic, or skill records
                  </span>
                </div>

                <div
                  className="quality-kpi-card clickable"
                  role="button"
                  tabIndex={0}
                  onClick={() => handleClickQualityIssue('INVALID_ACADEMICS')}
                  onKeyDown={e => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); handleClickQualityIssue('INVALID_ACADEMICS'); } }}
                  title="Filter invalid academic records in Student Directory"
                >
                  <span className="quality-kpi-title">Academic Value Integrity</span>
                  <div className="quality-kpi-number" style={{ color: (adminDataQualityReport?.invalidAcademicsCount || 0) > 0 ? '#ef4444' : '#16a34a' }}>
                    {adminDataQualityReport?.invalidAcademicsCount ?? 0}
                  </div>
                  <span className="quality-kpi-hint">
                    {(adminDataQualityReport?.invalidAcademicsCount || 0) > 0 ? 'Out-of-range CGPA/SGPA detected' : 'All academic values valid (0.0–10.0)'}
                  </span>
                </div>

                <div
                  className="quality-kpi-card clickable"
                  role="button"
                  tabIndex={0}
                  onClick={() => handleClickQualityIssue('INSUFFICIENT_DATA')}
                  onKeyDown={e => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); handleClickQualityIssue('INSUFFICIENT_DATA'); } }}
                  title="Filter students with insufficient assessment data"
                >
                  <span className="quality-kpi-title">Assessment Eligibility Gaps</span>
                  <div className="quality-kpi-number" style={{ color: '#64748b' }}>
                    {adminDataQualityReport?.insufficientDataCount ?? 0}
                  </div>
                  <span className="quality-kpi-hint">
                    Lacking sufficient data for ML inference
                  </span>
                </div>
              </div>

              {/* Data Quality Definition Notice Banner */}
              <div style={{
                background: 'var(--bg-card-subtle)',
                border: '1px solid var(--border)',
                borderRadius: 'var(--radius-sm)',
                padding: '12px 16px',
                marginBottom: '20px',
                fontSize: '12px',
                lineHeight: '1.5'
              }}>
                <b>📌 SPARS Formal Profile Completeness Formula:</b> A student profile is classified as <b>Complete (100%)</b> if and only if it satisfies 3 mandatory pillars:
                <b> (1) Verified Contact</b> (Full Name, valid Email, and Phone number),
                <b> (2) Valid Academic Record</b> (CGPA 0.0–10.0, SGPA 0.0–10.0, and Attendance 0.0–100.0%), and
                <b> (3) Technical Skills</b> (≥ 1 catalogued technical skill).
                <br />
                <span className="muted" style={{ display: 'inline-block', marginTop: '4px' }}>
                  Engineering Projects and Industry Internships are classified as <i>Optional Experience Enrichments</i>. They elevate placement readiness scores but are never treated as profile-breaking errors.
                </span>
              </div>

              {/* Data Quality Issues Master Table */}
              <div className="admin-table-scroll">
                <table className="quality-issues-table">
                <thead>
                  <tr>
                    <th>Quality Category & Anomaly</th>
                    <th>Requirement Type</th>
                    <th>Severity</th>
                    <th>Affected Students</th>
                    <th>Audit Definition & Root Cause</th>
                    <th>Action</th>
                  </tr>
                </thead>
                <tbody>
                  {(adminDataQualityReport?.issues || []).map(issue => (
                    <tr key={issue.issueKey}>
                      <td>
                        <div style={{ fontWeight: 700, fontSize: '13px', color: 'var(--text-main)' }}>
                          {issue.title}
                        </div>
                        <div style={{ fontSize: '11px', color: 'var(--text-muted)', marginTop: '2px' }}>
                          Category: {issue.category}
                        </div>
                      </td>
                      <td>
                        <span className={`nature-pill ${issue.requirementType === 'MANDATORY_CORE' ? 'nature-required' : issue.requirementType === 'DATA_INTEGRITY' ? 'nature-required' : 'nature-optional'}`}>
                          {issue.requirementType === 'MANDATORY_CORE' ? 'Mandatory Core' : issue.requirementType === 'DATA_INTEGRITY' ? 'Integrity Rule' : 'Optional Field'}
                        </span>
                      </td>
                      <td>
                        <span className={`severity-badge severity-${(issue.severity || 'low').toLowerCase()}`}>
                          {issue.severity}
                        </span>
                      </td>
                      <td>
                        <span style={{ fontSize: '15px', fontWeight: 800, color: issue.affectedStudentsCount > 0 ? 'var(--text-main)' : 'var(--text-muted)' }}>
                          {issue.affectedStudentsCount}
                        </span>
                        <span style={{ fontSize: '11px', color: 'var(--text-muted)', marginLeft: '4px' }}>
                          / {adminDataQualityReport?.totalStudents ?? 8}
                        </span>
                      </td>
                      <td style={{ maxWidth: '340px', fontSize: '12px', color: 'var(--text-muted)' }}>
                        {issue.description}
                      </td>
                      <td>
                        <button
                          type="button"
                          className="btn-secondary btn-sm"
                          onClick={() => handleClickQualityIssue(issue.directoryFilterParam)}
                          title={`Inspect ${issue.affectedStudentsCount} affected student records`}
                        >
                          Inspect Students →
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
              </div>
            </div>
          )}

          {/* Admin Tab 2: Audit Logs */}
          {adminTab === 'audit' && (
            <div className="admin-table-wrapper">
              <div className="admin-table-header">
                <h3>Security & Administration Audit Trail</h3>
                <button type="button" className="btn-secondary btn-sm" onClick={() => loadAdminData()}>
                  🔄 Refresh Trail
                </button>
              </div>

              <div className="admin-table-scroll">
                <table className="admin-table">
                <thead>
                  <tr>
                    <th>Timestamp</th>
                    <th>Action</th>
                    <th>Initiator</th>
                    <th>Target Resource</th>
                    <th>Audit Details</th>
                  </tr>
                </thead>
                <tbody>
                  {adminAuditLogs.length ? (
                    adminAuditLogs.map(log => (
                      <tr key={log.id}>
                        <td style={{ whiteSpace: 'nowrap', color: '#64748b' }}>
                          {log.timestamp ? new Date(log.timestamp).toLocaleString() : '—'}
                        </td>
                        <td>
                          <span className="pill-badge" style={{ fontSize: '11px' }}>{log.action}</span>
                        </td>
                        <td><b>{log.performedBy}</b></td>
                        <td>{log.targetEntity || '—'}</td>
                        <td style={{ color: '#334155' }}>{log.details || '—'}</td>
                      </tr>
                    ))
                  ) : (
                    <tr>
                      <td colSpan="5" style={{ textAlign: 'center', padding: '30px', color: '#64748b' }}>
                        No audit events recorded yet.
                      </td>
                    </tr>
                  )}
                </tbody>
              </table>
              </div>
            </div>
          )}

          {/* Admin Tab 3: Anti-Fraud & Verification Issues */}
          {adminTab === 'verification' && (
            <div className="admin-table-wrapper">
              <div className="admin-table-header">
                <div>
                  <h3>Anti-Fraud & External Profile Verification Issues</h3>
                  <p className="muted" style={{ fontSize: '13px', margin: '4px 0 0 0' }}>
                    Profiles flagged with statistical discrepancies, failed verifications, or unconfirmed ownership claims.
                  </p>
                </div>
                <button type="button" className="btn-secondary btn-sm" onClick={() => loadAdminData()}>
                  🔄 Refresh Issues
                </button>
              </div>

              <div className="admin-table-scroll">
                <table className="admin-table">
                <thead>
                  <tr>
                    <th>Student ID</th>
                    <th>Platform & Target URL</th>
                    <th>Ownership Status</th>
                    <th>Data Status</th>
                    <th>Claimed vs Verified</th>
                    <th>Discrepancy / Risk</th>
                    <th>Last Verified</th>
                  </tr>
                </thead>
                <tbody>
                  {adminVerificationIssues.length ? (
                    adminVerificationIssues.map(issue => (
                      <tr key={issue.id}>
                        <td>
                          <b>#{issue.studentId || '—'}</b>
                        </td>
                        <td>
                          <b>{issue.platform}</b>: <code>{issue.platformUsername || '—'}</code>
                          <br />
                          <a href={issue.profileUrl} target="_blank" rel="noopener noreferrer" className="link-ext" style={{ fontSize: '12px' }}>
                            {issue.profileUrl} ↗
                          </a>
                        </td>
                        <td>
                          <span className={`badge-evidence ${issue.ownershipStatus === 'VERIFIED' ? 'badge-verified' : 'badge-unverified'}`}>
                            {issue.ownershipStatus}
                          </span>
                        </td>
                        <td>
                          <span className={`badge-evidence ${issue.dataStatus === 'VERIFIED' ? 'badge-verified' : issue.dataStatus === 'ERROR' ? 'badge-discrepancy' : 'badge-unverified'}`}>
                            {issue.dataStatus}
                          </span>
                        </td>
                        <td>
                          <span>Claimed: <b>{issue.selfReportedQuestionCount ?? '—'}</b></span>
                          <br />
                          <span>Verified: <b>{issue.verifiedQuestionCount ?? '0'}</b></span>
                        </td>
                        <td>
                          {issue.hasDiscrepancy ? (
                            <span className="badge-evidence badge-discrepancy" title={issue.discrepancyMessage}>
                              ⚠️ {issue.discrepancyMessage || 'Discrepancy'}
                            </span>
                          ) : (
                            <span style={{ color: '#64748b', fontSize: '12px' }}>Standard</span>
                          )}
                        </td>
                        <td style={{ fontSize: '12px', color: '#64748b' }}>
                          {issue.lastVerifiedAt ? new Date(issue.lastVerifiedAt).toLocaleString() : 'Never'}
                        </td>
                      </tr>
                    ))
                  ) : (
                    <tr>
                      <td colSpan="7" style={{ textAlign: 'center', padding: '30px', color: '#15803d' }}>
                        ✅ No unresolved verification or anti-fraud issues detected.
                      </td>
                    </tr>
                  )}
                </tbody>
              </table>
              </div>
            </div>
          )}

          {/* Complete Student Profile Dossier Modal */}
          {inspectingDossier && (
            <div className="modal-overlay" onClick={handleCloseDossier}>
              <div
                className="modal-content"
                style={{ maxWidth: '920px' }}
                onClick={e => e.stopPropagation()}
              >
                {/* Dossier Header with Back Action */}
                <div className="modal-header" style={{ flexDirection: 'column', alignItems: 'stretch', gap: '14px' }}>
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                    <button
                      type="button"
                      className="btn-back-dossier"
                      onClick={handleCloseDossier}
                      title="Return to Student Directory (Preserves search & filters)"
                    >
                      ← Back to Student Directory
                    </button>
                    <button
                      type="button"
                      className="modal-close-btn"
                      onClick={handleCloseDossier}
                      title="Close Dossier"
                    >
                      ✕
                    </button>
                  </div>

                  <div style={{ display: 'flex', alignItems: 'center', gap: '16px', flexWrap: 'wrap' }}>
                    <div
                      style={{
                        width: '54px',
                        height: '54px',
                        borderRadius: '50%',
                        background: inspectingDossier.student?.avatarUrl ? 'transparent' : 'linear-gradient(135deg, #2563eb, #1d4ed8)',
                        color: '#ffffff',
                        display: 'flex',
                        alignItems: 'center',
                        justifyContent: 'center',
                        fontWeight: 800,
                        fontSize: '20px',
                        overflow: 'hidden',
                        flexShrink: 0
                      }}
                    >
                      {inspectingDossier.student?.avatarUrl ? (
                        <img
                          src={resolveAvatarUrl(inspectingDossier.student.avatarUrl)}
                          alt={inspectingDossier.student.fullName}
                          style={{ width: '100%', height: '100%', objectFit: 'cover' }}
                        />
                      ) : (
                        inspectingDossier.student?.fullName?.charAt(0).toUpperCase() || 'S'
                      )}
                    </div>
                    <div style={{ flex: '1 1 0%', minWidth: 0 }}>
                      <h3 style={{ margin: 0, fontSize: '20px', wordBreak: 'break-word' }}>
                        {inspectingDossier.student?.fullName}
                        <span style={{ fontSize: '14px', color: 'var(--text-muted)', fontWeight: 500, marginLeft: '8px', display: 'inline-block' }}>
                          (ID #{inspectingDossier.student?.id})
                        </span>
                      </h3>
                      <div style={{ display: 'flex', gap: '12px', alignItems: 'center', flexWrap: 'wrap', marginTop: '4px' }}>
                        <span style={{ fontSize: '13px', color: 'var(--text-muted)', wordBreak: 'break-word' }}>
                          📧 {inspectingDossier.student?.email}
                        </span>
                        {inspectingDossier.student?.phone && (
                          <span style={{ fontSize: '13px', color: 'var(--text-muted)', wordBreak: 'break-word' }}>
                            📞 {inspectingDossier.student.phone}
                          </span>
                        )}
                        <span className={`status-badge ${(inspectingDossier.student?.status || 'ACTIVE').toLowerCase()}`}>
                          {inspectingDossier.student?.status || 'ACTIVE'}
                        </span>
                      </div>
                    </div>
                  </div>

                  {/* Dossier Tabs Navigation */}
                  <nav className="dossier-tabs-bar" role="tablist">
                    <button
                      type="button"
                      className={`dossier-tab-btn ${adminDossierTab === 'personal' ? 'active' : ''}`}
                      onClick={() => setAdminDossierTab('personal')}
                    >
                      👤 Personal Info
                    </button>
                    <button
                      type="button"
                      className={`dossier-tab-btn ${adminDossierTab === 'academic' ? 'active' : ''}`}
                      onClick={() => setAdminDossierTab('academic')}
                    >
                      🎓 Academic
                    </button>
                    <button
                      type="button"
                      className={`dossier-tab-btn ${adminDossierTab === 'skills' ? 'active' : ''}`}
                      onClick={() => setAdminDossierTab('skills')}
                    >
                      💻 Technical Skills
                    </button>
                    <button
                      type="button"
                      className={`dossier-tab-btn ${adminDossierTab === 'coding' ? 'active' : ''}`}
                      onClick={() => setAdminDossierTab('coding')}
                    >
                      🌐 Coding Profile
                    </button>
                    <button
                      type="button"
                      className={`dossier-tab-btn ${adminDossierTab === 'projects' ? 'active' : ''}`}
                      onClick={() => setAdminDossierTab('projects')}
                    >
                      🚀 Projects ({inspectingDossier.projects?.length || 0})
                    </button>
                    <button
                      type="button"
                      className={`dossier-tab-btn ${adminDossierTab === 'internships' ? 'active' : ''}`}
                      onClick={() => setAdminDossierTab('internships')}
                    >
                      💼 Internships ({inspectingDossier.internships?.length || 0})
                    </button>
                    <button
                      type="button"
                      className={`dossier-tab-btn ${adminDossierTab === 'readiness' ? 'active' : ''}`}
                      onClick={() => setAdminDossierTab('readiness')}
                    >
                      📊 Assessment & Readiness
                    </button>
                  </nav>
                </div>

                <div className="modal-body">
                  {/* TAB 1: Personal Information */}
                  {adminDossierTab === 'personal' && (
                    <div className="dossier-section">
                      <div className="dossier-info-grid">
                        <div className="dossier-info-item">
                          <span className="dossier-info-label">Student ID</span>
                          <span className="dossier-info-val">#{inspectingDossier.student?.id}</span>
                        </div>
                        <div className="dossier-info-item">
                          <span className="dossier-info-label">Full Name</span>
                          <span className="dossier-info-val">{inspectingDossier.student?.fullName}</span>
                        </div>
                        <div className="dossier-info-item">
                          <span className="dossier-info-label">Email Address</span>
                          <span className="dossier-info-val">{inspectingDossier.student?.email}</span>
                        </div>
                        <div className="dossier-info-item">
                          <span className="dossier-info-label">Mobile Number</span>
                          <span className="dossier-info-val">{inspectingDossier.student?.phone || 'Not provided'}</span>
                        </div>
                        <div className="dossier-info-item">
                          <span className="dossier-info-label">Account Status</span>
                          <span className="dossier-info-val">{inspectingDossier.student?.status || 'ACTIVE'}</span>
                        </div>
                        <div className="dossier-info-item">
                          <span className="dossier-info-label">Profile Completeness</span>
                          <span className="dossier-info-val">
                            {inspectingDossier.student?.profileCompleted ? 'Complete (100%)' : 'Incomplete'}
                          </span>
                        </div>
                        <div className="dossier-info-item">
                          <span className="dossier-info-label">Registration Date</span>
                          <span className="dossier-info-val">
                            {inspectingDossier.student?.createdAt ? new Date(inspectingDossier.student.createdAt).toLocaleString() : '—'}
                          </span>
                        </div>
                        <div className="dossier-info-item">
                          <span className="dossier-info-label">Last Updated</span>
                          <span className="dossier-info-val">
                            {inspectingDossier.student?.updatedAt ? new Date(inspectingDossier.student.updatedAt).toLocaleString() : '—'}
                          </span>
                        </div>
                      </div>

                      <div className="dossier-info-item" style={{ marginTop: '12px' }}>
                        <span className="dossier-info-label">Bio / Professional Summary</span>
                        <span className="dossier-info-val" style={{ fontWeight: 400, marginTop: '4px', lineHeight: 1.5 }}>
                          {inspectingDossier.student?.bio || <span className="muted">No biography provided by student.</span>}
                        </span>
                      </div>
                    </div>
                  )}

                  {/* TAB 2: Academic Records */}
                  {adminDossierTab === 'academic' && (
                    <div className="dossier-section">
                      {inspectingDossier.academicRecord ? (
                        <>
                          <div className="dossier-info-grid">
                            <div className="dossier-info-item">
                              <span className="dossier-info-label">Class 12 Completed</span>
                              <span className="dossier-info-val">
                                {inspectingDossier.academicRecord.class12Completed ? 'Yes' : 'No'}
                              </span>
                            </div>
                            {inspectingDossier.academicRecord.class12Completed && (
                              <div className="dossier-info-item">
                                <span className="dossier-info-label">Class 12 Percentage</span>
                                <span className="dossier-info-val">
                                  {inspectingDossier.academicRecord.class12Percentage != null
                                    ? `${inspectingDossier.academicRecord.class12Percentage}%`
                                    : 'Not provided'}
                                </span>
                              </div>
                            )}
                            <div className="dossier-info-item">
                              <span className="dossier-info-label">Class 12 Stream</span>
                              <span className="dossier-info-val">
                                {inspectingDossier.academicRecord.class12Stream || 'Not provided'}
                              </span>
                            </div>
                            <div className="dossier-info-item">
                              <span className="dossier-info-label">Diploma Completed</span>
                              <span className="dossier-info-val">
                                {inspectingDossier.academicRecord.diplomaCompleted ? 'Yes' : 'No'}
                              </span>
                            </div>
                            {inspectingDossier.academicRecord.diplomaCompleted && (
                              <div className="dossier-info-item">
                                <span className="dossier-info-label">Diploma Background</span>
                                <span className="dossier-info-val">
                                  {inspectingDossier.academicRecord.diplomaCourse || inspectingDossier.academicRecord.diplomaBranch || 'Completed'}
                                </span>
                              </div>
                            )}
                            <div className="dossier-info-item">
                              <span className="dossier-info-label">Last Semester SGPA</span>
                              <span className="dossier-info-val">
                                {inspectingDossier.academicRecord.lastSemesterSgpa != null
                                  ? `${Number(inspectingDossier.academicRecord.lastSemesterSgpa).toFixed(2)} / 10.0`
                                  : 'Not provided'}
                              </span>
                            </div>
                            <div className="dossier-info-item">
                              <span className="dossier-info-label">Last Academic Year CGPA</span>
                              <span className="dossier-info-val">
                                {inspectingDossier.academicRecord.lastAcademicYearCgpa != null
                                  ? `${Number(inspectingDossier.academicRecord.lastAcademicYearCgpa).toFixed(2)} / 10.0`
                                  : 'Not provided'}
                              </span>
                            </div>
                            <div className="dossier-info-item">
                              <span className="dossier-info-label">Active Backlogs</span>
                              <span className="dossier-info-val" style={{ color: (inspectingDossier.academicRecord.activeBacklogs || 0) > 0 ? '#b91c1c' : '#15803d' }}>
                                {inspectingDossier.academicRecord.activeBacklogs ?? 0}
                              </span>
                            </div>
                            <div className="dossier-info-item">
                              <span className="dossier-info-label">Attendance Percentage</span>
                              <span className="dossier-info-val">
                                {inspectingDossier.academicRecord.attendancePercentage != null
                                  ? `${Number(inspectingDossier.academicRecord.attendancePercentage).toFixed(1)}%`
                                  : '85.0% (Default)'}
                              </span>
                            </div>
                            <div className="dossier-info-item">
                              <span className="dossier-info-label">College Email</span>
                              <span className="dossier-info-val">
                                {inspectingDossier.academicRecord.collegeEmail || 'Not provided'}
                              </span>
                            </div>
                          </div>
                        </>
                      ) : (
                        <div className="dossier-empty-card">
                          <b>No academic records submitted</b>
                          <span>The student has not submitted Class 12, diploma, SGPA, CGPA, or backlog information yet.</span>
                        </div>
                      )}
                    </div>
                  )}

                  {/* TAB 3: Technical Skills */}
                  {adminDossierTab === 'skills' && (
                    <div className="dossier-section admin-table-scroll">
                      {inspectingDossier.skillsList && inspectingDossier.skillsList.length > 0 ? (
                        <table className="admin-table">
                          <thead>
                            <tr>
                              <th>Skill Name</th>
                              <th>Category</th>
                              <th>Proficiency Level</th>
                              <th>Assessment Status</th>
                              <th>Verified Score</th>
                            </tr>
                          </thead>
                          <tbody>
                            {inspectingDossier.skillsList.map(skill => (
                              <tr key={skill.id || skill.skillId}>
                                <td><b>{skill.skillName}</b></td>
                                <td>{skill.categoryName || 'General'}</td>
                                <td>
                                  <span className="pill-badge" style={{ fontSize: '11px' }}>
                                    {skill.selfReportedLevel || 'BEGINNER'}
                                  </span>
                                </td>
                                <td>
                                  <span className={`badge-evidence ${skill.assessmentStatus === 'ASSESSED' ? 'badge-assessed' : skill.assessmentStatus === 'VERIFIED' ? 'badge-verified' : 'badge-self-reported'}`}>
                                    {skill.assessmentStatus || 'SELF_REPORTED'}
                                  </span>
                                </td>
                                <td>
                                  {skill.assessmentScore != null ? `${Number(skill.assessmentScore).toFixed(1)}%` : '—'}
                                </td>
                              </tr>
                            ))}
                          </tbody>
                        </table>
                      ) : (
                        <div className="dossier-empty-card">
                          <b>No technical skills recorded</b>
                          <span>The student has not linked any verified technical skills or assessment items yet.</span>
                        </div>
                      )}
                    </div>
                  )}

                  {/* TAB 4: Coding Profile */}
                  {adminDossierTab === 'coding' && (
                    <div className="dossier-section">
                      {inspectingDossier.skillProfile?.leetCodeProfileAvailable || (inspectingDossier.externalProfiles && inspectingDossier.externalProfiles.length > 0) ? (
                        <div className="dossier-info-grid">
                          <div className="dossier-info-item">
                            <span className="dossier-info-label">LeetCode Profile Available</span>
                            <span className="dossier-info-val">Yes</span>
                          </div>
                          <div className="dossier-info-item">
                            <span className="dossier-info-label">LeetCode Profile URL</span>
                            <span className="dossier-info-val">
                              {inspectingDossier.skillProfile?.leetCodeProfileUrl ? (
                                <a
                                  href={inspectingDossier.skillProfile.leetCodeProfileUrl}
                                  target="_blank"
                                  rel="noopener noreferrer"
                                  className="link-ext"
                                >
                                  {inspectingDossier.skillProfile.leetCodeProfileUrl} ↗
                                </a>
                              ) : 'Not provided'}
                            </span>
                          </div>
                          <div className="dossier-info-item">
                            <span className="dossier-info-label">Questions Solved (Self-Reported)</span>
                            <span className="dossier-info-val">
                              {inspectingDossier.skillProfile?.leetCodeQuestionsSolved ?? '—'}
                            </span>
                          </div>
                          <div className="dossier-info-item">
                            <span className="dossier-info-label">Verified External Questions</span>
                            <span className="dossier-info-val">
                              {inspectingDossier.metrics?.leetcodeSolved ?? '—'}
                            </span>
                          </div>
                        </div>
                      ) : (
                        <div className="dossier-empty-card">
                          <b>No coding profiles linked</b>
                          <span>The student has not connected an external LeetCode profile or competitive programming handle yet.</span>
                        </div>
                      )}
                    </div>
                  )}

                  {/* TAB 5: Projects Portfolio */}
                  {adminDossierTab === 'projects' && (
                    <div className="dossier-section">
                      {inspectingDossier.projects && inspectingDossier.projects.length > 0 ? (
                        <div style={{ display: 'flex', flexDirection: 'column', gap: '12px' }}>
                          {inspectingDossier.projects.map(proj => (
                            <div key={proj.id} className="dossier-info-item" style={{ padding: '16px' }}>
                              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', flexWrap: 'wrap', gap: '8px' }}>
                                <h4 style={{ margin: 0, fontSize: '16px', color: 'var(--text-main)' }}>{proj.projectName}</h4>
                                {proj.projectUrl && (
                                  <a href={proj.projectUrl} target="_blank" rel="noopener noreferrer" className="link-ext" style={{ fontSize: '13px' }}>
                                    🔗 View Repository / Demo ↗
                                  </a>
                                )}
                              </div>
                              <p style={{ margin: '6px 0', fontSize: '13px', color: 'var(--text-muted)' }}>
                                {proj.description || 'No description provided.'}
                              </p>
                              <div style={{ display: 'flex', gap: '6px', flexWrap: 'wrap', marginTop: '6px' }}>
                                {proj.technologiesUsed?.split(',').map((tech, i) => (
                                  <span key={i} className="tech-badge" style={{ fontSize: '11px' }}>
                                    {tech.trim()}
                                  </span>
                                ))}
                              </div>
                            </div>
                          ))}
                        </div>
                      ) : (
                        <div className="dossier-empty-card">
                          <b>No engineering projects submitted</b>
                          <span>The student has not added any portfolio builds, software systems, or code repositories yet.</span>
                        </div>
                      )}
                    </div>
                  )}

                  {/* TAB 6: Internships */}
                  {adminDossierTab === 'internships' && (
                    <div className="dossier-section">
                      {inspectingDossier.internships && inspectingDossier.internships.length > 0 ? (
                        <div style={{ display: 'flex', flexDirection: 'column', gap: '12px' }}>
                          {inspectingDossier.internships.map(internship => (
                            <div key={internship.id} className="dossier-info-item" style={{ padding: '16px' }}>
                              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '8px' }}>
                                <h4 style={{ margin: 0, fontSize: '16px', color: 'var(--text-main)' }}>
                                  {internship.internshipName}
                                </h4>
                                <span className="pill-badge" style={{ fontSize: '11px' }}>
                                  Type: {internship.internshipType || 'Virtual'}
                                </span>
                              </div>
                              <div style={{ display: 'flex', alignItems: 'center', gap: '12px', marginTop: '8px', fontSize: '13px' }}>
                                <span>
                                  Certificate: {internship.hasCertificate ? '✅ Uploaded & Verified' : '❌ Not Uploaded'}
                                </span>
                              </div>
                            </div>
                          ))}
                        </div>
                      ) : (
                        <div className="dossier-empty-card">
                          <b>No internships or practical credentials recorded</b>
                          <span>The student has not submitted any industrial internships, virtual externships, or completion certificates yet.</span>
                        </div>
                      )}
                    </div>
                  )}

                  {/* TAB 7: Assessment & Recommendations */}
                  {adminDossierTab === 'readiness' && (
                    <div className="dossier-section">
                      <div className="metrics-grid">
                        <div className="metric-card">
                          <span className="metric-label">Placement Readiness Score</span>
                          <span className="metric-value">
                            {inspectingDossier.readinessDetails?.readinessScore != null
                              ? Number(inspectingDossier.readinessDetails.readinessScore).toFixed(1)
                              : inspectingDossier.analysis?.performanceIndex != null
                                ? Number(inspectingDossier.analysis.performanceIndex).toFixed(1)
                                : '0.0'}
                            <span style={{ fontSize: '14px', color: 'var(--text-muted)' }}> / 100</span>
                          </span>
                          <span className="metric-hint">
                            {inspectingDossier.readinessDetails?.readinessBand || inspectingDossier.analysis?.riskLevel || 'EVALUATING'}
                          </span>
                        </div>
                        <div className="metric-card">
                          <span className="metric-label">Data Evidence Coverage</span>
                          <span className="metric-value">
                            {inspectingDossier.readinessDetails?.dataCoverage != null
                              ? `${Number(inspectingDossier.readinessDetails.dataCoverage).toFixed(0)}%`
                              : inspectingDossier.student?.profileCompleted ? '100%' : '25%'}
                          </span>
                          <span className="metric-hint">Profile completeness</span>
                        </div>
                      </div>

                      <div className="outcome-banner" style={{ marginTop: '16px' }}>
                        <b>Multi-Factor Readiness Evaluation: </b>
                        <span>{inspectingDossier.analysis?.predictedOutcome || 'Profile active'}</span>
                        <div style={{ marginTop: '4px', fontSize: '12px', color: 'var(--text-muted)' }}>
                          Note: Transparent multi-factor readiness indicator computed strictly from verified evidence. Not a guaranteed placement probability.
                        </div>
                      </div>

                      {inspectingDossier.careerMatches && inspectingDossier.careerMatches.length > 0 && (
                        <div style={{ marginTop: '16px' }}>
                          <h4 style={{ margin: '0 0 8px 0', fontSize: '15px' }}>Matched Career Domains</h4>
                          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(240px, 1fr))', gap: '10px' }}>
                            {inspectingDossier.careerMatches.map((m, idx) => (
                              <div key={idx} className="dossier-info-item">
                                <span style={{ fontWeight: 700 }}>{m.domainName}</span>
                                <span style={{ fontSize: '12px', color: '#2563eb' }}>Match: {m.matchPercentage}%</span>
                                {m.missingSkills && m.missingSkills.length > 0 && (
                                  <div style={{ fontSize: '11px', color: '#dc2626', marginTop: '4px' }}>
                                    Missing: {m.missingSkills.join(', ')}
                                  </div>
                                )}
                              </div>
                            ))}
                          </div>
                        </div>
                      )}

                      {inspectingDossier.actionableRoadmap && inspectingDossier.actionableRoadmap.length > 0 && (
                        <div style={{ marginTop: '16px' }}>
                          <h4 style={{ margin: '0 0 8px 0', fontSize: '15px' }}>Actionable Improvement Roadmap</h4>
                          <ul className="rec-list">
                            {inspectingDossier.actionableRoadmap.map((item, idx) => (
                              <li key={idx} className="rec-item">
                                <span className="rec-bullet">→</span>
                                <div>
                                  <b>{item.title}</b>: {item.reason}
                                </div>
                              </li>
                            ))}
                          </ul>
                        </div>
                      )}
                    </div>
                  )}
                </div>
              </div>
            </div>
          )}
          {adminTab === 'ml-model' && <MlPredictionDashboard isAdmin />}
        </main>
      ) : studentError && !dashboard && !dataLoading ? (
        <main className="dashboard-layout error-state-layout">
          <div className="admin-error-state" style={{ textAlign: 'center' }}>
            <div className="empty-state-icon">⚠️</div>
            <h4>Unable to Load Student Dashboard</h4>
            <p>{studentError}</p>
            <div className="empty-actions" style={{ justifyContent: 'center' }}>
              <button
                type="button"
                className="btn-primary btn-sm"
                onClick={loadStudentDashboard}
              >
                🔄 Retry Connection
              </button>
            </div>
          </div>
        </main>
      ) : (
        /* =========================================================
           VIEW 3: STUDENT SELF-SERVICE DASHBOARD
           ========================================================= */
        <main className="dashboard-layout">
          {/* Dashboard Summary Header */}
          <section className="dashboard-header-card">
            <div className="dashboard-user-info">
              <h2>{dashboard?.student?.fullName || currentUser.fullName}</h2>
              <div className="user-meta-pills">
                <span>📧 {dashboard?.student?.email || currentUser.email}</span>
                {dashboard?.metrics?.collegeEmail && (
                  <span>🏫 College: {dashboard.metrics.collegeEmail}</span>
                )}
                {dashboard?.metrics?.isLateralStudent && (
                  <span className="lateral-pill">🎓 Lateral Entry ({dashboard?.metrics?.diplomaBranch || 'Diploma'})</span>
                )}
                {dashboard?.student?.phone && <span>📞 {dashboard.student.phone}</span>}
                <span className="student-id-badge">Student ID: #{currentUser.id}</span>
              </div>
            </div>
            <div className="reanalyze-cta">
              <button
                type="button"
                className="btn-accent"
                onClick={handleReanalyze}
                disabled={dataLoading}
                id="reanalyze-btn"
              >
                {dataLoading ? 'Analyzing…' : '⚡ Re-Analyze Performance'}
              </button>
            </div>
          </section>

          {/* Metric KPI Summary Cards with Interactive Navigation */}
          <section className="metrics-grid" aria-label="Key Performance Indicators">
            <div
              className="metric-card clickable-shortcut"
              role="button"
              tabIndex={0}
              onClick={() => setActiveTab('academic')}
              onKeyDown={e => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); setActiveTab('academic'); } }}
              title="Click to view Academic Records"
            >
              <span className="metric-label">Cumulative CGPA</span>
              <div className="metric-value-row">
                <span className="metric-value">{dashboard?.metrics?.cgpa?.toFixed(2) ?? '0.00'}</span>
                <span className="metric-max">/ 10.0</span>
              </div>
              <span className="metric-hint">Academic standing</span>
              <span className="clickable-shortcut-hint">View Academic →</span>
            </div>

            <div
              className="metric-card clickable-shortcut"
              role="button"
              tabIndex={0}
              onClick={() => setActiveTab('academic')}
              onKeyDown={e => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); setActiveTab('academic'); } }}
              title="Click to view Academic Records"
            >
              <span className="metric-label">Last Semester SGPA</span>
              <div className="metric-value-row">
                <span className="metric-value">{dashboard?.metrics?.sgpa?.toFixed(2) ?? '0.00'}</span>
                <span className="metric-max">/ 10.0</span>
              </div>
              <span className="metric-hint">Recent semester velocity</span>
              <span className="clickable-shortcut-hint">View Academic →</span>
            </div>

            <div
              className={`metric-card clickable-shortcut ${(dashboard?.metrics?.attendancePercentage || 85) < 75 ? 'metric-card-alert' : ''}`}
              role="button"
              tabIndex={0}
              onClick={() => setActiveTab('academic')}
              onKeyDown={e => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); setActiveTab('academic'); } }}
              title="Click to view Academic Records"
            >
              <span className="metric-label">Attendance %</span>
              <div className="metric-value-row">
                <span className="metric-value">
                  {dashboard?.metrics?.attendancePercentage != null ? Number(dashboard.metrics.attendancePercentage).toFixed(1) : '85.0'}%
                </span>
              </div>
              <span className="metric-hint">
                {(dashboard?.metrics?.attendancePercentage || 85) >= 75 ? 'Satisfactory (≥ 75%) ✨' : 'Debarment Risk (< 75%) ⚠️'}
              </span>
              <span className="clickable-shortcut-hint">View Academic →</span>
            </div>

            <div
              className={`metric-card clickable-shortcut ${(dashboard?.metrics?.activeBacklogs || 0) > 0 ? 'metric-card-alert' : ''}`}
              role="button"
              tabIndex={0}
              onClick={() => setActiveTab('academic')}
              onKeyDown={e => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); setActiveTab('academic'); } }}
              title="Click to view Academic Records"
            >
              <span className="metric-label">Active Backlogs</span>
              <div className="metric-value-row">
                <span className="metric-value">{dashboard?.metrics?.activeBacklogs ?? 0}</span>
              </div>
              <span className="metric-hint">
                {(dashboard?.metrics?.activeBacklogs || 0) === 0 ? 'Clear record ✨' : 'Requires remediation ⚠️'}
              </span>
              <span className="clickable-shortcut-hint">View Academic →</span>
            </div>

            <div
              className="metric-card clickable-shortcut"
              role="button"
              tabIndex={0}
              onClick={() => setActiveTab('skills')}
              onKeyDown={e => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); setActiveTab('skills'); } }}
              title="Click to view Skilling & Coding"
            >
              <span className="metric-label">LeetCode Solved</span>
              <div className="metric-value-row">
                <span className="metric-value">{dashboard?.metrics?.leetcodeSolved ?? 0}</span>
                <span className="level-badge">{dashboard?.metrics?.skillLevel || 'BEGINNER'}</span>
              </div>
              <span className="metric-hint">Problem-solving volume</span>
              <span className="clickable-shortcut-hint">View Coding →</span>
            </div>

            <div
              className="metric-card clickable-shortcut"
              role="button"
              tabIndex={0}
              onClick={() => setActiveTab('projects')}
              onKeyDown={e => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); setActiveTab('projects'); } }}
              title="Click to view Projects Portfolio"
            >
              <span className="metric-label">Projects Portfolio</span>
              <div className="metric-value-row">
                <span className="metric-value">{dashboard?.metrics?.projectCount ?? 0}</span>
              </div>
              <span className="metric-hint">Engineering builds</span>
              <span className="clickable-shortcut-hint">View Projects →</span>
            </div>

            <div
              className="metric-card clickable-shortcut"
              role="button"
              tabIndex={0}
              onClick={() => setActiveTab('internships')}
              onKeyDown={e => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); setActiveTab('internships'); } }}
              title="Click to view Internships"
            >
              <span className="metric-label">Verified Internships</span>
              <div className="metric-value-row">
                <span className="metric-value">{dashboard?.metrics?.internshipCount ?? 0}</span>
              </div>
              <span className="metric-hint">Industry exposure</span>
              <span className="clickable-shortcut-hint">View Internships →</span>
            </div>
          </section>

          {/* Module Navigation Tabs */}
          <nav className="dashboard-tabs" role="tablist">
            <button
              type="button"
              role="tab"
              aria-selected={activeTab === 'insights'}
              className={`tab-btn ${activeTab === 'insights' ? 'active' : ''}`}
              onClick={() => setActiveTab('insights')}
              id="tab-insights"
            >
              📊 Student Dashboard
            </button>
            <button
              type="button"
              role="tab"
              aria-selected={activeTab === 'academic'}
              className={`tab-btn ${activeTab === 'academic' ? 'active' : ''}`}
              onClick={() => setActiveTab('academic')}
              id="tab-academic"
            >
              🎓 Academic Records
            </button>
            <button
              type="button"
              role="tab"
              aria-selected={activeTab === 'skills'}
              className={`tab-btn ${activeTab === 'skills' ? 'active' : ''}`}
              onClick={() => setActiveTab('skills')}
              id="tab-skills"
            >
              💻 Skilling & Coding
            </button>
            <button
              type="button"
              role="tab"
              aria-selected={activeTab === 'ml-prediction'}
              className={`tab-btn ${activeTab === 'ml-prediction' ? 'active' : ''}`}
              onClick={() => setActiveTab('ml-prediction')}
              id="tab-ml-prediction"
            >
              🧠 ML Risk Prediction
            </button>
            <button
              type="button"
              role="tab"
              aria-selected={activeTab === 'projects'}
              className={`tab-btn ${activeTab === 'projects' ? 'active' : ''}`}
              onClick={() => setActiveTab('projects')}
              id="tab-projects"
            >
              🚀 Projects ({dashboard?.projects?.length || 0})
            </button>
            <button
              type="button"
              role="tab"
              aria-selected={activeTab === 'internships'}
              className={`tab-btn ${activeTab === 'internships' ? 'active' : ''}`}
              onClick={() => setActiveTab('internships')}
              id="tab-internships"
            >
              💼 Internships ({dashboard?.internships?.length || 0})
            </button>
          </nav>

          {/* Tab 1: Student Dashboard */}
          {activeTab === 'insights' && (
            <section className="tab-pane student-dashboard-layout" aria-labelledby="tab-insights">
              {/* Data Divergence Notice if anti-fraud flagged */}
              {(dashboard?.readinessDetails?.hasDiscrepancy || dashboard?.metrics?.hasDiscrepancy) && (
                <div className="active-quality-filter-banner" style={{ borderColor: 'var(--warning)' }}>
                  <div className="filter-info">
                    <span style={{ fontWeight: 700 }}>Data Notice:</span>
                    <span>A divergence was detected between self-reported coding activity and verified platform metrics. Calculated scores reflect verified evidence only.</span>
                  </div>
                </div>
              )}

              {/* 1. Academic & Technical Performance Summary */}
              <div className="dashboard-section-card" id="student-perf-summary-card">
                <div className="section-card-header">
                  <div>
                    <h3>Performance Summary</h3>
                    <p>Verified academic records and technical activity for {currentUser?.fullName || dashboard?.student?.fullName || 'Student'}.</p>
                  </div>
                  <button
                    type="button"
                    className="btn-secondary-action"
                    onClick={loadStudentDashboard}
                    title="Refresh data"
                    id="refresh-student-dashboard-btn"
                  >
                    Refresh Data
                  </button>
                </div>

                <div className="perf-summary-grid">
                  <div className="perf-metric-group">
                    <div className="perf-group-title">Academic Metrics</div>
                    <div className="perf-metric-row">
                      <span className="perf-metric-label">CGPA</span>
                      <span className="perf-metric-value">
                        {dashboard?.academicRecord?.lastAcademicYearCgpa != null
                          ? Number(dashboard.academicRecord.lastAcademicYearCgpa).toFixed(2)
                          : 'Not recorded'}
                      </span>
                    </div>
                    <div className="perf-metric-row">
                      <span className="perf-metric-label">SGPA</span>
                      <span className="perf-metric-value">
                        {dashboard?.academicRecord?.lastSemesterSgpa != null
                          ? Number(dashboard.academicRecord.lastSemesterSgpa).toFixed(2)
                          : 'Not recorded'}
                      </span>
                    </div>
                    <div className="perf-metric-row">
                      <span className="perf-metric-label">Attendance</span>
                      <span className="perf-metric-value">
                        {dashboard?.academicRecord?.attendancePercentage != null
                          ? `${dashboard.academicRecord.attendancePercentage}%`
                          : 'Not recorded'}
                      </span>
                    </div>
                    <div className="perf-metric-row">
                      <span className="perf-metric-label">Active Backlogs</span>
                      <span className="perf-metric-value">
                        {dashboard?.academicRecord?.activeBacklogs != null
                          ? dashboard.academicRecord.activeBacklogs
                          : '0'}
                      </span>
                    </div>
                  </div>

                  <div className="perf-metric-group">
                    <div className="perf-group-title">Technical & Practical Engagement</div>
                    <div className="perf-metric-row">
                      <span className="perf-metric-label">Skills Recorded</span>
                      <span className="perf-metric-value">{dashboard?.skills?.length || 0}</span>
                    </div>
                    <div className="perf-metric-row">
                      <span className="perf-metric-label">Assessed Skills</span>
                      <span className="perf-metric-value">
                        {(dashboard?.skills || []).filter(s => s.assessmentStatus === 'ASSESSED').length}
                      </span>
                    </div>
                    <div className="perf-metric-row">
                      <span className="perf-metric-label">Verified Problems Solved</span>
                      <span className="perf-metric-value">
                        {(dashboard?.externalProfiles || []).reduce((max, p) => Math.max(max, p.verifiedQuestionCount || 0), 0)}
                      </span>
                    </div>
                    <div className="perf-metric-row">
                      <span className="perf-metric-label">Projects Built</span>
                      <span className="perf-metric-value">{dashboard?.projects?.length || 0}</span>
                    </div>
                    <div className="perf-metric-row">
                      <span className="perf-metric-label">Internships</span>
                      <span className="perf-metric-value">{dashboard?.internships?.length || 0}</span>
                    </div>
                  </div>
                </div>
              </div>

              {/* 2. Placement Readiness Score & Assessment Status */}
              <div className="dashboard-section-card" id="student-readiness-card">
                <div className="section-card-header">
                  <div>
                    <h3>Placement Readiness</h3>
                    <p>Transparent evaluation based on verified academic standing, technical assessments, coding practice, projects, and internships.</p>
                  </div>
                  <span className="readiness-band-tag">
                    Status: {dashboard?.readinessDetails?.isAssessed ? 'Assessed' : 'Not Assessed'}
                  </span>
                </div>

                <div className="readiness-status-box">
                  <div>
                    <span style={{ fontSize: '12px', color: 'var(--text-muted)', display: 'block', textTransform: 'uppercase', letterSpacing: '0.5px' }}>
                      Placement Readiness Score
                    </span>
                    <div style={{ marginTop: '4px' }}>
                      {dashboard?.readinessDetails?.isAssessed ? (
                        <>
                          <span className="readiness-score-val">
                            {Number(dashboard?.readinessDetails?.readinessScore ?? 0).toFixed(1)}
                          </span>
                          <span className="readiness-score-max">/ 100</span>
                        </>
                      ) : (
                        <span className="readiness-score-val" style={{ fontSize: '20px' }}>
                          Not Assessed
                        </span>
                      )}
                    </div>
                  </div>

                  {dashboard?.readinessDetails?.isAssessed ? (
                    <div>
                      <span className="readiness-band-tag">
                        {dashboard?.readinessDetails?.readinessBand === 'HIGH_READINESS'
                          ? 'High Readiness'
                          : dashboard?.readinessDetails?.readinessBand === 'MODERATE_READINESS'
                          ? 'Moderate Readiness'
                          : 'Developing Readiness'}
                      </span>
                    </div>
                  ) : (
                    <button
                      type="button"
                      className="btn-primary"
                      onClick={() => setActiveTab('skills')}
                      id="go-to-assessment-btn"
                    >
                      Take Skill Assessment
                    </button>
                  )}
                </div>

                {/* Evidence Data Coverage */}
                <div style={{ marginTop: '16px' }}>
                  <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: '12px', color: 'var(--text-muted)' }}>
                    <span>Profile Data Coverage</span>
                    <span>{(dashboard?.readinessDetails?.dataCoverage ?? 0).toFixed(0)}%</span>
                  </div>
                  <div className="coverage-progress-bar">
                    <div
                      className="coverage-progress-fill"
                      style={{ width: `${Math.min(100, dashboard?.readinessDetails?.dataCoverage ?? 0)}%` }}
                    />
                  </div>
                </div>

                {/* Explanation */}
                <p className="readiness-explanation-text">
                  {dashboard?.readinessDetails?.readinessExplanation ||
                    'Academic records and at least one standardized skill assessment are required to calculate your verified placement readiness score.'}
                </p>

                {dashboard?.readinessDetails?.isAssessed && (
                  <>
                    {/* Subscores Grid */}
                    <div className="readiness-subscores-table">
                      <div className="subscore-item">
                        <span className="subscore-item-label">Academics (25%)</span>
                        <span className="subscore-item-val">
                          {(dashboard?.readinessDetails?.academicScore ?? 0).toFixed(1)}
                        </span>
                      </div>
                      <div className="subscore-item">
                        <span className="subscore-item-label">Technical Skills (25%)</span>
                        <span className="subscore-item-val">
                          {(dashboard?.readinessDetails?.skillsScore ?? 0).toFixed(1)}
                        </span>
                      </div>
                      <div className="subscore-item">
                        <span className="subscore-item-label">Problem Solving (25%)</span>
                        <span className="subscore-item-val">
                          {(dashboard?.readinessDetails?.codingScore ?? 0).toFixed(1)}
                        </span>
                      </div>
                      <div className="subscore-item">
                        <span className="subscore-item-label">Projects (15%)</span>
                        <span className="subscore-item-val">
                          {(dashboard?.readinessDetails?.projectsScore ?? 0).toFixed(1)}
                        </span>
                      </div>
                      <div className="subscore-item">
                        <span className="subscore-item-label">Internships (10%)</span>
                        <span className="subscore-item-val">
                          {(dashboard?.readinessDetails?.internshipScore ?? 0).toFixed(1)}
                        </span>
                      </div>
                    </div>

                    <p className="readiness-disclaimer-text">
                      Note: Placement readiness is an advisory preparation indicator derived from verified performance evidence. It does not represent a guaranteed placement probability or job offer.
                    </p>
                  </>
                )}
              </div>

              {/* 3. Key Strengths & Skill Gaps */}
              <div className="dashboard-section-card" id="student-strengths-gaps-card">
                <div className="section-card-header">
                  <div>
                    <h3>Key Strengths & Skill Gaps</h3>
                    <p>Transparent evaluation separating confirmed proficiencies, verified weaknesses, and missing information.</p>
                  </div>
                </div>

                <div className="skills-triad-grid">
                  {/* Column 1: Key Strengths */}
                  <div className="skills-triad-col">
                    <div className="triad-col-title" style={{ color: 'var(--text-main)' }}>Key Strengths</div>
                    {dashboard?.readinessDetails?.keyStrengths?.length ? (
                      <ul className="triad-list">
                        {dashboard.readinessDetails.keyStrengths.map((str, idx) => (
                          <li key={idx} className="triad-list-item">
                            <span className="triad-bullet" style={{ color: '#16a34a' }}>+</span>
                            <span>{str}</span>
                          </li>
                        ))}
                      </ul>
                    ) : (
                      <p style={{ fontSize: '13px', color: 'var(--text-muted)', margin: 0 }}>
                        No confirmed strengths recorded yet. Complete assessments with scores of 70% or higher or record verified project builds.
                      </p>
                    )}
                  </div>

                  {/* Column 2: Confirmed Weaknesses */}
                  <div className="skills-triad-col">
                    <div className="triad-col-title" style={{ color: 'var(--text-main)' }}>Confirmed Weaknesses</div>
                    {dashboard?.readinessDetails?.confirmedWeaknesses?.length ? (
                      <ul className="triad-list">
                        {dashboard.readinessDetails.confirmedWeaknesses.map((weak, idx) => (
                          <li key={idx} className="triad-list-item">
                            <span className="triad-bullet" style={{ color: '#ef4444' }}>-</span>
                            <span>{weak}</span>
                          </li>
                        ))}
                      </ul>
                    ) : (
                      <p style={{ fontSize: '13px', color: 'var(--text-muted)', margin: 0 }}>
                        No critical weaknesses detected in assessed areas.
                      </p>
                    )}
                  </div>

                  {/* Column 3: Missing Information */}
                  <div className="skills-triad-col">
                    <div className="triad-col-title" style={{ color: 'var(--text-muted)' }}>Missing Information</div>
                    {dashboard?.readinessDetails?.missingInformation?.length ? (
                      <ul className="triad-list">
                        {dashboard.readinessDetails.missingInformation.map((item, idx) => (
                          <li key={idx} className="triad-list-item">
                            <span className="triad-bullet" style={{ color: 'var(--text-muted)' }}>•</span>
                            <span>{item}</span>
                          </li>
                        ))}
                      </ul>
                    ) : (
                      <p style={{ fontSize: '13px', color: 'var(--text-muted)', margin: 0 }}>
                        All primary profile records and technical assessments are provided.
                      </p>
                    )}
                  </div>
                </div>
              </div>

              {/* 4. Relevant Career Domain Recommendations */}
              <div className="dashboard-section-card" id="student-career-recommendations-card">
                <div className="section-card-header">
                  <div>
                    <h3>Career Domain Recommendations</h3>
                    <p>Transparent role alignment based on your demonstrated technical proficiencies and completed engineering work.</p>
                  </div>
                </div>

                <div className="career-domains-list">
                  {dashboard?.careerMatches?.length ? (
                    dashboard.careerMatches.map(match => (
                      <div key={match.domainId} className="career-domain-item">
                        <div className="career-domain-top">
                          <h4 className="career-domain-title">{match.domainName}</h4>
                          <span className="career-domain-match-score">
                            {match.matchPercentage?.toFixed(0)}% Match
                          </span>
                        </div>
                        {match.description && (
                          <p className="career-domain-desc">{match.description}</p>
                        )}
                        {match.matchReason && (
                          <p className="career-domain-reason">
                            <b>Why recommended:</b> {match.matchReason}
                          </p>
                        )}
                        <div className="career-domain-skills-block">
                          {match.demonstratedStrengths?.length > 0 && (
                            <div>
                              <span className="career-skills-label">Demonstrated: </span>
                              <div className="career-pills-row" style={{ marginTop: '4px' }}>
                                {match.demonstratedStrengths.map((str, i) => (
                                  <span key={i} className="career-pill-strength">{str}</span>
                                ))}
                              </div>
                            </div>
                          )}
                          {match.missingCoreSkills?.length > 0 && (
                            <div style={{ marginTop: '4px' }}>
                              <span className="career-skills-label">Missing Core Requirements: </span>
                              <div className="career-pills-row" style={{ marginTop: '4px' }}>
                                {match.missingCoreSkills.map((gap, i) => (
                                  <span key={i} className="career-pill-gap">{gap}</span>
                                ))}
                              </div>
                            </div>
                          )}
                        </div>
                      </div>
                    ))
                  ) : (
                    <p style={{ fontSize: '13px', color: 'var(--text-muted)', margin: 0 }}>
                      No domain recommendations available yet. Add skills and complete standardized assessments to evaluate career domain alignment.
                    </p>
                  )}
                </div>
              </div>

              {/* 5. Prioritized Improvement Roadmap */}
              <div className="dashboard-section-card" id="student-improvement-roadmap-card">
                <div className="section-card-header">
                  <div>
                    <h3>Improvement Roadmap</h3>
                    <p>Prioritized action items to resolve skill gaps and strengthen placement readiness.</p>
                  </div>
                </div>

                <div className="roadmap-list">
                  {dashboard?.actionableRoadmap?.length ? (
                    dashboard.actionableRoadmap.slice(0, 5).map(item => (
                      <div key={item.id} className="roadmap-clean-card">
                        <div className="roadmap-clean-info">
                          <div className="roadmap-clean-meta">
                            <span className={`priority-tag-clean ${item.priority === 'HIGH' ? 'high' : 'medium'}`}>
                              {item.priority} Priority
                            </span>
                            {item.domainName && (
                              <span style={{ fontSize: '12px', color: 'var(--text-muted)' }}>
                                {item.domainName}
                              </span>
                            )}
                          </div>
                          <h4 className="roadmap-clean-title">{item.title}</h4>
                          <p className="roadmap-clean-reason">{item.reason}</p>
                        </div>
                      </div>
                    ))
                  ) : (
                    <p style={{ fontSize: '13px', color: 'var(--text-muted)', margin: 0 }}>
                      No pending roadmap items. Keep maintaining consistent practice and project builds.
                    </p>
                  )}
                </div>
              </div>
            </section>
          )}

          {/* Tab 2: Academic Records */}
          {activeTab === 'academic' && (
            <section className="tab-pane" aria-labelledby="tab-academic">
              <form onSubmit={handleSaveAcademic} className="content-form-card" id="academic-form">
                <div className="form-card-title">
                  <h3>Academic Performance Details</h3>
                  <p className="muted">Maintain verified university records, attendance metrics, and admission qualification paths.</p>
                </div>

                {/* Institutional Contact */}
                <div className="form-group full-width" style={{ marginBottom: '18px' }}>
                  <label htmlFor="acad-college-email">
                    College / Institutional Email Address <span className="req-star">*</span>
                  </label>
                  <input
                    id="acad-college-email"
                    type="email"
                    required
                    className={academicFieldErrors.collegeEmail ? 'input-has-error' : ''}
                    placeholder="student.roll@college.edu.in"
                    value={academicForm.collegeEmail}
                    onChange={e => {
                      setAcademicForm({ ...academicForm, collegeEmail: e.target.value });
                      setAcademicFieldErrors(prev => ({ ...prev, collegeEmail: null }));
                    }}
                  />
                  {academicFieldErrors.collegeEmail && (
                    <span className="field-error-text" role="alert">⚠️ {academicFieldErrors.collegeEmail}</span>
                  )}
                  <span className="input-hint">Official college-issued email mapped to academic records and campus evaluation systems.</span>
                </div>

                {/* Admission Track Selector */}
                <div className="admission-toggle-card">
                  <span className="toggle-card-label">
                    Admission Pathway Category <span className="req-star">*</span>
                  </span>
                  <div className="admission-radio-group">
                    <label className={`radio-pill ${!academicForm.isLateralStudent ? 'selected' : ''}`}>
                      <input
                        type="radio"
                        name="admissionTrack"
                        checked={!academicForm.isLateralStudent}
                        onChange={() => setAcademicForm({
                          ...academicForm,
                          isLateralStudent: false,
                          diplomaCompleted: false,
                          class12Completed: true
                        })}
                      />
                      <span>🏫 Regular Entry (10+2 / Class 12 Direct)</span>
                    </label>

                    <label className={`radio-pill ${academicForm.isLateralStudent ? 'selected' : ''}`}>
                      <input
                        type="radio"
                        name="admissionTrack"
                        checked={academicForm.isLateralStudent}
                        onChange={() => setAcademicForm({
                          ...academicForm,
                          isLateralStudent: true,
                          diplomaCompleted: true,
                          class12Completed: false
                        })}
                      />
                      <span>🎓 Lateral Entry (Polytechnic Diploma direct to 2nd Year)</span>
                    </label>
                  </div>
                </div>

                {/* Conditional Pre-University Credentials */}
                {academicForm.isLateralStudent ? (
                  <>
                    <div className="conditional-banner lateral-banner">
                      <span style={{ fontSize: '18px' }}>💡</span>
                      <div>
                        <b>Lateral Entry Student:</b> Class 12 details are optional. Diploma completion and Polytechnic Branch selection are <b>mandatory</b>.
                      </div>
                    </div>

                    <div className="form-grid-2">
                      <div className="form-group full-width">
                        <label htmlFor="acad-diploma-branch">
                          Diploma / Polytechnic Branch <span className="req-star">*</span>
                        </label>
                        <select
                          id="acad-diploma-branch"
                          required
                          className={academicFieldErrors.diplomaBranch ? 'input-has-error' : ''}
                          value={academicForm.diplomaBranch}
                          onChange={e => {
                            setAcademicForm({
                              ...academicForm,
                              diplomaBranch: e.target.value,
                              diplomaCourse: e.target.value
                            });
                            setAcademicFieldErrors(prev => ({ ...prev, diplomaBranch: null }));
                          }}
                        >
                          <option value="">-- Choose Polytechnic Diploma Branch --</option>
                          <option value="Computer Science & Engineering (CSE)">Computer Science & Engineering (CSE)</option>
                          <option value="Artificial Intelligence & Machine Learning (AI & ML)">Artificial Intelligence & Machine Learning (AI & ML)</option>
                          <option value="Information Technology (IT)">Information Technology (IT)</option>
                          <option value="Data Science & Engineering">Data Science & Engineering</option>
                          <option value="Electronics & Communication Engineering (ECE)">Electronics & Communication Engineering (ECE)</option>
                          <option value="Electrical & Electronics Engineering (EEE)">Electrical & Electronics Engineering (EEE)</option>
                          <option value="Mechanical Engineering (ME)">Mechanical Engineering (ME)</option>
                          <option value="Civil Engineering (CE)">Civil Engineering (CE)</option>
                          <option value="Automobile Engineering">Automobile Engineering</option>
                          <option value="Chemical Engineering">Chemical Engineering</option>
                          <option value="Other Polytechnic Engineering Branch">Other Polytechnic Engineering Branch</option>
                        </select>
                        {academicFieldErrors.diplomaBranch && (
                          <span className="field-error-text" role="alert">⚠️ {academicFieldErrors.diplomaBranch}</span>
                        )}
                        <span className="input-hint">Select the specialization completed during your Polytechnic Diploma program.</span>
                      </div>

                      <div className="form-group">
                        <label htmlFor="acad-c12pct">
                          Class 12 Percentage <span className="opt-tag">(Optional for Lateral Entry)</span>
                        </label>
                        <input
                          id="acad-c12pct"
                          type="number"
                          step="0.01"
                          min="0"
                          max="100"
                          className={academicFieldErrors.class12Percentage ? 'input-has-error' : ''}
                          placeholder="e.g. 78.50 (if applicable)"
                          value={academicForm.class12Percentage}
                          onChange={e => {
                            setAcademicForm({ ...academicForm, class12Percentage: e.target.value });
                            setAcademicFieldErrors(prev => ({ ...prev, class12Percentage: null }));
                          }}
                        />
                        {academicFieldErrors.class12Percentage && (
                          <span className="field-error-text" role="alert">⚠️ {academicFieldErrors.class12Percentage}</span>
                        )}
                      </div>

                      <div className="form-group">
                        <label htmlFor="acad-stream">
                          Class 12 Stream <span className="opt-tag">(Optional for Lateral Entry)</span>
                        </label>
                        <input
                          id="acad-stream"
                          type="text"
                          maxLength="50"
                          className={academicFieldErrors.class12Stream ? 'input-has-error' : ''}
                          placeholder="e.g. Science / Vocational"
                          value={academicForm.class12Stream}
                          onChange={e => {
                            setAcademicForm({ ...academicForm, class12Stream: e.target.value });
                            setAcademicFieldErrors(prev => ({ ...prev, class12Stream: null }));
                          }}
                        />
                        {academicFieldErrors.class12Stream && (
                          <span className="field-error-text" role="alert">⚠️ {academicFieldErrors.class12Stream}</span>
                        )}
                      </div>
                    </div>
                  </>
                ) : (
                  <>
                    <div className="conditional-banner regular-banner">
                      <span style={{ fontSize: '18px' }}>📘</span>
                      <div>
                        <b>Regular Entry Student:</b> Class 12 percentage and stream are <b>mandatory</b> for university progression.
                      </div>
                    </div>

                    <div className="form-grid-2">
                      <div className="form-group">
                        <label htmlFor="acad-c12pct">
                          Class 12 Percentage (0.00 – 100.00%) <span className="req-star">*</span>
                        </label>
                        <input
                          id="acad-c12pct"
                          type="number"
                          step="0.01"
                          min="0"
                          max="100"
                          required
                          className={academicFieldErrors.class12Percentage ? 'input-has-error' : ''}
                          placeholder="e.g. 88.50"
                          value={academicForm.class12Percentage}
                          onChange={e => {
                            setAcademicForm({ ...academicForm, class12Percentage: e.target.value });
                            setAcademicFieldErrors(prev => ({ ...prev, class12Percentage: null }));
                          }}
                        />
                        {academicFieldErrors.class12Percentage && (
                          <span className="field-error-text" role="alert">⚠️ {academicFieldErrors.class12Percentage}</span>
                        )}
                      </div>

                      <div className="form-group">
                        <label htmlFor="acad-stream">
                          Class 12 Stream <span className="req-star">*</span>
                        </label>
                        <input
                          id="acad-stream"
                          type="text"
                          maxLength="50"
                          required
                          className={academicFieldErrors.class12Stream ? 'input-has-error' : ''}
                          placeholder="e.g. Science (PCM), Science (PCB), Commerce with Math"
                          value={academicForm.class12Stream}
                          onChange={e => {
                            setAcademicForm({ ...academicForm, class12Stream: e.target.value });
                            setAcademicFieldErrors(prev => ({ ...prev, class12Stream: null }));
                          }}
                        />
                        {academicFieldErrors.class12Stream && (
                          <span className="field-error-text" role="alert">⚠️ {academicFieldErrors.class12Stream}</span>
                        )}
                      </div>
                    </div>
                  </>
                )}

                {/* Current Degree Performance Metrics (All Required) */}
                <div className="form-section-header">
                  <h4>Engineering Degree Performance Metrics (All Required)</h4>
                  <p className="muted">Accurate semester metrics and attendance rates drive automated academic risk predictions.</p>
                </div>

                <div className="form-grid-2">
                  <div className="form-group">
                    <label htmlFor="acad-cgpa">
                      Cumulative CGPA (0.00 – 10.00) <span className="req-star">*</span>
                    </label>
                    <input
                      id="acad-cgpa"
                      type="number"
                      step="0.01"
                      min="0"
                      max="10"
                      required
                      className={academicFieldErrors.lastAcademicYearCgpa ? 'input-has-error' : ''}
                      placeholder="e.g. 8.45"
                      value={academicForm.lastAcademicYearCgpa}
                      onChange={e => {
                        setAcademicForm({ ...academicForm, lastAcademicYearCgpa: e.target.value });
                        setAcademicFieldErrors(prev => ({ ...prev, lastAcademicYearCgpa: null }));
                      }}
                    />
                    {academicFieldErrors.lastAcademicYearCgpa && (
                      <span className="field-error-text" role="alert">⚠️ {academicFieldErrors.lastAcademicYearCgpa}</span>
                    )}
                  </div>

                  <div className="form-group">
                    <label htmlFor="acad-sgpa">
                      Last Semester SGPA (0.00 – 10.00) <span className="req-star">*</span>
                    </label>
                    <input
                      id="acad-sgpa"
                      type="number"
                      step="0.01"
                      min="0"
                      max="10"
                      required
                      className={academicFieldErrors.lastSemesterSgpa ? 'input-has-error' : ''}
                      placeholder="e.g. 8.60"
                      value={academicForm.lastSemesterSgpa}
                      onChange={e => {
                        setAcademicForm({ ...academicForm, lastSemesterSgpa: e.target.value });
                        setAcademicFieldErrors(prev => ({ ...prev, lastSemesterSgpa: null }));
                      }}
                    />
                    {academicFieldErrors.lastSemesterSgpa && (
                      <span className="field-error-text" role="alert">⚠️ {academicFieldErrors.lastSemesterSgpa}</span>
                    )}
                  </div>

                  <div className="form-group">
                    <label htmlFor="acad-attendance">
                      Attendance in % (0.00 – 100.00%) <span className="req-star">*</span>
                    </label>
                    <input
                      id="acad-attendance"
                      type="number"
                      step="0.1"
                      min="0"
                      max="100"
                      required
                      className={academicFieldErrors.attendancePercentage ? 'input-has-error' : ''}
                      placeholder="e.g. 88.5"
                      value={academicForm.attendancePercentage}
                      onChange={e => {
                        setAcademicForm({ ...academicForm, attendancePercentage: e.target.value });
                        setAcademicFieldErrors(prev => ({ ...prev, attendancePercentage: null }));
                      }}
                    />
                    {academicFieldErrors.attendancePercentage && (
                      <span className="field-error-text" role="alert">⚠️ {academicFieldErrors.attendancePercentage}</span>
                    )}
                    <span className={`attendance-indicator ${Number(academicForm.attendancePercentage) < 75 && academicForm.attendancePercentage !== '' ? 'critical' : 'good'}`}>
                      {Number(academicForm.attendancePercentage) < 75 && academicForm.attendancePercentage !== ''
                        ? '⚠️ Below 75% university requirement (Debarment Warning)'
                        : '✨ ≥ 75% Satisfactory Academic Attendance'}
                    </span>
                  </div>

                  <div className="form-group">
                    <label htmlFor="acad-backlogs">
                      Active Backlogs Count <span className="req-star">*</span>
                    </label>
                    <input
                      id="acad-backlogs"
                      type="number"
                      min="0"
                      required
                      className={academicFieldErrors.activeBacklogs ? 'input-has-error' : ''}
                      placeholder="0"
                      value={academicForm.activeBacklogs}
                      onChange={e => {
                        setAcademicForm({ ...academicForm, activeBacklogs: e.target.value });
                        setAcademicFieldErrors(prev => ({ ...prev, activeBacklogs: null }));
                      }}
                    />
                    {academicFieldErrors.activeBacklogs && (
                      <span className="field-error-text" role="alert">⚠️ {academicFieldErrors.activeBacklogs}</span>
                    )}
                    <span className="input-hint">Total number of currently uncleared courses.</span>
                  </div>
                </div>

                <div className="form-submit-row">
                  <button type="submit" className="btn-primary" disabled={dataLoading} id="save-academic-btn">
                    {dataLoading ? 'Saving…' : 'Save Academic Changes →'}
                  </button>
                </div>
              </form>
            </section>
          )}

          {/* Tab 3: Skilling, External Profiles & Evidence-Based Assessments */}
          {activeTab === 'skills' && (
            <section className="tab-pane" aria-labelledby="tab-skills">
              {/* SECTION 1: External Coding Profiles & Anti-Fraud Verification */}
              <div className="content-form-card" style={{ marginBottom: '24px' }}>
                <div className="projects-header-bar" style={{ marginBottom: '12px' }}>
                  <div>
                    <h3 style={{ fontSize: '18px', fontWeight: 800, margin: '0 0 4px 0', color: '#0f172a' }}>
                      🌐 External Coding Profiles & Anti-Fraud Verification
                    </h3>
                    <p className="muted" style={{ fontSize: '13px', margin: 0 }}>
                      Link your public coding profiles. SPARS verifies statistics via HTTPS allowlisted APIs with SSRF protection.
                      Claims and verified statistics remain strictly distinguishable.
                    </p>
                  </div>
                  <button
                    type="button"
                    className="btn-primary btn-sm"
                    onClick={() => setShowAddProfile(!showAddProfile)}
                    id="toggle-add-profile-btn"
                  >
                    {showAddProfile ? '✕ Cancel' : '+ Link External Profile'}
                  </button>
                </div>

                {/* Anti-Fraud Linking Form */}
                {showAddProfile && (
                  <form onSubmit={handleAddProfile} className="add-item-card" id="add-profile-form" style={{ marginBottom: '20px' }}>
                    <h4 style={{ margin: '0 0 12px 0' }}>Link Coding Platform Profile</h4>
                    <div className="form-grid-2">
                      <div className="form-group">
                        <label htmlFor="prof-platform">Supported Platform *</label>
                        <select
                          id="prof-platform"
                          value={newProfileForm.platform}
                          onChange={e => setNewProfileForm({ ...newProfileForm, platform: e.target.value })}
                        >
                          <option value="LEETCODE">LeetCode (leetcode.com)</option>
                          <option value="GITHUB">GitHub (github.com)</option>
                          <option value="CODEFORCES">Codeforces (codeforces.com)</option>
                          <option value="HACKERRANK">HackerRank (hackerrank.com)</option>
                        </select>
                      </div>

                      <div className="form-group">
                        <label htmlFor="prof-self-count">Self-Reported Problem Count (Claimed)</label>
                        <input
                          id="prof-self-count"
                          type="number"
                          min="0"
                          placeholder="e.g. 150"
                          value={newProfileForm.selfReportedQuestionCount}
                          onChange={e => setNewProfileForm({ ...newProfileForm, selfReportedQuestionCount: e.target.value })}
                        />
                        <span className="input-hint">Will be audited against verified platform data.</span>
                      </div>

                      <div className="form-group form-col-span-2">
                        <label htmlFor="prof-url">Profile Public URL (HTTPS Only) *</label>
                        <input
                          id="prof-url"
                          type="url"
                          required
                          placeholder="https://leetcode.com/u/yourhandle or https://github.com/username"
                          value={newProfileForm.profileUrl}
                          onChange={e => setNewProfileForm({ ...newProfileForm, profileUrl: e.target.value })}
                        />
                        <span className="input-hint">
                          Strict allowlist enforced: Only HTTPS URLs on leetcode.com, github.com, codeforces.com, and hackerrank.com are permitted.
                        </span>
                      </div>
                    </div>

                    <div className="form-submit-row">
                      <button type="submit" className="btn-primary" disabled={dataLoading} id="submit-profile-btn">
                        {dataLoading ? 'Validating…' : 'Link Profile with Security Audit →'}
                      </button>
                    </div>
                  </form>
                )}

                {/* Linked Profiles Cards */}
                <div className="external-profile-grid">
                  {dashboard?.externalProfiles?.length ? (
                    dashboard.externalProfiles.map(prof => (
                      <article key={prof.id} className="external-profile-card" id={`profile-card-${prof.id}`}>
                        <div className="profile-card-header">
                          <div className="platform-title-badge">
                            <span>💻 {prof.platform}</span>
                            <span style={{ fontSize: '13px', color: '#64748b' }}>@{prof.platformUsername || 'profile'}</span>
                          </div>
                          <div style={{ display: 'flex', gap: '6px' }}>
                            <span className={`badge-evidence ${prof.ownershipStatus === 'VERIFIED' ? 'badge-verified' : 'badge-unverified'}`}>
                              {prof.ownershipStatus}
                            </span>
                            <span className={`badge-evidence ${prof.dataStatus === 'VERIFIED' ? 'badge-verified' : prof.dataStatus === 'ERROR' ? 'badge-discrepancy' : 'badge-unverified'}`}>
                              {prof.dataStatus}
                            </span>
                          </div>
                        </div>

                        {/* Self-Reported vs Verified Stats Row */}
                        <div className="profile-stats-row">
                          <div className="profile-stat-box">
                            <span className="stat-box-title">Claimed (Self)</span>
                            <span className="stat-box-num">{prof.selfReportedQuestionCount ?? '—'}</span>
                          </div>
                          <div className="profile-stat-box">
                            <span className="stat-box-title">Verified (API)</span>
                            <span className="stat-box-num" style={{ color: '#16a34a' }}>
                              {prof.verifiedQuestionCount ?? '0'}
                            </span>
                          </div>
                        </div>

                        {/* Discrepancy Alert */}
                        {prof.hasDiscrepancy && (
                          <div className="badge-evidence badge-discrepancy" style={{ padding: '8px 12px', borderRadius: '6px', fontSize: '12px' }}>
                            ⚠️ {prof.discrepancyMessage || 'Significant count discrepancy detected!'}
                          </div>
                        )}

                        {/* Ownership Bio Challenge Token */}
                        {prof.ownershipStatus !== 'VERIFIED' && prof.ownershipChallengeToken && (
                          <div className="challenge-token-box">
                            <span>🔑 Ownership Challenge: Add token <code>{prof.ownershipChallengeToken}</code> to your {prof.platform} profile bio to confirm ownership.</span>
                          </div>
                        )}

                        {/* External Link & Action Buttons */}
                        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginTop: 'auto', paddingTop: '8px', borderTop: '1px solid #f1f5f9' }}>
                          <a href={prof.profileUrl} target="_blank" rel="noopener noreferrer" className="link-ext" style={{ fontSize: '12px' }}>
                            View on {prof.platform} ↗
                          </a>
                          <div style={{ display: 'flex', gap: '8px' }}>
                            <button
                              type="button"
                              className="btn-secondary btn-sm"
                              onClick={() => handleVerifyProfile(prof.id)}
                              disabled={verifyingProfileId === prof.id}
                              id={`verify-prof-btn-${prof.id}`}
                            >
                              {verifyingProfileId === prof.id ? 'Checking…' : '⚡ Verify API'}
                            </button>
                            <button
                              type="button"
                              className="btn-danger-ghost"
                              title="Unlink Profile"
                              onClick={() => handleDeleteProfile(prof.id)}
                              id={`delete-prof-btn-${prof.id}`}
                            >
                              🗑️
                            </button>
                          </div>
                        </div>
                      </article>
                    ))
                  ) : (
                    <div className="empty-card" style={{ gridColumn: '1 / -1' }}>
                      <p>No external coding profiles linked yet. Click <b>+ Link External Profile</b> to verify your accounts.</p>
                    </div>
                  )}
                </div>
              </div>

              {/* SECTION 2: Standardized Interactive Skill Assessments */}
              <div className="content-form-card" style={{ marginBottom: '24px' }}>
                <div style={{ marginBottom: '16px' }}>
                  <h3 style={{ fontSize: '18px', fontWeight: 800, margin: '0 0 4px 0', color: '#0f172a' }}>
                    📝 Evidence-Based Technical Skill Assessments
                  </h3>
                  <p className="muted" style={{ fontSize: '13px', margin: 0 }}>
                    SPARS recognizes 4 distinct evidence categories. Complete standardized quiz assessments to upgrade self-reported skills into validated <b>ASSESSED</b> credentials.
                  </p>
                </div>

                {/* Evidence Category Legend */}
                <div style={{ display: 'flex', flexWrap: 'wrap', gap: '8px', marginBottom: '20px' }}>
                  <span className="badge-evidence badge-self-reported">🟡 SELF_REPORTED: Student Claim</span>
                  <span className="badge-evidence badge-verified">🟢 VERIFIED: External API Confirmation</span>
                  <span className="badge-evidence badge-assessed">🔵 ASSESSED: SPARS Standardized Quiz</span>
                  <span className="badge-evidence badge-unverified">⚪ NOT_ASSESSED: Required / Unassessed</span>
                </div>

                {/* Available Assessment Quizzes Launcher */}
                <div style={{ marginBottom: '24px' }}>
                  <h4 style={{ fontSize: '15px', fontWeight: 700, margin: '0 0 10px 0', color: '#1e293b' }}>
                    Available Assessment Quizzes (Standardized & Instant Grading):
                  </h4>
                  <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(220px, 1fr))', gap: '12px' }}>
                    {availableQuizzes.length ? (
                      availableQuizzes.map(q => (
                        <div key={q.skillId} className="subscore-box" style={{ background: '#f8fafc', border: '1px solid #cbd5e1', textAlign: 'left', padding: '14px' }}>
                          <span style={{ fontSize: '11px', color: '#64748b', fontWeight: 700, textTransform: 'uppercase' }}>
                            {q.categoryName || 'Technical Skill'}
                          </span>
                          <h4 style={{ margin: '4px 0 8px 0', fontSize: '15px', color: '#0f172a' }}>{q.skillName}</h4>
                          <span style={{ fontSize: '12px', color: '#475569', display: 'block', marginBottom: '12px' }}>
                            {q.questionCount} Questions · 100 Points Max
                          </span>
                          <button
                            type="button"
                            className="btn-primary btn-sm"
                            style={{ width: '100%' }}
                            onClick={() => handleStartQuiz(q.skillId, q.skillName)}
                            disabled={quizLoading}
                            id={`start-quiz-btn-${q.skillId}`}
                          >
                            🚀 Take Assessment Quiz
                          </button>
                        </div>
                      ))
                    ) : (
                      <p className="muted" style={{ fontSize: '13px' }}>Loading assessment catalog…</p>
                    )}
                  </div>
                </div>

                {/* Student's Verified Skills Catalog */}
                {dashboard?.skillsList?.length > 0 && (
                  <div className="admin-table-scroll">
                    <h4 style={{ fontSize: '15px', fontWeight: 700, margin: '0 0 10px 0', color: 'var(--text-main)' }}>
                      Your Skill Portfolio & Evaluated Status:
                    </h4>
                    <table className="admin-table">
                      <thead>
                        <tr>
                          <th>Skill Name</th>
                          <th>Category</th>
                          <th>Self-Reported Tier</th>
                          <th>Assessment Score</th>
                          <th>Evidence Level</th>
                          <th>Action</th>
                        </tr>
                      </thead>
                      <tbody>
                        {dashboard.skillsList.map(s => (
                          <tr key={s.id || s.skillId}>
                            <td><b>{s.skillName}</b></td>
                            <td style={{ color: '#64748b' }}>{s.categoryName || 'General'}</td>
                            <td>
                              <span className="level-badge">{s.selfReportedLevel || 'BEGINNER'}</span>
                            </td>
                            <td>
                              {s.assessmentScore != null ? (
                                <b style={{ color: '#047857' }}>{Number(s.assessmentScore).toFixed(1)}%</b>
                              ) : (
                                <span style={{ color: '#94a3b8' }}>Not assessed</span>
                              )}
                            </td>
                            <td>
                              <span className={`badge-evidence ${s.evidenceBadge === 'ASSESSED' ? 'badge-assessed' : s.evidenceBadge === 'VERIFIED' ? 'badge-verified' : 'badge-self-reported'}`}>
                                {s.evidenceBadge || 'SELF_REPORTED'}
                              </span>
                            </td>
                            <td>
                              <button
                                type="button"
                                className="btn-secondary btn-sm"
                                onClick={() => handleStartQuiz(s.skillId, s.skillName)}
                                disabled={quizLoading}
                              >
                                {s.assessmentStatus === 'ASSESSED' ? 'Re-take' : 'Assess'}
                              </button>
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </div>

              {/* SECTION 3: Technical Skills Management Form */}
              <form onSubmit={handleSaveSkills} className="content-form-card" id="skills-form">
                <div className="form-card-title">
                  <h3>Self-Reported Technical Skills & Programming Tags</h3>
                  <p className="muted">Update your self-reported skill tier and keywords. Changes immediately update your profile catalog.</p>
                </div>

                <div className="form-grid-2">
                  <div className="form-group">
                    <label htmlFor="skills-level">Technical Skill Tier</label>
                    <select
                      id="skills-level"
                      value={skillsForm.skillLevel}
                      onChange={e => setSkillsForm({ ...skillsForm, skillLevel: e.target.value })}
                    >
                      <option value="BEGINNER">BEGINNER — Developing Foundations</option>
                      <option value="INTERMEDIATE">INTERMEDIATE — Practical Applications</option>
                      <option value="ADVANCED">ADVANCED — Architecture & System Design</option>
                    </select>
                  </div>

                  <div className="form-group">
                    <label htmlFor="skills-leetcode-count">LeetCode Questions Solved (Legacy Quick Entry)</label>
                    <input
                      id="skills-leetcode-count"
                      type="number"
                      min="0"
                      value={skillsForm.leetCodeQuestionsSolved}
                      onChange={e => setSkillsForm({ ...skillsForm, leetCodeQuestionsSolved: e.target.value })}
                    />
                  </div>

                  <div className="form-group form-col-span-2">
                    <label htmlFor="skills-leetcode-url">LeetCode Profile URL</label>
                    <input
                      id="skills-leetcode-url"
                      type="url"
                      maxLength="500"
                      placeholder="https://leetcode.com/u/yourhandle"
                      value={skillsForm.leetCodeUrl}
                      onChange={e => setSkillsForm({ ...skillsForm, leetCodeUrl: e.target.value })}
                    />
                  </div>

                  <div className="form-group form-col-span-2">
                    <label htmlFor="skills-tags">Technical Skills (comma-separated)</label>
                    <input
                      id="skills-tags"
                      type="text"
                      maxLength="1000"
                      placeholder="Java, Python, React, SQL, Git, Docker, Spring Boot"
                      value={skillsForm.technicalSkills}
                      onChange={e => setSkillsForm({ ...skillsForm, technicalSkills: e.target.value })}
                    />
                  </div>
                </div>

                {skillsForm.technicalSkills && (
                  <div className="preview-skills-tags">
                    <span className="muted" style={{ fontSize: '12px' }}>Tags preview:</span>
                    <div className="skill-tags-row">
                      {skillsForm.technicalSkills.split(',').filter(Boolean).map((s, idx) => (
                        <span key={idx} className="tech-badge">{s.trim()}</span>
                      ))}
                    </div>
                  </div>
                )}

                <div className="checkbox-row">
                  <label className="checkbox-label">
                    <input
                      type="checkbox"
                      checked={skillsForm.leetCodeProfile}
                      onChange={e => setSkillsForm({ ...skillsForm, leetCodeProfile: e.target.checked })}
                    />
                    Active LeetCode Practice Profile
                  </label>
                </div>

                <div className="form-submit-row">
                  <button type="submit" className="btn-primary" disabled={dataLoading} id="save-skills-btn">
                    {dataLoading ? 'Saving…' : 'Save Skills Profile'}
                  </button>
                </div>
              </form>
            </section>
          )}

          {/* Tab 4: Projects */}
          {activeTab === 'projects' && (
            <section className="tab-pane" aria-labelledby="tab-projects">
              <div className="projects-header-bar">
                <div>
                  <h3>Student Engineering Projects</h3>
                  <p className="muted">Showcase projects with implementation stacks and URLs.</p>
                </div>
                <button
                  type="button"
                  className="btn-primary btn-sm"
                  onClick={() => setShowAddProject(!showAddProject)}
                  id="toggle-add-project"
                >
                  {showAddProject ? '✕ Close Form' : '+ Add New Project'}
                </button>
              </div>

              {showAddProject && (
                <form onSubmit={handleAddProject} className="add-item-card" id="add-project-form">
                  <h4>New Project Details</h4>
                  <div className="form-grid-2">
                    <div className="form-group">
                      <label htmlFor="proj-name">Project Name *</label>
                      <input
                        id="proj-name"
                        required
                        maxLength="150"
                        placeholder="e.g., Student Performance Analyzer"
                        value={newProject.projectName}
                        onChange={e => setNewProject({ ...newProject, projectName: e.target.value })}
                      />
                    </div>
                    <div className="form-group">
                      <label htmlFor="proj-tech">Technologies Used *</label>
                      <input
                        id="proj-tech"
                        required
                        maxLength="500"
                        placeholder="Java, Spring Boot, React, MySQL"
                        value={newProject.technologiesUsed}
                        onChange={e => setNewProject({ ...newProject, technologiesUsed: e.target.value })}
                      />
                    </div>
                    <div className="form-group form-col-span-2">
                      <label htmlFor="proj-url">Project / GitHub URL</label>
                      <input
                        id="proj-url"
                        type="url"
                        maxLength="500"
                        placeholder="https://github.com/username/project"
                        value={newProject.projectUrl}
                        onChange={e => setNewProject({ ...newProject, projectUrl: e.target.value })}
                      />
                    </div>
                    <div className="form-group form-col-span-2">
                      <label htmlFor="proj-desc">Description</label>
                      <textarea
                        id="proj-desc"
                        rows="3"
                        maxLength="2000"
                        placeholder="Architectural overview and key features implemented..."
                        value={newProject.description}
                        onChange={e => setNewProject({ ...newProject, description: e.target.value })}
                      />
                    </div>
                  </div>
                  <div className="form-submit-row">
                    <button type="submit" className="btn-primary" disabled={dataLoading} id="submit-project-btn">
                      {dataLoading ? 'Saving…' : 'Save Project'}
                    </button>
                  </div>
                </form>
              )}

              {/* Projects Grid */}
              <div className="items-grid">
                {dashboard?.projects?.length ? (
                  dashboard.projects.map(proj => (
                    <article key={proj.id} className="item-card" id={`project-${proj.id}`}>
                      <div className="item-card-top">
                        <h4>{proj.projectName}</h4>
                        <button
                          type="button"
                          className="btn-danger-ghost"
                          title="Delete Project"
                          onClick={() => handleDeleteProject(proj.id)}
                        >
                          🗑️
                        </button>
                      </div>
                      <p className="item-desc">{proj.description || 'No description provided.'}</p>
                      <div className="skill-tags-row">
                        {proj.technologiesUsed.split(',').map((t, idx) => (
                          <span key={idx} className="tech-badge">{t.trim()}</span>
                        ))}
                      </div>
                      {proj.projectUrl && (
                        <div className="item-footer">
                          <a href={proj.projectUrl} target="_blank" rel="noopener noreferrer" className="link-ext">
                            🔗 View Repository / Demo ↗
                          </a>
                        </div>
                      )}
                    </article>
                  ))
                ) : (
                  <div className="empty-card">
                    <p>No projects documented yet. Click <b>+ Add New Project</b> to begin building your portfolio.</p>
                  </div>
                )}
              </div>
            </section>
          )}

          {/* Tab 5: Internships */}
          {activeTab === 'internships' && (
            <section className="tab-pane" aria-labelledby="tab-internships">
              <div className="projects-header-bar">
                <div>
                  <h3>Industry Internships & Certificates</h3>
                  <p className="muted">Record practical experience and upload verified completion certificates.</p>
                </div>
                <button
                  type="button"
                  className="btn-primary btn-sm"
                  onClick={() => setShowAddInternship(!showAddInternship)}
                  id="toggle-add-internship"
                >
                  {showAddInternship ? '✕ Close Form' : '+ Add Internship'}
                </button>
              </div>

              {showAddInternship && (
                <form onSubmit={handleAddInternship} className="add-item-card" id="add-internship-form">
                  <h4>New Internship Record</h4>
                  <div className="form-grid-2">
                    <div className="form-group">
                      <label htmlFor="intern-name">Internship Name / Organization *</label>
                      <input
                        id="intern-name"
                        required
                        maxLength="120"
                        placeholder="e.g., Full Stack Engineering Intern at Tech Corp"
                        value={newInternship.internshipName}
                        onChange={e => setNewInternship({ ...newInternship, internshipName: e.target.value })}
                      />
                    </div>
                    <div className="form-group">
                      <label htmlFor="intern-type">Internship Type *</label>
                      <select
                        id="intern-type"
                        value={newInternship.internshipType}
                        onChange={e => setNewInternship({ ...newInternship, internshipType: e.target.value })}
                      >
                        <option value="VIRTUAL">Virtual / Remote</option>
                        <option value="PHYSICAL">Physical / On-site</option>
                      </select>
                    </div>
                  </div>
                  <div className="form-submit-row">
                    <button type="submit" className="btn-primary" disabled={dataLoading} id="submit-internship-btn">
                      {dataLoading ? 'Saving…' : 'Save Internship'}
                    </button>
                  </div>
                </form>
              )}

              {/* Internships Grid */}
              <div className="items-grid">
                {dashboard?.internships?.length ? (
                  dashboard.internships.map(intern => (
                    <article key={intern.id} className="item-card" id={`internship-${intern.id}`}>
                      <div className="item-card-top">
                        <h4>{intern.internshipName}</h4>
                        <div style={{ display: 'flex', alignItems: 'center', gap: '8px' }}>
                          <span className="type-badge">{intern.internshipType}</span>
                          <button
                            type="button"
                            className="btn-danger-ghost"
                            title="Delete Internship"
                            onClick={() => handleDeleteInternship(intern.id)}
                          >
                            🗑️
                          </button>
                        </div>
                      </div>
                      <div className="certificate-zone">
                        {intern.certificateStorageKey ? (
                          <div className="cert-verified-box">
                            <span>📄 Certificate Verified</span>
                            <a
                              href={api.getMyCertificateUrl(intern.id)}
                              target="_blank"
                              rel="noopener noreferrer"
                              className="btn-secondary btn-sm"
                            >
                              View Certificate ↗
                            </a>
                          </div>
                        ) : (
                          <div className="cert-upload-box">
                            <span className="muted" style={{ fontSize: '13px' }}>Upload Certificate (PDF, PNG, JPG max 5MB):</span>
                            <label className="file-upload-btn">
                              {uploadingCertFor === intern.id ? 'Uploading…' : '📎 Choose Certificate'}
                              <input
                                type="file"
                                accept=".pdf,.png,.jpg,.jpeg"
                                onChange={e => handleUploadCertificate(intern.id, e)}
                                disabled={uploadingCertFor === intern.id}
                                style={{ display: 'none' }}
                              />
                            </label>
                          </div>
                        )}
                      </div>
                    </article>
                  ))
                ) : (
                  <div className="empty-card">
                    <p>No internships added yet. Click <b>+ Add Internship</b> to record practical work.</p>
                  </div>
                )}
              </div>
            </section>
          )}
          {activeTab === 'ml-prediction' && <MlPredictionDashboard isAdmin={false} />}
        </main>
      )}

      {/* Interactive Skill Assessment Quiz Modal */}
      {activeQuiz && (
        <div className="modal-overlay" onClick={() => !activeQuiz.result && setActiveQuiz(null)}>
          <div className="modal-content" onClick={e => e.stopPropagation()} style={{ maxWidth: '750px' }}>
            <div className="modal-header">
              <div>
                <span className="pill-badge" style={{ background: '#eff6ff', color: '#1d4ed8', fontSize: '11px' }}>
                  STANDARDIZED ASSESSMENT
                </span>
                <h3 style={{ margin: '4px 0 0 0' }}>{activeQuiz.skillName} Skill Evaluation</h3>
              </div>
              <button
                type="button"
                className="modal-close-btn"
                onClick={() => setActiveQuiz(null)}
              >
                ✕
              </button>
            </div>

            <div className="modal-body">
              {!activeQuiz.result ? (
                /* Question answering view */
                <>
                  <p className="muted" style={{ margin: 0, fontSize: '13px' }}>
                    Answer all questions to establish an independently evaluated <b>ASSESSED</b> evidence tier.
                    Instant grading updates your profile and career matches.
                  </p>

                  <div className="quiz-question-container">
                    {activeQuiz.questions.map((q, qIdx) => (
                      <div key={q.id || qIdx} className="quiz-question-box">
                        <div className="quiz-question-text">
                          <span style={{ color: '#2563eb', marginRight: '6px' }}>Q{qIdx + 1}.</span>
                          {q.questionText}
                        </div>
                        <div className="quiz-options-list">
                          {q.options.map((opt, optIdx) => {
                            const isSelected = activeQuiz.answers[qIdx] === optIdx;
                            return (
                              <label
                                key={optIdx}
                                className="quiz-option-label"
                                style={isSelected ? { borderColor: '#2563eb', background: '#eff6ff' } : {}}
                              >
                                <input
                                  type="radio"
                                  name={`quiz-q-${qIdx}`}
                                  checked={isSelected}
                                  onChange={() => handleSelectQuizAnswer(qIdx, optIdx)}
                                />
                                <span>{opt}</span>
                              </label>
                            );
                          })}
                        </div>
                      </div>
                    ))}
                  </div>

                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginTop: '12px' }}>
                    <span style={{ fontSize: '13px', color: '#64748b' }}>
                      Questions answered: {Object.keys(activeQuiz.answers).length} / {activeQuiz.questions.length}
                    </span>
                    <div style={{ display: 'flex', gap: '10px' }}>
                      <button
                        type="button"
                        className="btn-secondary btn-sm"
                        onClick={() => setActiveQuiz(null)}
                      >
                        Cancel
                      </button>
                      <button
                        type="button"
                        className="btn-primary"
                        onClick={handleSubmitQuiz}
                        disabled={quizLoading}
                        id="submit-quiz-answers-btn"
                      >
                        {quizLoading ? 'Evaluating…' : 'Submit & Grade Assessment →'}
                      </button>
                    </div>
                  </div>
                </>
              ) : (
                /* Assessment Result view */
                <>
                  <div style={{ background: '#ecfdf5', border: '1px solid #a7f3d0', borderRadius: '12px', padding: '20px', textAlign: 'center' }}>
                    <span style={{ fontSize: '32px' }}>🎉</span>
                    <h3 style={{ margin: '8px 0 4px 0', color: '#065f46' }}>Assessment Evaluation Complete!</h3>
                    <div style={{ fontSize: '28px', fontWeight: 900, color: '#047857', margin: '8px 0' }}>
                      Score: {activeQuiz.result.percentage?.toFixed(1)}% ({activeQuiz.result.score} / {activeQuiz.result.maxScore})
                    </div>
                    <span className="badge-evidence badge-assessed" style={{ fontSize: '13px', padding: '6px 14px' }}>
                      Granted Skill Level: {activeQuiz.result.verifiedLevel}
                    </span>
                    <p style={{ fontSize: '13px', color: '#047857', marginTop: '12px' }}>
                      {activeQuiz.result.feedback || 'Your technical skill has been verified with an ASSESSED evidence tier on your SPARS profile.'}
                    </p>
                  </div>

                  {activeQuiz.result.detailedReview?.length > 0 && (
                    <div>
                      <h4 style={{ margin: '16px 0 8px 0', fontSize: '14px', color: '#1e293b' }}>Detailed Question Review:</h4>
                      <div className="quiz-question-container">
                        {activeQuiz.result.detailedReview.map((rev, idx) => (
                          <div
                            key={idx}
                            className="quiz-question-box"
                            style={{ borderLeft: `4px solid ${rev.isCorrect ? '#10b981' : '#ef4444'}` }}
                          >
                            <div className="quiz-question-text">
                              <span style={{ color: rev.isCorrect ? '#10b981' : '#ef4444', marginRight: '6px' }}>
                                {rev.isCorrect ? '✓' : '✕'} Q{idx + 1}:
                              </span>
                              {rev.questionText}
                            </div>
                            <div style={{ fontSize: '12px', color: '#334155', display: 'flex', flexDirection: 'column', gap: '4px' }}>
                              <span>Your answer: <b>{rev.userChoice}</b></span>
                              {!rev.isCorrect && (
                                <span style={{ color: '#047857' }}>Correct answer: <b>{rev.correctChoice}</b></span>
                              )}
                              <span style={{ color: '#64748b', fontStyle: 'italic', marginTop: '4px' }}>
                                💡 {rev.explanation}
                              </span>
                            </div>
                          </div>
                        ))}
                      </div>
                    </div>
                  )}

                  <div style={{ textAlign: 'right', marginTop: '16px' }}>
                    <button
                      type="button"
                      className="btn-primary"
                      onClick={() => setActiveQuiz(null)}
                      id="close-quiz-modal-btn"
                    >
                      Close & Return to Dashboard
                    </button>
                  </div>
                </>
              )}
            </div>
          </div>
        </div>
      )}

      {/* Logout Confirmation Dialog */}
      {showLogoutConfirm && (
        <div className="confirm-modal-overlay" role="dialog" aria-modal="true" aria-labelledby="logout-confirm-title">
          <div className="confirm-modal-card">
            <div className="confirm-modal-icon-badge">🚪</div>
            <h3 className="confirm-modal-title" id="logout-confirm-title">Confirm Sign Out</h3>
            <p className="confirm-modal-text">
              Are you sure you want to sign out of <strong>SPARS</strong>? Your active session token will be revoked
              on the server and sensitive cached data will be cleared from your browser.
            </p>
            <div className="confirm-modal-actions">
              <button
                type="button"
                className="btn-secondary"
                onClick={() => setShowLogoutConfirm(false)}
                disabled={authLoading}
                id="cancel-logout-btn"
              >
                Cancel
              </button>
              <button
                type="button"
                className="btn-danger"
                onClick={handleLogoutConfirm}
                disabled={authLoading}
                id="confirm-logout-btn"
              >
                {authLoading ? 'Signing Out…' : 'Sign Out'}
              </button>
            </div>
          </div>
        </div>
      )}



      {/* Account & Security Modal */}
      {showAccountSecurityModal && currentUser && (
        <div className="modal-overlay" role="dialog" aria-modal="true" aria-labelledby="acc-sec-title">
          <div className="modal-content" style={{ maxWidth: '520px' }}>
            <div className="modal-header">
              <h3 id="acc-sec-title">Account & Security Profile</h3>
              <button
                type="button"
                className="modal-close-btn"
                onClick={() => setShowAccountSecurityModal(false)}
                aria-label="Close modal"
              >
                ✕
              </button>
            </div>
            <div className="modal-body">
              {/* Profile Avatar Management Section */}
              <div className="modal-avatar-section">
                <div className="modal-avatar-preview" id="modal-avatar-preview">
                  {avatarPreviewUrl ? (
                    <img src={avatarPreviewUrl} alt="Avatar preview" className="profile-avatar-img" />
                  ) : resolveAvatarUrl(currentUser.avatarUrl) ? (
                    <img src={resolveAvatarUrl(currentUser.avatarUrl)} alt={currentUser.fullName} className="profile-avatar-img" />
                  ) : (
                    currentUser.fullName ? currentUser.fullName.split(' ').map(n => n[0]).slice(0, 2).join('').toUpperCase() : 'U'
                  )}
                </div>

                <div className="modal-avatar-controls">
                  <h4 className="modal-avatar-controls-title">Profile Picture</h4>
                  <p className="modal-avatar-controls-subtitle">
                    {avatarFile
                      ? `Selected: ${avatarFile.name} (${Math.round(avatarFile.size / 1024)} KB) - Preview ready`
                      : 'JPEG, PNG, or WebP images up to 10 MB.'}
                  </p>

                  {avatarError && (
                    <div className="form-error" role="alert" style={{ margin: 0, padding: '4px 8px', fontSize: '12px' }}>
                      {avatarError}
                    </div>
                  )}

                  <input
                    type="file"
                    ref={avatarInputRef}
                    style={{ display: 'none' }}
                    accept="image/jpeg,image/png,image/webp"
                    onChange={handleAvatarFileSelect}
                    disabled={avatarUploading || avatarRemoving}
                    id="avatar-file-input"
                  />

                  <div className="modal-avatar-btn-row">
                    {avatarFile ? (
                      <>
                        <button
                          type="button"
                          className="btn-primary btn-sm"
                          onClick={handleConfirmAvatarUpload}
                          disabled={avatarUploading}
                          id="confirm-avatar-upload-btn"
                        >
                          {avatarUploading ? 'Uploading...' : '✓ Save Picture'}
                        </button>
                        <button
                          type="button"
                          className="btn-secondary btn-sm"
                          onClick={handleCancelAvatarSelection}
                          disabled={avatarUploading}
                          id="cancel-avatar-btn"
                        >
                          Cancel
                        </button>
                      </>
                    ) : (
                      <>
                        <button
                          type="button"
                          className="btn-secondary btn-sm"
                          onClick={() => avatarInputRef.current?.click()}
                          disabled={avatarUploading || avatarRemoving}
                          id="upload-avatar-trigger-btn"
                        >
                          {currentUser.avatarUrl ? '🔄 Replace Picture' : '📤 Upload Picture'}
                        </button>
                        {currentUser.avatarUrl && (
                          <button
                            type="button"
                            className="btn-danger-outline btn-sm"
                            onClick={handleRemoveAvatar}
                            disabled={avatarUploading || avatarRemoving}
                            id="remove-avatar-btn"
                          >
                            {avatarRemoving ? 'Removing...' : '🗑️ Remove Picture'}
                          </button>
                        )}
                      </>
                    )}
                  </div>
                </div>
              </div>

              {isEditingProfile ? (
                <form onSubmit={handleSavePersonalDetails} className="edit-personal-details-form" id="edit-personal-details-form">
                  {profileEditError && (
                    <div className="form-error" role="alert" style={{ margin: 0 }}>
                      {profileEditError}
                    </div>
                  )}

                  <div className="form-group">
                    <label htmlFor="edit-fullName">Full Name <span className="req-star">*</span></label>
                    <input
                      id="edit-fullName"
                      type="text"
                      value={profileEditForm.fullName}
                      onChange={(e) => setProfileEditForm({ ...profileEditForm, fullName: e.target.value })}
                      required
                      maxLength={100}
                      placeholder="e.g. John Doe"
                      disabled={profileEditSaving}
                    />
                    <small className="input-hint">Display name changes are limited to once per rolling 24-hour window.</small>
                  </div>

                  <div className="form-group">
                    <label htmlFor="edit-phone">Contact Phone</label>
                    <input
                      id="edit-phone"
                      type="tel"
                      value={profileEditForm.phone}
                      onChange={(e) => setProfileEditForm({ ...profileEditForm, phone: e.target.value })}
                      maxLength={30}
                      placeholder="e.g. +1 555-0199 or 9876543210"
                      disabled={profileEditSaving}
                    />
                    <small className="input-hint">Used for official institutional and verification notices.</small>
                  </div>

                  <div className="form-group">
                    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                      <label htmlFor="edit-bio">
                        Personal Bio <span className="opt-tag">(Optional)</span>
                      </label>
                      <span
                        className={`char-counter ${(profileEditForm.bio?.length || 0) >= 480 ? 'warn' : ''}`}
                        id="bio-char-counter"
                      >
                        {profileEditForm.bio?.length || 0} / 500
                      </span>
                    </div>
                    <textarea
                      id="edit-bio"
                      rows={4}
                      value={profileEditForm.bio}
                      onChange={(e) => {
                        if (e.target.value.length <= 500) {
                          setProfileEditForm({ ...profileEditForm, bio: e.target.value });
                        }
                      }}
                      maxLength={500}
                      placeholder="Share a concise professional summary of your background, technical interests, or career objectives (max 500 characters)..."
                      disabled={profileEditSaving}
                    />
                    <small className="input-hint">Maximum 500 characters. Persisted securely to your student record.</small>
                  </div>

                  <div className="form-group">
                    <label htmlFor="edit-email-readonly">Primary Email</label>
                    <input
                      id="edit-email-readonly"
                      type="email"
                      value={currentUser.email}
                      disabled
                      style={{ opacity: 0.7, cursor: 'not-allowed' }}
                    />
                    <small className="input-hint">Email is linked to your authentication credentials and cannot be modified directly.</small>
                  </div>

                  <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '10px', marginTop: '10px' }}>
                    <button
                      type="button"
                      className="btn-secondary"
                      onClick={() => { setIsEditingProfile(false); setProfileEditError(''); }}
                      disabled={profileEditSaving}
                    >
                      Cancel
                    </button>
                    <button
                      type="submit"
                      className="btn-primary"
                      id="save-personal-details-btn"
                      disabled={profileEditSaving}
                    >
                      {profileEditSaving ? 'Saving Changes...' : '💾 Save Changes'}
                    </button>
                  </div>
                </form>
              ) : (
                <>
                  <div className="account-security-card">
                    <div className="account-field-row">
                      <span className="account-field-label">Student ID</span>
                      <span className="account-field-value">#{currentUser.id}</span>
                    </div>
                    <div className="account-field-row">
                      <span className="account-field-label">Full Name</span>
                      <span className="account-field-value" id="view-full-name">{currentUser.fullName}</span>
                    </div>
                    <div className="account-field-row">
                      <span className="account-field-label">Primary Email</span>
                      <div style={{ display: 'flex', alignItems: 'center', gap: '8px' }}>
                        <span className="account-field-value" id="view-email">{currentUser.email}</span>
                        <button
                          type="button"
                          className="btn-secondary btn-sm"
                          style={{ padding: '2px 8px', fontSize: '11px' }}
                          onClick={() => handleOpenContactModal('EMAIL')}
                          id="trigger-change-email-btn"
                          title="Change registered email via OTP verification"
                        >
                          🔐 Change
                        </button>
                      </div>
                    </div>
                    <div className="account-field-row">
                      <span className="account-field-label">Contact Phone</span>
                      <div style={{ display: 'flex', alignItems: 'center', gap: '8px' }}>
                        <span className="account-field-value" id="view-phone">{currentUser.phone || 'Not provided'}</span>
                        <button
                          type="button"
                          className="btn-secondary btn-sm"
                          style={{ padding: '2px 8px', fontSize: '11px' }}
                          onClick={() => handleOpenContactModal('PHONE')}
                          id="trigger-change-phone-btn"
                          title="Change registered phone via OTP verification"
                        >
                          🔐 Change
                        </button>
                      </div>
                    </div>
                    <div className="account-field-row vertical">
                      <span className="account-field-label">Personal Bio</span>
                      <div className="bio-display-box" id="view-bio">
                        {currentUser.bio ? (
                          currentUser.bio
                        ) : (
                          <span className="muted-italic">No bio provided yet. Click "Edit Personal Details" below to introduce yourself.</span>
                        )}
                      </div>
                    </div>
                    <div className="account-field-row">
                      <span className="account-field-label">Security Role</span>
                      <span className="account-field-value">{currentUser.role}</span>
                    </div>
                    <div className="account-field-row">
                      <span className="account-field-label">Authentication Provider</span>
                      <span className="account-field-value">{currentUser.authProvider || 'LOCAL'}</span>
                    </div>
                    <div className="account-field-row">
                      <span className="account-field-label">Account Status</span>
                      <span className="account-field-value" style={{ color: currentUser.status === 'ACTIVE' ? '#16a34a' : '#dc2626' }}>
                        {currentUser.status || 'ACTIVE'}
                      </span>
                    </div>
                  </div>

                  <p style={{ fontSize: '12px', color: 'var(--text-muted)', margin: 0 }}>
                    Passkeys and third-party provider links are cryptographically protected and subject to token revocation upon sign out.
                  </p>

                  <div className="account-modal-actions">
                    <button
                      type="button"
                      className="btn-primary"
                      onClick={handleStartEditProfile}
                      id="edit-personal-details-btn"
                    >
                      ✏️ Edit Personal Details
                    </button>
                    <button
                      type="button"
                      className="btn-secondary"
                      onClick={() => setShowAccountSecurityModal(false)}
                      id="close-account-modal-btn"
                    >
                      Close
                    </button>
                  </div>
                </>
              )}
            </div>
          </div>
        </div>
      )}

      {/* Contact Verification OTP Modal */}
      {showContactModal && (
        <div className="modal-overlay" onClick={() => !contactLoading && setShowContactModal(false)}>
          <div
            className="modal-card"
            style={{ maxWidth: '480px', width: '100%' }}
            onClick={(e) => e.stopPropagation()}
            role="dialog"
            aria-modal="true"
            aria-labelledby="contact-otp-modal-title"
          >
            <div className="modal-header">
              <h3 id="contact-otp-modal-title">
                {contactChangeType === 'EMAIL' ? '🔐 Change Registered Email' : '📱 Change Contact Phone'}
              </h3>
              <button
                type="button"
                className="modal-close-btn"
                onClick={() => !contactLoading && setShowContactModal(false)}
                disabled={contactLoading}
                aria-label="Close dialog"
              >
                &times;
              </button>
            </div>

            <div className="modal-body" style={{ display: 'flex', flexDirection: 'column', gap: '14px' }}>
              {contactError && (
                <div className="form-error" role="alert" style={{ margin: 0 }}>
                  {contactError}
                </div>
              )}

              {contactStep === 'INPUT' ? (
                <form onSubmit={handleRequestContactOtp} style={{ display: 'flex', flexDirection: 'column', gap: '14px' }}>
                  <p style={{ fontSize: '13px', color: 'var(--text-muted)', margin: 0 }}>
                    To protect your account, modifying your {contactChangeType === 'EMAIL' ? 'email address' : 'mobile number'} requires OTP verification dispatched to your currently registered contact: <strong>{contactChangeType === 'EMAIL' ? currentUser.email : (currentUser.phone || currentUser.email)}</strong>.
                  </p>

                  <div className="form-group" style={{ margin: 0 }}>
                    <label htmlFor="new-contact-input">
                      New {contactChangeType === 'EMAIL' ? 'Email Address' : 'Phone Number'} <span className="req-star">*</span>
                    </label>
                    <input
                      id="new-contact-input"
                      type={contactChangeType === 'EMAIL' ? 'email' : 'tel'}
                      value={newContactValue}
                      onChange={(e) => setNewContactValue(e.target.value)}
                      required
                      placeholder={contactChangeType === 'EMAIL' ? 'e.g. new.student@spars.edu' : 'e.g. +1 555-0199 or 9876543210'}
                      disabled={contactLoading}
                      autoFocus
                    />
                  </div>

                  <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '10px', marginTop: '6px' }}>
                    <button
                      type="button"
                      className="btn-secondary"
                      onClick={() => setShowContactModal(false)}
                      disabled={contactLoading}
                    >
                      Cancel
                    </button>
                    <button
                      type="submit"
                      className="btn-primary"
                      id="request-contact-otp-btn"
                      disabled={contactLoading || !newContactValue.trim()}
                    >
                      {contactLoading ? 'Generating Code...' : '📨 Send Verification Code'}
                    </button>
                  </div>
                </form>
              ) : (
                <form onSubmit={handleVerifyContactOtp} style={{ display: 'flex', flexDirection: 'column', gap: '14px' }}>
                  <div style={{ padding: '10px 12px', background: 'var(--bg-subtle, rgba(0,0,0,0.03))', borderRadius: '6px', fontSize: '13px' }}>
                    <div>Target: <strong>{newContactValue}</strong></div>
                    <div>Sent to: <strong>{contactInfo?.currentContactMasked || 'Registered contact'}</strong></div>
                    {!contactInfo?.providerConfigured && (
                      <div style={{ marginTop: '6px', fontSize: '12px', color: 'var(--text-muted)', fontStyle: 'italic' }}>
                        ℹ️ Delivery provider is unconfigured in this environment. The generated test code has been logged to the server terminal.
                      </div>
                    )}
                  </div>

                  <div className="form-group" style={{ margin: 0 }}>
                    <label htmlFor="contact-otp-input">Enter 6-Digit Verification Code <span className="req-star">*</span></label>
                    <input
                      id="contact-otp-input"
                      type="text"
                      inputMode="numeric"
                      pattern="[0-9]*"
                      maxLength={6}
                      value={contactOtpCode}
                      onChange={(e) => setContactOtpCode(e.target.value.replace(/\D/g, ''))}
                      required
                      placeholder="123456"
                      disabled={contactLoading}
                      style={{ letterSpacing: '4px', fontSize: '18px', textAlign: 'center', fontWeight: 'bold' }}
                      autoFocus
                    />
                  </div>

                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginTop: '6px' }}>
                    <button
                      type="button"
                      className="btn-secondary btn-sm"
                      onClick={handleRequestContactOtp}
                      disabled={contactLoading || contactCooldownRemaining > 0}
                      id="resend-contact-otp-btn"
                    >
                      {contactCooldownRemaining > 0 ? `Resend code in ${contactCooldownRemaining}s` : '🔄 Resend Code'}
                    </button>

                    <div style={{ display: 'flex', gap: '10px' }}>
                      <button
                        type="button"
                        className="btn-secondary"
                        onClick={() => setContactStep('INPUT')}
                        disabled={contactLoading}
                      >
                        Back
                      </button>
                      <button
                        type="submit"
                        className="btn-primary"
                        id="verify-contact-otp-btn"
                        disabled={contactLoading || contactOtpCode.trim().length !== 6}
                      >
                        {contactLoading ? 'Verifying...' : '✓ Verify & Update'}
                      </button>
                    </div>
                  </div>
                </form>
              )}
            </div>
          </div>
        </div>
      )}

      {/* Liquid I.V. Reference Responsive SPARS Footer */}
      <Footer
        currentUser={currentUser}
        onNavigateHome={() => {
          window.scrollTo({ top: 0, behavior: 'smooth' });
        }}
        onNavigateDashboard={() => {
          if (currentUser) {
            window.scrollTo({ top: 0, behavior: 'smooth' });
          } else {
            setAuthMode('login');
            window.scrollTo({ top: 0, behavior: 'smooth' });
          }
        }}
        onSwitchToLogin={() => {
          setAuthMode('login');
          window.scrollTo({ top: 0, behavior: 'smooth' });
        }}
      />
    </div>
  );
}
