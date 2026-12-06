import React from 'react';
import { useAuth } from '../../context/AuthContext';
import { FiSettings, FiShield, FiBriefcase, FiUser, FiGlobe } from 'react-icons/fi';

export const SettingsPage = () => {
  const { user, company } = useAuth();

  return (
    <div className="space-y-5 sm:space-y-6">
      <div className="bg-white dark:bg-slate-900 p-4 sm:p-5 rounded-2xl border border-slate-200/80 dark:border-slate-800 shadow-xs">
        <h2 className="text-lg sm:text-xl font-bold text-slate-900 dark:text-white tracking-tight">
          Organization & Tenant Settings
        </h2>
        <p className="text-xs text-slate-500 dark:text-slate-400 mt-0.5">
          Tenant-level configuration, base operational currency, tax schemas, and identity isolation
        </p>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-5 sm:gap-6">
        {/* Left Column: Tenant Information */}
        <div className="lg:col-span-2 space-y-5 sm:space-y-6">
          <div className="bg-white dark:bg-slate-900 rounded-2xl p-5 sm:p-6 border border-slate-200/80 dark:border-slate-800 shadow-xs">
            <h3 className="text-sm font-bold text-slate-900 dark:text-white flex items-center mb-4">
              <FiBriefcase className="w-4 h-4 mr-2 text-brand-600" />
              Tenant Organization Profile
            </h3>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 text-xs">
              <div>
                <label className="block text-slate-400 font-medium mb-1">Company Name</label>
                <p className="font-bold text-slate-800 dark:text-slate-200 text-sm">{company?.name || 'My Organization'}</p>
              </div>

              <div>
                <label className="block text-slate-400 font-medium mb-1">Unique Tenant Slug</label>
                <p className="font-mono font-bold text-slate-800 dark:text-slate-200 text-sm">{company?.slug || 'my-tenant'}</p>
              </div>

              <div>
                <label className="block text-slate-400 font-medium mb-1">Operating Currency</label>
                <p className="font-bold text-slate-800 dark:text-slate-200 text-sm">{company?.currency || 'INR'} (₹)</p>
              </div>

              <div>
                <label className="block text-slate-400 font-medium mb-1">Default Sales Tax Rate</label>
                <p className="font-bold text-slate-800 dark:text-slate-200 text-sm">{company?.taxRate || '10.00'}%</p>
              </div>

              <div className="sm:col-span-2">
                <label className="block text-slate-400 font-medium mb-1">Headquarters Address</label>
                <p className="text-slate-700 dark:text-slate-300">{company?.address || '100 Enterprise Way, Suite 500'}</p>
              </div>
            </div>
          </div>

          {/* User Profile */}
          <div className="bg-white dark:bg-slate-900 rounded-2xl p-5 sm:p-6 border border-slate-200/80 dark:border-slate-800 shadow-xs">
            <h3 className="text-sm font-bold text-slate-900 dark:text-white flex items-center mb-4">
              <FiUser className="w-4 h-4 mr-2 text-brand-600" />
              Operator Identity & Profile
            </h3>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 text-xs">
              <div>
                <label className="block text-slate-400 font-medium mb-1">Full Name</label>
                <p className="font-bold text-slate-800 dark:text-slate-200 text-sm">{user?.fullName}</p>
              </div>

              <div>
                <label className="block text-slate-400 font-medium mb-1">Email</label>
                <p className="font-mono text-slate-800 dark:text-slate-200">{user?.email}</p>
              </div>

              <div>
                <label className="block text-slate-400 font-medium mb-1">Role in Current Tenant</label>
                <span className="inline-block mt-0.5 px-2.5 py-0.5 rounded-full text-xs font-bold bg-brand-50 text-brand-700 dark:bg-brand-950 dark:text-brand-300">
                  {user?.currentRole}
                </span>
              </div>

              <div>
                <label className="block text-slate-400 font-medium mb-1">Phone</label>
                <p className="text-slate-700 dark:text-slate-300">{user?.phone || 'Not configured'}</p>
              </div>
            </div>
          </div>
        </div>

        {/* Right Column: Multi-Tenant Architecture & Security Info */}
        <div className="space-y-5 sm:space-y-6">
          <div className="bg-white dark:bg-slate-900 rounded-2xl p-5 sm:p-6 border border-slate-200/80 dark:border-slate-800 shadow-xs">
            <h3 className="text-sm font-bold text-slate-900 dark:text-white flex items-center mb-3">
              <FiShield className="w-4 h-4 mr-2 text-emerald-500" />
              Tenant Context & Isolation
            </h3>
            <p className="text-xs text-slate-500 leading-relaxed">
              Every database query and mutation is strictly filtered server-side via cryptographic JWT claims. All inventory movements, orders, and ledger trails are logically isolated.
            </p>

            <div className="mt-4 pt-3 border-t border-slate-100 dark:border-slate-800 space-y-2 text-[11px] font-mono">
              <div>
                <span className="text-slate-400 block">Tenant UUID:</span>
                <span className="text-slate-800 dark:text-slate-200 truncate block">{company?.id || 'N/A'}</span>
              </div>
              <div>
                <span className="text-slate-400 block">User UUID:</span>
                <span className="text-slate-800 dark:text-slate-200 truncate block">{user?.id || 'N/A'}</span>
              </div>
            </div>
          </div>

          <div className="bg-gradient-to-br from-brand-600 to-indigo-700 rounded-2xl p-6 text-white shadow-md">
            <h4 className="font-bold text-sm">Need Custom Integrations?</h4>
            <p className="mt-1 text-xs text-brand-100 leading-relaxed">
              InventoryOps supports REST APIs and direct Razorpay Payment Link integrations to connect with your storefront, ERP, and accounting tools.
            </p>
          </div>
        </div>
      </div>
    </div>
  );
};

