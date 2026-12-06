import React, { useState, useRef, useCallback } from 'react';
import { NavLink } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import { useOutsideClick } from '../../hooks/useOutsideClick';
import {
  FiGrid,
  FiBox,
  FiLayers,
  FiShoppingBag,
  FiTruck,
  FiHome,
  FiTag,
  FiUsers,
  FiUserCheck,
  FiBarChart2,
  FiFileText,
  FiSettings,
  FiLogOut,
  FiChevronDown,
  FiCheck,
  FiCpu,
  FiX,
} from 'react-icons/fi';

export const Sidebar = ({ isOpen, onClose, onOpenAi }) => {
  const { user, company, availableCompanies, switchCompany, logout } = useAuth();
  const [showCompanyMenu, setShowCompanyMenu] = useState(false);
  const companyMenuRef = useRef(null);
  const closeCompanyMenu = useCallback(() => setShowCompanyMenu(false), []);

  useOutsideClick(companyMenuRef, showCompanyMenu, closeCompanyMenu);

  const isAdmin = user?.currentRole === 'ADMIN';

  const navItems = [
    { name: 'Dashboard', path: '/', icon: FiGrid },
    { name: 'Inventory & Stock', path: '/inventory', icon: FiLayers },
    { name: 'Products & SKUs', path: '/products', icon: FiBox },
    { name: 'Sales Orders', path: '/orders', icon: FiShoppingBag },
    { name: 'Purchase Orders', path: '/purchase-orders', icon: FiTruck },
    { name: 'Warehouses', path: '/warehouses', icon: FiHome },
    { name: 'Categories', path: '/categories', icon: FiTag },
    { name: 'Suppliers', path: '/suppliers', icon: FiUsers },
    { name: 'Customers', path: '/customers', icon: FiUserCheck },
    { name: 'Team & Access', path: '/employees', icon: FiUsers, adminOnly: true },
    { name: 'Reports & Export', path: '/reports', icon: FiBarChart2, adminOnly: true },
    { name: 'Audit Trail', path: '/audit-logs', icon: FiFileText, adminOnly: true },
    { name: 'Settings', path: '/settings', icon: FiSettings, adminOnly: true },
  ].filter((item) => !item.adminOnly || isAdmin);

  return (
    <>
      {/* Mobile Backdrop */}
      {isOpen && (
        <div
          className="fixed inset-0 z-40 bg-slate-900/60 backdrop-blur-xs lg:hidden"
          onClick={onClose}
        />
      )}

      <aside
        className={`fixed top-0 bottom-0 left-0 z-40 w-64 bg-white dark:bg-slate-900 border-r border-slate-200 dark:border-slate-800 flex flex-col transition-transform duration-200 ease-in-out lg:translate-x-0 ${
          isOpen ? 'translate-x-0' : '-translate-x-full'
        }`}
      >
        {/* Brand Logo & Header */}
        <div className="h-16 flex items-center justify-between px-5 border-b border-slate-200/80 dark:border-slate-800">
          <div className="flex items-center space-x-2.5">
            <div className="w-9 h-9 rounded-xl bg-gradient-to-tr from-brand-600 to-indigo-500 flex items-center justify-center text-white font-black shadow-md shadow-brand-500/20 text-lg">
              IO
            </div>
            <div>
              <span className="font-bold text-base tracking-tight text-slate-900 dark:text-white">
                Inventory<span className="text-brand-600 dark:text-brand-400">Ops</span>
              </span>
              <span className="block text-[10px] font-medium uppercase tracking-wider text-slate-400 dark:text-slate-500">
                Enterprise SaaS
              </span>
            </div>
          </div>

          <button
            onClick={onClose}
            className="p-1.5 rounded-xl text-slate-400 hover:text-slate-700 dark:hover:text-slate-200 hover:bg-slate-100 dark:hover:bg-slate-800 lg:hidden transition"
            aria-label="Close menu"
          >
            <FiX className="w-5 h-5" />
          </button>
        </div>

        {/* Multi-Tenant Organization Switcher */}
        <div ref={companyMenuRef} className="p-3 border-b border-slate-100 dark:border-slate-800/60 relative">
          <button
            type="button"
            onClick={() => setShowCompanyMenu((prev) => !prev)}
            aria-expanded={showCompanyMenu}
            aria-haspopup="true"
            className="w-full flex items-center justify-between p-2 rounded-xl bg-slate-50 dark:bg-slate-800/60 hover:bg-slate-100 dark:hover:bg-slate-800 border border-slate-200/80 dark:border-slate-700/60 transition text-left"
          >
            <div className="truncate pr-2">
              <span className="block text-[11px] font-semibold text-slate-400 dark:text-slate-500 uppercase tracking-wider">
                Organization
              </span>
              <span className="block text-sm font-semibold text-slate-800 dark:text-slate-200 truncate">
                {company?.name || 'My Organization'}
              </span>
            </div>
            <FiChevronDown className="w-4 h-4 text-slate-400 shrink-0" />
          </button>

          {/* Org Switcher Dropdown */}
          {showCompanyMenu && (
            <div className="absolute top-full left-3 right-3 mt-1 py-1.5 bg-white dark:bg-slate-800 rounded-xl shadow-xl border border-slate-200 dark:border-slate-700 z-50">
              <div className="px-3 py-1.5 text-xs font-semibold text-slate-400 uppercase tracking-wider">
                Switch Tenant Workspace
              </div>
              {availableCompanies.map((c) => (
                <button
                  key={c.id}
                  onClick={() => {
                    switchCompany(c.id);
                    setShowCompanyMenu(false);
                  }}
                  className="w-full flex items-center justify-between px-3 py-2 text-xs font-medium text-slate-700 dark:text-slate-200 hover:bg-brand-50 dark:hover:bg-slate-700 transition"
                >
                  <span className="truncate">{c.name}</span>
                  {company?.id === c.id && <FiCheck className="w-4 h-4 text-brand-600 shrink-0 ml-2" />}
                </button>
              ))}
            </div>
          )}
        </div>

        {/* AI Assistant Quick Pill */}
        <div className="px-3 pt-2">
          <button
            onClick={onOpenAi}
            className="w-full flex items-center justify-between px-3 py-2 rounded-xl bg-gradient-to-r from-brand-600/10 via-indigo-600/10 to-sky-600/10 border border-brand-200 dark:border-brand-800/60 text-brand-700 dark:text-brand-300 hover:bg-brand-50 dark:hover:bg-brand-950/40 transition group"
          >
            <div className="flex items-center space-x-2">
              <FiCpu className="w-4 h-4 text-brand-600 dark:text-brand-400 group-hover:rotate-12 transition-transform" />
              <span className="text-xs font-semibold">AI Inventory Assistant</span>
            </div>
            <span className="text-[10px] uppercase font-bold px-1.5 py-0.5 rounded bg-brand-600 text-white">
              Grounded
            </span>
          </button>
        </div>

        {/* Nav Links */}
        <div className="flex-1 overflow-y-auto px-3 py-3 space-y-1">
          {navItems.map((item) => (
            <NavLink
              key={item.path}
              to={item.path}
              end={item.path === '/'}
              onClick={() => {
                if (window.innerWidth < 1024) onClose();
              }}
              className={({ isActive }) =>
                `flex items-center px-3 py-2 rounded-xl text-xs font-medium transition ${
                  isActive
                    ? 'bg-brand-50 text-brand-700 dark:bg-brand-950/50 dark:text-brand-300 font-semibold shadow-xs'
                    : 'text-slate-600 dark:text-slate-400 hover:bg-slate-100 dark:hover:bg-slate-800/60 hover:text-slate-900 dark:hover:text-slate-200'
                }`
              }
            >
              <item.icon className="w-4 h-4 mr-3 shrink-0" />
              <span>{item.name}</span>
            </NavLink>
          ))}
        </div>

        {/* User Card & Logout */}
        <div className="p-3 border-t border-slate-200 dark:border-slate-800">
          <div className="flex items-center justify-between p-2 rounded-xl bg-slate-50 dark:bg-slate-800/40">
            <div className="flex items-center space-x-2.5 truncate mr-2">
              <div className="w-8 h-8 rounded-lg bg-brand-100 dark:bg-brand-950 text-brand-700 dark:text-brand-300 font-bold flex items-center justify-center text-xs shrink-0">
                {user?.firstName?.[0] || 'U'}
              </div>
              <div className="truncate">
                <p className="text-xs font-semibold text-slate-800 dark:text-slate-200 truncate">
                  {user?.fullName || 'User'}
                </p>
                <p className="text-[10px] text-slate-400 dark:text-slate-500 capitalize truncate">
                  {user?.currentRole?.replace(/_/g, ' ').toLowerCase() || 'Admin'}
                </p>
              </div>
            </div>
            <button
              onClick={logout}
              title="Sign Out"
              className="p-1.5 rounded-lg text-slate-400 hover:text-rose-600 hover:bg-rose-50 dark:hover:bg-rose-950/40 transition"
            >
              <FiLogOut className="w-4 h-4" />
            </button>
          </div>
        </div>
      </aside>
    </>
  );
};

