import React, { useState } from 'react';
import { analyticsApi } from '../../services/api';
import { useToast } from '../../context/ToastContext';
import { FiDownload, FiFileText, FiBarChart2, FiCheckCircle, FiLoader } from 'react-icons/fi';

export const ReportsPage = () => {
  const toast = useToast();
  const [downloadingInventory, setDownloadingInventory] = useState(false);
  const [downloadingOrders, setDownloadingOrders] = useState(false);

  const triggerBlobDownload = (blobData, filename) => {
    const blob = blobData instanceof Blob ? blobData : new Blob([blobData], { type: 'text/csv;charset=utf-8;' });
    const url = window.URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.setAttribute('download', filename);
    document.body.appendChild(link);
    link.click();
    link.remove();
    window.URL.revokeObjectURL(url);
  };

  const handleDownloadInventory = async () => {
    if (downloadingInventory) return;
    setDownloadingInventory(true);
    try {
      const blob = await analyticsApi.downloadInventoryCsv();
      const dateStamp = new Date().toISOString().split('T')[0];
      triggerBlobDownload(blob, `inventory-valuation-${dateStamp}.csv`);
      toast.success('Inventory valuation CSV downloaded successfully.');
    } catch (err) {
      toast.error(err.message || 'Failed to download inventory report');
    } finally {
      setDownloadingInventory(false);
    }
  };

  const handleDownloadOrders = async () => {
    if (downloadingOrders) return;
    setDownloadingOrders(true);
    try {
      const blob = await analyticsApi.downloadOrdersCsv();
      const dateStamp = new Date().toISOString().split('T')[0];
      triggerBlobDownload(blob, `sales-orders-${dateStamp}.csv`);
      toast.success('Sales orders CSV downloaded successfully.');
    } catch (err) {
      toast.error(err.message || 'Failed to download sales orders report');
    } finally {
      setDownloadingOrders(false);
    }
  };

  return (
    <div className="space-y-5 sm:space-y-6">
      <div className="bg-white dark:bg-slate-900 p-4 sm:p-5 rounded-2xl border border-slate-200/80 dark:border-slate-800 shadow-xs">
        <h2 className="text-lg sm:text-xl font-bold text-slate-900 dark:text-white tracking-tight">
          Reports & Business Data Exports
        </h2>
        <p className="text-xs text-slate-500 dark:text-slate-400 mt-0.5">
          Generate structured UTF-8 CSV exports for ERP integration, tax preparation, and supply chain audits
        </p>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-2 gap-4 sm:gap-6">
        {/* Inventory Report Card */}
        <div className="bg-white dark:bg-slate-900 rounded-2xl p-5 sm:p-6 border border-slate-200/80 dark:border-slate-800 shadow-xs hover:shadow-sm transition flex flex-col justify-between">
          <div>
            <div className="w-12 h-12 rounded-xl bg-brand-50 text-brand-600 dark:bg-brand-950 dark:text-brand-400 flex items-center justify-center mb-4">
              <FiFileText className="w-6 h-6" />
            </div>
            <h3 className="text-base font-bold text-slate-900 dark:text-white">
              Inventory & Valuation Catalog Export
            </h3>
            <p className="mt-2 text-xs text-slate-500 dark:text-slate-400 leading-relaxed">
              Complete snapshot of all SKU products, physical & reserved balances per warehouse, unit cost, selling price, tax percentage, and calculated inventory valuation.
            </p>

            <ul className="mt-4 space-y-1.5 text-xs text-slate-600 dark:text-slate-300">
              <li className="flex items-center"><FiCheckCircle className="w-3.5 h-3.5 text-emerald-500 mr-2 shrink-0" /> Product Name, SKU, Barcode, Category & Warehouse</li>
              <li className="flex items-center"><FiCheckCircle className="w-3.5 h-3.5 text-emerald-500 mr-2 shrink-0" /> Available & Reserved Stock, Cost, Selling & Tax %</li>
              <li className="flex items-center"><FiCheckCircle className="w-3.5 h-3.5 text-emerald-500 mr-2 shrink-0" /> Calculated Valuation & Buffer Stock Status</li>
            </ul>
          </div>

          <div className="mt-6 pt-4 border-t border-slate-100 dark:border-slate-800">
            <button
              type="button"
              onClick={handleDownloadInventory}
              disabled={downloadingInventory}
              className="w-full inline-flex items-center justify-center py-2.5 px-4 rounded-xl text-xs font-semibold text-white bg-brand-600 hover:bg-brand-700 disabled:opacity-60 disabled:cursor-not-allowed transition shadow-xs"
            >
              {downloadingInventory ? (
                <>
                  <FiLoader className="w-4 h-4 mr-2 animate-spin" />
                  Generating Inventory CSV...
                </>
              ) : (
                <>
                  <FiDownload className="w-4 h-4 mr-2" />
                  Download Inventory CSV (.csv)
                </>
              )}
            </button>
          </div>
        </div>

        {/* Orders Report Card */}
        <div className="bg-white dark:bg-slate-900 rounded-2xl p-5 sm:p-6 border border-slate-200/80 dark:border-slate-800 shadow-xs hover:shadow-sm transition flex flex-col justify-between">
          <div>
            <div className="w-12 h-12 rounded-xl bg-emerald-50 text-emerald-600 dark:bg-emerald-950 dark:text-emerald-400 flex items-center justify-center mb-4">
              <FiBarChart2 className="w-6 h-6" />
            </div>
            <h3 className="text-base font-bold text-slate-900 dark:text-white">
              Sales Order Transactions & Fulfillment Log
            </h3>
            <p className="mt-2 text-xs text-slate-500 dark:text-slate-400 leading-relaxed">
              Comprehensive transaction history of sales orders, customer accounts, payment statuses, subtotals, tax breakdowns, warehouses, and shipping details.
            </p>

            <ul className="mt-4 space-y-1.5 text-xs text-slate-600 dark:text-slate-300">
              <li className="flex items-center"><FiCheckCircle className="w-3.5 h-3.5 text-emerald-500 mr-2 shrink-0" /> Order Number, Customer & Order Date</li>
              <li className="flex items-center"><FiCheckCircle className="w-3.5 h-3.5 text-emerald-500 mr-2 shrink-0" /> Subtotal, Tax, Total Amount & Payment Status</li>
              <li className="flex items-center"><FiCheckCircle className="w-3.5 h-3.5 text-emerald-500 mr-2 shrink-0" /> Warehouse, Fulfillment Status & Shipping Info</li>
            </ul>
          </div>

          <div className="mt-6 pt-4 border-t border-slate-100 dark:border-slate-800">
            <button
              type="button"
              onClick={handleDownloadOrders}
              disabled={downloadingOrders}
              className="w-full inline-flex items-center justify-center py-2.5 px-4 rounded-xl text-xs font-semibold text-white bg-emerald-600 hover:bg-emerald-700 disabled:opacity-60 disabled:cursor-not-allowed transition shadow-xs"
            >
              {downloadingOrders ? (
                <>
                  <FiLoader className="w-4 h-4 mr-2 animate-spin" />
                  Generating Sales Orders CSV...
                </>
              ) : (
                <>
                  <FiDownload className="w-4 h-4 mr-2" />
                  Download Orders History CSV (.csv)
                </>
              )}
            </button>
          </div>
        </div>
      </div>
    </div>
  );
};
