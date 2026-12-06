import React, { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import { analyticsApi } from '../../services/api';
import { useAuth } from '../../context/AuthContext';
import { StatCard } from '../../components/common/StatCard';
import { StatusBadge } from '../../components/common/StatusBadge';
import { LoadingSpinner } from '../../components/common/LoadingSpinner';
import { formatINR, formatINRCompact } from '../../utils/currency';
import {
  FiDollarSign,
  FiShoppingBag,
  FiClock,
  FiAlertTriangle,
  FiBox,
  FiLayers,
  FiPlus,
  FiArrowRight,
  FiTruck,
  FiActivity,
} from 'react-icons/fi';
import {
  AreaChart,
  Area,
  XAxis,
  YAxis,
  CartesianGrid,
  Tooltip,
  ResponsiveContainer,
  BarChart,
  Bar,
} from 'recharts';

export const DashboardPage = () => {
  const { user, company } = useAuth();
  const isAdmin = user?.currentRole === 'ADMIN';
  const [metrics, setMetrics] = useState(null);
  const [range, setRange] = useState('6M');
  const [loading, setLoading] = useState(true);
  const [chartLoading, setChartLoading] = useState(false);

  useEffect(() => {
    let active = true;
    if (metrics) {
      setChartLoading(true);
    } else {
      setLoading(true);
    }
    analyticsApi.getDashboardMetrics(range)
      .then((res) => {
        if (active && res?.data) {
          setMetrics(res.data);
        }
      })
      .catch((err) => console.error('Failed to load metrics:', err))
      .finally(() => {
        if (active) {
          setLoading(false);
          setChartLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [range]);

  if (loading) {
    return <LoadingSpinner message="Calculating real-time analytics..." />;
  }

  const currency = company?.currency || 'INR';

  return (
    <div className="space-y-5 sm:space-y-6">
      {/* Top Banner & Quick Actions */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 bg-white dark:bg-slate-900 p-4 sm:p-5 rounded-2xl border border-slate-200/80 dark:border-slate-800 shadow-xs">
        <div>
          <h2 className="text-lg sm:text-xl font-bold text-slate-900 dark:text-white tracking-tight">
            Executive Operations Dashboard
          </h2>
          <p className="text-xs text-slate-500 dark:text-slate-400 mt-0.5">
            Real-time supply chain overview, fulfillment throughput & stock health
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <Link
            to="/orders"
            className="inline-flex items-center px-3 py-2 text-xs font-semibold rounded-xl text-white bg-brand-600 hover:bg-brand-700 transition shadow-xs"
          >
            <FiPlus className="w-3.5 h-3.5 mr-1.5" />
            New Sales Order
          </Link>
          {isAdmin && (
            <Link
              to="/inventory"
              className="inline-flex items-center px-3 py-2 text-xs font-semibold rounded-xl text-slate-700 dark:text-slate-200 bg-slate-50 dark:bg-slate-800 hover:bg-slate-100 dark:hover:bg-slate-700 border border-slate-200/80 dark:border-slate-700 transition"
            >
              <FiActivity className="w-3.5 h-3.5 mr-1.5" />
              Adjust / Transfer Stock
            </Link>
          )}
        </div>
      </div>

      {/* KPI Stats Grid */}
      <div className="grid grid-cols-1 xs:grid-cols-2 lg:grid-cols-4 gap-3 sm:gap-4 items-stretch">
        <StatCard
          title="Total Recognized Revenue"
          value={formatINR(metrics?.totalRevenue || 0)}
          change={`Currency: ${currency}`}
          changeType="positive"
          icon={FiDollarSign}
          color="brand"
        />
        <StatCard
          title="Total Sales Orders"
          value={metrics?.totalOrders || 0}
          change="+12 today"
          changeType="positive"
          icon={FiShoppingBag}
          color="emerald"
        />
        <StatCard
          title="Awaiting Fulfillment"
          value={metrics?.pendingOrders || 0}
          change={metrics?.pendingOrders > 0 ? 'Requires attention' : 'All clear'}
          changeType={metrics?.pendingOrders > 0 ? 'negative' : 'positive'}
          icon={FiClock}
          color="amber"
        />
        <StatCard
          title="Low Stock Buffer Warnings"
          value={metrics?.lowStockCount || 0}
          change={metrics?.lowStockCount > 0 ? 'Immediate PO needed' : 'Optimal'}
          changeType={metrics?.lowStockCount > 0 ? 'negative' : 'positive'}
          icon={FiAlertTriangle}
          color="rose"
        />
      </div>

      {/* Secondary Quick Metrics */}
      <div className="grid grid-cols-2 md:grid-cols-4 gap-3 sm:gap-4 items-stretch">
        <div className="min-w-0 p-3.5 sm:p-4 rounded-2xl bg-white dark:bg-slate-900 border border-slate-200/80 dark:border-slate-800 shadow-xs overflow-hidden">
          <span className="text-xs text-slate-400 font-medium block truncate">SKU Catalog</span>
          <p className="text-base sm:text-lg font-bold text-slate-900 dark:text-white mt-1 truncate tabular-nums">{metrics?.totalProducts || 0}</p>
        </div>
        <div className="min-w-0 p-3.5 sm:p-4 rounded-2xl bg-white dark:bg-slate-900 border border-slate-200/80 dark:border-slate-800 shadow-xs overflow-hidden">
          <span className="text-xs text-slate-400 font-medium block truncate">Stocked Units</span>
          <p className="text-base sm:text-lg font-bold text-slate-900 dark:text-white mt-1 truncate tabular-nums">{Number(metrics?.totalStockUnits || 0).toLocaleString()}</p>
        </div>
        <div className="min-w-0 p-3.5 sm:p-4 rounded-2xl bg-white dark:bg-slate-900 border border-slate-200/80 dark:border-slate-800 shadow-xs overflow-hidden">
          <span className="text-xs text-slate-400 font-medium block truncate">Warehouses</span>
          <p className="text-base sm:text-lg font-bold text-slate-900 dark:text-white mt-1 truncate tabular-nums">{metrics?.totalWarehouses || 0}</p>
        </div>
        <div className="min-w-0 p-3.5 sm:p-4 rounded-2xl bg-white dark:bg-slate-900 border border-slate-200/80 dark:border-slate-800 shadow-xs overflow-hidden">
          <span className="text-xs text-slate-400 font-medium block truncate">Suppliers</span>
          <p className="text-base sm:text-lg font-bold text-slate-900 dark:text-white mt-1 truncate tabular-nums">{metrics?.totalSuppliers || 0}</p>
        </div>
      </div>

      {/* Analytics Charts Section */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-5 sm:gap-6">
        {/* Sales Trend Chart */}
        <div className="min-w-0 lg:col-span-2 bg-white dark:bg-slate-900 p-4 sm:p-5 rounded-2xl border border-slate-200/80 dark:border-slate-800 shadow-xs">
          <div className="flex flex-col xs:flex-row xs:items-center justify-between gap-2 mb-4">
            <div>
              <h3 className="text-sm font-bold text-slate-900 dark:text-white">Revenue & Sales Trends</h3>
              <p className="text-xs text-slate-400">
                {range === '5Y' ? 'Annual gross recognized volume' : 'Monthly gross recognized volume'}
              </p>
            </div>
            <div className="flex items-center gap-2 self-start xs:self-auto">
              {chartLoading && (
                <span className="text-[11px] font-medium text-brand-600 dark:text-brand-400 animate-pulse">
                  Updating...
                </span>
              )}
              <select
                aria-label="Revenue trend date range"
                value={range}
                onChange={(e) => setRange(e.target.value)}
                disabled={chartLoading}
                className="text-xs font-semibold px-3 py-1.5 rounded-xl border border-slate-200 dark:border-slate-700 bg-slate-50 dark:bg-slate-800 text-slate-700 dark:text-slate-200 focus:outline-hidden focus:ring-2 focus:ring-brand-500 disabled:opacity-60"
              >
                <option value="6M">Last 6 Months</option>
                <option value="1Y">Last 1 Year</option>
                <option value="5Y">Last 5 Years</option>
              </select>
            </div>
          </div>

          <div className={`h-64 sm:h-72 w-full transition-opacity duration-150 ${chartLoading ? 'opacity-50' : 'opacity-100'}`}>
            {(!metrics?.salesTrends || metrics.salesTrends.length === 0) ? (
              <div className="h-full flex items-center justify-center text-xs text-slate-400">
                No sales orders recorded for this period.
              </div>
            ) : (
              <ResponsiveContainer width="100%" height="100%">
                <AreaChart data={metrics.salesTrends} margin={{ top: 10, right: 10, left: -20, bottom: 0 }}>
                  <defs>
                    <linearGradient id="salesGrad" x1="0" y1="0" x2="0" y2="1">
                      <stop offset="5%" stopColor="#6366f1" stopOpacity={0.4}/>
                      <stop offset="95%" stopColor="#6366f1" stopOpacity={0.0}/>
                    </linearGradient>
                  </defs>
                  <CartesianGrid strokeDasharray="3 3" vertical={false} stroke="#e2e8f0" opacity={0.5} />
                  <XAxis dataKey="date" tick={{ fontSize: 11, fill: '#94a3b8' }} tickLine={false} axisLine={false} />
                  <YAxis tick={{ fontSize: 11, fill: '#94a3b8' }} tickLine={false} axisLine={false} tickFormatter={(val) => formatINRCompact(val)} />
                  <Tooltip
                    formatter={(val, _name, item) => [
                      `${formatINR(val)} (${item?.payload?.orders ?? 0} orders)`,
                      'Sales',
                    ]}
                    contentStyle={{ backgroundColor: '#1e293b', border: 'none', borderRadius: '12px', fontSize: '12px', color: '#fff' }}
                  />
                  <Area type="monotone" dataKey="sales" stroke="#6366f1" strokeWidth={2.5} fillOpacity={1} fill="url(#salesGrad)" />
                </AreaChart>
              </ResponsiveContainer>
            )}
          </div>
        </div>

        {/* Category Breakdown Chart */}
        <div className="min-w-0 bg-white dark:bg-slate-900 p-4 sm:p-5 rounded-2xl border border-slate-200/80 dark:border-slate-800 shadow-xs">
          <div className="flex items-center justify-between mb-4">
            <div>
              <h3 className="text-sm font-bold text-slate-900 dark:text-white">Stock by Category</h3>
              <p className="text-xs text-slate-400">Physical units in storage</p>
            </div>
          </div>

          <div className="h-64 sm:h-72 w-full">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={metrics?.categoryBreakdown || []} margin={{ top: 10, right: 10, left: -20, bottom: 0 }}>
                <CartesianGrid strokeDasharray="3 3" vertical={false} stroke="#e2e8f0" opacity={0.5} />
                <XAxis dataKey="category" tick={{ fontSize: 10, fill: '#94a3b8' }} tickLine={false} axisLine={false} />
                <YAxis tick={{ fontSize: 11, fill: '#94a3b8' }} tickLine={false} axisLine={false} />
                <Tooltip
                  formatter={(val) => [Number(val).toLocaleString(), 'Units']}
                  contentStyle={{ backgroundColor: '#1e293b', border: 'none', borderRadius: '12px', fontSize: '12px', color: '#fff' }}
                />
                <Bar dataKey="stockUnits" fill="#3b82f6" radius={[6, 6, 0, 0]} />
              </BarChart>
            </ResponsiveContainer>
          </div>
        </div>
      </div>

      {/* Two Column Grid: Recent Orders & Stock Movements */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-5 sm:gap-6">
        {/* Recent Orders */}
        <div className="bg-white dark:bg-slate-900 rounded-2xl border border-slate-200/80 dark:border-slate-800 shadow-xs overflow-hidden">
          <div className="p-4 sm:p-5 border-b border-slate-100 dark:border-slate-800 flex items-center justify-between">
            <div>
              <h3 className="text-sm font-bold text-slate-900 dark:text-white">Recent Sales Orders</h3>
              <p className="text-xs text-slate-400">Latest customer transactions</p>
            </div>
            <Link to="/orders" className="text-xs font-semibold text-brand-600 dark:text-brand-400 hover:underline flex items-center">
              View all <FiArrowRight className="w-3.5 h-3.5 ml-1" />
            </Link>
          </div>

          <div className="overflow-x-auto w-full">
            <table className="w-full text-left text-xs min-w-[420px]">
              <thead className="bg-slate-50 dark:bg-slate-800/50 text-slate-500 font-semibold uppercase tracking-wider text-[10px]">
                <tr>
                  <th className="py-3 px-4">Order #</th>
                  <th className="py-3 px-4">Customer</th>
                  <th className="py-3 px-4">Total</th>
                  <th className="py-3 px-4">Status</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
                {metrics?.recentOrders?.length === 0 ? (
                  <tr>
                    <td colSpan={4} className="py-6 text-center text-slate-400">No orders yet</td>
                  </tr>
                ) : (
                  metrics?.recentOrders?.map((o) => (
                    <tr key={o.id} className="hover:bg-slate-50 dark:hover:bg-slate-800/40 transition">
                      <td className="py-3 px-4 font-mono font-bold text-slate-900 dark:text-white">{o.orderNumber}</td>
                      <td className="py-3 px-4 text-slate-600 dark:text-slate-300 truncate max-w-[120px]">{o.customerName}</td>
                      <td className="py-3 px-4 font-semibold text-slate-900 dark:text-white">{formatINR(o.totalAmount)}</td>
                      <td className="py-3 px-4"><StatusBadge status={o.status} /></td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>
        </div>

        {/* Recent Ledger Movements */}
        <div className="bg-white dark:bg-slate-900 rounded-2xl border border-slate-200/80 dark:border-slate-800 shadow-xs overflow-hidden">
          <div className="p-4 sm:p-5 border-b border-slate-100 dark:border-slate-800 flex items-center justify-between">
            <div>
              <h3 className="text-sm font-bold text-slate-900 dark:text-white">Auditable Stock Activity</h3>
              <p className="text-xs text-slate-400">Live inventory movement stream</p>
            </div>
            <Link to="/inventory" className="text-xs font-semibold text-brand-600 dark:text-brand-400 hover:underline flex items-center">
              View ledger <FiArrowRight className="w-3.5 h-3.5 ml-1" />
            </Link>
          </div>

          <div className="overflow-x-auto w-full">
            <table className="w-full text-left text-xs min-w-[420px]">
              <thead className="bg-slate-50 dark:bg-slate-800/50 text-slate-500 font-semibold uppercase tracking-wider text-[10px]">
                <tr>
                  <th className="py-3 px-4">SKU / Product</th>
                  <th className="py-3 px-4">Type</th>
                  <th className="py-3 px-4">Qty</th>
                  <th className="py-3 px-4">New Balance</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
                {metrics?.recentMovements?.length === 0 ? (
                  <tr>
                    <td colSpan={4} className="py-6 text-center text-slate-400">No stock movements recorded</td>
                  </tr>
                ) : (
                  metrics?.recentMovements?.map((m) => (
                    <tr key={m.id} className="hover:bg-slate-50 dark:hover:bg-slate-800/40 transition">
                      <td className="py-3 px-4 truncate max-w-[150px]">
                        <span className="block font-bold text-slate-900 dark:text-white truncate">{m.productName}</span>
                        <span className="text-[10px] text-slate-400 font-mono">{m.productSku}</span>
                      </td>
                      <td className="py-3 px-4"><StatusBadge status={m.movementType} /></td>
                      <td className="py-3 px-4 font-semibold text-slate-800 dark:text-slate-200">{m.quantity}</td>
                      <td className="py-3 px-4 font-mono font-bold text-brand-600 dark:text-brand-400">{m.newStock}</td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>
        </div>
      </div>
    </div>
  );
};

