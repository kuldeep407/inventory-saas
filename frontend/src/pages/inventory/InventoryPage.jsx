import React, { useState, useEffect } from 'react';
import { inventoryApi, warehousesApi, productsApi } from '../../services/api';
import { useAuth } from '../../context/AuthContext';
import { StatusBadge } from '../../components/common/StatusBadge';
import { Pagination } from '../../components/common/Pagination';
import { Modal } from '../../components/common/Modal';
import { LoadingSpinner } from '../../components/common/LoadingSpinner';
import { EmptyState } from '../../components/common/EmptyState';
import {
  FiLayers,
  FiRepeat,
  FiSliders,
  FiSearch,
  FiPlus,
  FiAlertTriangle,
  FiCheckCircle,
  FiArrowRight,
  FiMapPin,
} from 'react-icons/fi';

export const InventoryPage = () => {
  const { user } = useAuth();
  const isAdmin = user?.currentRole === 'ADMIN';
  const [activeTab, setActiveTab] = useState('balances'); // 'balances' | 'movements'
  const [inventories, setInventories] = useState([]);
  const [movements, setMovements] = useState([]);
  const [warehouses, setWarehouses] = useState([]);
  const [products, setProducts] = useState([]);

  const [loading, setLoading] = useState(true);
  const [selectedWarehouse, setSelectedWarehouse] = useState('');
  const [selectedProduct, setSelectedProduct] = useState('');
  const [movementType, setMovementType] = useState('');

  // Pagination states
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const [totalElements, setTotalElements] = useState(0);

  // Modals
  const [adjustModalOpen, setAdjustModalOpen] = useState(false);
  const [transferModalOpen, setTransferModalOpen] = useState(false);
  const [modalLoading, setModalLoading] = useState(false);
  const [modalError, setModalError] = useState('');

  // Form states
  const [adjustForm, setAdjustForm] = useState({ productId: '', warehouseId: '', newQuantity: 0, notes: '' });
  const [transferForm, setTransferForm] = useState({ productId: '', fromWarehouseId: '', toWarehouseId: '', quantity: 1, notes: '' });

  useEffect(() => {
    // Load lookup data
    warehousesApi.getAllWarehouses().then((res) => setWarehouses(res?.data || [])).catch(() => {});
    productsApi.getAllProducts().then((res) => setProducts(res?.data || [])).catch(() => {});
  }, []);

  const fetchData = () => {
    setLoading(true);
    if (activeTab === 'balances') {
      inventoryApi.getInventories({
        warehouseId: selectedWarehouse || undefined,
        productId: selectedProduct || undefined,
        page,
        size: 15,
      })
        .then((res) => {
          if (res?.data) {
            setInventories(res.data.content || []);
            setTotalPages(res.data.totalPages || 1);
            setTotalElements(res.data.totalElements || 0);
          }
        })
        .finally(() => setLoading(false));
    } else {
      inventoryApi.getMovements({
        warehouseId: selectedWarehouse || undefined,
        productId: selectedProduct || undefined,
        type: movementType || undefined,
        page,
        size: 15,
      })
        .then((res) => {
          if (res?.data) {
            setMovements(res.data.content || []);
            setTotalPages(res.data.totalPages || 1);
            setTotalElements(res.data.totalElements || 0);
          }
        })
        .finally(() => setLoading(false));
    }
  };

  useEffect(() => {
    fetchData();
  }, [activeTab, page, selectedWarehouse, selectedProduct, movementType]);

  const handleAdjustSubmit = async (e) => {
    e.preventDefault();
    setModalLoading(true);
    setModalError('');
    try {
      await inventoryApi.adjustStock({
        productId: adjustForm.productId,
        warehouseId: adjustForm.warehouseId,
        newQuantity: parseInt(adjustForm.newQuantity, 10),
        notes: adjustForm.notes,
      });
      setAdjustModalOpen(false);
      fetchData();
    } catch (err) {
      setModalError(err.message || 'Failed to adjust stock');
    } finally {
      setModalLoading(false);
    }
  };

  const handleTransferSubmit = async (e) => {
    e.preventDefault();
    setModalLoading(true);
    setModalError('');
    try {
      await inventoryApi.transferStock({
        productId: transferForm.productId,
        fromWarehouseId: transferForm.fromWarehouseId,
        toWarehouseId: transferForm.toWarehouseId,
        quantity: parseInt(transferForm.quantity, 10),
        notes: transferForm.notes,
      });
      setTransferModalOpen(false);
      fetchData();
    } catch (err) {
      setModalError(err.message || 'Failed to transfer stock');
    } finally {
      setModalLoading(false);
    }
  };

  return (
    <div className="space-y-5 sm:space-y-6">
      {/* Page Header & Actions */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 bg-white dark:bg-slate-900 p-4 sm:p-5 rounded-2xl border border-slate-200/80 dark:border-slate-800 shadow-xs">
        <div>
          <h2 className="text-lg sm:text-xl font-bold text-slate-900 dark:text-white tracking-tight">
            Inventory & Auditable Stock Ledger
          </h2>
          <p className="text-xs text-slate-500 dark:text-slate-400 mt-0.5">
            Monitor real-time warehouse balances, buffer health, and immutable movement history
          </p>
        </div>

        {isAdmin && (
          <div className="flex flex-wrap items-center gap-2">
            <button
              onClick={() => {
                setModalError('');
                setAdjustForm({ productId: products[0]?.id || '', warehouseId: warehouses[0]?.id || '', newQuantity: 10, notes: 'Count verification' });
                setAdjustModalOpen(true);
              }}
              className="inline-flex items-center px-3 py-2 text-xs font-semibold rounded-xl text-slate-700 dark:text-slate-200 bg-slate-50 dark:bg-slate-800 hover:bg-slate-100 dark:hover:bg-slate-700 border border-slate-200/80 dark:border-slate-700 transition"
            >
              <FiSliders className="w-3.5 h-3.5 mr-1.5" />
              Adjust Stock Count
            </button>

            <button
              onClick={() => {
                setModalError('');
                setTransferForm({
                  productId: products[0]?.id || '',
                  fromWarehouseId: warehouses[0]?.id || '',
                  toWarehouseId: warehouses[1]?.id || '',
                  quantity: 5,
                  notes: 'Supply redistribution',
                });
                setTransferModalOpen(true);
              }}
              className="inline-flex items-center px-3 py-2 text-xs font-semibold rounded-xl text-white bg-brand-600 hover:bg-brand-700 transition shadow-xs"
            >
              <FiRepeat className="w-3.5 h-3.5 mr-1.5" />
              Transfer Between Warehouses
            </button>
          </div>
        )}
      </div>

      {/* Navigation Tabs */}
      <div className="flex border-b border-slate-200/80 dark:border-slate-800 space-x-4 sm:space-x-6 overflow-x-auto whitespace-nowrap">
        <button
          onClick={() => {
            setActiveTab('balances');
            setPage(0);
          }}
          className={`pb-3 text-xs font-bold uppercase tracking-wider transition border-b-2 flex items-center shrink-0 ${
            activeTab === 'balances'
              ? 'border-brand-600 text-brand-600 dark:text-brand-400'
              : 'border-transparent text-slate-400 hover:text-slate-700 dark:hover:text-slate-300'
          }`}
        >
          <FiLayers className="w-4 h-4 mr-1.5" />
          Warehouse Stock Balances
        </button>

        <button
          onClick={() => {
            setActiveTab('movements');
            setPage(0);
          }}
          className={`pb-3 text-xs font-bold uppercase tracking-wider transition border-b-2 flex items-center shrink-0 ${
            activeTab === 'movements'
              ? 'border-brand-600 text-brand-600 dark:text-brand-400'
              : 'border-transparent text-slate-400 hover:text-slate-700 dark:hover:text-slate-300'
          }`}
        >
          <FiRepeat className="w-4 h-4 mr-1.5" />
          Immutable Movement Ledger
        </button>
      </div>

      {/* Filter Bar */}
      <div className="bg-white dark:bg-slate-900 p-3 sm:p-4 rounded-2xl border border-slate-200/80 dark:border-slate-800 flex flex-col sm:flex-row gap-2.5 sm:gap-3 items-stretch sm:items-center justify-between">
        <div className="flex flex-col sm:flex-row flex-wrap gap-2 sm:gap-2.5 items-stretch sm:items-center flex-1">
          <select
            value={selectedWarehouse}
            onChange={(e) => {
              setSelectedWarehouse(e.target.value);
              setPage(0);
            }}
            className="text-xs px-3 py-2 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-900 dark:text-white w-full sm:w-auto"
          >
            <option value="">All Warehouses</option>
            {warehouses.map((w) => (
              <option key={w.id} value={w.id}>{w.name} ({w.code})</option>
            ))}
          </select>

          <select
            value={selectedProduct}
            onChange={(e) => {
              setSelectedProduct(e.target.value);
              setPage(0);
            }}
            className="text-xs px-3 py-2 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-900 dark:text-white w-full sm:w-auto"
          >
            <option value="">All Products</option>
            {products.map((p) => (
              <option key={p.id} value={p.id}>{p.name} ({p.sku})</option>
            ))}
          </select>

          {activeTab === 'movements' && (
            <select
              value={movementType}
              onChange={(e) => {
                setMovementType(e.target.value);
                setPage(0);
              }}
              className="text-xs px-3 py-2 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-900 dark:text-white w-full sm:w-auto"
            >
              <option value="">All Movement Types</option>
              <option value="STOCK_IN">Stock In</option>
              <option value="STOCK_OUT">Stock Out</option>
              <option value="ADJUSTMENT">Adjustment</option>
              <option value="TRANSFER_IN">Transfer In</option>
              <option value="TRANSFER_OUT">Transfer Out</option>
              <option value="ORDER_FULFILLMENT">Order Fulfillment</option>
              <option value="PURCHASE_RECEIPT">Purchase Receipt</option>
            </select>
          )}
        </div>

        {(selectedWarehouse || selectedProduct || movementType) && (
          <button
            onClick={() => {
              setSelectedWarehouse('');
              setSelectedProduct('');
              setMovementType('');
              setPage(0);
            }}
            className="text-xs font-semibold text-brand-600 hover:text-brand-700 self-start sm:self-auto py-1"
          >
            Reset Filters
          </button>
        )}
      </div>

      {/* Main Table Content */}
      <div className="bg-white dark:bg-slate-900 rounded-2xl border border-slate-200/80 dark:border-slate-800 shadow-xs overflow-hidden">
        {loading ? (
          <LoadingSpinner message="Querying inventory ledger..." />
        ) : activeTab === 'balances' ? (
          inventories.length === 0 ? (
            <EmptyState
              title="No Inventory Balances Found"
              description="There is no recorded stock matching your criteria. Try adjusting filters or initialize inventory stock."
            />
          ) : (
            <div className="overflow-x-auto w-full">
              <table className="w-full text-left text-xs min-w-[650px]">
                <thead className="bg-slate-50 dark:bg-slate-800/50 text-slate-500 font-semibold uppercase tracking-wider text-[10px]">
                  <tr>
                    <th className="py-3 px-4">SKU / Product</th>
                    <th className="py-3 px-4">Warehouse</th>
                    <th className="py-3 px-4">Category</th>
                    <th className="py-3 px-4 text-center">Physical Qty</th>
                    <th className="py-3 px-4 text-center">Reserved</th>
                    <th className="py-3 px-4 text-center">Available</th>
                    <th className="py-3 px-4">Buffer Status</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
                  {inventories.map((inv) => (
                    <tr key={inv.id} className="hover:bg-slate-50 dark:hover:bg-slate-800/40 transition">
                      <td className="py-3.5 px-4">
                        <span className="font-bold text-slate-900 dark:text-white block">{inv.productName}</span>
                        <span className="text-[10px] text-slate-400 font-mono">{inv.productSku} &bull; {inv.productBrand || 'Brand'}</span>
                      </td>
                      <td className="py-3.5 px-4 font-medium text-slate-700 dark:text-slate-300">
                        <span className="flex items-center">
                          <FiMapPin className="w-3.5 h-3.5 mr-1 text-slate-400" />
                          {inv.warehouseName} ({inv.warehouseCode})
                        </span>
                      </td>
                      <td className="py-3.5 px-4 text-slate-500 dark:text-slate-400">{inv.productCategory}</td>
                      <td className="py-3.5 px-4 text-center font-bold text-slate-900 dark:text-white">{inv.quantity}</td>
                      <td className="py-3.5 px-4 text-center text-amber-600 dark:text-amber-400 font-semibold">{inv.reservedQuantity}</td>
                      <td className="py-3.5 px-4 text-center font-black text-brand-600 dark:text-brand-400">{inv.availableQuantity}</td>
                      <td className="py-3.5 px-4">
                        {inv.isLowStock ? (
                          <span className="inline-flex items-center px-2 py-0.5 rounded-full text-[10px] font-bold bg-rose-50 text-rose-700 border border-rose-200 dark:bg-rose-950/40 dark:text-rose-300 dark:border-rose-800">
                            <FiAlertTriangle className="w-3 h-3 mr-1" />
                            Low Stock (&lt;={inv.minStockLevel})
                          </span>
                        ) : (
                          <span className="inline-flex items-center px-2 py-0.5 rounded-full text-[10px] font-bold bg-emerald-50 text-emerald-700 border border-emerald-200 dark:bg-emerald-950/40 dark:text-emerald-300 dark:border-emerald-800">
                            <FiCheckCircle className="w-3 h-3 mr-1" />
                            Sufficient
                          </span>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )
        ) : movements.length === 0 ? (
          <EmptyState
            title="No Movement Logs"
            description="No inventory movement records match your criteria."
          />
        ) : (
          <div className="overflow-x-auto w-full">
            <table className="w-full text-left text-xs min-w-[750px]">
              <thead className="bg-slate-50 dark:bg-slate-800/50 text-slate-500 font-semibold uppercase tracking-wider text-[10px]">
                <tr>
                  <th className="py-3 px-4">Date / Time</th>
                  <th className="py-3 px-4">Product</th>
                  <th className="py-3 px-4">Warehouse</th>
                  <th className="py-3 px-4">Movement Type</th>
                  <th className="py-3 px-4">Change Qty</th>
                  <th className="py-3 px-4">Before / After</th>
                  <th className="py-3 px-4">Reference</th>
                  <th className="py-3 px-4">Performed By</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
                {movements.map((m) => (
                  <tr key={m.id} className="hover:bg-slate-50 dark:hover:bg-slate-800/40 transition">
                    <td className="py-3 px-4 text-slate-500 dark:text-slate-400 text-[11px] whitespace-nowrap">
                      {new Date(m.createdAt).toLocaleString()}
                    </td>
                    <td className="py-3 px-4">
                      <span className="font-bold text-slate-900 dark:text-white block">{m.productName}</span>
                      <span className="text-[10px] text-slate-400 font-mono">{m.productSku}</span>
                    </td>
                    <td className="py-3 px-4 text-slate-700 dark:text-slate-300">{m.warehouseName}</td>
                    <td className="py-3 px-4"><StatusBadge status={m.movementType} /></td>
                    <td className="py-3 px-4 font-bold text-slate-900 dark:text-white">{m.quantity}</td>
                    <td className="py-3 px-4 font-mono text-[11px] text-slate-500">
                      {m.previousStock} &rarr; <strong className="text-slate-900 dark:text-white">{m.newStock}</strong>
                    </td>
                    <td className="py-3 px-4 font-mono text-slate-600 dark:text-slate-400 truncate max-w-[120px]">
                      {m.referenceId || '-'}
                    </td>
                    <td className="py-3 px-4 text-slate-600 dark:text-slate-300">{m.performedByName}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        <Pagination
          currentPage={page}
          totalPages={totalPages}
          totalElements={totalElements}
          onPageChange={setPage}
        />
      </div>

      {/* Stock Adjustment Modal */}
      <Modal
        isOpen={adjustModalOpen}
        onClose={() => setAdjustModalOpen(false)}
        title="Adjust Warehouse Stock Count"
      >
        {modalError && (
          <div className="mb-4 p-3 rounded-xl bg-rose-50 text-xs text-rose-600 dark:bg-rose-950/40 dark:text-rose-300">
            {modalError}
          </div>
        )}
        <form onSubmit={handleAdjustSubmit} className="space-y-4">
          <div>
            <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">
              Select Product
            </label>
            <select
              required
              value={adjustForm.productId}
              onChange={(e) => setAdjustForm({ ...adjustForm, productId: e.target.value })}
              className="w-full text-xs px-3 py-2 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-900 dark:text-white"
            >
              {products.map((p) => (
                <option key={p.id} value={p.id}>{p.name} ({p.sku})</option>
              ))}
            </select>
          </div>

          <div>
            <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">
              Fulfillment Warehouse
            </label>
            <select
              required
              value={adjustForm.warehouseId}
              onChange={(e) => setAdjustForm({ ...adjustForm, warehouseId: e.target.value })}
              className="w-full text-xs px-3 py-2 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-900 dark:text-white"
            >
              {warehouses.map((w) => (
                <option key={w.id} value={w.id}>{w.name} ({w.code})</option>
              ))}
            </select>
          </div>

          <div>
            <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">
              New Counted Physical Quantity
            </label>
            <input
              type="number"
              min={0}
              required
              value={adjustForm.newQuantity}
              onChange={(e) => setAdjustForm({ ...adjustForm, newQuantity: e.target.value })}
              className="w-full text-xs px-3 py-2 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-900 dark:text-white"
            />
          </div>

          <div>
            <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">
              Adjustment Reason / Notes
            </label>
            <textarea
              rows={2}
              value={adjustForm.notes}
              onChange={(e) => setAdjustForm({ ...adjustForm, notes: e.target.value })}
              placeholder="e.g. Physical inventory cycle count audit discrepancy"
              className="w-full text-xs px-3 py-2 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-900 dark:text-white"
            />
          </div>

          <div className="flex justify-end space-x-2 pt-2">
            <button
              type="button"
              onClick={() => setAdjustModalOpen(false)}
              className="px-4 py-2 text-xs font-medium rounded-xl bg-slate-100 dark:bg-slate-800 text-slate-700 dark:text-slate-300"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={modalLoading}
              className="px-4 py-2 text-xs font-medium rounded-xl bg-brand-600 text-white hover:bg-brand-700 transition"
            >
              {modalLoading ? 'Saving...' : 'Apply Stock Adjustment'}
            </button>
          </div>
        </form>
      </Modal>

      {/* Inter-Warehouse Transfer Modal */}
      <Modal
        isOpen={transferModalOpen}
        onClose={() => setTransferModalOpen(false)}
        title="Inter-Warehouse Stock Transfer"
      >
        {modalError && (
          <div className="mb-4 p-3 rounded-xl bg-rose-50 text-xs text-rose-600 dark:bg-rose-950/40 dark:text-rose-300">
            {modalError}
          </div>
        )}
        <form onSubmit={handleTransferSubmit} className="space-y-4">
          <div>
            <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">
              Select Product to Transfer
            </label>
            <select
              required
              value={transferForm.productId}
              onChange={(e) => setTransferForm({ ...transferForm, productId: e.target.value })}
              className="w-full text-xs px-3 py-2 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-900 dark:text-white"
            >
              {products.map((p) => (
                <option key={p.id} value={p.id}>{p.name} ({p.sku})</option>
              ))}
            </select>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">
                Source Warehouse (From)
              </label>
              <select
                required
                value={transferForm.fromWarehouseId}
                onChange={(e) => setTransferForm({ ...transferForm, fromWarehouseId: e.target.value })}
                className="w-full text-xs px-3 py-2 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-900 dark:text-white"
              >
                {warehouses.map((w) => (
                  <option key={w.id} value={w.id}>{w.name} ({w.code})</option>
                ))}
              </select>
            </div>

            <div>
              <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">
                Destination Warehouse (To)
              </label>
              <select
                required
                value={transferForm.toWarehouseId}
                onChange={(e) => setTransferForm({ ...transferForm, toWarehouseId: e.target.value })}
                className="w-full text-xs px-3 py-2 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-900 dark:text-white"
              >
                {warehouses.map((w) => (
                  <option key={w.id} value={w.id}>{w.name} ({w.code})</option>
                ))}
              </select>
            </div>
          </div>

          <div>
            <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">
              Quantity to Transfer
            </label>
            <input
              type="number"
              min={1}
              required
              value={transferForm.quantity}
              onChange={(e) => setTransferForm({ ...transferForm, quantity: e.target.value })}
              className="w-full text-xs px-3 py-2 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-900 dark:text-white"
            />
          </div>

          <div>
            <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">
              Transfer Manifest / Reference Notes
            </label>
            <textarea
              rows={2}
              value={transferForm.notes}
              onChange={(e) => setTransferForm({ ...transferForm, notes: e.target.value })}
              placeholder="e.g. Replenishing west coast distribution hub"
              className="w-full text-xs px-3 py-2 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-900 dark:text-white"
            />
          </div>

          <div className="flex justify-end space-x-2 pt-2">
            <button
              type="button"
              onClick={() => setTransferModalOpen(false)}
              className="px-4 py-2 text-xs font-medium rounded-xl bg-slate-100 dark:bg-slate-800 text-slate-700 dark:text-slate-300"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={modalLoading}
              className="px-4 py-2 text-xs font-medium rounded-xl bg-brand-600 text-white hover:bg-brand-700 transition"
            >
              {modalLoading ? 'Executing Transfer...' : 'Initiate Stock Transfer'}
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
};

