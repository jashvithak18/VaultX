import React, { useState, useEffect } from 'react';
import { useAuth } from '../../hooks/useAuth';
import { api } from '../../services/api';
import type { ApiResponseEnvelope as ApiResponse } from '../../types/auth';
import type { UserDashboardData, CustomerProfile, AdminMetrics, Transaction, Account } from '../../types/banking';
import { motion, AnimatePresence } from 'framer-motion';
import {
  LogOut,
  ShieldCheck,
  Activity,
  Calendar,
  Plus,
  Send,
  Landmark,
  Wallet,
  CheckCircle,
  AlertTriangle,
  RefreshCw,
  Bell,
  Search,
  Download,
  Key,
  Database,
  Layers,
  Moon,
  Sun,
  Trash2,
  Check
} from 'lucide-react';

interface LoginSession {
  id: string;
  email: string;
  ipAddress: string;
  userAgent: string;
  loginStatus: string;
  createdAt: string;
}

export const Dashboard: React.FC = () => {
  const { user, logout } = useAuth();
  
  // Dashboard & Profile data states
  const [dashboardData, setDashboardData] = useState<UserDashboardData | null>(null);
  const [profile, setProfile] = useState<CustomerProfile | null>(null);
  const [adminMetrics, setAdminMetrics] = useState<AdminMetrics | null>(null);
  
  // Custom alerts/notifications states
  const [notifications, setNotifications] = useState<any[]>([]);
  const [unreadCount, setUnreadCount] = useState<number>(0);
  const [loginSessions, setLoginSessions] = useState<LoginSession[]>([]);

  // Navigation tab & theme states
  const [activeTab, setActiveTab] = useState<'HOME' | 'TRANSFERS' | 'NOTIFICATIONS' | 'SECURITY' | 'ADMIN'>('HOME');
  const [isDarkMode, setIsDarkMode] = useState<boolean>(() => {
    return localStorage.getItem('vaultx_theme') === 'dark';
  });

  // Global search states
  const [searchQuery, setSearchQuery] = useState<string>('');
  const [searchResults, setSearchResults] = useState<any>(null);
  const [searchLoading, setSearchLoading] = useState<boolean>(false);
  const [showSearchOverlay, setShowSearchOverlay] = useState<boolean>(false);

  // Loading & error trackers
  const [loading, setLoading] = useState<boolean>(true);
  const [error, setError] = useState<string>('');
  const [currentTime, setCurrentTime] = useState<string>('');
  
  // Dialog/Form triggers
  const [walletMode, setWalletMode] = useState<'DEPOSIT' | 'WITHDRAW' | null>(null);
  const [walletAmount, setWalletAmount] = useState<string>('');
  const [walletRemarks, setWalletRemarks] = useState<string>('');
  const [walletError, setWalletError] = useState<string>('');
  const [walletSuccess, setWalletSuccess] = useState<string>('');
  
  // Account opening form states
  const [openAccountType, setOpenAccountType] = useState<'SAVINGS' | 'CURRENT' | 'BUSINESS' | 'JOINT'>('SAVINGS');
  const [openAccountCurrency, setOpenAccountCurrency] = useState<string>('USD');
  const [accountError, setAccountError] = useState<string>('');
  const [accountSuccess, setAccountSuccess] = useState<string>('');
  
  // Money transfer form states
  const [transferSource, setTransferSource] = useState<string>('');
  const [transferDest, setTransferDest] = useState<string>('');
  const [transferAmount, setTransferAmount] = useState<string>('');
  const [transferRemarks, setTransferRemarks] = useState<string>('');
  const [transferError, setTransferError] = useState<string>('');
  const [transferSuccess, setTransferSuccess] = useState<string>('');
  
  // Change Password states
  const [oldPassword, setOldPassword] = useState<string>('');
  const [newPassword, setNewPassword] = useState<string>('');
  const [confirmPassword, setConfirmPassword] = useState<string>('');
  const [passwordError, setPasswordError] = useState<string>('');
  const [passwordSuccess, setPasswordSuccess] = useState<string>('');

  // OTP Verification states
  const [emailOtp, setEmailOtp] = useState<string>('');
  const [showEmailOtp, setShowEmailOtp] = useState<boolean>(false);
  const [phoneInput, setPhoneInput] = useState<string>('');
  const [phoneOtp, setPhoneOtp] = useState<string>('');
  const [showPhoneOtp, setShowPhoneOtp] = useState<boolean>(false);
  const [verificationError, setVerificationError] = useState<string>('');
  const [verificationSuccess, setVerificationSuccess] = useState<string>('');

  // Transaction Filters
  const [filterType, setFilterType] = useState<string>('ALL');
  const [filterSearch, setFilterSearch] = useState<string>('');

  const isAdmin = user?.roles.includes('ROLE_ADMIN') || false;

  const toggleTheme = () => {
    setIsDarkMode(prev => {
      const nextTheme = !prev;
      localStorage.setItem('vaultx_theme', nextTheme ? 'dark' : 'light');
      return nextTheme;
    });
  };

  const fetchUserData = async () => {
    try {
      // Fetch user profile status
      const profileRes = await api.get<ApiResponse<CustomerProfile>>('/customers/profile');
      if (profileRes.data.success) {
        setProfile(profileRes.data.data);
        if (profileRes.data.data.phone) {
          setPhoneInput(profileRes.data.data.phone);
        }
      }

      // Fetch user account and wallet data
      const dashboardRes = await api.get<ApiResponse<UserDashboardData>>('/dashboard/user');
      if (dashboardRes.data.success) {
        setDashboardData(dashboardRes.data.data);
        if (dashboardRes.data.data.accounts.length > 0 && !transferSource) {
          setTransferSource(dashboardRes.data.data.accounts[0].accountNumber);
        }
      }

      // Fetch login history logs
      const loginRes = await api.get<ApiResponse<LoginSession[]>>('/customers/login-sessions');
      if (loginRes.data.success) {
        setLoginSessions(loginRes.data.data);
      }
    } catch (err: any) {
      logError('Failed to synchronize client banking dashboard data.', err);
    }
  };

  const fetchNotifications = async () => {
    try {
      const listRes = await api.get<ApiResponse<any[]>>('/notifications');
      if (listRes.data.success) {
        setNotifications(listRes.data.data);
      }
      const countRes = await api.get<ApiResponse<number>>('/notifications/unread-count');
      if (countRes.data.success) {
        setUnreadCount(countRes.data.data);
      }
    } catch (err: any) {
      console.error('Failed to sync notifications', err);
    }
  };

  const fetchAdminData = async () => {
    if (!isAdmin) return;
    try {
      const adminRes = await api.get<ApiResponse<AdminMetrics>>('/dashboard/admin');
      if (adminRes.data.success) {
        setAdminMetrics(adminRes.data.data);
      }
    } catch (err: any) {
      logError('Failed to fetch admin metrics.', err);
    }
  };

  const logError = (customMsg: string, err: any) => {
    const apiError = err.response?.data?.message || err.message || '';
    setError(`${customMsg} ${apiError}`);
  };

  const triggerRefresh = async () => {
    setError('');
    await Promise.all([fetchUserData(), fetchNotifications(), fetchAdminData()]);
  };

  useEffect(() => {
    const initialize = async () => {
      setLoading(true);
      await Promise.all([fetchUserData(), fetchNotifications(), fetchAdminData()]);
      setLoading(false);
    };

    initialize();

    // Clock
    const timer = setInterval(() => {
      const date = new Date();
      setCurrentTime(date.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', second: '2-digit' }));
    }, 1000);

    return () => clearInterval(timer);
  }, []);

  // Search trigger
  const handleGlobalSearch = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!searchQuery.trim()) return;
    setSearchLoading(true);
    try {
      const res = await api.get<ApiResponse<any>>(`/search?query=${encodeURIComponent(searchQuery)}`);
      if (res.data.success) {
        setSearchResults(res.data.data);
        setShowSearchOverlay(true);
      }
    } catch (err: any) {
      console.error(err);
    } finally {
      setSearchLoading(false);
    }
  };

  // Handlers
  const handleOpenAccount = async (e: React.FormEvent) => {
    e.preventDefault();
    setAccountError('');
    setAccountSuccess('');
    try {
      const res = await api.post<ApiResponse<any>>(
        `/accounts/open?type=${openAccountType}&currency=${openAccountCurrency}`
      );
      if (res.data.success) {
        setAccountSuccess(`Successfully opened new ${openAccountType.toLowerCase()} account: ${res.data.data.accountNumber}`);
        await fetchUserData();
        await fetchAdminData();
      }
    } catch (err: any) {
      setAccountError(err.response?.data?.message || 'Failed to open account. Ensure KYC is approved.');
    }
  };

  const handleWalletSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setWalletError('');
    setWalletSuccess('');
    if (!walletAmount || parseFloat(walletAmount) <= 0) {
      setWalletError('Amount must be positive');
      return;
    }
    try {
      const endpoint = walletMode === 'DEPOSIT' ? 'deposit' : 'withdraw';
      const res = await api.post<ApiResponse<any>>(
        `/wallets/${endpoint}?amount=${walletAmount}&remarks=${encodeURIComponent(walletRemarks || 'Wallet ' + endpoint.toLowerCase())}`
      );
      if (res.data.success) {
        setWalletSuccess(`Wallet ${endpoint.toLowerCase()} of $${walletAmount} successful!`);
        setWalletAmount('');
        setWalletRemarks('');
        setWalletMode(null);
        await fetchUserData();
        await fetchAdminData();
      }
    } catch (err: any) {
      setWalletError(err.response?.data?.message || 'Wallet transaction failed.');
    }
  };

  const handleTransferSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setTransferError('');
    setTransferSuccess('');
    if (!transferSource || !transferDest || !transferAmount || parseFloat(transferAmount) <= 0) {
      setTransferError('Please fill all fields with valid values');
      return;
    }
    try {
      const res = await api.post<ApiResponse<any>>('/transfers', {
        sourceAccountNumber: transferSource,
        destinationAccountNumber: transferDest,
        amount: parseFloat(transferAmount),
        remarks: transferRemarks
      });
      if (res.data.success) {
        setTransferSuccess(`Transfer of $${transferAmount} completed! Ref: ${res.data.data.reference}`);
        setTransferAmount('');
        setTransferRemarks('');
        await fetchUserData();
        await fetchNotifications();
        await fetchAdminData();
      }
    } catch (err: any) {
      setTransferError(err.response?.data?.message || 'Transfer transaction rejected.');
    }
  };

  const handleChangePassword = async (e: React.FormEvent) => {
    e.preventDefault();
    setPasswordError('');
    setPasswordSuccess('');
    if (newPassword !== confirmPassword) {
      setPasswordError('Passwords do not match');
      return;
    }
    try {
      const res = await api.post<ApiResponse<any>>('/customers/change-password', {
        oldPassword,
        newPassword
      });
      if (res.data.success) {
        setPasswordSuccess('Password successfully updated!');
        setOldPassword('');
        setNewPassword('');
        setConfirmPassword('');
      }
    } catch (err: any) {
      setPasswordError(err.response?.data?.message || 'Failed to update credentials.');
    }
  };

  // OTP triggers
  const triggerEmailVerification = async () => {
    setVerificationError('');
    setVerificationSuccess('');
    try {
      const res = await api.post<ApiResponse<any>>('/customers/email/verify/send');
      if (res.data.success) {
        setShowEmailOtp(true);
        setVerificationSuccess('Verification code sent to your email.');
      }
    } catch (err: any) {
      setVerificationError(err.response?.data?.message || 'Failed to dispatch email verification OTP.');
    }
  };

  const submitEmailOtp = async () => {
    setVerificationError('');
    setVerificationSuccess('');
    try {
      const res = await api.post<ApiResponse<any>>(`/customers/email/verify?code=${emailOtp}`);
      if (res.data.success) {
        setVerificationSuccess('Email verified successfully!');
        setShowEmailOtp(false);
        setEmailOtp('');
        await fetchUserData();
      }
    } catch (err: any) {
      setVerificationError(err.response?.data?.message || 'Invalid email OTP code.');
    }
  };

  const triggerPhoneVerification = async () => {
    setVerificationError('');
    setVerificationSuccess('');
    if (!phoneInput) {
      setVerificationError('Please enter a phone number first');
      return;
    }
    try {
      const res = await api.post<ApiResponse<any>>(`/customers/phone/verify/send?phone=${encodeURIComponent(phoneInput)}`);
      if (res.data.success) {
        setShowPhoneOtp(true);
        setVerificationSuccess('Verification code sent via SMS.');
      }
    } catch (err: any) {
      setVerificationError(err.response?.data?.message || 'Failed to send phone verification OTP.');
    }
  };

  const submitPhoneOtp = async () => {
    setVerificationError('');
    setVerificationSuccess('');
    try {
      const res = await api.post<ApiResponse<any>>(`/customers/phone/verify?code=${phoneOtp}`);
      if (res.data.success) {
        setVerificationSuccess('Phone verified successfully! KYC approved.');
        setShowPhoneOtp(false);
        setPhoneOtp('');
        await fetchUserData();
      }
    } catch (err: any) {
      setVerificationError(err.response?.data?.message || 'Invalid SMS OTP code.');
    }
  };

  // Notifications operations
  const handleMarkRead = async (id: string) => {
    try {
      const res = await api.post<ApiResponse<any>>(`/notifications/${id}/read`);
      if (res.data.success) {
        await fetchNotifications();
      }
    } catch (err) {
      console.error(err);
    }
  };

  const handleMarkAllRead = async () => {
    try {
      const res = await api.post<ApiResponse<any>>('/notifications/read-all');
      if (res.data.success) {
        await fetchNotifications();
      }
    } catch (err) {
      console.error(err);
    }
  };

  const handleDeleteNotification = async (id: string) => {
    try {
      const res = await api.delete<ApiResponse<any>>(`/notifications/${id}`);
      if (res.data.success) {
        await fetchNotifications();
      }
    } catch (err) {
      console.error(err);
    }
  };

  // CSV Statement Exporter
  const handleDownloadCsv = async (accountNumber: string) => {
    try {
      const response = await api.get(`/reports/statement/csv?accountNumber=${accountNumber}`, {
        responseType: 'blob'
      });
      const blob = new Blob([response.data], { type: 'text/csv' });
      const url = window.URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      link.setAttribute('download', `statement_${accountNumber}.csv`);
      document.body.appendChild(link);
      link.click();
      link.remove();
    } catch (err: any) {
      console.error('Failed to export statement', err);
      alert('Failed to generate CSV download statement.');
    }
  };

  // Admin locking profile trigger
  const handleLockAccountToggle = async (email: string, isLocked: boolean) => {
    try {
      const endpoint = isLocked ? 'reactivate' : 'deactivate';
      const param = isLocked ? `email=${email}` : `email=${email}&reason=AdminManualLock`;
      const res = await api.post<ApiResponse<any>>(`/customers/${endpoint}?${param}`);
      if (res.data.success) {
        await handleGlobalSearch({ preventDefault: () => {} } as any);
        await fetchAdminData();
      }
    } catch (err: any) {
      alert(err.response?.data?.message || 'Operation failed');
    }
  };

  // Custom Chart Plotter (Real CSS-SVG plotting)
  const renderSVGChart = () => {
    if (!dashboardData || dashboardData.recentTransactions.length === 0) {
      return (
        <div className="h-48 flex items-center justify-center border border-dashed border-slate-200 dark:border-slate-800 rounded-lg text-slate-400">
          No transactions available.
        </div>
      );
    }

    const sorted = [...dashboardData.recentTransactions].reverse();
    const maxVal = Math.max(...sorted.map(t => t.amount), 100);
    const height = 150;
    const width = 450;
    const padding = 20;

    const points = sorted.map((t, idx) => {
      const x = padding + (idx * (width - padding * 2)) / Math.max(sorted.length - 1, 1);
      const y = height - padding - (t.amount * (height - padding * 2)) / maxVal;
      return `${x},${y}`;
    }).join(' ');

    return (
      <div className="w-full overflow-hidden">
        <svg viewBox={`0 0 ${width} ${height}`} className="w-full h-48 text-slate-300 dark:text-slate-700">
          {/* Grid lines */}
          <line x1={padding} y1={padding} x2={width - padding} y2={padding} stroke="currentColor" strokeDasharray="3 3" strokeWidth="0.5" />
          <line x1={padding} y1={height / 2} x2={width - padding} y2={height / 2} stroke="currentColor" strokeDasharray="3 3" strokeWidth="0.5" />
          <line x1={padding} y1={height - padding} x2={width - padding} y2={height - padding} stroke="currentColor" strokeWidth="0.5" />
          
          {/* Area under curve */}
          {sorted.length > 1 && (
            <polygon
              points={`${padding},${height - padding} ${points} ${width - padding},${height - padding}`}
              fill="rgba(15, 23, 42, 0.05)"
              className="dark:fill-slate-100/5"
            />
          )}

          {/* Plotting Line */}
          {sorted.length > 1 ? (
            <polyline
              fill="none"
              stroke="rgb(15, 23, 42)"
              strokeWidth="2.5"
              className="dark:stroke-slate-100"
              points={points}
            />
          ) : (
            <circle cx={width/2} cy={height/2} r="4" fill="currentColor" />
          )}

          {/* Tooltip points */}
          {sorted.map((t, idx) => {
            const x = padding + (idx * (width - padding * 2)) / Math.max(sorted.length - 1, 1);
            const y = height - padding - (t.amount * (height - padding * 2)) / maxVal;
            return (
              <circle
                key={t.id}
                cx={x}
                cy={y}
                r="3.5"
                className="fill-slate-900 dark:fill-white hover:r-5 transition-all cursor-pointer"
              >
                <title>{`$${t.amount.toFixed(2)} - ${t.transactionType}`}</title>
              </circle>
            );
          })}
        </svg>
        <div className="flex justify-between text-[10px] text-slate-400 font-semibold px-4 pt-2">
          <span>Oldest Activity</span>
          <span>Latest Activity</span>
        </div>
      </div>
    );
  };

  // Filters transactions
  const filteredTransactions = dashboardData?.recentTransactions.filter(tx => {
    const typeMatch = filterType === 'ALL' || tx.transactionType === filterType;
    const searchMatch = !filterSearch || 
      tx.reference.toLowerCase().includes(filterSearch.toLowerCase()) ||
      (tx.remarks && tx.remarks.toLowerCase().includes(filterSearch.toLowerCase()));
    return typeMatch && searchMatch;
  }) || [];

  const themeClasses = isDarkMode 
    ? 'dark bg-slate-950 text-slate-100' 
    : 'bg-slate-50 text-slate-900';

  if (loading) {
    return (
      <div className={`min-h-screen flex items-center justify-center ${isDarkMode ? 'bg-slate-950 text-slate-100' : 'bg-slate-50 text-slate-900'}`}>
        <div className="flex flex-col items-center space-y-4">
          <RefreshCw className="w-8 h-8 animate-spin text-slate-800 dark:text-slate-100" />
          <p className="text-sm font-semibold text-slate-500">Synchronizing VaultX core ledger accounts...</p>
        </div>
      </div>
    );
  }

  return (
    <div className={`min-h-screen flex flex-col font-sans transition-all duration-300 ${themeClasses}`}>
      
      {/* Top Header */}
      <header className="border-b border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900 sticky top-0 z-50 px-6 py-4 flex items-center justify-between shadow-sm">
        <div className="flex items-center space-x-3">
          <div className="bg-slate-950 dark:bg-white text-white dark:text-slate-950 p-1.5 rounded-lg">
            <ShieldCheck className="w-5 h-5" />
          </div>
          <span className="text-lg font-bold tracking-tight text-slate-950 dark:text-white">Vault<span className="text-slate-500">X</span></span>
          <span className="hidden md:inline-block px-2.5 py-0.5 text-[10px] font-semibold bg-slate-100 dark:bg-slate-800 text-slate-600 dark:text-slate-300 rounded border border-slate-200 dark:border-slate-700 uppercase tracking-widest">
            Production Ready
          </span>
        </div>

        {/* Global Search Bar */}
        <form onSubmit={handleGlobalSearch} className="hidden md:flex items-center relative w-72">
          <input
            type="text"
            placeholder="Search accounts, reference tags..."
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
            className="w-full pl-9 pr-4 py-1.5 border border-slate-200 dark:border-slate-700 rounded-lg text-xs bg-slate-50 dark:bg-slate-800 focus:bg-white focus:outline-none focus:ring-1 focus:ring-slate-950 dark:focus:ring-white transition-all text-slate-900 dark:text-white"
          />
          <Search className="w-4 h-4 text-slate-400 absolute left-3" />
          {searchLoading && <RefreshCw className="w-3.5 h-3.5 absolute right-3 animate-spin text-slate-400" />}
        </form>

        <div className="flex items-center space-x-3">
          {/* Sync Button */}
          <button
            onClick={triggerRefresh}
            className="p-2 text-slate-500 hover:text-slate-900 dark:text-slate-400 dark:hover:text-white hover:bg-slate-100 dark:hover:bg-slate-800 rounded-lg cursor-pointer"
            title="Sync Ledger Data"
          >
            <RefreshCw className="w-4.5 h-4.5" />
          </button>

          {/* Light/Dark Toggle */}
          <button
            onClick={toggleTheme}
            className="p-2 text-slate-500 hover:text-slate-900 dark:text-slate-400 dark:hover:text-white hover:bg-slate-100 dark:hover:bg-slate-800 rounded-lg cursor-pointer"
            title="Toggle theme mode"
          >
            {isDarkMode ? <Sun className="w-4.5 h-4.5" /> : <Moon className="w-4.5 h-4.5" />}
          </button>

          {/* Alert Center Trigger */}
          <button
            onClick={() => setActiveTab('NOTIFICATIONS')}
            className="p-2 text-slate-500 hover:text-slate-900 dark:text-slate-400 dark:hover:text-white hover:bg-slate-100 dark:hover:bg-slate-800 rounded-lg relative cursor-pointer"
          >
            <Bell className="w-4.5 h-4.5" />
            {unreadCount > 0 && (
              <span className="absolute top-1.5 right-1.5 bg-rose-500 text-white font-extrabold text-[8px] px-1 rounded-full animate-pulse">
                {unreadCount}
              </span>
            )}
          </button>

          <div className="h-6 w-px bg-slate-200 dark:bg-slate-800 hidden sm:block"></div>

          <div className="hidden sm:flex flex-col text-right">
            <span className="text-xs font-semibold text-slate-900 dark:text-slate-100">{user?.firstName} {user?.lastName}</span>
            <span className="text-[10px] text-slate-500 font-medium">{user?.email}</span>
          </div>

          <button
            onClick={logout}
            className="px-3.5 py-1.5 rounded-lg text-slate-600 dark:text-slate-400 hover:text-slate-950 dark:hover:text-white hover:bg-slate-100 dark:hover:bg-slate-800 border border-transparent hover:border-slate-200 dark:hover:border-slate-700 transition-all flex items-center space-x-1.5 text-xs font-semibold cursor-pointer"
          >
            <LogOut className="w-4 h-4" />
            <span className="hidden sm:inline">Logout</span>
          </button>
        </div>
      </header>

      {/* Tabs Navigation Header */}
      <nav className="bg-white dark:bg-slate-900 border-b border-slate-200 dark:border-slate-800 px-6 flex items-center space-x-6 text-xs font-semibold">
        <button
          onClick={() => { setActiveTab('HOME'); setError(''); }}
          className={`py-3.5 border-b-2 cursor-pointer transition-colors uppercase tracking-wider ${activeTab === 'HOME' ? 'border-slate-900 dark:border-white text-slate-900 dark:text-white' : 'border-transparent text-slate-500 hover:text-slate-900'}`}
        >
          Overview
        </button>
        <button
          onClick={() => { setActiveTab('TRANSFERS'); setError(''); }}
          className={`py-3.5 border-b-2 cursor-pointer transition-colors uppercase tracking-wider ${activeTab === 'TRANSFERS' ? 'border-slate-900 dark:border-white text-slate-900 dark:text-white' : 'border-transparent text-slate-500 hover:text-slate-900'}`}
        >
          Transfers & CSV Statements
        </button>
        <button
          onClick={() => { setActiveTab('NOTIFICATIONS'); setError(''); }}
          className={`py-3.5 border-b-2 cursor-pointer transition-colors uppercase tracking-wider ${activeTab === 'NOTIFICATIONS' ? 'border-slate-900 dark:border-white text-slate-900 dark:text-white' : 'border-transparent text-slate-500 hover:text-slate-900'}`}
        >
          Inbox Alerts ({unreadCount})
        </button>
        <button
          onClick={() => { setActiveTab('SECURITY'); setError(''); }}
          className={`py-3.5 border-b-2 cursor-pointer transition-colors uppercase tracking-wider ${activeTab === 'SECURITY' ? 'border-slate-900 dark:border-white text-slate-900 dark:text-white' : 'border-transparent text-slate-500 hover:text-slate-900'}`}
        >
          Security & Devices
        </button>
        {isAdmin && (
          <button
            onClick={() => { setActiveTab('ADMIN'); setError(''); }}
            className={`py-3.5 border-b-2 cursor-pointer transition-colors uppercase tracking-wider ${activeTab === 'ADMIN' ? 'border-slate-900 dark:border-white text-slate-900 dark:text-white' : 'border-transparent text-slate-500 hover:text-slate-900'}`}
          >
            Admin Panel
          </button>
        )}
      </nav>

      {/* Main Area */}
      <main className="flex-1 max-w-7xl w-full mx-auto p-6 md:p-8 space-y-6">

        {/* Global Errors Banner */}
        {error && (
          <div className="p-4 bg-rose-50 dark:bg-rose-955/20 border border-rose-200 dark:border-rose-800/30 text-rose-800 dark:text-rose-300 rounded-lg text-xs flex items-center space-x-2.5">
            <AlertTriangle className="w-4.5 h-4.5 text-rose-500 shrink-0" />
            <span>{error}</span>
          </div>
        )}

        {/* Search Results Modal / Overlay */}
        <AnimatePresence>
          {showSearchOverlay && searchResults && (
            <motion.div
              initial={{ opacity: 0, y: -10 }}
              animate={{ opacity: 1, y: 0 }}
              exit={{ opacity: 0, y: -10 }}
              className="bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-800 p-6 rounded-xl shadow-lg space-y-4"
            >
              <div className="flex items-center justify-between border-b border-slate-100 dark:border-slate-800 pb-3">
                <span className="text-sm font-bold uppercase tracking-wider">Search Results</span>
                <button
                  onClick={() => { setShowSearchOverlay(false); setSearchQuery(''); setSearchResults(null); }}
                  className="text-xs text-slate-400 hover:text-slate-600 cursor-pointer"
                >
                  Close [X]
                </button>
              </div>

              {/* Accounts Matches */}
              {searchResults.accounts.length > 0 && (
                <div className="text-left">
                  <h4 className="text-xs font-bold text-slate-400 uppercase tracking-widest mb-1.5">Matched Accounts</h4>
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                    {searchResults.accounts.map((acc: Account) => (
                      <div key={acc.id} className="p-3 bg-slate-50 dark:bg-slate-850 rounded border border-slate-100 dark:border-slate-800 flex justify-between text-xs">
                        <span>{acc.accountNumber} ({acc.accountType})</span>
                        <span className="font-bold">${acc.balance.toFixed(2)}</span>
                      </div>
                    ))}
                  </div>
                </div>
              )}

              {/* Transactions Matches */}
              {searchResults.transactions.length > 0 && (
                <div className="text-left">
                  <h4 className="text-xs font-bold text-slate-400 uppercase tracking-widest mb-1.5">Matched Transactions</h4>
                  <div className="space-y-1.5 max-h-36 overflow-y-auto">
                    {searchResults.transactions.map((tx: Transaction) => (
                      <div key={tx.id} className="p-2.5 bg-slate-50 dark:bg-slate-850 rounded border border-slate-100 dark:border-slate-800 flex justify-between text-xs font-mono">
                        <span>{tx.reference} - {tx.remarks || 'No remarks'}</span>
                        <span className="font-extrabold text-slate-900 dark:text-slate-100">${tx.amount.toFixed(2)}</span>
                      </div>
                    ))}
                  </div>
                </div>
              )}

              {/* Admin Customer Matches */}
              {isAdmin && searchResults.customers.length > 0 && (
                <div className="text-left">
                  <h4 className="text-xs font-bold text-slate-400 uppercase tracking-widest mb-1.5">Matched Customers (Admin Only)</h4>
                  <div className="space-y-2">
                    {searchResults.customers.map((c: any) => (
                      <div key={c.id} className="p-3 bg-slate-50 dark:bg-slate-855 rounded border border-slate-100 dark:border-slate-800 flex flex-wrap justify-between items-center text-xs gap-3">
                        <div>
                          <span className="font-bold block">{c.firstName} {c.lastName} ({c.email})</span>
                          <span className="text-[10px] text-slate-400 font-mono">Wallet: ${c.walletBalance.toFixed(2)}</span>
                        </div>
                        <div className="flex gap-2">
                          <button
                            onClick={() => handleLockAccountToggle(c.email, c.status === 'SUSPENDED')}
                            className={`px-2.5 py-1 rounded text-[10px] font-bold uppercase transition-all cursor-pointer ${
                              c.status === 'SUSPENDED' ? 'bg-emerald-50 text-emerald-700 hover:bg-emerald-100' : 'bg-rose-50 text-rose-700 hover:bg-rose-100'
                            }`}
                          >
                            {c.status === 'SUSPENDED' ? 'Reactivate Profile' : 'Lock Profile'}
                          </button>
                        </div>
                      </div>
                    ))}
                  </div>
                </div>
              )}

              {searchResults.accounts.length === 0 && searchResults.transactions.length === 0 && (!isAdmin || searchResults.customers.length === 0) && (
                <p className="text-xs text-slate-400 text-center py-4 font-medium">No matches found for "{searchQuery}".</p>
              )}
            </motion.div>
          )}
        </AnimatePresence>

        {/* ========================================================
            TAB 1: OVERVIEW (HOME)
            ======================================================== */}
        {activeTab === 'HOME' && (
          <div className="space-y-6">
            {/* Welcome banner */}
            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-800 p-6 rounded-xl shadow-sm">
              <div className="text-left">
                <h1 className="text-xl font-bold tracking-tight text-slate-950 dark:text-white">
                  Welcome back, {user?.firstName}!
                </h1>
                <p className="text-xs text-slate-500">
                  Manage balances, execute transfers, and verify double-entry reconciliations in real-time.
                </p>
              </div>
              <div className="flex items-center space-x-3 bg-slate-50 dark:bg-slate-850 px-4 py-2 rounded-lg border border-slate-200 dark:border-slate-800 w-fit">
                <Calendar className="w-4 h-4 text-slate-400" />
                <span className="text-xs font-semibold text-slate-500">{new Date().toLocaleDateString([], { month: 'short', day: 'numeric', year: 'numeric' })}</span>
                <span className="text-xs font-mono text-slate-700 dark:text-slate-300">{currentTime}</span>
              </div>
            </div>

            <div className="grid grid-cols-1 lg:grid-cols-3 gap-8">
              
              {/* Left side: Wallet, accounts and dynamic transaction activity curves */}
              <div className="lg:col-span-2 space-y-8">
                
                {/* Profile KYC Banner Alert */}
                {profile?.kycStatus !== 'APPROVED' && (
                  <div className="p-4 bg-amber-50 dark:bg-amber-955/20 border border-amber-200 dark:border-amber-800/30 text-amber-800 dark:text-amber-300 rounded-lg text-xs flex items-center justify-between gap-4">
                    <div className="flex items-center space-x-2 text-left">
                      <AlertTriangle className="w-5 h-5 text-amber-500 shrink-0" />
                      <span>Your customer profile is PENDING verification. Please verify email and phone in the Security tab to unlock all features.</span>
                    </div>
                    <button
                      onClick={() => setActiveTab('SECURITY')}
                      className="px-3 py-1 bg-slate-900 hover:bg-slate-850 dark:bg-white dark:hover:bg-slate-100 text-white dark:text-slate-900 rounded font-semibold text-[10px] uppercase shrink-0 cursor-pointer"
                    >
                      Go Verify
                    </button>
                  </div>
                )}

                {/* Wallet block */}
                <div className="bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-800 rounded-xl shadow-sm p-6 flex flex-col sm:flex-row items-start sm:items-center justify-between gap-6">
                  <div className="flex items-center space-x-4">
                    <div className="bg-slate-100 dark:bg-slate-800 p-3 rounded-xl text-slate-900 dark:text-white border border-slate-200 dark:border-slate-700">
                      <Wallet className="w-6 h-6" />
                    </div>
                    <div className="text-left">
                      <span className="text-xs font-semibold text-slate-500 uppercase tracking-wider block">Wallet Balance</span>
                      <span className="text-3xl font-extrabold text-slate-950 dark:text-white tracking-tight">
                        ${dashboardData?.walletBalance.toFixed(2) || '0.00'}{' '}
                        <span className="text-xs font-bold text-slate-400">{dashboardData?.walletCurrency || 'USD'}</span>
                      </span>
                    </div>
                  </div>

                  <div className="flex items-center space-x-3 w-full sm:w-auto">
                    <button
                      onClick={() => { setWalletMode('DEPOSIT'); setWalletError(''); setWalletSuccess(''); }}
                      className="flex-1 sm:flex-none px-4 py-2 border border-slate-200 dark:border-slate-700 hover:bg-slate-55 dark:hover:bg-slate-800 text-slate-800 dark:text-slate-200 text-sm font-semibold rounded-lg transition-colors cursor-pointer"
                    >
                      Add Funds
                    </button>
                    <button
                      onClick={() => { setWalletMode('WITHDRAW'); setWalletError(''); setWalletSuccess(''); }}
                      className="flex-1 sm:flex-none px-4 py-2 bg-slate-900 hover:bg-slate-850 dark:bg-white dark:hover:bg-slate-100 text-white dark:text-slate-900 text-sm font-semibold rounded-lg transition-colors cursor-pointer"
                    >
                      Withdraw
                    </button>
                  </div>
                </div>

                {/* Wallet Forms Dialog */}
                <AnimatePresence>
                  {walletMode && (
                    <motion.div
                      initial={{ opacity: 0, height: 0 }}
                      animate={{ opacity: 1, height: 'auto' }}
                      exit={{ opacity: 0, height: 0 }}
                      className="bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-800 rounded-xl p-6 overflow-hidden shadow"
                    >
                      <h3 className="text-xs font-bold text-slate-950 dark:text-white mb-4 uppercase tracking-wide text-left">
                        {walletMode === 'DEPOSIT' ? 'Deposit Funds to Wallet' : 'Withdraw Funds from Wallet'}
                      </h3>
                      <form onSubmit={handleWalletSubmit} className="space-y-4">
                        <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 text-left">
                          <div className="flex flex-col">
                            <label className="text-[10px] font-bold text-slate-500 uppercase mb-1">Amount ($)</label>
                            <input
                              type="number"
                              step="0.01"
                              placeholder="100.00"
                              value={walletAmount}
                              onChange={(e) => setWalletAmount(e.target.value)}
                              className="border border-slate-200 dark:border-slate-700 rounded-lg px-3 py-2 text-slate-900 dark:text-white bg-white dark:bg-slate-800 focus:outline-none text-sm"
                              required
                            />
                          </div>
                          <div className="flex flex-col">
                            <label className="text-[10px] font-bold text-slate-500 uppercase mb-1">Remarks</label>
                            <input
                              type="text"
                              placeholder="Wallet transfer description"
                              value={walletRemarks}
                              onChange={(e) => setWalletRemarks(e.target.value)}
                              className="border border-slate-200 dark:border-slate-700 rounded-lg px-3 py-2 text-slate-900 dark:text-white bg-white dark:bg-slate-800 focus:outline-none text-sm"
                            />
                          </div>
                        </div>

                        {walletError && <p className="text-xs text-rose-600 font-semibold text-left">{walletError}</p>}
                        {walletSuccess && <p className="text-xs text-emerald-600 font-semibold text-left">{walletSuccess}</p>}

                        <div className="flex justify-end space-x-3">
                          <button
                            type="button"
                            onClick={() => setWalletMode(null)}
                            className="px-4 py-2 border border-slate-200 dark:border-slate-700 text-slate-600 dark:text-slate-400 rounded-lg hover:bg-slate-50 dark:hover:bg-slate-850 text-sm font-semibold cursor-pointer"
                          >
                            Cancel
                          </button>
                          <button
                            type="submit"
                            className="px-4 py-2 bg-slate-900 dark:bg-white text-white dark:text-slate-900 rounded-lg hover:bg-slate-800 text-sm font-semibold cursor-pointer"
                          >
                            Confirm
                          </button>
                        </div>
                      </form>
                    </motion.div>
                  )}
                </AnimatePresence>

                {/* Dynamic SVG Charts plotting */}
                <div className="bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-800 rounded-xl shadow-sm p-6 space-y-4">
                  <div className="flex items-center justify-between border-b border-slate-100 dark:border-slate-800 pb-3">
                    <div className="text-left">
                      <h3 className="text-sm font-bold text-slate-950 dark:text-white uppercase tracking-wider">Dynamic Transaction Trend</h3>
                      <p className="text-xs text-slate-400">Activity volume graphed from database ledger lines</p>
                    </div>
                    <Activity className="w-4 h-4 text-slate-400" />
                  </div>
                  {renderSVGChart()}
                </div>

                {/* Accounts list */}
                <div className="bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-800 rounded-xl shadow-sm p-6 space-y-6">
                  <div className="flex items-center justify-between border-b border-slate-100 dark:border-slate-800 pb-4">
                    <div className="text-left">
                      <h3 className="text-sm font-bold text-slate-950 dark:text-white uppercase tracking-wider">Active Bank Accounts</h3>
                      <p className="text-xs text-slate-400">Savings and checking deposits</p>
                    </div>
                    <Landmark className="w-4 h-4 text-slate-400" />
                  </div>

                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                    {dashboardData && dashboardData.accounts.length > 0 ? (
                      dashboardData.accounts.map((acc) => (
                        <div key={acc.id} className="p-4 border border-slate-200 dark:border-slate-800 rounded-xl flex flex-col justify-between h-32 bg-slate-50/50 dark:bg-slate-800/20">
                          <div className="flex items-center justify-between">
                            <div className="text-left">
                              <span className="text-[9px] font-bold bg-slate-200 dark:bg-slate-800 text-slate-700 dark:text-slate-300 px-2 py-0.5 rounded uppercase tracking-wider">
                                {acc.accountType}
                              </span>
                              <span className="text-xs font-mono text-slate-500 block mt-1">{acc.accountNumber}</span>
                            </div>
                            <span className={`w-2 h-2 rounded-full ${acc.status === 'ACTIVE' || acc.status === 'OPEN' ? 'bg-emerald-500' : 'bg-slate-400'}`}></span>
                          </div>

                          <div className="text-right">
                            <span className="text-[10px] font-semibold text-slate-400 block uppercase">Balance</span>
                            <span className="text-lg font-extrabold text-slate-950 dark:text-white">${acc.balance.toFixed(2)} {acc.currency}</span>
                          </div>
                        </div>
                      ))
                    ) : (
                      <div className="col-span-2 py-8 text-center text-slate-400 text-xs font-semibold border border-dashed border-slate-200 dark:border-slate-800 rounded-xl">
                        No accounts found. Complete verification and open an account.
                      </div>
                    )}
                  </div>

                  {/* Open Account Section */}
                  <div className="bg-slate-50 dark:bg-slate-800/20 border border-slate-200 dark:border-slate-800 rounded-xl p-4 mt-4">
                    <h4 className="text-xs font-bold text-slate-900 dark:text-white mb-3 flex items-center space-x-2 text-left">
                      <Plus className="w-4 h-4 text-slate-700 dark:text-slate-300" />
                      <span>Open New Account</span>
                    </h4>
                    <form onSubmit={handleOpenAccount} className="flex flex-col sm:flex-row gap-3 items-end text-left">
                      <div className="flex flex-col flex-1 w-full">
                        <label className="text-[9px] font-bold text-slate-500 uppercase tracking-wider mb-1">Account Type</label>
                        <select
                          value={openAccountType}
                          onChange={(e) => setOpenAccountType(e.target.value as any)}
                          className="border border-slate-200 dark:border-slate-700 rounded-lg px-3 py-1.5 text-slate-900 dark:text-white bg-white dark:bg-slate-800 focus:outline-none text-xs w-full"
                        >
                          <option value="SAVINGS">Savings Account</option>
                          <option value="CURRENT">Checking/Current Account</option>
                          <option value="BUSINESS">Business Account</option>
                          <option value="JOINT">Joint Account</option>
                        </select>
                      </div>

                      <div className="flex flex-col w-full sm:w-28">
                        <label className="text-[9px] font-bold text-slate-500 uppercase tracking-wider mb-1">Currency</label>
                        <select
                          value={openAccountCurrency}
                          onChange={(e) => setOpenAccountCurrency(e.target.value)}
                          className="border border-slate-200 dark:border-slate-700 rounded-lg px-3 py-1.5 text-slate-900 dark:text-white bg-white dark:bg-slate-800 focus:outline-none text-xs w-full"
                        >
                          <option value="USD">USD ($)</option>
                          <option value="EUR">EUR (€)</option>
                        </select>
                      </div>

                      <button
                        type="submit"
                        className="w-full sm:w-auto px-4 py-1.5 bg-slate-950 dark:bg-white text-white dark:text-slate-900 font-bold text-xs rounded-lg hover:bg-slate-850 dark:hover:bg-slate-100 transition-all cursor-pointer h-8 shrink-0 uppercase"
                      >
                        Open
                      </button>
                    </form>
                    {accountError && <p className="text-xs text-rose-600 font-semibold mt-2 text-left">{accountError}</p>}
                    {accountSuccess && <p className="text-xs text-emerald-600 font-semibold mt-2 text-left">{accountSuccess}</p>}
                  </div>
                </div>

              </div>

              {/* Right side: Connection status, fast metrics, KYC overview */}
              <div className="space-y-8">
                
                {/* Account Quick Status */}
                <div className="bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-800 rounded-xl shadow-sm p-6 space-y-4">
                  <h3 className="text-xs font-bold text-slate-900 dark:text-white uppercase tracking-wider border-b border-slate-100 dark:border-slate-800 pb-3 text-left">
                    KYC Level
                  </h3>
                  <div className="space-y-3 text-xs">
                    <div className="flex justify-between items-center">
                      <span className="text-slate-400">KYC Verify Status:</span>
                      <span className={`font-bold px-2 py-0.5 rounded text-[10px] uppercase ${
                        profile?.kycStatus === 'APPROVED' ? 'bg-emerald-50 text-emerald-700 dark:bg-emerald-950/20 dark:text-emerald-300' : 'bg-amber-50 text-amber-700 dark:bg-amber-955/20 dark:text-amber-300'
                      }`}>
                        {profile?.kycStatus}
                      </span>
                    </div>
                    <div className="flex justify-between items-center">
                      <span className="text-slate-400">Email Linked:</span>
                      <span className="text-slate-800 dark:text-slate-200 font-mono font-semibold">{profile?.email}</span>
                    </div>
                  </div>
                </div>

                {/* Server Status Metrics (Actuator and Prometheus hooks) */}
                <div className="bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-800 rounded-xl shadow-sm p-6 space-y-4">
                  <h3 className="text-xs font-bold text-slate-900 dark:text-white uppercase tracking-wider border-b border-slate-100 dark:border-slate-800 pb-3 flex items-center justify-between">
                    <span>System Observability</span>
                    <Activity className="w-4 h-4 text-emerald-500 animate-pulse" />
                  </h3>
                  
                  <div className="space-y-3 text-xs">
                    <div className="flex justify-between">
                      <span className="text-slate-400">Metrics Collector:</span>
                      <span className="text-slate-800 dark:text-slate-200 font-semibold flex items-center space-x-1">
                        <span className="w-1.5 h-1.5 bg-emerald-500 rounded-full"></span>
                        <span>Prometheus UP</span>
                      </span>
                    </div>
                    <div className="flex justify-between">
                      <span className="text-slate-400">Endpoint:</span>
                      <span className="text-slate-500 font-mono text-[10px]">/actuator/prometheus</span>
                    </div>
                    <div className="flex justify-between">
                      <span className="text-slate-400">Replay Protection:</span>
                      <span className="text-slate-800 dark:text-slate-200 font-semibold">Active Session Log</span>
                    </div>
                  </div>
                </div>

              </div>

            </div>
          </div>
        )}

        {/* ========================================================
            TAB 2: TRANSFERS & STATEMENTS
            ======================================================== */}
        {activeTab === 'TRANSFERS' && (
          <div className="grid grid-cols-1 lg:grid-cols-3 gap-8">
            
            {/* Transfer form */}
            <div className="lg:col-span-2 space-y-6">
              
              {/* Money Transfer Card */}
              <div className="bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-800 rounded-xl shadow-sm p-6 space-y-6">
                <div className="text-left">
                  <h3 className="text-sm font-bold text-slate-955 dark:text-white uppercase tracking-wider">Execute Money Transfer</h3>
                  <p className="text-xs text-slate-400">Send money instantly across double-entry ledger accounts</p>
                </div>

                <form onSubmit={handleTransferSubmit} className="space-y-4 text-left">
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                    <div className="flex flex-col">
                      <label className="text-xs font-bold text-slate-500 mb-1">Source Account</label>
                      <select
                        value={transferSource}
                        onChange={(e) => setTransferSource(e.target.value)}
                        className="border border-slate-200 dark:border-slate-700 rounded-lg px-3 py-2 text-slate-900 dark:text-white bg-white dark:bg-slate-800 focus:outline-none text-sm"
                        required
                      >
                        <option value="">Select source account...</option>
                        {dashboardData?.accounts.map((acc) => (
                          <option key={acc.id} value={acc.accountNumber}>
                            {acc.accountNumber} ({acc.accountType}) - ${acc.balance.toFixed(2)}
                          </option>
                        ))}
                      </select>
                    </div>

                    <div className="flex flex-col">
                      <label className="text-xs font-bold text-slate-500 mb-1">Destination Account Number</label>
                      <input
                        type="text"
                        placeholder="e.g. VX10023485"
                        value={transferDest}
                        onChange={(e) => setTransferDest(e.target.value)}
                        className="border border-slate-200 dark:border-slate-700 rounded-lg px-3 py-2 text-slate-900 dark:text-white bg-white dark:bg-slate-800 focus:outline-none text-sm"
                        required
                      />
                    </div>

                    <div className="flex flex-col">
                      <label className="text-xs font-bold text-slate-500 mb-1">Amount ($) <span className="text-[10px] text-slate-400 font-normal">(Fee: $1.00)</span></label>
                      <input
                        type="number"
                        step="0.01"
                        placeholder="50.00"
                        value={transferAmount}
                        onChange={(e) => setTransferAmount(e.target.value)}
                        className="border border-slate-200 dark:border-slate-700 rounded-lg px-3 py-2 text-slate-900 dark:text-white bg-white dark:bg-slate-800 focus:outline-none text-sm"
                        required
                      />
                    </div>

                    <div className="flex flex-col">
                      <label className="text-xs font-bold text-slate-500 mb-1">Remarks</label>
                      <input
                        type="text"
                        placeholder="Rent, utilities, etc."
                        value={transferRemarks}
                        onChange={(e) => setTransferRemarks(e.target.value)}
                        className="border border-slate-200 dark:border-slate-700 rounded-lg px-3 py-2 text-slate-900 dark:text-white bg-white dark:bg-slate-800 focus:outline-none text-sm"
                      />
                    </div>
                  </div>

                  {transferError && <p className="text-xs text-rose-600 font-semibold">{transferError}</p>}
                  {transferSuccess && <p className="text-xs text-emerald-600 font-semibold">{transferSuccess}</p>}

                  <div className="flex justify-end">
                    <button
                      type="submit"
                      className="px-6 py-2 bg-slate-950 dark:bg-white text-white dark:text-slate-900 rounded-lg hover:bg-slate-850 dark:hover:bg-slate-100 text-sm font-semibold transition-colors cursor-pointer flex items-center space-x-1.5"
                    >
                      <Send className="w-4 h-4" />
                      <span>Transfer Funds</span>
                    </button>
                  </div>
                </form>
              </div>

              {/* Transactions list with search and filter */}
              <div className="bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-800 rounded-xl shadow-sm p-6 space-y-4">
                <div className="flex flex-col sm:flex-row sm:items-center justify-between border-b border-slate-100 dark:border-slate-800 pb-3 gap-3">
                  <div className="text-left">
                    <h3 className="text-sm font-bold text-slate-950 dark:text-white uppercase tracking-wider">Statement Records</h3>
                    <p className="text-xs text-slate-400">Statement audits with search filters</p>
                  </div>

                  <div className="flex items-center space-x-2 w-full sm:w-auto">
                    <input
                      type="text"
                      placeholder="Filter remarks..."
                      value={filterSearch}
                      onChange={(e) => setFilterSearch(e.target.value)}
                      className="border border-slate-200 dark:border-slate-700 rounded px-2.5 py-1 text-[11px] w-full sm:w-36 focus:outline-none bg-white dark:bg-slate-800"
                    />
                    <select
                      value={filterType}
                      onChange={(e) => setFilterType(e.target.value)}
                      className="border border-slate-200 dark:border-slate-700 rounded px-2 py-1 text-[11px] bg-white dark:bg-slate-800 focus:outline-none"
                    >
                      <option value="ALL">All Types</option>
                      <option value="DEPOSIT">Deposits</option>
                      <option value="WITHDRAWAL">Withdrawals</option>
                      <option value="TRANSFER">Transfers</option>
                    </select>
                  </div>
                </div>

                <div className="overflow-x-auto">
                  <table className="w-full text-left border-collapse text-xs">
                    <thead>
                      <tr className="border-b border-slate-100 dark:border-slate-800 text-slate-400 font-bold uppercase tracking-wider">
                        <th className="py-2.5 px-3">Date</th>
                        <th className="py-2.5 px-3">Reference</th>
                        <th className="py-2.5 px-3">Type</th>
                        <th className="py-2.5 px-3 text-right">Amount</th>
                        <th className="py-2.5 px-3">Remarks</th>
                        <th className="py-2.5 px-3 text-center">Status</th>
                      </tr>
                    </thead>
                    <tbody>
                      {filteredTransactions.length > 0 ? (
                        filteredTransactions.map((tx) => (
                          <tr key={tx.id} className="border-b border-slate-50 dark:border-slate-850 hover:bg-slate-50/50 dark:hover:bg-slate-850/50 transition-colors">
                            <td className="py-3 px-3 text-slate-500">
                              {new Date(tx.createdAt).toLocaleDateString([], { month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit' })}
                            </td>
                            <td className="py-3 px-3 font-mono font-medium text-slate-700 dark:text-slate-300">{tx.reference}</td>
                            <td className="py-3 px-3">
                              <span className={`px-2 py-0.5 rounded text-[9px] font-bold border uppercase ${
                                tx.transactionType === 'DEPOSIT' ? 'bg-emerald-50 text-emerald-700 border-emerald-100 dark:bg-emerald-955/20 dark:text-emerald-300' :
                                tx.transactionType === 'WITHDRAWAL' ? 'bg-rose-50 text-rose-700 border-rose-100 dark:bg-rose-955/20 dark:text-rose-300' :
                                'bg-slate-50 text-slate-600 border-slate-200 dark:bg-slate-800 dark:text-slate-300 dark:border-slate-700'
                              }`}>
                                {tx.transactionType}
                              </span>
                            </td>
                            <td className={`py-3 px-3 text-right font-bold ${
                              tx.transactionType === 'DEPOSIT' ? 'text-emerald-600' : 'text-slate-900 dark:text-slate-100'
                            }`}>
                              {tx.transactionType === 'DEPOSIT' ? '+' : '-'}${tx.amount.toFixed(2)}
                            </td>
                            <td className="py-3 px-3 text-slate-500 max-w-[120px] truncate">{tx.remarks || '-'}</td>
                            <td className="py-3 px-3 text-center">
                              <span className={`px-2 py-0.5 rounded text-[9px] font-bold ${
                                tx.status === 'SUCCESS' ? 'text-emerald-700 bg-emerald-50 dark:bg-emerald-950/20' :
                                tx.status === 'PENDING' ? 'text-amber-700 bg-amber-50 dark:bg-amber-955/20' : 'text-rose-700 bg-rose-50 dark:bg-rose-955/20'
                              }`}>
                                {tx.status}
                              </span>
                            </td>
                          </tr>
                        ))
                      ) : (
                        <tr>
                          <td colSpan={6} className="py-12 text-center text-slate-400 font-medium">
                            No transactions available.
                          </td>
                        </tr>
                      )}
                    </tbody>
                  </table>
                </div>
              </div>

            </div>

            {/* Right side: CSV exports panel */}
            <div className="space-y-6 text-left">
              <div className="bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-800 rounded-xl shadow-sm p-6 space-y-4">
                <h3 className="text-xs font-bold text-slate-900 dark:text-white uppercase tracking-wider border-b border-slate-100 dark:border-slate-800 pb-3 flex items-center justify-between">
                  <span>Export Statement Reports</span>
                  <Download className="w-4 h-4 text-slate-400" />
                </h3>
                <p className="text-xs text-slate-500 leading-relaxed">
                  Download spreadsheets of your account transactional entries directly. CSV formats can be read natively in Excel or Numbers.
                </p>

                <div className="space-y-3.5 pt-2">
                  {dashboardData && dashboardData.accounts.map(acc => (
                    <button
                      key={acc.id}
                      onClick={() => handleDownloadCsv(acc.accountNumber)}
                      className="w-full flex items-center justify-between p-3 border border-slate-200 dark:border-slate-700 hover:bg-slate-55 dark:hover:bg-slate-800 rounded-xl text-xs font-bold text-slate-800 dark:text-slate-200 text-left transition-colors cursor-pointer"
                    >
                      <div>
                        <span className="block uppercase text-[10px] tracking-wide text-slate-400">{acc.accountType}</span>
                        <span className="font-mono text-slate-600 dark:text-slate-300">{acc.accountNumber}</span>
                      </div>
                      <span className="flex items-center space-x-1 text-slate-900 dark:text-white">
                        <Download className="w-4 h-4" />
                        <span>CSV</span>
                      </span>
                    </button>
                  ))}
                  {(!dashboardData || dashboardData.accounts.length === 0) && (
                    <p className="text-xs text-slate-400 text-center py-4 font-medium">No accounts open for export statement.</p>
                  )}
                </div>
              </div>
            </div>

          </div>
        )}

        {/* ========================================================
            TAB 3: INBOX ALERTS (NOTIFICATIONS)
            ======================================================== */}
        {activeTab === 'NOTIFICATIONS' && (
          <div className="max-w-3xl mx-auto space-y-6">
            <div className="bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-800 rounded-xl shadow-sm p-6 space-y-4">
              <div className="flex items-center justify-between border-b border-slate-100 dark:border-slate-800 pb-3">
                <div className="text-left">
                  <h3 className="text-sm font-bold text-slate-955 dark:text-white uppercase tracking-wider">Inbox Notifications</h3>
                  <p className="text-xs text-slate-400">Security warnings, login records, and transaction receipts</p>
                </div>
                <button
                  onClick={handleMarkAllRead}
                  className="px-3 py-1 border border-slate-200 dark:border-slate-700 hover:bg-slate-50 dark:hover:bg-slate-800 text-slate-700 dark:text-slate-300 text-[10px] font-bold rounded uppercase cursor-pointer"
                >
                  Mark all read
                </button>
              </div>

              <div className="space-y-3 max-h-[500px] overflow-y-auto pr-1">
                {notifications.length > 0 ? (
                  notifications.map((n) => (
                    <div
                      key={n.id}
                      className={`p-4 border rounded-xl flex items-start justify-between gap-4 transition-colors ${
                        n.read ? 'bg-slate-50/50 dark:bg-slate-850/50 border-slate-200 dark:border-slate-800' : 'bg-indigo-50/30 dark:bg-indigo-950/15 border-indigo-200 dark:border-indigo-850'
                      }`}
                    >
                      <div className="space-y-1 text-left">
                        <div className="flex items-center space-x-2">
                          <span className={`w-1.5 h-1.5 rounded-full ${n.read ? 'bg-slate-400' : 'bg-indigo-500 animate-pulse'}`}></span>
                          <span className="text-xs font-bold text-slate-950 dark:text-white">{n.title}</span>
                          <span className="text-[8px] font-bold uppercase px-1.5 py-0.25 bg-slate-100 dark:bg-slate-800 text-slate-500 dark:text-slate-400 border border-slate-200 dark:border-slate-700 rounded font-sans tracking-widest">
                            {n.category}
                          </span>
                        </div>
                        <p className="text-xs text-slate-600 dark:text-slate-300 leading-relaxed">{n.message}</p>
                        <span className="text-[10px] text-slate-400 font-mono block">
                          {new Date(n.createdAt).toLocaleString()}
                        </span>
                      </div>

                      <div className="flex items-center space-x-2">
                        {!n.read && (
                          <button
                            onClick={() => handleMarkRead(n.id)}
                            className="p-1 text-slate-400 hover:text-slate-900 dark:hover:text-white transition-colors cursor-pointer"
                            title="Mark as read"
                          >
                            <Check className="w-4 h-4" />
                          </button>
                        )}
                        <button
                          onClick={() => handleDeleteNotification(n.id)}
                          className="p-1 text-slate-400 hover:text-rose-600 transition-colors cursor-pointer"
                          title="Delete message"
                        >
                          <Trash2 className="w-4 h-4" />
                        </button>
                      </div>
                    </div>
                  ))
                ) : (
                  <div className="py-12 text-center text-slate-400 text-xs font-semibold border border-dashed border-slate-200 dark:border-slate-800 rounded-xl">
                    No notifications.
                  </div>
                )}
              </div>
            </div>
          </div>
        )}

        {/* ========================================================
            TAB 4: SECURITY & DEVICES
            ======================================================== */}
        {activeTab === 'SECURITY' && (
          <div className="grid grid-cols-1 lg:grid-cols-3 gap-8">
            
            {/* Left side: password changes, verification forms */}
            <div className="lg:col-span-2 space-y-6">
              
              {/* KYC Step Up Verification details */}
              {profile && (
                <div className="bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-800 rounded-xl shadow-sm p-6 space-y-6">
                  <div className="text-left">
                    <h3 className="text-sm font-bold text-slate-950 dark:text-white uppercase tracking-wider">KYC Verification Steps</h3>
                    <p className="text-xs text-slate-400">Complete verification to approve account opening limits</p>
                  </div>

                  <div className="space-y-4">
                    <div className="flex items-center justify-between p-3 bg-slate-50 dark:bg-slate-800/30 rounded-xl border border-slate-100 dark:border-slate-700">
                      <div className="text-left">
                        <span className="text-xs font-bold text-slate-900 dark:text-white block">Email Verification</span>
                        <span className="text-[10px] text-slate-500 font-mono">{profile.email}</span>
                      </div>
                      {profile.emailVerified ? (
                        <span className="flex items-center space-x-1 text-emerald-600 font-bold text-xs">
                          <CheckCircle className="w-4 h-4" />
                          <span>Verified</span>
                        </span>
                      ) : (
                        <button
                          onClick={triggerEmailVerification}
                          className="px-3.5 py-1.5 bg-slate-955 text-white text-[10px] font-bold uppercase rounded cursor-pointer hover:bg-slate-800"
                        >
                          Verify Email
                        </button>
                      )}
                    </div>

                    <AnimatePresence>
                      {showEmailOtp && (
                        <motion.div
                          initial={{ opacity: 0, height: 0 }}
                          animate={{ opacity: 1, height: 'auto' }}
                          exit={{ opacity: 0, height: 0 }}
                          className="p-4 bg-slate-50 dark:bg-slate-800/20 border border-slate-200 dark:border-slate-700 rounded-xl space-y-3 text-left"
                        >
                          <label className="text-[10px] font-bold text-slate-500 uppercase">Enter Email Verification OTP</label>
                          <div className="flex gap-2">
                            <input
                              type="text"
                              placeholder="e.g. 123456"
                              value={emailOtp}
                              onChange={(e) => setEmailOtp(e.target.value)}
                              className="border border-slate-200 dark:border-slate-700 rounded-lg px-3 py-1.5 text-xs flex-1 bg-white dark:bg-slate-800"
                            />
                            <button
                              type="button"
                              onClick={submitEmailOtp}
                              className="px-4 py-1.5 bg-slate-955 text-white text-[10px] font-bold uppercase rounded cursor-pointer"
                            >
                              Submit
                            </button>
                          </div>
                        </motion.div>
                      )}
                    </AnimatePresence>

                    <div className="flex items-center justify-between p-3 bg-slate-50 dark:bg-slate-800/30 rounded-xl border border-slate-100 dark:border-slate-700">
                      <div className="text-left">
                        <span className="text-xs font-bold text-slate-900 dark:text-white block">SMS Phone Verification</span>
                        <span className="text-[10px] text-slate-500 font-mono">{profile.phone || 'Enter phone number'}</span>
                      </div>
                      {profile.phoneVerified ? (
                        <span className="flex items-center space-x-1 text-emerald-600 font-bold text-xs">
                          <CheckCircle className="w-4 h-4" />
                          <span>Verified</span>
                        </span>
                      ) : (
                        <button
                          onClick={() => setShowPhoneOtp(!showPhoneOtp)}
                          className="px-3.5 py-1.5 bg-slate-950 text-white text-[10px] font-bold uppercase rounded cursor-pointer hover:bg-slate-800"
                        >
                          Verify Phone
                        </button>
                      )}
                    </div>

                    {!profile.phoneVerified && showPhoneOtp && (
                      <motion.div
                        initial={{ opacity: 0, height: 0 }}
                        animate={{ opacity: 1, height: 'auto' }}
                        className="p-4 bg-slate-50 dark:bg-slate-800/20 border border-slate-200 dark:border-slate-700 rounded-xl space-y-3 text-left"
                      >
                        {!profile.phone && (
                          <div className="flex flex-col">
                            <label className="text-[10px] font-bold text-slate-500 uppercase mb-1">Phone Number</label>
                            <input
                              type="text"
                              placeholder="e.g. +14155552671"
                              value={phoneInput}
                              onChange={(e) => setPhoneInput(e.target.value)}
                              className="border border-slate-200 dark:border-slate-700 rounded-lg px-3 py-1.5 text-xs bg-white dark:bg-slate-800 focus:outline-none mb-2"
                            />
                          </div>
                        )}
                        <div className="flex gap-2">
                          <button
                            type="button"
                            onClick={triggerPhoneVerification}
                            className="px-4 py-1.5 border border-slate-200 dark:border-slate-700 text-slate-700 dark:text-slate-300 text-[10px] font-bold uppercase rounded hover:bg-slate-50 cursor-pointer"
                          >
                            Send SMS Code
                          </button>
                        </div>

                        <div className="flex flex-col pt-2">
                          <label className="text-[10px] font-bold text-slate-500 uppercase mb-1">SMS Code</label>
                          <div className="flex gap-2">
                            <input
                              type="text"
                              placeholder="6-digit code"
                              value={phoneOtp}
                              onChange={(e) => setPhoneOtp(e.target.value)}
                              className="border border-slate-200 dark:border-slate-700 rounded-lg px-3 py-1.5 text-xs flex-1 bg-white dark:bg-slate-800 focus:outline-none"
                            />
                            <button
                              type="button"
                              onClick={submitPhoneOtp}
                              className="px-4 py-1.5 bg-slate-950 text-white text-[10px] font-bold uppercase rounded cursor-pointer"
                            >
                              Confirm
                            </button>
                          </div>
                        </div>
                      </motion.div>
                    )}
                  </div>

                  {verificationError && <p className="text-xs text-rose-600 font-semibold text-left">{verificationError}</p>}
                  {verificationSuccess && <p className="text-xs text-emerald-600 font-semibold text-left">{verificationSuccess}</p>}
                </div>
              )}

              {/* Password update Form */}
              <div className="bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-800 rounded-xl shadow-sm p-6 space-y-6">
                <div className="text-left">
                  <h3 className="text-sm font-bold text-slate-950 dark:text-white uppercase tracking-wider">Update Authorization Password</h3>
                  <p className="text-xs text-slate-400">Regularly rotate passwords to protect credentials</p>
                </div>

                <form onSubmit={handleChangePassword} className="space-y-4 text-left">
                  <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
                    <div className="flex flex-col">
                      <label className="text-xs font-bold text-slate-500 mb-1">Current Password</label>
                      <input
                        type="password"
                        placeholder="••••••••"
                        value={oldPassword}
                        onChange={(e) => setOldPassword(e.target.value)}
                        className="border border-slate-200 dark:border-slate-700 rounded-lg px-3 py-2 text-slate-900 dark:text-white bg-white dark:bg-slate-800 focus:outline-none text-sm"
                        required
                      />
                    </div>
                    <div className="flex flex-col">
                      <label className="text-xs font-bold text-slate-500 mb-1">New Password</label>
                      <input
                        type="password"
                        placeholder="Min 8 characters"
                        value={newPassword}
                        onChange={(e) => setNewPassword(e.target.value)}
                        className="border border-slate-200 dark:border-slate-700 rounded-lg px-3 py-2 text-slate-900 dark:text-white bg-white dark:bg-slate-800 focus:outline-none text-sm"
                        required
                      />
                    </div>
                    <div className="flex flex-col">
                      <label className="text-xs font-bold text-slate-500 mb-1">Confirm New Password</label>
                      <input
                        type="password"
                        placeholder="Min 8 characters"
                        value={confirmPassword}
                        onChange={(e) => setConfirmPassword(e.target.value)}
                        className="border border-slate-200 dark:border-slate-700 rounded-lg px-3 py-2 text-slate-900 dark:text-white bg-white dark:bg-slate-800 focus:outline-none text-sm"
                        required
                      />
                    </div>
                  </div>

                  {passwordError && <p className="text-xs text-rose-600 font-semibold">{passwordError}</p>}
                  {passwordSuccess && <p className="text-xs text-emerald-600 font-semibold">{passwordSuccess}</p>}

                  <div className="flex justify-end">
                    <button
                      type="submit"
                      className="px-6 py-2 bg-slate-950 dark:bg-white text-white dark:text-slate-900 rounded-lg hover:bg-slate-850 dark:hover:bg-slate-100 text-sm font-semibold transition-colors cursor-pointer flex items-center space-x-1.5"
                    >
                      <Key className="w-4 h-4" />
                      <span>Rotate Password</span>
                    </button>
                  </div>
                </form>
              </div>

            </div>

            {/* Right side: Login session list */}
            <div className="space-y-6 text-left">
              <div className="bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-800 rounded-xl shadow-sm p-6 space-y-4">
                <h3 className="text-xs font-bold text-slate-900 dark:text-white uppercase tracking-wider border-b border-slate-100 dark:border-slate-800 pb-3 flex items-center justify-between">
                  <span>Recent Login History</span>
                  <Layers className="w-4 h-4 text-slate-400" />
                </h3>
                <p className="text-xs text-slate-505">
                  Top 5 devices audited login history sessions.
                </p>

                <div className="space-y-3 pt-2">
                  {loginSessions.length > 0 ? (
                    loginSessions.map(sess => (
                      <div key={sess.id} className="p-3 bg-slate-50 dark:bg-slate-800/30 border border-slate-100 dark:border-slate-700 rounded-xl space-y-1.5 text-[11px] font-sans">
                        <div className="flex justify-between items-center">
                          <span className={`font-bold px-1.5 py-0.25 rounded-[3px] text-[9px] uppercase ${
                            sess.loginStatus === 'SUCCESS' ? 'bg-emerald-50 text-emerald-700 dark:bg-emerald-955/20 dark:text-emerald-300' : 'bg-rose-50 text-rose-700 dark:bg-rose-955/20 dark:text-rose-300'
                          }`}>
                            {sess.loginStatus}
                          </span>
                          <span className="text-[10px] text-slate-400">{new Date(sess.createdAt).toLocaleDateString()}</span>
                        </div>
                        <p className="text-slate-600 dark:text-slate-300 font-mono text-[9px] truncate" title={sess.userAgent}>{sess.userAgent}</p>
                        <div className="flex justify-between text-slate-400 font-semibold">
                          <span>IP Address:</span>
                          <span className="font-mono text-slate-700 dark:text-slate-300">{sess.ipAddress}</span>
                        </div>
                      </div>
                    ))
                  ) : (
                    <p className="text-xs text-slate-400 text-center py-4 font-medium">No recent login sessions recorded.</p>
                  )}
                </div>
              </div>
            </div>

          </div>
        )}

        {/* ========================================================
            TAB 5: ADMIN PANEL
            ======================================================== */}
        {activeTab === 'ADMIN' && isAdmin && (
          <div className="space-y-8">
            
            {/* System aggregate cards */}
            <div className="grid grid-cols-1 sm:grid-cols-4 gap-6">
              
              <div className="bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-800 p-5 rounded-xl shadow-sm space-y-1 text-left">
                <span className="text-[10px] font-bold text-slate-400 uppercase tracking-widest block">Total Registered Customers</span>
                <span className="text-2xl font-extrabold text-slate-955 dark:text-white tracking-tight">{adminMetrics?.totalCustomers || 0}</span>
              </div>

              <div className="bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-800 p-5 rounded-xl shadow-sm space-y-1 text-left">
                <span className="text-[10px] font-bold text-slate-400 uppercase tracking-widest block">Global Cash Reserves</span>
                <span className="text-2xl font-extrabold text-slate-955 dark:text-white tracking-tight">${adminMetrics?.totalAccountBalance.toFixed(2) || '0.00'}</span>
              </div>

              <div className="bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-800 p-5 rounded-xl shadow-sm space-y-1 text-left">
                <span className="text-[10px] font-bold text-slate-400 uppercase tracking-widest block">Collected Fee Revenue</span>
                <span className="text-2xl font-extrabold text-slate-955 dark:text-white tracking-tight">${adminMetrics?.totalFeeRevenue.toFixed(2) || '0.00'}</span>
              </div>

              <div className="bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-800 p-5 rounded-xl shadow-sm space-y-1 text-left">
                <span className="text-[10px] font-bold text-slate-400 uppercase tracking-widest block">Double-Entry Reconciliation</span>
                <div className="flex items-center space-x-2.5 pt-1">
                  <span className={`w-2.5 h-2.5 rounded-full ${adminMetrics?.globalReconciliationPassed ? 'bg-emerald-500 animate-pulse' : 'bg-rose-500'}`}></span>
                  <span className="text-xs font-bold text-slate-700 dark:text-slate-300">
                    {adminMetrics?.globalReconciliationPassed ? 'Passed' : 'Ledger Discrepancy'}
                  </span>
                </div>
              </div>

            </div>

            {/* Admin customer lookup utility */}
            <div className="bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-800 rounded-xl shadow-sm p-6 space-y-6">
              <div className="text-left">
                <h3 className="text-sm font-bold text-slate-955 dark:text-white uppercase tracking-wider">Customer Registry Lookup</h3>
                <p className="text-xs text-slate-400">Search customer emails to locks/unlock banking privileges</p>
              </div>

              <form onSubmit={handleGlobalSearch} className="flex gap-3 text-left">
                <input
                  type="text"
                  placeholder="Enter email to search..."
                  value={searchQuery}
                  onChange={(e) => setSearchQuery(e.target.value)}
                  className="border border-slate-200 dark:border-slate-700 rounded-lg px-3 py-2 text-slate-900 dark:text-white bg-white dark:bg-slate-800 focus:outline-none text-sm flex-1"
                  required
                />
                <button
                  type="submit"
                  className="px-5 py-2 bg-slate-955 dark:bg-white text-white dark:text-slate-900 rounded-lg text-sm font-bold cursor-pointer hover:bg-slate-850 dark:hover:bg-slate-100"
                >
                  Search Registry
                </button>
              </form>

              {searchResults && searchResults.customers && (
                <div className="overflow-x-auto">
                  <table className="w-full text-left border-collapse text-xs">
                    <thead>
                      <tr className="border-b border-slate-100 dark:border-slate-800 text-slate-400 font-bold uppercase tracking-wider">
                        <th className="py-2.5 px-3">Name</th>
                        <th className="py-2.5 px-3">Email</th>
                        <th className="py-2.5 px-3 text-center">KYC Status</th>
                        <th className="py-2.5 px-3 text-right">Wallet Balance</th>
                        <th className="py-2.5 px-3 text-center">Status</th>
                        <th className="py-2.5 px-3 text-right">Actions</th>
                      </tr>
                    </thead>
                    <tbody>
                      {searchResults.customers.map((c: any) => (
                        <tr key={c.id} className="border-b border-slate-50 dark:border-slate-850 hover:bg-slate-50/50 dark:hover:bg-slate-850/50 transition-colors">
                          <td className="py-3.5 px-3 font-semibold text-slate-900 dark:text-slate-100">{c.firstName} {c.lastName}</td>
                          <td className="py-3.5 px-3 font-mono text-slate-500">{c.email}</td>
                          <td className="py-3.5 px-3 text-center">
                            <span className="px-2 py-0.5 rounded-full font-bold text-[9px] bg-emerald-50 dark:bg-emerald-955/20 text-emerald-700 dark:text-emerald-300 border border-emerald-100">
                              {c.kycStatus}
                            </span>
                          </td>
                          <td className="py-3.5 px-3 text-right font-extrabold">${c.walletBalance.toFixed(2)}</td>
                          <td className="py-3.5 px-3 text-center">
                            <span className={`px-2 py-0.5 rounded text-[9px] font-bold ${
                              c.status === 'ACTIVE' ? 'bg-emerald-50 text-emerald-700' : 'bg-rose-50 text-rose-700'
                            }`}>
                              {c.status}
                            </span>
                          </td>
                          <td className="py-3.5 px-3 text-right">
                            <button
                              onClick={() => handleLockAccountToggle(c.email, c.status === 'SUSPENDED')}
                              className={`px-3 py-1 rounded text-[10px] font-bold uppercase transition-all cursor-pointer ${
                                c.status === 'SUSPENDED' ? 'bg-emerald-50 text-emerald-700 hover:bg-emerald-100' : 'bg-rose-50 text-rose-700 hover:bg-rose-100'
                              }`}
                            >
                              {c.status === 'SUSPENDED' ? 'Unlock Account' : 'Lock Account'}
                            </button>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>

            {/* Admin metrics logs check */}
            <div className="bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-800 rounded-xl p-6 space-y-4 text-left">
              <h3 className="text-xs font-bold text-slate-950 dark:text-white uppercase tracking-wider border-b border-slate-100 dark:border-slate-800 pb-3 flex items-center justify-between">
                <span>Core System Parameters</span>
                <Database className="w-4 h-4 text-slate-400" />
              </h3>

              <div className="grid grid-cols-1 sm:grid-cols-3 gap-6 text-xs text-left">
                <div className="p-3 bg-slate-50 dark:bg-slate-800/30 border border-slate-100 dark:border-slate-700 rounded-lg">
                  <span className="text-[10px] font-bold text-slate-400 uppercase tracking-wider block">Total Transaction Entries</span>
                  <span className="text-lg font-extrabold text-slate-955 dark:text-white mt-1 block">{adminMetrics?.totalTransactions || 0}</span>
                </div>
                <div className="p-3 bg-slate-50 dark:bg-slate-800/30 border border-slate-100 dark:border-slate-700 rounded-lg">
                  <span className="text-[10px] font-bold text-slate-400 uppercase tracking-wider block">Active Fraud Warnings</span>
                  <span className="text-lg font-extrabold text-slate-955 dark:text-white mt-1 block">{adminMetrics?.unresolvedFraudAlerts || 0}</span>
                </div>
                <div className="p-3 bg-slate-50 dark:bg-slate-800/30 border border-slate-100 dark:border-slate-700 rounded-lg">
                  <span className="text-[10px] font-bold text-slate-400 uppercase tracking-wider block">Audits Trace Logging</span>
                  <span className="text-emerald-500 font-bold mt-1 block flex items-center space-x-1">
                    <span className="w-1.5 h-1.5 bg-emerald-500 rounded-full animate-pulse"></span>
                    <span>Synchronized</span>
                  </span>
                </div>
              </div>
            </div>

          </div>
        )}

      </main>
    </div>
  );
};
