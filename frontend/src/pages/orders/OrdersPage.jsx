import React, { useState, useEffect, useMemo } from 'react';
import { ordersApi, customersApi, warehousesApi, productsApi } from '../../services/api';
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
  FiTrash2,
  FiCreditCard,
  FiLink,
  FiCopy,
  FiMail,
  FiExternalLink,
  FiList,
  FiCheckCircle,
  FiShield,
  FiRefreshCw,
} from 'react-icons/fi';

export const OrdersPage = () => {
  const { user } = useAuth();
  const toast = useToast();
  const isAdmin = user?.currentRole === 'ADMIN';

  const [orders, setOrders] = useState([]);
  const [customers, setCustomers] = useState([]);
  const [warehouses, setWarehouses] = useState([]);
  const [products, setProducts] = useState([]);

  const [loading, setLoading] = useState(true);
  const [query, setQuery] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [paymentFilter, setPaymentFilter] = useState('');

  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const [totalElements, setTotalElements] = useState(0);

  // Modals
  const [createModalOpen, setCreateModalOpen] = useState(false);
  const [detailModalOpen, setDetailModalOpen] = useState(false);
  const [paymentHistoryModalOpen, setPaymentHistoryModalOpen] = useState(false);
  const [adjustmentModalOpen, setAdjustmentModalOpen] = useState(false);

  const [selectedOrder, setSelectedOrder] = useState(null);
  const [paymentDetails, setPaymentDetails] = useState(null);
  const [modalLoading, setModalLoading] = useState(false);
  const [paymentActionLoading, setPaymentActionLoading] = useState(false);
  const [modalError, setModalError] = useState('');

  // Create Order Form
  const [orderForm, setOrderForm] = useState({
    customerId: '',
    warehouseId: '',
    shippingAddress: '',
    discountAmount: 0,
    notes: '',
    items: [],
  });

  // Controlled manual adjustment form
  const [adjustmentForm, setAdjustmentForm] = useState({
    adjustmentType: 'PAYMENT',
    amount: '',
    method: 'BANK_TRANSFER',
    referenceNumber: '',
    reason: '',
  });

  useEffect(() => {
    customersApi.getAllCustomers().then((res) => setCustomers(res?.data || [])).catch(() => {});
    warehousesApi.getAllWarehouses().then((res) => setWarehouses(res?.data || [])).catch(() => {});
    productsApi.getAllProducts().then((res) => setProducts(res?.data || [])).catch(() => {});
  }, []);

  const fetchOrders = () => {
    setLoading(true);
    ordersApi.getOrders({
      query: query || undefined,
      status: statusFilter || undefined,
      paymentStatus: paymentFilter || undefined,
      page,
      size: 15,
    })
      .then((res) => {
        if (res?.data) {
          setOrders(res.data.content || []);
          setTotalPages(res.data.totalPages || 1);
          setTotalElements(res.data.totalElements || 0);
        }
      })
      .catch((err) => toast.error(err.message || 'Failed to load orders'))
      .finally(() => setLoading(false));
  };

  useEffect(() => {
    fetchOrders();
  }, [page, query, statusFilter, paymentFilter]);

  const handleOpenCreate = () => {
    const firstProd = products[0];
    setOrderForm({
      customerId: customers[0]?.id || '',
      warehouseId: warehouses[0]?.id || '',
      shippingAddress: customers[0]?.address || '',
      discountAmount: 0,
      notes: '',
      items: firstProd
        ? [
            {
              productId: firstProd.id,
              quantity: 1,
              unitPrice: Number(firstProd.sellingPrice || 0),
              taxPercent: Number(firstProd.taxPercent ?? 0),
            },
          ]
        : [],
    });
    setModalError('');
    setCreateModalOpen(true);
  };

  const handleAddItem = () => {
    if (products.length === 0) return;
    const firstProd = products[0];
    setOrderForm((prev) => ({
      ...prev,
      items: [
        ...prev.items,
        {
          productId: firstProd.id,
          quantity: 1,
          unitPrice: Number(firstProd.sellingPrice || 0),
          taxPercent: Number(firstProd.taxPercent ?? 0),
        },
      ],
    }));
  };

  const handleRemoveItem = (idx) => {
    setOrderForm((prev) => ({
      ...prev,
      items: prev.items.filter((_, i) => i !== idx),
    }));
  };

  const handleItemChange = (idx, field, value) => {
    setOrderForm((prev) => {
      const newItems = [...prev.items];
      newItems[idx] = { ...newItems[idx], [field]: value };
      if (field === 'productId') {
        const prod = products.find((p) => p.id === value);
        if (prod) {
          newItems[idx].unitPrice = Number(prod.sellingPrice || 0);
          newItems[idx].taxPercent = Number(prod.taxPercent ?? 0);
        }
      }
      return { ...prev, items: newItems };
    });
  };

  const orderPreviewTotals = useMemo(() => {
    let subtotal = 0;
    let tax = 0;
    orderForm.items.forEach((item) => {
      const qty = Math.max(0, Number(item.quantity || 0));
      const price = Math.max(0, Number(item.unitPrice || 0));
      const taxPct = Math.max(0, Number(item.taxPercent || 0));
      const lineSub = qty * price;
      subtotal += lineSub;
      tax += (lineSub * taxPct) / 100;
    });
    const discount = Math.max(0, Number(orderForm.discountAmount || 0));
    const total = Math.max(0, subtotal + tax - discount);
    return { subtotal, tax, discount, total };
  }, [orderForm.items, orderForm.discountAmount]);

  const handleCreateSubmit = async (e) => {
    e.preventDefault();
    if (orderForm.items.length === 0) {
      setModalError('Please add at least one line item to the order');
      return;
    }
    setModalLoading(true);
    setModalError('');
    try {
      const res = await ordersApi.createOrder({
        customerId: orderForm.customerId || null,
        warehouseId: orderForm.warehouseId,
        shippingAddress: orderForm.shippingAddress,
        discountAmount: Number(orderForm.discountAmount || 0),
        notes: orderForm.notes,
        items: orderForm.items.map((it) => ({
          productId: it.productId,
          quantity: parseInt(it.quantity, 10) || 1,
          unitPrice: Number(it.unitPrice || 0),
        })),
      });
      setCreateModalOpen(false);
      toast.success(`Sales Order ${res?.data?.orderNumber || ''} created`);
      fetchOrders();
    } catch (err) {
      setModalError(err.message || 'Failed to create order');
    } finally {
      setModalLoading(false);
    }
  };

  const refreshOrderAndPaymentDetails = async (orderId, refreshPayment = true) => {
    const [orderRes, payRes] = await Promise.all([
      ordersApi.getOrderById(orderId),
      ordersApi.getPaymentDetails(orderId, refreshPayment).catch(() => null),
    ]);
    if (orderRes?.data) setSelectedOrder(orderRes.data);
    if (payRes?.data) setPaymentDetails(payRes.data);
  };

  const handleVerifyPaymentStatus = async () => {
    if (!selectedOrder) return;
    setPaymentActionLoading(true);
    try {
      const res = await ordersApi.verifyPaymentStatus(selectedOrder.id, {
        razorpayPaymentLinkId: paymentDetails?.activePaymentLink?.razorpayLinkId || undefined,
      });
      if (res?.data) {
        setPaymentDetails(res.data);
      }
      await refreshOrderAndPaymentDetails(selectedOrder.id, false);
      fetchOrders();
      toast.success(`Payment status synced: ${res?.data?.paymentStatus || 'UPDATED'}`);
    } catch (err) {
      toast.error(err.message || 'Could not verify payment status with Razorpay');
    } finally {
      setPaymentActionLoading(false);
    }
  };

  const handleOpenDetail = async (order) => {
    setModalError('');
    try {
      await refreshOrderAndPaymentDetails(order.id);
      setDetailModalOpen(true);
    } catch (err) {
      toast.error(err.message || 'Error loading order details');
    }
  };

  const handleStatusChange = async (newStatus) => {
    if (!selectedOrder) return;
    setModalLoading(true);
    try {
      const res = await ordersApi.updateOrderStatus(selectedOrder.id, {
        status: newStatus,
      });
      if (res?.data) {
        setSelectedOrder(res.data);
        toast.success(`Order status updated to ${newStatus}`);
        fetchOrders();
      }
    } catch (err) {
      toast.error(err.message || 'Status transition failed');
    } finally {
      setModalLoading(false);
    }
  };

  const handleGeneratePaymentLink = async (sendEmail = true) => {
    if (!selectedOrder) return;
    if (paymentDetails?.paymentStatus === 'PAID' || selectedOrder.paymentStatus === 'PAID') {
      toast.info('This order is already fully paid.');
      return;
    }
    setPaymentActionLoading(true);
    try {
      const callbackUrl = `${window.location.origin}/payment-return?orderId=${selectedOrder.id}`;
      const res = await ordersApi.generatePaymentLink(selectedOrder.id, sendEmail, callbackUrl);
      const data = res?.data;
      if (data?.paymentDetails) {
        setPaymentDetails(data.paymentDetails);
      } else {
        await refreshOrderAndPaymentDetails(selectedOrder.id);
      }
      if (sendEmail && data?.emailSent) {
        toast.success(data.emailMessage || 'Payment link generated and emailed to customer.');
      } else if (sendEmail && !data?.emailSent && data?.paymentLink?.shortUrl) {
        toast.warning(data.emailMessage || 'Payment link generated, but email failed. Use Copy Link.', 8000);
      } else {
        toast.success(data?.emailMessage || 'Razorpay payment link generated.');
      }
      fetchOrders();
    } catch (err) {
      toast.error(err.message || 'Failed to generate Razorpay payment link');
    } finally {
      setPaymentActionLoading(false);
    }
  };

  const handleResendPaymentEmail = async () => {
    if (!selectedOrder) return;
    if (paymentDetails?.paymentStatus === 'PAID' || selectedOrder.paymentStatus === 'PAID') {
      toast.info('This order is already fully paid.');
      return;
    }
    setPaymentActionLoading(true);
    try {
      const res = await ordersApi.resendPaymentEmail(selectedOrder.id);
      const data = res?.data;
      if (data?.paymentDetails) {
        setPaymentDetails(data.paymentDetails);
      }
      toast.success(data?.emailMessage || 'Payment link email sent to customer.');
    } catch (err) {
      toast.error(err.message || 'Failed to send payment link email');
    } finally {
      setPaymentActionLoading(false);
    }
  };

  const handleCopyPaymentLink = async (url) => {
    if (!url) return;
    try {
      await navigator.clipboard.writeText(url);
      toast.success('Payment link copied to clipboard');
    } catch {
      toast.error('Could not copy link automatically');
    }
  };

  const handleOpenAdjustment = () => {
    const remaining = Number(paymentDetails?.remainingAmount ?? selectedOrder?.remainingAmount ?? 0);
    setAdjustmentForm({
      adjustmentType: 'PAYMENT',
      amount: remaining > 0 ? remaining.toFixed(2) : '',
      method: 'BANK_TRANSFER',
      referenceNumber: '',
      reason: '',
    });
    setAdjustmentModalOpen(true);
  };

  const handleSubmitAdjustment = async (e) => {
    e.preventDefault();
    if (!selectedOrder) return;
    setPaymentActionLoading(true);
    try {
      const res = await ordersApi.recordManualAdjustment(selectedOrder.id, {
        adjustmentType: adjustmentForm.adjustmentType,
        amount: parseFloat(adjustmentForm.amount),
        method: adjustmentForm.method,
        referenceNumber: adjustmentForm.referenceNumber,
        reason: adjustmentForm.reason,
      });
      if (res?.data) {
        setPaymentDetails(res.data);
      }
      await refreshOrderAndPaymentDetails(selectedOrder.id);
      setAdjustmentModalOpen(false);
      toast.success('Audited payment adjustment recorded');
      fetchOrders();
    } catch (err) {
      toast.error(err.message || 'Payment adjustment failed');
    } finally {
      setPaymentActionLoading(false);
    }
  };

  const activeCurrency = paymentDetails?.currency || 'INR';
  const sym = '₹';

  return (
    <div className="space-y-5 sm:space-y-6">
      {/* Top Banner */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 bg-white dark:bg-slate-900 p-4 sm:p-5 rounded-2xl border border-slate-200/80 dark:border-slate-800 shadow-xs">
        <div>
          <h2 className="text-lg sm:text-xl font-bold text-slate-900 dark:text-white tracking-tight">
            Sales Orders & Fulfillment
          </h2>
          <p className="text-xs text-slate-500 dark:text-slate-400 mt-0.5">
            Process incoming orders, reserve inventory, collect Razorpay payments, and track fulfillment lifecycles
          </p>
        </div>

        <button
          onClick={handleOpenCreate}
          className="inline-flex items-center justify-center px-3.5 py-2 text-xs font-semibold rounded-xl text-white bg-brand-600 hover:bg-brand-700 transition shadow-xs self-start sm:self-auto"
        >
          <FiPlus className="w-3.5 h-3.5 mr-1.5" />
          Create New Sales Order
        </button>
      </div>

      {/* Filter Toolbar */}
      <div className="bg-white dark:bg-slate-900 p-3 sm:p-4 rounded-2xl border border-slate-200/80 dark:border-slate-800 flex flex-col md:flex-row gap-2.5 sm:gap-3 items-stretch md:items-center justify-between">
        <div className="flex-1 min-w-[200px] relative">
          <FiSearch className="absolute left-3 top-2.5 w-4 h-4 text-slate-400" />
          <input
            type="text"
            value={query}
            onChange={(e) => {
              setQuery(e.target.value);
              setPage(0);
            }}
            placeholder="Search by order # or customer..."
            className="w-full pl-9 pr-3 py-2 text-xs rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-900 dark:text-white"
          />
        </div>

        <div className="flex flex-col sm:flex-row flex-wrap gap-2 items-stretch sm:items-center">
          <select
            value={statusFilter}
            onChange={(e) => {
              setStatusFilter(e.target.value);
              setPage(0);
            }}
            className="text-xs px-3 py-2 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-900 dark:text-white w-full sm:w-auto"
          >
            <option value="">All Fulfillment Statuses</option>
            <option value="PENDING">PENDING</option>
            <option value="CONFIRMED">CONFIRMED</option>
            <option value="PROCESSING">PROCESSING</option>
            <option value="SHIPPED">SHIPPED</option>
            <option value="DELIVERED">DELIVERED</option>
            <option value="CANCELLED">CANCELLED</option>
          </select>

          <select
            value={paymentFilter}
            onChange={(e) => {
              setPaymentFilter(e.target.value);
              setPage(0);
            }}
            className="text-xs px-3 py-2 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-900 dark:text-white w-full sm:w-auto"
          >
            <option value="">All Payments</option>
            <option value="PAID">PAID</option>
            <option value="UNPAID">UNPAID</option>
            <option value="PARTIALLY_PAID">PARTIALLY PAID</option>
            <option value="REFUNDED">REFUNDED</option>
          </select>
        </div>
      </div>

      {/* Orders Table */}
      <div className="bg-white dark:bg-slate-900 rounded-2xl border border-slate-200/80 dark:border-slate-800 shadow-xs overflow-hidden">
        {loading ? (
          <LoadingSpinner message="Querying sales orders..." />
        ) : orders.length === 0 ? (
          <EmptyState
            title="No Sales Orders Found"
            description="No orders match your criteria. Create your first sales order to begin fulfillment tracking."
            actionLabel="Create Order"
            onAction={handleOpenCreate}
          />
        ) : (
          <div className="overflow-x-auto w-full">
            <table className="w-full text-left text-xs min-w-[780px]">
              <thead className="bg-slate-50 dark:bg-slate-800/50 text-slate-500 font-semibold uppercase tracking-wider text-[10px]">
                <tr>
                  <th className="py-3 px-4">Order Number</th>
                  <th className="py-3 px-4">Date</th>
                  <th className="py-3 px-4">Customer</th>
                  <th className="py-3 px-4">Fulfillment Hub</th>
                  <th className="py-3 px-4">Total Amount</th>
                  <th className="py-3 px-4">Payment</th>
                  <th className="py-3 px-4">Fulfillment Status</th>
                  <th className="py-3 px-4 text-right">Action</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
                {orders.map((o) => (
                  <tr key={o.id} className="hover:bg-slate-50 dark:hover:bg-slate-800/40 transition">
                    <td className="py-3.5 px-4 font-mono font-bold text-slate-900 dark:text-white">
                      {o.orderNumber}
                    </td>
                    <td className="py-3.5 px-4 text-slate-500 text-[11px] whitespace-nowrap">
                      {new Date(o.createdAt).toLocaleDateString()}
                    </td>
                    <td className="py-3.5 px-4 font-medium text-slate-800 dark:text-slate-200">
                      {o.customerName}
                    </td>
                    <td className="py-3.5 px-4 text-slate-600 dark:text-slate-400">
                      {o.warehouseName || 'Unassigned'}
                    </td>
                    <td className="py-3.5 px-4 font-mono font-semibold text-slate-900 dark:text-white">
                      {formatINR(o.totalAmount)}
                    </td>
                    <td className="py-3.5 px-4"><StatusBadge status={o.paymentStatus} /></td>
                    <td className="py-3.5 px-4"><StatusBadge status={o.status} /></td>
                    <td className="py-3.5 px-4 text-right">
                      <button
                        onClick={() => handleOpenDetail(o)}
                        className="inline-flex items-center px-2.5 py-1.5 text-xs font-semibold rounded-lg bg-slate-100 hover:bg-slate-200 dark:bg-slate-800 dark:hover:bg-slate-700 text-slate-700 dark:text-slate-200 transition"
                      >
                        <FiEye className="w-3.5 h-3.5 mr-1" />
                        Manage
                      </button>
                    </td>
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

      {/* Create Order Modal */}
      <Modal
        isOpen={createModalOpen}
        onClose={() => setCreateModalOpen(false)}
        title="Create New Sales Order"
        maxWidth="max-w-3xl"
      >
        {modalError && (
          <div className="mb-4 p-3 rounded-xl bg-rose-50 text-xs text-rose-600 dark:bg-rose-950/40 dark:text-rose-300">
            {modalError}
          </div>
        )}

        <form onSubmit={handleCreateSubmit} className="space-y-4">
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">
                Customer Account
              </label>
              <select
                value={orderForm.customerId}
                onChange={(e) => {
                  const cust = customers.find((c) => c.id === e.target.value);
                  setOrderForm({
                    ...orderForm,
                    customerId: e.target.value,
                    shippingAddress: cust?.address || '',
                  });
                }}
                className="w-full text-xs px-3 py-2 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-900 dark:text-white"
              >
                <option value="">Walk-in / Guest Customer</option>
                {customers.map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.name} ({c.email || c.phone || 'No contact'})
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">
                Fulfillment Hub / Warehouse *
              </label>
              <select
                required
                value={orderForm.warehouseId}
                onChange={(e) => setOrderForm({ ...orderForm, warehouseId: e.target.value })}
                className="w-full text-xs px-3 py-2 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-900 dark:text-white"
              >
                {warehouses.map((w) => (
                  <option key={w.id} value={w.id}>
                    {w.name} ({w.code})
                  </option>
                ))}
              </select>
            </div>
          </div>

          <div>
            <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">
              Shipping Destination Address
            </label>
            <input
              type="text"
              value={orderForm.shippingAddress}
              onChange={(e) => setOrderForm({ ...orderForm, shippingAddress: e.target.value })}
              placeholder="123 Industrial Parkway, Suite 400"
              className="w-full text-xs px-3 py-2 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-900 dark:text-white"
            />
          </div>

          {/* Line Items */}
          <div>
            <div className="flex items-center justify-between mb-2">
              <label className="block text-xs font-bold text-slate-900 dark:text-white uppercase tracking-wider">
                Order Items
              </label>
              <button
                type="button"
                onClick={handleAddItem}
                className="text-xs font-semibold text-brand-600 dark:text-brand-400 hover:underline flex items-center"
              >
                <FiPlus className="w-3.5 h-3.5 mr-1" /> Add Item
              </button>
            </div>

            <div className="space-y-2 max-h-56 overflow-y-auto">
              {orderForm.items.map((item, idx) => (
                <div
                  key={idx}
                  className="flex flex-col sm:flex-row sm:items-center gap-2 bg-slate-50 dark:bg-slate-800/60 p-2.5 rounded-xl border border-slate-200/80 dark:border-slate-700"
                >
                  <select
                    value={item.productId}
                    onChange={(e) => handleItemChange(idx, 'productId', e.target.value)}
                    className="w-full sm:flex-1 text-xs px-2.5 py-1.5 rounded-lg border border-slate-200 dark:border-slate-600 bg-white dark:bg-slate-700 text-slate-900 dark:text-white"
                  >
                    {products.map((p) => (
                      <option key={p.id} value={p.id}>
                        {p.name} - {formatINR(p.sellingPrice)} (Tax: {Number(p.taxPercent ?? 0)}%, Stock: {p.availableStock})
                      </option>
                    ))}
                  </select>

                  <div className="flex items-center justify-between sm:justify-end gap-2 w-full sm:w-auto">
                    <div className="flex items-center space-x-1.5">
                      <span className="text-[11px] text-slate-400 sm:hidden">Qty:</span>
                      <input
                        type="number"
                        min={1}
                        value={item.quantity}
                        onChange={(e) => handleItemChange(idx, 'quantity', parseInt(e.target.value, 10) || 1)}
                        className="w-16 sm:w-20 text-xs px-2 py-1.5 rounded-lg border border-slate-200 dark:border-slate-600 bg-white dark:bg-slate-700 text-center font-bold"
                      />
                    </div>

                    <div className="w-24 sm:w-28 text-right text-xs font-mono font-bold text-slate-900 dark:text-white">
                      {formatINR(Number(item.unitPrice || 0) * Number(item.quantity || 1))}
                    </div>

                    <button
                      type="button"
                      onClick={() => handleRemoveItem(idx)}
                      className="p-1.5 text-slate-400 hover:text-rose-600 rounded-lg hover:bg-slate-200/60 transition"
                      aria-label="Remove item"
                    >
                      <FiTrash2 className="w-4 h-4" />
                    </button>
                  </div>
                </div>
              ))}
            </div>

            {/* Order Pricing Summary */}
            <div className="mt-3 p-3.5 rounded-xl bg-slate-50 dark:bg-slate-800/40 border border-slate-200/70 dark:border-slate-700 space-y-1.5 text-xs">
              <div className="flex justify-between text-slate-600 dark:text-slate-400">
                <span>Subtotal:</span>
                <span className="font-mono font-semibold">{formatINR(orderPreviewTotals.subtotal)}</span>
              </div>
              <div className="flex justify-between text-slate-600 dark:text-slate-400">
                <span>Product Tax:</span>
                <span className="font-mono font-semibold">{formatINR(orderPreviewTotals.tax)}</span>
              </div>
              <div className="flex justify-between text-slate-600 dark:text-slate-400">
                <span>Discount:</span>
                <span className="font-mono font-semibold text-rose-600">-{formatINR(orderPreviewTotals.discount)}</span>
              </div>
              <div className="flex justify-between pt-1.5 border-t border-slate-200 dark:border-slate-700 text-sm font-black text-slate-900 dark:text-white">
                <span>Estimated Total:</span>
                <span className="font-mono text-brand-600 dark:text-brand-400">
                  {formatINR(orderPreviewTotals.total)}
                </span>
              </div>
            </div>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">
                Discount Amount (₹)
              </label>
              <input
                type="number"
                min={0}
                step="0.01"
                value={orderForm.discountAmount}
                onChange={(e) => setOrderForm({ ...orderForm, discountAmount: parseFloat(e.target.value) || 0 })}
                className="w-full text-xs px-3 py-2 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-900 dark:text-white"
              />
            </div>

            <div>
              <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">
                Notes
              </label>
              <input
                type="text"
                value={orderForm.notes}
                onChange={(e) => setOrderForm({ ...orderForm, notes: e.target.value })}
                placeholder="Delivery instructions or order memo..."
                className="w-full text-xs px-3 py-2 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-900 dark:text-white"
              />
            </div>
          </div>

          <p className="text-[11px] text-slate-500">
            Orders start as <strong>UNPAID</strong>. After placing the order, open <strong>Manage</strong> to generate &amp; email a Razorpay Payment Link or record an audited payment.
          </p>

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
              className="w-full sm:w-auto px-4 py-2 text-xs font-semibold rounded-xl bg-brand-600 text-white hover:bg-brand-700 transition"
            >
              {modalLoading ? 'Creating...' : 'Place Sales Order'}
            </button>
          </div>
        </form>
      </Modal>

      {/* Order Details, Lifecycle & Payment Information Modal */}
      <Modal
        isOpen={detailModalOpen}
        onClose={() => setDetailModalOpen(false)}
        title={selectedOrder ? `Order Details: ${selectedOrder.orderNumber}` : 'Order Details'}
        maxWidth="max-w-4xl"
      >
        {selectedOrder && (
          <div className="space-y-5">
            {/* Summary Cards */}
            <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
              <div className="p-3 rounded-xl bg-slate-50 dark:bg-slate-800/60">
                <span className="text-[10px] text-slate-400 uppercase font-semibold">Fulfillment</span>
                <div className="mt-1"><StatusBadge status={selectedOrder.status} /></div>
              </div>
              <div className="p-3 rounded-xl bg-slate-50 dark:bg-slate-800/60">
                <span className="text-[10px] text-slate-400 uppercase font-semibold">Payment</span>
                <div className="mt-1">
                  <StatusBadge status={paymentDetails?.paymentStatus || selectedOrder.paymentStatus} />
                </div>
              </div>
              <div className="p-3 rounded-xl bg-slate-50 dark:bg-slate-800/60">
                <span className="text-[10px] text-slate-400 uppercase font-semibold">Warehouse</span>
                <p className="mt-1 text-xs font-bold text-slate-800 dark:text-slate-200 truncate">
                  {selectedOrder.warehouseName}
                </p>
              </div>
              <div className="p-3 rounded-xl bg-slate-50 dark:bg-slate-800/60">
                <span className="text-[10px] text-slate-400 uppercase font-semibold">Total</span>
                <p className="mt-1 text-xs font-black text-brand-600 dark:text-brand-400 font-mono">
                  {sym}{Number(selectedOrder.totalAmount || 0).toFixed(2)}
                </p>
              </div>
            </div>

            {/* Lifecycle Action Buttons */}
            <div className="p-4 rounded-2xl bg-slate-50 dark:bg-slate-800/40 border border-slate-200/80 dark:border-slate-700 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
              <div>
                <h4 className="text-xs font-bold text-slate-900 dark:text-white">Fulfillment Lifecycle Transition</h4>
                <p className="text-[11px] text-slate-500">Automatic inventory reservations &amp; ledger tracking</p>
              </div>

              <div className="flex flex-wrap gap-2">
                {selectedOrder.status === 'PENDING' && (
                  <button
                    onClick={() => handleStatusChange('CONFIRMED')}
                    disabled={modalLoading}
                    className="px-3 py-1.5 text-xs font-semibold rounded-xl bg-blue-600 text-white hover:bg-blue-700 transition"
                  >
                    Confirm &amp; Reserve Stock
                  </button>
                )}

                {(selectedOrder.status === 'CONFIRMED' || selectedOrder.status === 'PENDING') && (
                  <button
                    onClick={() => handleStatusChange('PROCESSING')}
                    disabled={modalLoading}
                    className="px-3 py-1.5 text-xs font-semibold rounded-xl bg-indigo-600 text-white hover:bg-indigo-700 transition"
                  >
                    Pick &amp; Process
                  </button>
                )}

                {selectedOrder.status === 'PROCESSING' && (
                  <button
                    onClick={() => handleStatusChange('SHIPPED')}
                    disabled={modalLoading}
                    className="px-3 py-1.5 text-xs font-semibold rounded-xl bg-purple-600 text-white hover:bg-purple-700 transition"
                  >
                    Ship Order (Deducts Stock)
                  </button>
                )}

                {selectedOrder.status === 'SHIPPED' && (
                  <button
                    onClick={() => handleStatusChange('DELIVERED')}
                    disabled={modalLoading}
                    className="px-3 py-1.5 text-xs font-semibold rounded-xl bg-emerald-600 text-white hover:bg-emerald-700 transition"
                  >
                    Mark Delivered
                  </button>
                )}

                {selectedOrder.status !== 'CANCELLED' && selectedOrder.status !== 'DELIVERED' && (
                  <button
                    onClick={() => handleStatusChange('CANCELLED')}
                    disabled={modalLoading}
                    className="px-3 py-1.5 text-xs font-semibold rounded-xl bg-rose-50 text-rose-700 hover:bg-rose-100 dark:bg-rose-950/40 dark:text-rose-300 transition"
                  >
                    Cancel Order
                  </button>
                )}
              </div>
            </div>

            {/* Dedicated Payment Information Section (Section 9.4 & 10) */}
            <div className="p-4 rounded-2xl bg-white dark:bg-slate-900 border border-slate-200/80 dark:border-slate-700 space-y-4">
              <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2 pb-3 border-b border-slate-100 dark:border-slate-800">
                <div className="flex items-center gap-2">
                  <div className="p-2 rounded-xl bg-brand-50 text-brand-600 dark:bg-brand-950 dark:text-brand-400">
                    <FiCreditCard className="w-4 h-4" />
                  </div>
                  <div>
                    <h4 className="text-xs font-bold text-slate-900 dark:text-white">
                      Payment Information &amp; Razorpay Collection (INR)
                    </h4>
                    <p className="text-[11px] text-slate-500">
                      Automated Razorpay INR Payment Links, Gmail SMTP delivery &amp; direct API verification
                    </p>
                  </div>
                </div>

                <div className="flex flex-wrap gap-2">
                  <button
                    type="button"
                    onClick={() => setPaymentHistoryModalOpen(true)}
                    className="inline-flex items-center px-2.5 py-1.5 text-[11px] font-semibold rounded-xl bg-slate-100 hover:bg-slate-200 dark:bg-slate-800 dark:hover:bg-slate-700 text-slate-700 dark:text-slate-200 transition"
                  >
                    <FiList className="w-3.5 h-3.5 mr-1" />
                    View Payment Details
                  </button>

                  {isAdmin && selectedOrder.status !== 'CANCELLED' && (
                    <button
                      type="button"
                      onClick={handleOpenAdjustment}
                      className="inline-flex items-center px-2.5 py-1.5 text-[11px] font-semibold rounded-xl bg-amber-50 hover:bg-amber-100 text-amber-800 border border-amber-200/80 transition"
                    >
                      <FiShield className="w-3.5 h-3.5 mr-1" />
                      Record Adjustment
                    </button>
                  )}
                </div>
              </div>

              <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 text-xs">
                <div className="p-3 rounded-xl bg-slate-50 dark:bg-slate-800/50">
                  <span className="text-[10px] uppercase font-semibold text-slate-400 block">Payment Status</span>
                  <div className="mt-1">
                    <StatusBadge status={paymentDetails?.paymentStatus || selectedOrder.paymentStatus} />
                  </div>
                </div>
                <div className="p-3 rounded-xl bg-slate-50 dark:bg-slate-800/50">
                  <span className="text-[10px] uppercase font-semibold text-slate-400 block">Total Order Amount</span>
                  <span className="mt-1 block font-mono font-bold text-slate-900 dark:text-white">
                    {formatINR(paymentDetails?.totalAmount ?? selectedOrder.totalAmount ?? 0)}
                  </span>
                </div>
                <div className="p-3 rounded-xl bg-slate-50 dark:bg-slate-800/50">
                  <span className="text-[10px] uppercase font-semibold text-slate-400 block">Amount Paid</span>
                  <span className="mt-1 block font-mono font-bold text-emerald-600 dark:text-emerald-400">
                    {formatINR(paymentDetails?.amountPaid ?? selectedOrder.amountPaid ?? 0)}
                  </span>
                </div>
                <div className="p-3 rounded-xl bg-slate-50 dark:bg-slate-800/50">
                  <span className="text-[10px] uppercase font-semibold text-slate-400 block">Remaining Amount</span>
                  <span className="mt-1 block font-mono font-bold text-rose-600 dark:text-rose-400">
                    {formatINR(paymentDetails?.remainingAmount ?? selectedOrder.remainingAmount ?? 0)}
                  </span>
                </div>
              </div>

              {/* Payment Link Metadata */}
              <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3 text-[11px]">
                <div>
                  <span className="text-slate-400 block">Payment Link Status</span>
                  <span className="font-semibold text-slate-800 dark:text-slate-200">
                    {paymentDetails?.activePaymentLink?.status || 'Not generated'}
                  </span>
                </div>
                <div>
                  <span className="text-slate-400 block">Razorpay Payment ID</span>
                  <span className="font-mono font-semibold text-slate-800 dark:text-slate-200 break-all">
                    {paymentDetails?.latestRazorpayPaymentId || '—'}
                  </span>
                </div>
                <div>
                  <span className="text-slate-400 block">Last Payment Date</span>
                  <span className="font-semibold text-slate-800 dark:text-slate-200">
                    {paymentDetails?.lastPaymentAt
                      ? new Date(paymentDetails.lastPaymentAt).toLocaleString()
                      : '—'}
                  </span>
                </div>
                <div>
                  <span className="text-slate-400 block">Customer Email</span>
                  <span className="font-medium text-slate-700 dark:text-slate-300 truncate block">
                    {selectedOrder.customerEmail || 'Not configured'}
                  </span>
                </div>
              </div>

              {paymentDetails?.activePaymentLink?.shortUrl && (
                <div className="p-3 rounded-xl bg-brand-50/50 dark:bg-brand-950/30 border border-brand-200/70 dark:border-brand-800/60 flex flex-col sm:flex-row sm:items-center justify-between gap-2">
                  <div className="min-w-0">
                    <span className="text-[10px] font-bold uppercase tracking-wider text-brand-700 dark:text-brand-300 block">
                      Payment Link URL
                    </span>
                    <a
                      href={paymentDetails.activePaymentLink.shortUrl}
                      target="_blank"
                      rel="noopener noreferrer"
                      className="text-xs font-mono text-brand-600 dark:text-brand-400 hover:underline inline-flex items-center gap-1 break-all"
                    >
                      {paymentDetails.activePaymentLink.shortUrl}
                      <FiExternalLink className="w-3 h-3 shrink-0" />
                    </a>
                  </div>

                  <div className="flex flex-wrap gap-1.5 shrink-0">
                    <button
                      type="button"
                      onClick={() => handleCopyPaymentLink(paymentDetails.activePaymentLink.shortUrl)}
                      className="inline-flex items-center px-2.5 py-1.5 text-[11px] font-semibold rounded-lg bg-white dark:bg-slate-800 border border-slate-200 dark:border-slate-700 text-slate-700 dark:text-slate-200 hover:bg-slate-50 transition"
                    >
                      <FiCopy className="w-3 h-3 mr-1" />
                      Copy Link
                    </button>
                  </div>
                </div>
              )}

              {/* Payment Action Controls */}
              {(paymentDetails?.paymentStatus || selectedOrder.paymentStatus) === 'PAID' ? (
                <div className="flex items-center gap-2 p-3 rounded-xl bg-emerald-50 border border-emerald-200/80 text-xs text-emerald-800 font-medium">
                  <FiCheckCircle className="w-4 h-4 text-emerald-600 shrink-0" />
                  This order is already fully paid. No further payment link is required.
                </div>
              ) : selectedOrder.status !== 'CANCELLED' ? (
                <div className="flex flex-wrap gap-2">
                  {isAdmin && (
                    <button
                      type="button"
                      disabled={paymentActionLoading}
                      onClick={() => handleGeneratePaymentLink(true)}
                      className="inline-flex items-center px-3.5 py-2 text-xs font-semibold rounded-xl bg-brand-600 text-white hover:bg-brand-700 disabled:opacity-60 transition shadow-xs"
                    >
                      <FiLink className="w-3.5 h-3.5 mr-1.5" />
                      {paymentActionLoading ? 'Processing...' : 'Generate & Email Link'}
                    </button>
                  )}

                  {isAdmin && paymentDetails?.activePaymentLink?.shortUrl && (
                    <button
                      type="button"
                      disabled={paymentActionLoading}
                      onClick={handleResendPaymentEmail}
                      className="inline-flex items-center px-3.5 py-2 text-xs font-semibold rounded-xl bg-slate-100 hover:bg-slate-200 dark:bg-slate-800 dark:hover:bg-slate-700 text-slate-800 dark:text-slate-200 disabled:opacity-60 transition"
                    >
                      <FiMail className="w-3.5 h-3.5 mr-1.5" />
                      Resend Email
                    </button>
                  )}

                  {paymentDetails?.activePaymentLink?.razorpayLinkId && (
                    <button
                      type="button"
                      disabled={paymentActionLoading}
                      onClick={handleVerifyPaymentStatus}
                      className="inline-flex items-center px-3.5 py-2 text-xs font-semibold rounded-xl bg-emerald-50 hover:bg-emerald-100 text-emerald-700 border border-emerald-200/80 disabled:opacity-60 transition"
                    >
                      <FiRefreshCw className={`w-3.5 h-3.5 mr-1.5 ${paymentActionLoading ? 'animate-spin' : ''}`} />
                      Verify Payment Status
                    </button>
                  )}
                </div>
              ) : null}
            </div>

            {/* Line Items Table + Tax Breakdown */}
            <div>
              <h4 className="text-xs font-bold text-slate-900 dark:text-white uppercase tracking-wider mb-2">
                Ordered Products
              </h4>
              <div className="border border-slate-200 dark:border-slate-700 rounded-xl overflow-x-auto">
                <table className="w-full text-left text-xs min-w-[460px]">
                  <thead className="bg-slate-50 dark:bg-slate-800 text-slate-500 font-semibold uppercase text-[10px]">
                    <tr>
                      <th className="py-2.5 px-3">Product SKU</th>
                      <th className="py-2.5 px-3">Unit Price</th>
                      <th className="py-2.5 px-3 text-center">Qty</th>
                      <th className="py-2.5 px-3 text-right">Tax %</th>
                      <th className="py-2.5 px-3 text-right">Subtotal</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
                    {selectedOrder.items?.map((it) => (
                      <tr key={it.id}>
                        <td className="py-2.5 px-3">
                          <span className="font-bold text-slate-900 dark:text-white block">{it.productName}</span>
                          <span className="text-[10px] text-slate-400 font-mono">{it.productSku}</span>
                        </td>
                        <td className="py-2.5 px-3 font-mono">{formatINR(it.unitPrice)}</td>
                        <td className="py-2.5 px-3 text-center font-bold">{it.quantity}</td>
                        <td className="py-2.5 px-3 text-right font-mono">{Number(it.taxPercent || 0).toFixed(1)}%</td>
                        <td className="py-2.5 px-3 text-right font-mono font-bold text-slate-900 dark:text-white">
                          {formatINR(it.subtotal)}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>

              <div className="mt-3 flex flex-col items-end text-xs space-y-1">
                <div className="flex justify-between w-full sm:w-56 text-slate-500">
                  <span>Subtotal:</span>
                  <span className="font-mono">{formatINR(selectedOrder.subtotal)}</span>
                </div>
                <div className="flex justify-between w-full sm:w-56 text-slate-500">
                  <span>Tax Amount:</span>
                  <span className="font-mono">{formatINR(selectedOrder.taxAmount)}</span>
                </div>
                <div className="flex justify-between w-full sm:w-56 text-slate-500">
                  <span>Discount:</span>
                  <span className="font-mono">-{formatINR(selectedOrder.discountAmount)}</span>
                </div>
                <div className="flex justify-between w-full sm:w-56 font-bold text-slate-900 dark:text-white text-sm pt-1 border-t border-slate-200 dark:border-slate-700">
                  <span>Total Amount ({activeCurrency}):</span>
                  <span className="font-mono">{formatINR(selectedOrder.totalAmount)}</span>
                </div>
              </div>
            </div>

            {/* Shipping Info */}
            <div className="text-xs text-slate-600 dark:text-slate-400 space-y-1 pt-2 border-t border-slate-100 dark:border-slate-800">
              <p>
                <strong>Customer:</strong> {selectedOrder.customerName}{' '}
                {selectedOrder.customerEmail && `(${selectedOrder.customerEmail})`}
              </p>
              <p>
                <strong>Shipping Address:</strong> {selectedOrder.shippingAddress || 'No address provided'}
              </p>
            </div>
          </div>
        )}
      </Modal>

      {/* View Payment Details (Transactions & Email Logs) Modal */}
      <Modal
        isOpen={paymentHistoryModalOpen}
        onClose={() => setPaymentHistoryModalOpen(false)}
        title={selectedOrder ? `Payment Audit Log: ${selectedOrder.orderNumber}` : 'Payment Audit Log'}
        maxWidth="max-w-3xl"
      >
        {paymentDetails && (
          <div className="space-y-5">
            <div>
              <h4 className="text-xs font-bold uppercase tracking-wider text-slate-900 dark:text-white mb-2">
                Recorded Payment Transactions
              </h4>
              {paymentDetails.transactions?.length === 0 ? (
                <p className="text-xs text-slate-400 p-4 rounded-xl bg-slate-50 dark:bg-slate-800/40">
                  No verified payment transactions recorded yet.
                </p>
              ) : (
                <div className="border border-slate-200 dark:border-slate-700 rounded-xl overflow-x-auto">
                  <table className="w-full text-left text-xs min-w-[520px]">
                    <thead className="bg-slate-50 dark:bg-slate-800 text-slate-500 font-semibold uppercase text-[10px]">
                      <tr>
                        <th className="py-2 px-3">Date</th>
                        <th className="py-2 px-3">Provider / Method</th>
                        <th className="py-2 px-3">Payment ID</th>
                        <th className="py-2 px-3">Status</th>
                        <th className="py-2 px-3 text-right">Amount</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
                      {paymentDetails.transactions.map((tx) => (
                        <tr key={tx.id}>
                          <td className="py-2 px-3 text-[11px] text-slate-500 whitespace-nowrap">
                            {new Date(tx.paidAt).toLocaleString()}
                          </td>
                          <td className="py-2 px-3">
                            <span className="font-bold text-slate-800 dark:text-slate-200">{tx.provider}</span>{' '}
                            <span className="text-slate-400">({tx.method || 'N/A'})</span>
                            {tx.notes && <p className="text-[10px] text-slate-400 mt-0.5">{tx.notes}</p>}
                          </td>
                          <td className="py-2 px-3 font-mono text-[11px]">{tx.razorpayPaymentId || 'MANUAL'}</td>
                          <td className="py-2 px-3"><StatusBadge status={tx.status} /></td>
                          <td className="py-2 px-3 text-right font-mono font-bold">
                            {formatINR(tx.amount)}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>

            <div>
              <h4 className="text-xs font-bold uppercase tracking-wider text-slate-900 dark:text-white mb-2">
                Email Delivery Logs
              </h4>
              {paymentDetails.emailLogs?.length === 0 ? (
                <p className="text-xs text-slate-400 p-4 rounded-xl bg-slate-50 dark:bg-slate-800/40">
                  No payment link emails sent yet.
                </p>
              ) : (
                <div className="border border-slate-200 dark:border-slate-700 rounded-xl overflow-x-auto">
                  <table className="w-full text-left text-xs min-w-[500px]">
                    <thead className="bg-slate-50 dark:bg-slate-800 text-slate-500 font-semibold uppercase text-[10px]">
                      <tr>
                        <th className="py-2 px-3">Attempted At</th>
                        <th className="py-2 px-3">Recipient</th>
                        <th className="py-2 px-3">Subject</th>
                        <th className="py-2 px-3">Status</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
                      {paymentDetails.emailLogs.map((log) => (
                        <tr key={log.id}>
                          <td className="py-2 px-3 text-[11px] text-slate-500 whitespace-nowrap">
                            {new Date(log.attemptedAt).toLocaleString()}
                          </td>
                          <td className="py-2 px-3 font-mono text-[11px]">{log.recipientEmail}</td>
                          <td className="py-2 px-3">
                            <span>{log.subject}</span>
                            {log.errorDetails && (
                              <p className="text-[10px] text-rose-500 mt-0.5">{log.errorDetails}</p>
                            )}
                          </td>
                          <td className="py-2 px-3"><StatusBadge status={log.status} /></td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>
          </div>
        )}
      </Modal>

      {/* Controlled Manual Payment Adjustment Modal */}
      <Modal
        isOpen={adjustmentModalOpen}
        onClose={() => setAdjustmentModalOpen(false)}
        title="Record Audited Payment Adjustment"
        maxWidth="max-w-md"
      >
        <form onSubmit={handleSubmitAdjustment} className="space-y-4">
          <p className="text-[11px] text-slate-500">
            Online Razorpay payments are verified directly via Razorpay&apos;s server API. Use this controlled form only for verified offline payments or refunds. Every adjustment is permanently audited.
          </p>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">
                Adjustment Type *
              </label>
              <select
                value={adjustmentForm.adjustmentType}
                onChange={(e) => setAdjustmentForm({ ...adjustmentForm, adjustmentType: e.target.value })}
                className="w-full text-xs px-3 py-2 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800"
              >
                <option value="PAYMENT">Offline Payment</option>
                <option value="REFUND">Refund</option>
              </select>
            </div>

            <div>
              <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">
                Amount ({sym}) *
              </label>
              <input
                type="number"
                step="0.01"
                min="0.01"
                required
                value={adjustmentForm.amount}
                onChange={(e) => setAdjustmentForm({ ...adjustmentForm, amount: e.target.value })}
                className="w-full text-xs px-3 py-2 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 font-mono"
              />
            </div>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">
                Payment Method *
              </label>
              <select
                value={adjustmentForm.method}
                onChange={(e) => setAdjustmentForm({ ...adjustmentForm, method: e.target.value })}
                className="w-full text-xs px-3 py-2 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800"
              >
                <option value="BANK_TRANSFER">Bank Transfer / NEFT</option>
                <option value="UPI">Direct UPI</option>
                <option value="CASH">Cash</option>
                <option value="CHEQUE">Cheque</option>
              </select>
            </div>

            <div>
              <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">
                Transaction / UTR Ref
              </label>
              <input
                type="text"
                value={adjustmentForm.referenceNumber}
                onChange={(e) => setAdjustmentForm({ ...adjustmentForm, referenceNumber: e.target.value })}
                placeholder="UTR / Cheque #"
                className="w-full text-xs px-3 py-2 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800"
              />
            </div>
          </div>

          <div>
            <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">
              Audit Reason *
            </label>
            <textarea
              rows={2}
              required
              value={adjustmentForm.reason}
              onChange={(e) => setAdjustmentForm({ ...adjustmentForm, reason: e.target.value })}
              placeholder="Explain why this manual adjustment is being recorded..."
              className="w-full text-xs px-3 py-2 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800"
            />
          </div>

          <div className="flex flex-col-reverse sm:flex-row sm:justify-end gap-2 pt-2">
            <button
              type="button"
              onClick={() => setAdjustmentModalOpen(false)}
              className="w-full sm:w-auto px-4 py-2 text-xs font-medium rounded-xl bg-slate-100 text-slate-700"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={paymentActionLoading}
              className="w-full sm:w-auto px-4 py-2 text-xs font-semibold rounded-xl bg-brand-600 text-white hover:bg-brand-700 transition"
            >
              {paymentActionLoading ? 'Recording...' : 'Record Adjustment'}
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
};
