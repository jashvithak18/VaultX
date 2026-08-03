export interface CustomerProfile {
  id: string;
  email: string;
  firstName: string;
  lastName: string;
  phone: string;
  kycStatus: 'PENDING' | 'APPROVED' | 'REJECTED';
  emailVerified: boolean;
  phoneVerified: boolean;
  addressLine1: string;
  addressLine2: string;
  city: string;
  state: string;
  postalCode: string;
  country: string;
  status: 'ACTIVE' | 'INACTIVE' | 'SUSPENDED';
  walletBalance: number;
  currency: string;
}

export interface Account {
  id: string;
  accountNumber: string;
  accountType: 'SAVINGS' | 'CURRENT' | 'BUSINESS' | 'JOINT';
  balance: number;
  currency: string;
  status: 'OPEN' | 'ACTIVE' | 'FROZEN' | 'CLOSED' | 'BLOCKED';
}

export interface Transaction {
  id: string;
  reference: string;
  transactionType: 'DEPOSIT' | 'WITHDRAWAL' | 'TRANSFER' | 'REFUND' | 'REVERSAL';
  status: 'PENDING' | 'SUCCESS' | 'FAILED' | 'REVERSED';
  sourceId: string | null;
  destinationId: string | null;
  amount: number;
  currency: string;
  fees: number;
  remarks: string;
  createdAt: string;
}

export interface AdminMetrics {
  totalCustomers: number;
  totalAccountBalance: number;
  totalFeeRevenue: number;
  globalReconciliationPassed: boolean;
  totalTransactions: number;
  unresolvedFraudAlerts: number;
}

export interface UserDashboardData {
  walletBalance: number;
  walletCurrency: string;
  accounts: Account[];
  recentTransactions: Transaction[];
}
