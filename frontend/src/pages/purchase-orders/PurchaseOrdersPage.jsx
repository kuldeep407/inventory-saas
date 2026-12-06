import React, { useState, useEffect, useMemo } from 'react';
import { purchaseOrdersApi, suppliersApi, warehousesApi, productsApi } from '../../services/api';
import { useAuth } from '../../context/AuthContext';
import { useToast } from '../../context/ToastContext';
import { formatINR } from '../../utils/currency';
import { StatusBadge } from '../../components/common/StatusBadge';
import { Pagination } from '../../components/common/Pagination';
import { Modal } from '../../components/common/Modal';
import { LoadingSpinner } from '../../components/common/LoadingSpinner';
import { EmptyState } from '../../components/common/EmptyState';
import {
  FiPlus,
  FiSearch,
  FiEye,
  FiCheckCircle,
  FiXCircle,
  FiSend,
  FiTrash2,
  FiInbox,
  FiUser,
  FiMail,
  FiPhone,
  FiClock,
  FiPackage,
} from 'react-icons/fi';

export const PurchaseOrdersPage = () => {
  const { user } = useAuth();
  const toast = useToast();
  const isAdmin = user?.currentRole === 'ADMIN';

  const [purchaseOrders, setPurchaseOrders] = useState([]);
  const [suppliers, setSuppliers] = useState([]);
  const [warehouses, setWarehouses] = useState([]);
  const [products, setProducts] = useState([]);

  const [loading, setLoading] = useState(true);
  const [query, setQuery] = useState('');
  const [statusFilter, setStatusFilter] = useState('');

  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const [totalElements, setTotalElements] = useState(0);

  // Modals
  const [createModalOpen, setCreateModalOpen] = useState(false);
  const [detailModalOpen, setDetailModalOpen] = useState(false);
  const [receiveModalOpen, setReceiveModalOpen] = useState(false);
  const [rejectModalOpen, setRejectModalOpen] = useState(false);

  const [selectedPo, setSelectedPo] = useState(null);
  const [modalLoading, setModalLoading] = useState(false);
  const [modalError, setModalError] = useState('');
  const [productSearch, setProductSearch] = useState('');
  const [rejectionReason, setRejectionReason] = useState('');

  // Create PO Form
  const todayDateStr = () => new Date().toISOString().split('T')[0];

  const [poForm, setPoForm] = useState({
    supplierId: '',
    warehouseId: '',
    orderDate: todayDateStr(),
    expectedDelivery: '',
    paymentTerms: '',
    additionalCharges: 0,
    notes: '',
    items: [],
  });

  const [receiptItems, setReceiptItems] = useState({});
  const [receiptNotes, setReceiptNotes] = useState('Inbound physical dock receipt');

  useEffect(() => {
    suppliersApi.getAllSuppliers().then((res) => setSuppliers(res?.data || [])).catch(() => {});
    warehousesApi.getAllWarehouses().then((res) => setWarehouses(res?.data || [])).catch(() => {});
    productsApi.getAllProducts().then((res) => setProducts(res?.data || [])).catch(() => {});
  }, []);

  const fetchPOs = () => {
    setLoading(true);
    purchaseOrdersApi.getPurchaseOrders({
      query: query || undefined,
      status: statusFilter || undefined,
      page,
      size: 15,
    })
      .then((res) => {
        if (res?.data) {
          setPurchaseOrders(res.data.content || []);
          setTotalPages(res.data.totalPages || 1);
          setTotalElements(res.data.totalElements || 0);
        }
      })
      .catch((err) => toast.error(err.message || 'Failed to load purchase orders'))
      .finally(() => setLoading(false));
  };

  useEffect(() => {
    fetchPOs();
  }, [page, query, statusFilter]);

  const selectedSupplier = useMemo(
    () => suppliers.find((s) => s.id === poForm.supplierId) || null,
    [suppliers, poForm.supplierId]
  );

  const filteredProducts = useMemo(() => {
    if (!productSearch.trim()) return products;
    const q = productSearch.toLowerCase();
    return products.filter(
      (p) =>
        p.name?.toLowerCase().includes(q) ||
        p.sku?.toLowerCase().includes(q) ||
        p.brand?.toLowerCase().includes(q)
    );
  }, [products, productSearch]);

  const handleOpenCreate = () => {
    const defaultSupplier = suppliers[0] || null;
    const defaultProduct = products[0] || null;
    setProductSearch('');
    setPoForm({
      supplierId: defaultSupplier?.id || '',
      warehouseId: warehouses[0]?.id || '',
      orderDate: todayDateStr(),
      expectedDelivery: '',
      paymentTerms: defaultSupplier?.paymentTerms || 'NET 30',
      additionalCharges: 0,
      notes: '',
      items: defaultProduct
        ? [
            {
              productId: defaultProduct.id,
              orderedQuantity: 10,
              unitCost: Number(defaultProduct.costPrice || 0),
              taxPercent: Number(defaultProduct.taxPercent ?? 0),
            },
          ]
        : [],
    });
    setModalError('');
    setCreateModalOpen(true);
  };

  const handleSupplierChange = (supplierId) => {
    const sup = suppliers.find((s) => s.id === supplierId);
    setPoForm((prev) => ({
      ...prev,
      supplierId,
      paymentTerms: sup?.paymentTerms || prev.paymentTerms || 'NET 30',
    }));
  };

  const handleAddItem = () => {
    const candidate = filteredProducts[0] || products[0];
    if (!candidate) {
      toast.error('Please add products to your catalog first.');
      return;
    }
    setPoForm((prev) => ({
      ...prev,
      items: [
        ...prev.items,
        {
          productId: candidate.id,
          orderedQuantity: 10,
          unitCost: Number(candidate.costPrice || 0),
          taxPercent: Number(candidate.taxPercent ?? 0),
        },
      ],
    }));
  };

  const handleRemoveItem = (idx) => {
    setPoForm((prev) => ({
      ...prev,
      items: prev.items.filter((_, i) => i !== idx),
    }));
  };

  const handleItemChange = (idx, field, value) => {
    setPoForm((prev) => {
      const next = [...prev.items];
      next[idx] = { ...next[idx], [field]: value };
      if (field === 'productId') {
        const prod = products.find((p) => p.id === value);
        if (prod) {
          next[idx].unitCost = Number(prod.costPrice || 0);
          next[idx].taxPercent = Number(prod.taxPercent ?? 0);
        }
      }
      return { ...prev, items: next };
    });
  };

  const poTotals = useMemo(() => {
    let subtotal = 0;
    let totalTax = 0;
    poForm.items.forEach((it) => {
      const qty = Math.max(0, Number(it.orderedQuantity || 0));
      const cost = Math.max(0, Number(it.unitCost || 0));
      const taxPct = Math.min(100, Math.max(0, Number(it.taxPercent || 0)));
      const lineSub = qty * cost;
      const lineTax = (lineSub * taxPct) / 100;
      subtotal += lineSub;
      totalTax += lineTax;
    });
    const additional = Math.max(0, Number(poForm.additionalCharges || 0));
    return {
      subtotal,
      totalTax,
      additional,
      grandTotal: subtotal + totalTax + additional,
    };
  }, [poForm.items, poForm.additionalCharges]);

  const handleCreateSubmit = async (e) => {
    e.preventDefault();
    if (!poForm.supplierId) {
      setModalError('Please select a supplier.');
      return;
    }
    if (!poForm.warehouseId) {
      setModalError('Please select a receiving warehouse.');
      return;
    }
    if (poForm.items.length === 0) {
      setModalError('Please add at least one product line to this purchase order.');
      return;
    }
    const invalidQty = poForm.items.some((i) => !i.orderedQuantity || Number(i.orderedQuantity) < 1);
    if (invalidQty) {
      setModalError('Every product line must have an ordered quantity of at least 1.');
      return;
    }

    setModalLoading(true);
    setModalError('');
    try {
      const payload = {
        supplierId: poForm.supplierId,
        warehouseId: poForm.warehouseId,
        orderDate: poForm.orderDate ? new Date(poForm.orderDate).toISOString() : undefined,
        expectedDelivery: poForm.expectedDelivery ? new Date(poForm.expectedDelivery).toISOString() : undefined,
        paymentTerms: poForm.paymentTerms || undefined,
        additionalCharges: Number(poForm.additionalCharges || 0),
        notes: poForm.notes || undefined,
        items: poForm.items.map((it) => ({
          productId: it.productId,
          orderedQuantity: parseInt(it.orderedQuantity, 10),
          unitCost: Number(it.unitCost || 0),
          taxPercent: Number(it.taxPercent || 0),
        })),
      };
      const res = await purchaseOrdersApi.createPurchaseOrder(payload);
      setCreateModalOpen(false);
      toast.success(`Purchase Order ${res?.data?.poNumber || ''} created as DRAFT`);
      fetchPOs();
    } catch (err) {
      setModalError(err.message || 'Failed to create purchase order');
    } finally {
      setModalLoading(false);
    }
  };

  const handleOpenDetail = async (po) => {
    setModalError('');
    try {
      const res = await purchaseOrdersApi.getPurchaseOrderById(po.id);
      if (res?.data) {
        setSelectedPo(res.data);
        setDetailModalOpen(true);
      }
    } catch (err) {
      toast.error(err.message || 'Error loading purchase order details');
    }
  };

  const handleOpenReceive = async (po) => {
    setModalError('');
    try {
      const res = await purchaseOrdersApi.getPurchaseOrderById(po.id);
      if (res?.data) {
        setSelectedPo(res.data);
        const initReceipts = {};
        (res.data.items || []).forEach((it) => {
          initReceipts[it.id] = Math.max(0, it.orderedQuantity - it.receivedQuantity);
        });
        setReceiptItems(initReceipts);
        setReceiptNotes('Inbound physical dock receipt');
        setReceiveModalOpen(true);
      }
    } catch (err) {
      toast.error(err.message || 'Error loading purchase order');
    }
  };

  const handleWorkflowAction = async (action) => {
    if (!selectedPo) return;
    setModalLoading(true);
    setModalError('');
    try {
      let res;
      if (action === 'submit') {
        res = await purchaseOrdersApi.submitForApproval(selectedPo.id);
        toast.success('Purchase Order submitted for approval');
      } else if (action === 'approve') {
        res = await purchaseOrdersApi.approve(selectedPo.id);
        toast.success('Purchase Order approved — ready for goods receiving');
      } else if (action === 'cancel') {
        res = await purchaseOrdersApi.cancel(selectedPo.id);
        toast.info('Purchase Order cancelled');
      }
      if (res?.data) {
        setSelectedPo(res.data);
        fetchPOs();
      }
    } catch (err) {
      setModalError(err.message || 'Workflow action failed');
      toast.error(err.message || 'Workflow action failed');
    } finally {
      setModalLoading(false);
    }
  };

  const handleRejectSubmit = async (e) => {
    e.preventDefault();
    if (!selectedPo) return;
    setModalLoading(true);
    try {
      const res = await purchaseOrdersApi.reject(selectedPo.id, rejectionReason);
      setRejectModalOpen(false);
      setRejectionReason('');
      if (res?.data) {
        setSelectedPo(res.data);
      }
      toast.info('Purchase Order rejected');
      fetchPOs();
    } catch (err) {
      toast.error(err.message || 'Failed to reject PO');
    } finally {
      setModalLoading(false);
    }
  };

  const handleReceiveSubmit = async (e) => {
    e.preventDefault();
    setModalLoading(true);
    setModalError('');
    try {
      const payload = {
        items: Object.entries(receiptItems).map(([itemId, qty]) => ({
          itemId,
          quantityReceived: parseInt(qty, 10) || 0,
        })),
        notes: receiptNotes || 'Inbound physical dock receipt',
      };
      const res = await purchaseOrdersApi.receiveItems(selectedPo.id, payload);
      setReceiveModalOpen(false);
      if (res?.data) {
        setSelectedPo(res.data);
      }
      toast.success('Goods received and warehouse inventory updated');
      fetchPOs();
    } catch (err) {
      setModalError(err.message || 'Failed to record receipt');
    } finally {
      setModalLoading(false);
    }
  };

  return (
    <div className="space-y-5 sm:space-y-6">
      {/* Top Banner */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 bg-white dark:bg-slate-900 p-4 sm:p-5 rounded-2xl border border-slate-200/80 dark:border-slate-800 shadow-xs">
        <div>
          <h2 className="text-lg sm:text-xl font-bold text-slate-900 dark:text-white tracking-tight">
            Procurement & Purchase Orders
          </h2>
          <p className="text-xs text-slate-500 dark:text-slate-400 mt-0.5">
            Draft vendor orders, route through approval workflow, and receive stock into warehouses
          </p>
        </div>

        {isAdmin && (
          <button
            onClick={handleOpenCreate}
            className="inline-flex items-center justify-center px-3.5 py-2 text-xs font-semibold rounded-xl text-white bg-brand-600 hover:bg-brand-700 transition shadow-xs self-start sm:self-auto"
          >
            <FiPlus className="w-3.5 h-3.5 mr-1.5" />
            Create Purchase Order
          </button>
        )}
      </div>

      {/* Filter Toolbar */}
      <div className="bg-white dark:bg-slate-900 p-3 sm:p-4 rounded-2xl border border-slate-200/80 dark:border-slate-800 flex flex-col sm:flex-row gap-2.5 sm:gap-3 items-stretch sm:items-center justify-between">
        <div className="flex-1 min-w-[200px] relative">
          <FiSearch className="absolute left-3 top-2.5 w-4 h-4 text-slate-400" />
          <input
            type="text"
            value={query}
            onChange={(e) => {
              setQuery(e.target.value);
              setPage(0);
            }}
            placeholder="Search by PO # or supplier..."
            className="w-full pl-9 pr-3 py-2 text-xs rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-900 dark:text-white"
          />
        </div>

        <select
          value={statusFilter}
          onChange={(e) => {
            setStatusFilter(e.target.value);
            setPage(0);
          }}
          className="text-xs px-3 py-2 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-900 dark:text-white w-full sm:w-auto"
        >
          <option value="">All Statuses</option>
          <option value="DRAFT">DRAFT</option>
          <option value="PENDING_APPROVAL">PENDING APPROVAL</option>
          <option value="APPROVED">APPROVED</option>
          <option value="REJECTED">REJECTED</option>
          <option value="PARTIALLY_RECEIVED">PARTIALLY RECEIVED</option>
          <option value="RECEIVED">RECEIVED</option>
          <option value="CANCELLED">CANCELLED</option>
        </select>
      </div>

      {/* PO Table */}
      <div className="bg-white dark:bg-slate-900 rounded-2xl border border-slate-200/80 dark:border-slate-800 shadow-xs overflow-hidden">
        {loading ? (
          <LoadingSpinner message="Querying procurement orders..." />
        ) : purchaseOrders.length === 0 ? (
          <EmptyState
            title="No Purchase Orders Found"
            description="No purchase orders match your criteria."
            actionLabel={isAdmin ? 'Create Purchase Order' : undefined}
            onAction={isAdmin ? handleOpenCreate : undefined}
          />
        ) : (
          <div className="overflow-x-auto w-full">
            <table className="w-full text-left text-xs min-w-[780px]">
              <thead className="bg-slate-50 dark:bg-slate-800/50 text-slate-500 font-semibold uppercase tracking-wider text-[10px]">
                <tr>
                  <th className="py-3 px-4">PO Number</th>
                  <th className="py-3 px-4">Order Date</th>
                  <th className="py-3 px-4">Supplier</th>
                  <th className="py-3 px-4">Destination Hub</th>
                  <th className="py-3 px-4">Grand Total</th>
                  <th className="py-3 px-4">Status</th>
                  <th className="py-3 px-4 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
                {purchaseOrders.map((po) => {
                  const canReceive = po.status === 'APPROVED' || po.status === 'PARTIALLY_RECEIVED';
                  return (
                    <tr key={po.id} className="hover:bg-slate-50 dark:hover:bg-slate-800/40 transition">
                      <td className="py-3.5 px-4 font-mono font-bold text-slate-900 dark:text-white">
                        {po.poNumber}
                      </td>
                      <td className="py-3.5 px-4 text-slate-500 text-[11px] whitespace-nowrap">
                        {new Date(po.orderDate || po.createdAt).toLocaleDateString()}
                      </td>
                      <td className="py-3.5 px-4 font-medium text-slate-800 dark:text-slate-200">
                        {po.supplierName}
                      </td>
                      <td className="py-3.5 px-4 text-slate-600 dark:text-slate-400">
                        {po.warehouseName}
                      </td>
                      <td className="py-3.5 px-4 font-mono font-semibold text-slate-900 dark:text-white">
                        {formatINR(po.totalAmount)}
                      </td>
                      <td className="py-3.5 px-4"><StatusBadge status={po.status} /></td>
                      <td className="py-3.5 px-4 text-right">
                        <div className="inline-flex items-center gap-1.5">
                          <button
                            onClick={() => handleOpenDetail(po)}
                            className="inline-flex items-center px-2.5 py-1.5 text-xs font-semibold rounded-lg bg-slate-100 hover:bg-slate-200 dark:bg-slate-800 dark:hover:bg-slate-700 text-slate-700 dark:text-slate-200 transition"
                          >
                            <FiEye className="w-3.5 h-3.5 mr-1" />
                            Details
                          </button>

                          {canReceive && (
                            <button
                              onClick={() => handleOpenReceive(po)}
                              className="inline-flex items-center px-2.5 py-1.5 text-xs font-semibold rounded-lg bg-emerald-50 hover:bg-emerald-100 dark:bg-emerald-950/40 dark:hover:bg-emerald-900/60 text-emerald-700 dark:text-emerald-300 transition"
                            >
                              <FiInbox className="w-3.5 h-3.5 mr-1" />
                              Receive
                            </button>
                          )}
                        </div>
                      </td>
                    </tr>
                  );
                })}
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

      {/* Create Purchase Order Modal (Sections A - E) */}
      <Modal
        isOpen={createModalOpen}
        onClose={() => setCreateModalOpen(false)}
        title="Create Supplier Purchase Order"
        maxWidth="max-w-4xl"
      >
        {modalError && (
          <div className="mb-4 p-3 rounded-xl bg-rose-50 border border-rose-200 text-xs text-rose-700 dark:bg-rose-950/40 dark:border-rose-800 dark:text-rose-300">
            {modalError}
          </div>
        )}

        <form onSubmit={handleCreateSubmit} className="space-y-6">
          {/* Section A & B: Supplier & Receiving Warehouse */}
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            {/* Section A */}
            <div className="p-4 rounded-2xl bg-slate-50/70 dark:bg-slate-800/40 border border-slate-200/80 dark:border-slate-700/80 space-y-3">
              <div>
                <span className="text-[10px] font-bold uppercase tracking-wider text-brand-600 dark:text-brand-400">
                  Section A &bull; Supplier Information
                </span>
                <label className="block text-xs font-bold text-slate-900 dark:text-white mt-1">
                  Select Supplier *
                </label>
                <p className="text-[11px] text-slate-500 dark:text-slate-400 mb-2">
                  Select the vendor from whom you are purchasing products.
                </p>
                <select
                  required
                  value={poForm.supplierId}
                  onChange={(e) => handleSupplierChange(e.target.value)}
                  className="w-full text-xs px-3 py-2 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-900 dark:text-white"
                >
                  <option value="">Choose a supplier from your supplier directory...</option>
                  {suppliers.map((s) => (
                    <option key={s.id} value={s.id}>
                      {s.name}
                    </option>
                  ))}
                </select>
              </div>

              {selectedSupplier && (
                <div className="p-3 rounded-xl bg-white dark:bg-slate-900 border border-slate-200/80 dark:border-slate-700 text-[11px] space-y-1">
                  <p className="font-bold text-slate-800 dark:text-slate-100">{selectedSupplier.name}</p>
                  <div className="flex flex-wrap gap-x-4 gap-y-1 text-slate-500 dark:text-slate-400">
                    <span className="inline-flex items-center">
                      <FiUser className="w-3 h-3 mr-1" />
                      {selectedSupplier.contactPerson || 'No contact person'}
                    </span>
                    <span className="inline-flex items-center">
                      <FiMail className="w-3 h-3 mr-1" />
                      {selectedSupplier.email || 'No email'}
                    </span>
                    <span className="inline-flex items-center">
                      <FiPhone className="w-3 h-3 mr-1" />
                      {selectedSupplier.phone || 'No phone'}
                    </span>
                    <span className="inline-flex items-center font-semibold text-brand-600 dark:text-brand-400">
                      <FiClock className="w-3 h-3 mr-1" />
                      Terms: {selectedSupplier.paymentTerms || 'NET 30'}
                    </span>
                  </div>
                </div>
              )}
            </div>

            {/* Section B */}
            <div className="p-4 rounded-2xl bg-slate-50/70 dark:bg-slate-800/40 border border-slate-200/80 dark:border-slate-700/80 space-y-3">
              <div>
                <span className="text-[10px] font-bold uppercase tracking-wider text-brand-600 dark:text-brand-400">
                  Section B &bull; Receiving Warehouse
                </span>
                <label className="block text-xs font-bold text-slate-900 dark:text-white mt-1">
                  Receiving Warehouse *
                </label>
                <p className="text-[11px] text-slate-500 dark:text-slate-400 mb-2">
                  Choose the warehouse where the purchased goods will be delivered and stored.
                </p>
                <select
                  required
                  value={poForm.warehouseId}
                  onChange={(e) => setPoForm({ ...poForm, warehouseId: e.target.value })}
                  className="w-full text-xs px-3 py-2 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-900 dark:text-white"
                >
                  <option value="">Select warehouse</option>
                  {warehouses.map((w) => (
                    <option key={w.id} value={w.id}>
                      {w.name} ({w.code})
                    </option>
                  ))}
                </select>
              </div>
            </div>
          </div>

          {/* Section C: Purchase Order Details */}
          <div className="p-4 rounded-2xl bg-slate-50/70 dark:bg-slate-800/40 border border-slate-200/80 dark:border-slate-700/80 space-y-3">
            <span className="block text-[10px] font-bold uppercase tracking-wider text-brand-600 dark:text-brand-400">
              Section C &bull; Purchase Order Details
            </span>

            <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3">
              <div>
                <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">
                  PO Number
                </label>
                <input
                  type="text"
                  readOnly
                  value="Auto-generated on save"
                  className="w-full text-xs px-3 py-2 rounded-xl border border-slate-200 dark:border-slate-700 bg-slate-100 dark:bg-slate-800/80 text-slate-500 font-mono cursor-not-allowed"
                />
              </div>

              <div>
                <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">
                  Order Date *
                </label>
                <input
                  type="date"
                  required
                  value={poForm.orderDate}
                  onChange={(e) => setPoForm({ ...poForm, orderDate: e.target.value })}
                  className="w-full text-xs px-3 py-2 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-900 dark:text-white"
                />
              </div>

              <div>
                <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">
                  Expected Delivery Date
                </label>
                <input
                  type="date"
                  value={poForm.expectedDelivery}
                  onChange={(e) => setPoForm({ ...poForm, expectedDelivery: e.target.value })}
                  className="w-full text-xs px-3 py-2 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-900 dark:text-white"
                />
              </div>

              <div>
                <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">
                  Payment Terms
                </label>
                <input
                  type="text"
                  value={poForm.paymentTerms}
                  onChange={(e) => setPoForm({ ...poForm, paymentTerms: e.target.value })}
                  placeholder="e.g. NET 30, Immediate Wire"
                  className="w-full text-xs px-3 py-2 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-900 dark:text-white"
                />
              </div>
            </div>

            <div>
              <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">
                Notes / Internal Instructions
              </label>
              <textarea
                rows={2}
                value={poForm.notes}
                onChange={(e) => setPoForm({ ...poForm, notes: e.target.value })}
                placeholder="Add receiving dock instructions, carrier notes, or vendor packing guidelines..."
                className="w-full text-xs px-3 py-2 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-900 dark:text-white"
              />
            </div>
          </div>

          {/* Section D: Products */}
          <div className="space-y-3">
            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2">
              <div>
                <span className="block text-[10px] font-bold uppercase tracking-wider text-brand-600 dark:text-brand-400">
                  Section D &bull; Products
                </span>
                <p className="text-[11px] text-slate-500">
                  Add SKUs to order, verify unit purchase costs, and review calculated taxes.
                </p>
              </div>

              <div className="flex flex-col xs:flex-row items-stretch xs:items-center gap-2">
                <div className="relative">
                  <FiSearch className="w-3.5 h-3.5 text-slate-400 absolute left-2.5 top-2.5" />
                  <input
                    type="text"
                    value={productSearch}
                    onChange={(e) => setProductSearch(e.target.value)}
                    placeholder="Filter products..."
                    className="w-full xs:w-44 pl-8 pr-2.5 py-1.5 text-xs rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800"
                  />
                </div>
                <button
                  type="button"
                  onClick={handleAddItem}
                  className="inline-flex items-center justify-center px-3 py-1.5 text-xs font-semibold rounded-xl bg-brand-50 text-brand-700 border border-brand-200 hover:bg-brand-100 dark:bg-brand-950/60 dark:text-brand-300 dark:border-brand-800 transition"
                >
                  <FiPlus className="w-3.5 h-3.5 mr-1" />
                  Add Product
                </button>
              </div>
            </div>

            {poForm.items.length === 0 ? (
              <div className="p-6 text-center rounded-2xl border-2 border-dashed border-slate-200 dark:border-slate-700 text-xs text-slate-500">
                <FiPackage className="w-6 h-6 mx-auto text-slate-400 mb-2" />
                No products added yet. Click <strong>Add Product</strong> above to add items to this purchase order.
              </div>
            ) : (
              <div className="space-y-3 max-h-72 overflow-y-auto pr-1">
                {poForm.items.map((item, idx) => {
                  const prod = products.find((p) => p.id === item.productId);
                  const qty = Math.max(0, Number(item.orderedQuantity || 0));
                  const cost = Math.max(0, Number(item.unitCost || 0));
                  const taxPct = Math.min(100, Math.max(0, Number(item.taxPercent || 0)));
                  const lineSub = qty * cost;
                  const lineTax = (lineSub * taxPct) / 100;
                  const lineTotal = lineSub + lineTax;

                  return (
                    <div
                      key={idx}
                      className="p-3.5 rounded-2xl bg-slate-50/80 dark:bg-slate-800/50 border border-slate-200/80 dark:border-slate-700 space-y-3"
                    >
                      <div className="grid grid-cols-1 md:grid-cols-12 gap-2.5 items-end">
                        <div className="md:col-span-5">
                          <label className="block text-[10px] font-bold uppercase tracking-wider text-slate-500 mb-1">
                            Product (Select SKU to purchase)
                          </label>
                          <select
                            value={item.productId}
                            onChange={(e) => handleItemChange(idx, 'productId', e.target.value)}
                            className="w-full text-xs px-2.5 py-2 rounded-xl border border-slate-200 dark:border-slate-600 bg-white dark:bg-slate-800 text-slate-900 dark:text-white"
                          >
                            {filteredProducts.map((p) => (
                              <option key={p.id} value={p.id}>
                                {p.name} ({p.sku})
                              </option>
                            ))}
                            {!filteredProducts.some((p) => p.id === item.productId) && prod && (
                              <option value={prod.id}>
                                {prod.name} ({prod.sku})
                              </option>
                            )}
                          </select>
                        </div>

                        <div className="md:col-span-2">
                          <label className="block text-[10px] font-bold uppercase tracking-wider text-slate-500 mb-1">
                            SKU
                          </label>
                          <div className="text-xs px-2.5 py-2 rounded-xl bg-white dark:bg-slate-900 border border-slate-200/80 dark:border-slate-700 font-mono text-slate-600 dark:text-slate-300 truncate">
                            {prod?.sku || '-'}
                          </div>
                        </div>

                        <div className="md:col-span-2">
                          <label className="block text-[10px] font-bold uppercase tracking-wider text-slate-500 mb-1">
                            Ordered Qty *
                          </label>
                          <input
                            type="number"
                            min={1}
                            required
                            value={item.orderedQuantity}
                            onChange={(e) =>
                              handleItemChange(idx, 'orderedQuantity', parseInt(e.target.value, 10) || 1)
                            }
                            className="w-full text-xs px-2.5 py-2 rounded-xl border border-slate-200 dark:border-slate-600 bg-white dark:bg-slate-800 text-center font-bold"
                          />
                        </div>

                        <div className="md:col-span-2">
                          <label className="block text-[10px] font-bold uppercase tracking-wider text-slate-500 mb-1">
                            Unit Cost (₹)
                          </label>
                          <input
                            type="number"
                            step="0.01"
                            min={0}
                            required
                            value={item.unitCost}
                            onChange={(e) => handleItemChange(idx, 'unitCost', parseFloat(e.target.value) || 0)}
                            className="w-full text-xs px-2.5 py-2 rounded-xl border border-slate-200 dark:border-slate-600 bg-white dark:bg-slate-800 text-right font-mono"
                          />
                        </div>

                        <div className="md:col-span-1 flex justify-end">
                          <button
                            type="button"
                            onClick={() => handleRemoveItem(idx)}
                            className="p-2 rounded-xl text-slate-400 hover:text-rose-600 hover:bg-rose-50 dark:hover:bg-rose-950/40 transition"
                            title="Remove product line"
                          >
                            <FiTrash2 className="w-4 h-4" />
                          </button>
                        </div>
                      </div>

                      <div className="grid grid-cols-2 sm:grid-cols-4 gap-2 pt-2 border-t border-slate-200/70 dark:border-slate-700 text-[11px]">
                        <div>
                          <label className="block text-[10px] text-slate-400 mb-0.5">Tax (%) Override</label>
                          <input
                            type="number"
                            step="0.01"
                            min={0}
                            max={100}
                            value={item.taxPercent}
                            onChange={(e) => handleItemChange(idx, 'taxPercent', parseFloat(e.target.value) || 0)}
                            className="w-24 text-xs px-2 py-1 rounded-lg border border-slate-200 dark:border-slate-600 bg-white dark:bg-slate-800 font-mono"
                          />
                        </div>
                        <div>
                          <span className="block text-[10px] text-slate-400">Line Subtotal</span>
                          <span className="font-mono font-semibold text-slate-700 dark:text-slate-200">
                            {formatINR(lineSub)}
                          </span>
                        </div>
                        <div>
                          <span className="block text-[10px] text-slate-400">Tax Amount</span>
                          <span className="font-mono font-semibold text-slate-700 dark:text-slate-200">
                            {formatINR(lineTax)}
                          </span>
                        </div>
                        <div className="text-right">
                          <span className="block text-[10px] text-slate-400">Line Total</span>
                          <span className="font-mono font-bold text-slate-900 dark:text-white">
                            {formatINR(lineTotal)}
                          </span>
                        </div>
                      </div>
                    </div>
                  );
                })}
              </div>
            )}
          </div>

          {/* Section E: Purchase Order Summary */}
          <div className="p-4 rounded-2xl bg-slate-50 dark:bg-slate-800/60 border border-slate-200/80 dark:border-slate-700 space-y-2.5">
            <span className="block text-[10px] font-bold uppercase tracking-wider text-brand-600 dark:text-brand-400">
              Section E &bull; Purchase Order Summary
            </span>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 items-center">
              <div>
                <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">
                  Additional Charges / Freight (₹)
                </label>
                <input
                  type="number"
                  step="0.01"
                  min={0}
                  value={poForm.additionalCharges}
                  onChange={(e) => setPoForm({ ...poForm, additionalCharges: e.target.value })}
                  className="w-full sm:w-48 text-xs px-3 py-2 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 font-mono"
                />
              </div>

              <div className="space-y-1.5 text-xs">
                <div className="flex justify-between text-slate-600 dark:text-slate-300">
                  <span>Subtotal:</span>
                  <span className="font-mono font-semibold">{formatINR(poTotals.subtotal)}</span>
                </div>
                <div className="flex justify-between text-slate-600 dark:text-slate-300">
                  <span>Total Tax:</span>
                  <span className="font-mono font-semibold">{formatINR(poTotals.totalTax)}</span>
                </div>
                <div className="flex justify-between text-slate-600 dark:text-slate-300">
                  <span>Additional Charges:</span>
                  <span className="font-mono font-semibold">{formatINR(poTotals.additional)}</span>
                </div>
                <div className="flex justify-between pt-1.5 border-t border-slate-200 dark:border-slate-700 text-sm font-black text-slate-900 dark:text-white">
                  <span>Grand Total:</span>
                  <span className="font-mono text-brand-600 dark:text-brand-400">
                    {formatINR(poTotals.grandTotal)}
                  </span>
                </div>
              </div>
            </div>
          </div>

          <div className="flex flex-col-reverse sm:flex-row sm:justify-end gap-2 pt-2">
            <button
              type="button"
              onClick={() => setCreateModalOpen(false)}
              className="w-full sm:w-auto px-4 py-2 text-xs font-medium rounded-xl bg-slate-100 dark:bg-slate-800 text-slate-700 dark:text-slate-300"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={modalLoading}
              className="w-full sm:w-auto px-5 py-2 text-xs font-semibold rounded-xl bg-brand-600 text-white hover:bg-brand-700 transition shadow-xs"
            >
              {modalLoading ? 'Saving Draft...' : 'Save Purchase Order (DRAFT)'}
            </button>
          </div>
        </form>
      </Modal>

      {/* Purchase Order Details & Approval Modal */}
      <Modal
        isOpen={detailModalOpen}
        onClose={() => setDetailModalOpen(false)}
        title={selectedPo ? `Purchase Order: ${selectedPo.poNumber}` : 'Purchase Order Details'}
        maxWidth="max-w-3xl"
      >
        {modalError && (
          <div className="mb-4 p-3 rounded-xl bg-rose-50 text-xs text-rose-600 dark:bg-rose-950/40 dark:text-rose-300">
            {modalError}
          </div>
        )}

        {selectedPo && (
          <div className="space-y-5">
            {/* Summary Grid */}
            <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
              <div className="p-3 rounded-xl bg-slate-50 dark:bg-slate-800/60">
                <span className="text-[10px] text-slate-400 uppercase font-semibold">Status</span>
                <div className="mt-1"><StatusBadge status={selectedPo.status} /></div>
              </div>
              <div className="p-3 rounded-xl bg-slate-50 dark:bg-slate-800/60">
                <span className="text-[10px] text-slate-400 uppercase font-semibold">Supplier</span>
                <p className="mt-1 text-xs font-bold text-slate-800 dark:text-slate-200 truncate">
                  {selectedPo.supplierName}
                </p>
              </div>
              <div className="p-3 rounded-xl bg-slate-50 dark:bg-slate-800/60">
                <span className="text-[10px] text-slate-400 uppercase font-semibold">Warehouse</span>
                <p className="mt-1 text-xs font-bold text-slate-800 dark:text-slate-200 truncate">
                  {selectedPo.warehouseName}
                </p>
              </div>
              <div className="p-3 rounded-xl bg-slate-50 dark:bg-slate-800/60">
                <span className="text-[10px] text-slate-400 uppercase font-semibold">Grand Total</span>
                <p className="mt-1 text-xs font-black text-brand-600 dark:text-brand-400 font-mono">
                  {formatINR(selectedPo.totalAmount)}
                </p>
              </div>
            </div>

            {/* Workflow Actions */}
            <div className="p-4 rounded-2xl bg-slate-50 dark:bg-slate-800/40 border border-slate-200/80 dark:border-slate-700 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
              <div>
                <h4 className="text-xs font-bold text-slate-900 dark:text-white">
                  Procurement Approval & Receiving Workflow
                </h4>
                <p className="text-[11px] text-slate-500">
                  DRAFT &rarr; PENDING APPROVAL &rarr; APPROVED &rarr; RECEIVED
                </p>
              </div>

              <div className="flex flex-wrap gap-2">
                {isAdmin && (selectedPo.status === 'DRAFT' || selectedPo.status === 'REJECTED') && (
                  <button
                    type="button"
                    disabled={modalLoading}
                    onClick={() => handleWorkflowAction('submit')}
                    className="inline-flex items-center px-3 py-1.5 text-xs font-semibold rounded-xl bg-brand-600 text-white hover:bg-brand-700 transition"
                  >
                    <FiSend className="w-3.5 h-3.5 mr-1.5" />
                    Submit for Approval
                  </button>
                )}

                {selectedPo.status === 'PENDING_APPROVAL' && isAdmin && (
                  <>
                    <button
                      type="button"
                      disabled={modalLoading}
                      onClick={() => handleWorkflowAction('approve')}
                      className="inline-flex items-center px-3 py-1.5 text-xs font-semibold rounded-xl bg-emerald-600 text-white hover:bg-emerald-700 transition"
                    >
                      <FiCheckCircle className="w-3.5 h-3.5 mr-1.5" />
                      Approve PO
                    </button>
                    <button
                      type="button"
                      disabled={modalLoading}
                      onClick={() => setRejectModalOpen(true)}
                      className="inline-flex items-center px-3 py-1.5 text-xs font-semibold rounded-xl bg-rose-50 text-rose-700 border border-rose-200 hover:bg-rose-100 transition"
                    >
                      <FiXCircle className="w-3.5 h-3.5 mr-1.5" />
                      Reject
                    </button>
                  </>
                )}

                {selectedPo.status === 'PENDING_APPROVAL' && !isAdmin && (
                  <span className="text-[11px] font-medium text-amber-700 dark:text-amber-300 bg-amber-50 dark:bg-amber-950/40 px-2.5 py-1 rounded-lg border border-amber-200">
                    Awaiting Admin Approval
                  </span>
                )}

                {(selectedPo.status === 'APPROVED' || selectedPo.status === 'PARTIALLY_RECEIVED') && (
                  <button
                    type="button"
                    disabled={modalLoading}
                    onClick={() => {
                      setDetailModalOpen(false);
                      handleOpenReceive(selectedPo);
                    }}
                    className="inline-flex items-center px-3 py-1.5 text-xs font-semibold rounded-xl bg-emerald-600 text-white hover:bg-emerald-700 transition"
                  >
                    <FiInbox className="w-3.5 h-3.5 mr-1.5" />
                    Receive Goods
                  </button>
                )}

                {isAdmin && (selectedPo.status === 'DRAFT' ||
                  selectedPo.status === 'PENDING_APPROVAL' ||
                  selectedPo.status === 'APPROVED') && (
                  <button
                    type="button"
                    disabled={modalLoading}
                    onClick={() => handleWorkflowAction('cancel')}
                    className="px-3 py-1.5 text-xs font-semibold rounded-xl bg-slate-200/70 text-slate-700 hover:bg-slate-300/70 transition"
                  >
                    Cancel PO
                  </button>
                )}
              </div>
            </div>

            {selectedPo.status === 'REJECTED' && selectedPo.rejectionReason && (
              <div className="p-3 rounded-xl bg-rose-50 border border-rose-200 text-xs text-rose-700">
                <strong>Rejection Reason:</strong> {selectedPo.rejectionReason}
              </div>
            )}

            {/* Approval Audit Metadata */}
            <div className="grid grid-cols-1 sm:grid-cols-3 gap-2 text-[11px] text-slate-500">
              <div>
                <span className="font-semibold text-slate-700 dark:text-slate-300">Payment Terms:</span>{' '}
                {selectedPo.paymentTerms || selectedPo.supplierPaymentTerms || 'Standard'}
              </div>
              {selectedPo.approvedByName && (
                <div>
                  <span className="font-semibold text-slate-700 dark:text-slate-300">Approved By:</span>{' '}
                  {selectedPo.approvedByName}
                </div>
              )}
              {selectedPo.expectedDelivery && (
                <div>
                  <span className="font-semibold text-slate-700 dark:text-slate-300">Expected Delivery:</span>{' '}
                  {new Date(selectedPo.expectedDelivery).toLocaleDateString()}
                </div>
              )}
            </div>

            {/* Line Items Table */}
            <div className="border border-slate-200 dark:border-slate-700 rounded-xl overflow-x-auto">
              <table className="w-full text-left text-xs min-w-[540px]">
                <thead className="bg-slate-50 dark:bg-slate-800 text-slate-500 font-semibold uppercase text-[10px]">
                  <tr>
                    <th className="py-2.5 px-3">Product</th>
                    <th className="py-2.5 px-3 text-center">Ordered / Recv</th>
                    <th className="py-2.5 px-3 text-right">Unit Cost</th>
                    <th className="py-2.5 px-3 text-right">Tax</th>
                    <th className="py-2.5 px-3 text-right">Line Total</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
                  {selectedPo.items?.map((it) => (
                    <tr key={it.id}>
                      <td className="py-2.5 px-3">
                        <span className="font-bold text-slate-900 dark:text-white block">{it.productName}</span>
                        <span className="text-[10px] text-slate-400 font-mono">{it.productSku}</span>
                      </td>
                      <td className="py-2.5 px-3 text-center font-semibold">
                        {it.orderedQuantity} /{' '}
                        <span className="text-emerald-600">{it.receivedQuantity}</span>
                      </td>
                      <td className="py-2.5 px-3 text-right font-mono">{formatINR(it.unitCost)}</td>
                      <td className="py-2.5 px-3 text-right font-mono">
                        {Number(it.taxPercent || 0).toFixed(1)}% ({formatINR(it.taxAmount)})
                      </td>
                      <td className="py-2.5 px-3 text-right font-mono font-bold text-slate-900 dark:text-white">
                        {formatINR(it.totalCost)}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            <div className="flex flex-col items-end text-xs space-y-1 pt-2 border-t border-slate-100 dark:border-slate-800">
              <div className="flex justify-between w-full sm:w-56 text-slate-500">
                <span>Subtotal:</span>
                <span className="font-mono">{formatINR(selectedPo.subtotal || selectedPo.totalAmount || 0)}</span>
              </div>
              <div className="flex justify-between w-full sm:w-56 text-slate-500">
                <span>Tax:</span>
                <span className="font-mono">{formatINR(selectedPo.taxAmount)}</span>
              </div>
              <div className="flex justify-between w-full sm:w-56 text-slate-500">
                <span>Additional Charges:</span>
                <span className="font-mono">{formatINR(selectedPo.additionalCharges)}</span>
              </div>
              <div className="flex justify-between w-full sm:w-56 font-bold text-slate-900 dark:text-white text-sm pt-1 border-t border-slate-200 dark:border-slate-700">
                <span>Grand Total:</span>
                <span className="font-mono">{formatINR(selectedPo.totalAmount)}</span>
              </div>
            </div>
          </div>
        )}
      </Modal>

      {/* Reject Reason Modal */}
      <Modal
        isOpen={rejectModalOpen}
        onClose={() => setRejectModalOpen(false)}
        title="Reject Purchase Order"
        maxWidth="max-w-md"
      >
        <form onSubmit={handleRejectSubmit} className="space-y-4">
          <div>
            <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">
              Reason for Rejection *
            </label>
            <textarea
              rows={3}
              required
              value={rejectionReason}
              onChange={(e) => setRejectionReason(e.target.value)}
              placeholder="Explain why this purchase order is being rejected..."
              className="w-full text-xs px-3 py-2 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-900 dark:text-white"
            />
          </div>
          <div className="flex justify-end gap-2">
            <button
              type="button"
              onClick={() => setRejectModalOpen(false)}
              className="px-4 py-2 text-xs font-medium rounded-xl bg-slate-100 text-slate-700"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={modalLoading}
              className="px-4 py-2 text-xs font-semibold rounded-xl bg-rose-600 text-white hover:bg-rose-700 transition"
            >
              {modalLoading ? 'Rejecting...' : 'Confirm Rejection'}
            </button>
          </div>
        </form>
      </Modal>

      {/* Receive Goods Modal */}
      <Modal
        isOpen={receiveModalOpen}
        onClose={() => setReceiveModalOpen(false)}
        title={selectedPo ? `Receive Goods: ${selectedPo.poNumber}` : 'Receive Goods'}
        maxWidth="max-w-2xl"
      >
        {modalError && (
          <div className="mb-4 p-3 rounded-xl bg-rose-50 text-xs text-rose-600 dark:bg-rose-950/40 dark:text-rose-300">
            {modalError}
          </div>
        )}

        {selectedPo && (
          <form onSubmit={handleReceiveSubmit} className="space-y-4">
            <p className="text-xs text-slate-500">
              Receiving goods increments stock in <strong>{selectedPo.warehouseName}</strong> and records an immutable <strong>PURCHASE_RECEIPT</strong> ledger entry.
            </p>

            <div className="border border-slate-200 dark:border-slate-700 rounded-xl overflow-x-auto">
              <table className="w-full text-left text-xs min-w-[460px]">
                <thead className="bg-slate-50 dark:bg-slate-800 text-slate-500 font-semibold uppercase text-[10px]">
                  <tr>
                    <th className="py-2.5 px-3">Product</th>
                    <th className="py-2.5 px-3 text-center">Ordered</th>
                    <th className="py-2.5 px-3 text-center">Prev Received</th>
                    <th className="py-2.5 px-3 text-right">Receive Now</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
                  {selectedPo.items?.map((it) => (
                    <tr key={it.id}>
                      <td className="py-2.5 px-3">
                        <span className="font-bold text-slate-900 dark:text-white block">{it.productName}</span>
                        <span className="text-[10px] text-slate-400 font-mono">{it.productSku}</span>
                      </td>
                      <td className="py-2.5 px-3 text-center font-semibold">{it.orderedQuantity}</td>
                      <td className="py-2.5 px-3 text-center text-slate-500">{it.receivedQuantity}</td>
                      <td className="py-2.5 px-3 text-right">
                        <input
                          type="number"
                          min={0}
                          max={it.orderedQuantity - it.receivedQuantity}
                          value={receiptItems[it.id] ?? 0}
                          onChange={(e) =>
                            setReceiptItems({ ...receiptItems, [it.id]: parseInt(e.target.value, 10) || 0 })
                          }
                          className="w-20 text-xs px-2 py-1 rounded-lg border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-center font-bold"
                        />
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            <div>
              <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">
                Receiving Notes
              </label>
              <input
                type="text"
                value={receiptNotes}
                onChange={(e) => setReceiptNotes(e.target.value)}
                className="w-full text-xs px-3 py-2 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800"
              />
            </div>

            <div className="flex flex-col-reverse sm:flex-row sm:justify-end gap-2 pt-2">
              <button
                type="button"
                onClick={() => setReceiveModalOpen(false)}
                className="w-full sm:w-auto px-4 py-2 text-xs font-medium rounded-xl bg-slate-100 dark:bg-slate-800 text-slate-700 dark:text-slate-300"
              >
                Cancel
              </button>
              <button
                type="submit"
                disabled={modalLoading}
                className="w-full sm:w-auto px-4 py-2 text-xs font-semibold rounded-xl bg-emerald-600 text-white hover:bg-emerald-700 transition"
              >
                {modalLoading ? 'Ingesting Stock...' : 'Confirm Inbound Receipt'}
              </button>
            </div>
          </form>
        )}
      </Modal>
    </div>
  );
};
