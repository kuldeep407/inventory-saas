import React, { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { ordersApi } from '../../services/api';
import { formatINR } from '../../utils/currency';
import { LoadingSpinner } from '../../components/common/LoadingSpinner';
import { FiCheckCircle, FiAlertCircle, FiArrowLeft, FiCreditCard } from 'react-icons/fi';

export const PaymentCallbackPage = () => {
  const [searchParams] = useSearchParams();
  const [status, setStatus] = useState('verifying'); // 'verifying' | 'success' | 'error'
  const [summary, setSummary] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    const orderId = searchParams.get('orderId');
    const linkId = searchParams.get('razorpay_payment_link_id');
    const paymentId = searchParams.get('razorpay_payment_id');

    if (!orderId || !linkId) {
      setStatus('error');
      setError('Missing payment reference details from Razorpay return URL.');
      return;
    }

    ordersApi.verifyPublicPaymentLink({
      orderId,
      razorpayPaymentLinkId: linkId,
      razorpayPaymentId: paymentId || undefined,
    })
      .then((res) => {
        setSummary(res?.data || null);
        setStatus('success');
      })
      .catch((err) => {
        setError(err.message || 'Could not verify payment status with Razorpay.');
        setStatus('error');
      });
  }, [searchParams]);

  return (
    <div className="min-h-screen bg-white dark:bg-slate-950 flex items-center justify-center p-4">
      <div className="w-full max-w-md bg-white dark:bg-slate-900 rounded-2xl border border-slate-200/80 dark:border-slate-800 shadow-lg p-6 sm:p-8 text-center space-y-5">
        {status === 'verifying' && (
          <>
            <LoadingSpinner message="Verifying payment securely with Razorpay API..." />
            <p className="text-xs text-slate-500">
              Please wait while we confirm your INR transaction directly with Razorpay.
            </p>
          </>
        )}

        {status === 'success' && (
          <>
            <div className="w-12 h-12 rounded-2xl bg-emerald-50 text-emerald-600 flex items-center justify-center mx-auto">
              <FiCheckCircle className="w-6 h-6" />
            </div>
            <div>
              <h2 className="text-lg font-bold text-slate-900 dark:text-white">
                Payment Verification Complete
              </h2>
              <p className="text-xs text-slate-500 mt-1">
                Order <span className="font-mono font-bold text-slate-800 dark:text-slate-200">{summary?.orderNumber}</span>
              </p>
            </div>

            <div className="p-4 rounded-xl bg-slate-50 dark:bg-slate-800/60 text-left space-y-2 text-xs">
              <div className="flex justify-between">
                <span className="text-slate-500">Payment Status</span>
                <span className="font-bold text-emerald-600">{summary?.paymentStatus}</span>
              </div>
              <div className="flex justify-between">
                <span className="text-slate-500">Amount Paid</span>
                <span className="font-mono font-bold text-slate-900 dark:text-white">
                  {formatINR(summary?.amountPaid)}
                </span>
              </div>
              <div className="flex justify-between">
                <span className="text-slate-500">Remaining Balance</span>
                <span className="font-mono font-semibold text-slate-700 dark:text-slate-300">
                  {formatINR(summary?.remainingAmount)}
                </span>
              </div>
            </div>

            <Link
              to="/orders"
              className="inline-flex items-center justify-center w-full px-4 py-2.5 text-xs font-semibold rounded-xl bg-brand-600 text-white hover:bg-brand-700 transition"
            >
              <FiArrowLeft className="w-4 h-4 mr-1.5" />
              Back to Sales Orders
            </Link>
          </>
        )}

        {status === 'error' && (
          <>
            <div className="w-12 h-12 rounded-2xl bg-rose-50 text-rose-600 flex items-center justify-center mx-auto">
              <FiAlertCircle className="w-6 h-6" />
            </div>
            <div>
              <h2 className="text-lg font-bold text-slate-900 dark:text-white">
                Payment Verification Issue
              </h2>
              <p className="text-xs text-rose-600 mt-1">{error}</p>
            </div>
            <Link
              to="/orders"
              className="inline-flex items-center justify-center w-full px-4 py-2.5 text-xs font-semibold rounded-xl bg-slate-900 text-white hover:bg-slate-800 transition"
            >
              <FiCreditCard className="w-4 h-4 mr-1.5" />
              Go to Orders
            </Link>
          </>
        )}
      </div>
    </div>
  );
};
