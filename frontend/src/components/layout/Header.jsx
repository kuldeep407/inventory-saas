import React, { useState, useEffect, useRef, useCallback } from 'react';
import { useLocation } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import { useTheme } from '../../context/ThemeContext';
import { notificationsApi } from '../../services/api';
import { useOutsideClick } from '../../hooks/useOutsideClick';
import {
  FiMenu,
  FiBell,
  FiSun,
  FiMoon,
  FiSearch,
  FiCpu,
  FiCheckCircle,
  FiAlertCircle,
  FiPackage,
  FiUser,
  FiLogOut,
} from 'react-icons/fi';

export const Header = ({ onToggleSidebar, onOpenAi }) => {
  const { user, company, logout } = useAuth();
  const { theme, toggleTheme } = useTheme();
  const location = useLocation();

  const [unreadCount, setUnreadCount] = useState(0);
  const [notifications, setNotifications] = useState([]);
  const [showNotifications, setShowNotifications] = useState(false);
  const [showUserMenu, setShowUserMenu] = useState(false);

  const notificationsRef = useRef(null);
  const userMenuRef = useRef(null);

  const closeNotifications = useCallback(() => setShowNotifications(false), []);
  const closeUserMenu = useCallback(() => setShowUserMenu(false), []);

  useOutsideClick(notificationsRef, showNotifications, closeNotifications);
  useOutsideClick(userMenuRef, showUserMenu, closeUserMenu);

  // Derive current title
  const getPageTitle = (path) => {
    if (path === '/') return 'Dashboard & Analytics';
    if (path.startsWith('/inventory')) return 'Inventory & Stock Ledger';
    if (path.startsWith('/products')) return 'Product & SKU Catalog';
    if (path.startsWith('/orders')) return 'Sales Orders & Fulfillment';
    if (path.startsWith('/purchase-orders')) return 'Purchase Orders & Inbound Stock';
    if (path.startsWith('/warehouses')) return 'Fulfillment Centers & Warehouses';
    if (path.startsWith('/categories')) return 'Product Categories';
    if (path.startsWith('/suppliers')) return 'Suppliers & Vendors';
    if (path.startsWith('/customers')) return 'Customer Directory';
    if (path.startsWith('/employees')) return 'Team & RBAC Permissions';
    if (path.startsWith('/reports')) return 'Reports & Data Exports';
    if (path.startsWith('/audit-logs')) return 'Immutable Audit Trail';
    if (path.startsWith('/settings')) return 'Organization Settings';
    return 'InventoryOps Enterprise';
  };

  const fetchUnread = () => {
    notificationsApi.getUnreadCount()
      .then((res) => setUnreadCount(res?.data?.unreadCount || 0))
      .catch(() => {});
  };

  const loadNotifications = () => {
    notificationsApi.getNotifications({ size: 5 })
      .then((res) => setNotifications(res?.data?.content || []))
      .catch(() => {});
  };

  useEffect(() => {
    fetchUnread();
    const interval = setInterval(fetchUnread, 30000);
    return () => clearInterval(interval);
  }, []);

  const handleOpenNotifications = () => {
    setShowUserMenu(false);
    const next = !showNotifications;
    setShowNotifications(next);
    if (next) {
      loadNotifications();
    }
  };

  const handleToggleUserMenu = () => {
    setShowNotifications(false);
    setShowUserMenu((prev) => !prev);
  };

  const handleMarkAllRead = async () => {
    try {
      await notificationsApi.markAllRead();
      setUnreadCount(0);
      loadNotifications();
    } catch (e) {}
  };

  return (
    <header className="sticky top-0 z-30 h-16 bg-white/95 dark:bg-slate-900/95 backdrop-blur-md border-b border-slate-200/80 dark:border-slate-800 transition-colors">
      <div className="h-full px-3 sm:px-6 flex items-center justify-between">
        {/* Left: Mobile Toggle & Page Title */}
        <div className="flex items-center space-x-2 sm:space-x-3 min-w-0">
          <button
            onClick={onToggleSidebar}
            aria-label="Open navigation menu"
            className="p-2 -ml-1 rounded-xl text-slate-600 hover:text-slate-900 dark:text-slate-300 dark:hover:text-white hover:bg-slate-100 dark:hover:bg-slate-800 lg:hidden transition shrink-0"
          >
            <FiMenu className="w-5 h-5" />
          </button>

          <div className="min-w-0">
            <h1 className="text-sm sm:text-base md:text-lg font-bold text-slate-900 dark:text-white truncate max-w-[150px] xs:max-w-[220px] sm:max-w-none">
              {getPageTitle(location.pathname)}
            </h1>
            <p className="text-[11px] font-medium text-slate-400 dark:text-slate-500 hidden sm:block truncate">
              {company?.name} &bull; Multi-Tenant Workspace
            </p>
          </div>
        </div>

        {/* Right: Actions */}
        <div className="flex items-center space-x-1.5 sm:space-x-3 shrink-0">
          {/* AI Copilot Button */}
          <button
            onClick={onOpenAi}
            className="inline-flex items-center space-x-1.5 px-2.5 py-1.5 rounded-xl text-xs font-semibold bg-brand-50 text-brand-700 dark:bg-brand-950/60 dark:text-brand-300 border border-brand-200 dark:border-brand-800 hover:bg-brand-100 transition shadow-2xs"
            title="Open AI Inventory Copilot"
          >
            <FiCpu className="w-3.5 h-3.5 text-brand-600 dark:text-brand-400" />
            <span className="hidden xs:inline">AI Copilot</span>
          </button>

          {/* Theme Toggle */}
          <button
            onClick={toggleTheme}
            className="p-2 rounded-xl text-slate-500 hover:text-slate-900 dark:text-slate-400 dark:hover:text-white hover:bg-slate-100 dark:hover:bg-slate-800 transition"
            title="Toggle Light/Dark Theme"
          >
            {theme === 'dark' ? <FiSun className="w-4 h-4 text-amber-400" /> : <FiMoon className="w-4 h-4 text-slate-600" />}
          </button>

          {/* Notifications Dropdown */}
          <div className="relative" ref={notificationsRef}>
            <button
              type="button"
              onClick={handleOpenNotifications}
              aria-expanded={showNotifications}
              aria-haspopup="true"
              className="relative p-2 rounded-xl text-slate-500 hover:text-slate-900 dark:text-slate-400 dark:hover:text-white hover:bg-slate-100 dark:hover:bg-slate-800 transition"
              title="Notifications"
            >
              <FiBell className="w-4 h-4" />
              {unreadCount > 0 && (
                <span className="absolute top-1.5 right-1.5 w-2 h-2 rounded-full bg-rose-500 ring-2 ring-white dark:ring-slate-900"></span>
              )}
            </button>

            {showNotifications && (
              <div className="fixed inset-x-3 top-16 sm:inset-auto sm:absolute sm:right-0 sm:top-full sm:mt-2 w-auto sm:w-96 bg-white dark:bg-slate-900 rounded-2xl shadow-2xl border border-slate-200 dark:border-slate-800 py-3 z-50">
                <div className="px-4 pb-2 border-b border-slate-100 dark:border-slate-800 flex items-center justify-between">
                  <h4 className="text-xs font-bold text-slate-900 dark:text-white uppercase tracking-wider">
                    Notifications {unreadCount > 0 && `(${unreadCount})`}
                  </h4>
                  {unreadCount > 0 && (
                    <button
                      type="button"
                      onClick={handleMarkAllRead}
                      className="text-[11px] font-semibold text-brand-600 dark:text-brand-400 hover:underline"
                    >
                      Mark all read
                    </button>
                  )}
                </div>

                <div className="max-h-72 overflow-y-auto divide-y divide-slate-100 dark:divide-slate-800">
                  {notifications.length === 0 ? (
                    <div className="py-8 text-center text-xs text-slate-400">
                      No notifications to display
                    </div>
                  ) : (
                    notifications.map((n) => (
                      <div
                        key={n.id}
                        className={`p-3.5 hover:bg-slate-50 dark:hover:bg-slate-800/60 transition ${
                          !n.read ? 'bg-brand-50/40 dark:bg-brand-950/20' : ''
                        }`}
                      >
                        <div className="flex items-start space-x-2.5">
                          <div className="mt-0.5 shrink-0">
                            {n.type === 'LOW_STOCK' ? (
                              <FiAlertCircle className="w-4 h-4 text-rose-500" />
                            ) : n.type === 'ORDER_CREATED' ? (
                              <FiPackage className="w-4 h-4 text-brand-500" />
                            ) : (
                              <FiCheckCircle className="w-4 h-4 text-emerald-500" />
                            )}
                          </div>
                          <div className="flex-1 min-w-0">
                            <p className="text-xs font-semibold text-slate-800 dark:text-slate-200 truncate">
                              {n.title}
                            </p>
                            <p className="text-[11px] text-slate-500 dark:text-slate-400 mt-0.5 line-clamp-2">
                              {n.message}
                            </p>
                          </div>
                        </div>
                      </div>
                    ))
                  )}
                </div>
              </div>
            )}
          </div>

          {/* User Profile Avatar Dropdown */}
          <div className="relative" ref={userMenuRef}>
            <button
              type="button"
              onClick={handleToggleUserMenu}
              aria-expanded={showUserMenu}
              aria-haspopup="true"
              className="flex items-center space-x-2 p-1 rounded-xl hover:bg-slate-100 dark:hover:bg-slate-800 transition"
            >
              <div className="w-8 h-8 rounded-xl bg-gradient-to-tr from-brand-600 to-indigo-500 text-white font-bold text-xs flex items-center justify-center shadow-xs">
                {user?.firstName?.[0] || 'U'}
              </div>
              <span className="text-xs font-semibold text-slate-700 dark:text-slate-300 hidden md:inline-block">
                {user?.firstName}
              </span>
            </button>

            {showUserMenu && (
              <div className="absolute right-0 mt-2 w-56 max-w-[calc(100vw-2rem)] bg-white dark:bg-slate-900 rounded-xl shadow-xl border border-slate-200 dark:border-slate-800 py-2 z-50">
                <div className="px-4 py-2 border-b border-slate-100 dark:border-slate-800">
                  <p className="text-xs font-bold text-slate-900 dark:text-white truncate">
                    {user?.fullName}
                  </p>
                  <p className="text-[11px] text-slate-400 dark:text-slate-500 truncate">
                    {user?.email}
                  </p>
                  <span className="mt-1 inline-block text-[10px] uppercase font-bold tracking-wider px-1.5 py-0.5 rounded bg-brand-50 dark:bg-brand-950 text-brand-700 dark:text-brand-300">
                    {user?.currentRole}
                  </span>
                </div>

                <div className="pt-1">
                  <button
                    type="button"
                    onClick={() => {
                      setShowUserMenu(false);
                      logout();
                    }}
                    className="w-full flex items-center px-4 py-2 text-xs font-medium text-rose-600 hover:bg-rose-50 dark:hover:bg-rose-950/40 transition"
                  >
                    <FiLogOut className="w-3.5 h-3.5 mr-2" />
                    Sign Out
                  </button>
                </div>
              </div>
            )}
          </div>
        </div>
      </div>
    </header>
  );
};

