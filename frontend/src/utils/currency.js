const inrFormatter = new Intl.NumberFormat('en-IN', {
  style: 'currency',
  currency: 'INR',
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
});

/**
 * Formats a numeric or string monetary amount into standardized Indian Rupees (₹).
 * Example: 100000 -> "₹1,00,000.00"
 */
export const formatINR = (amount) => {
  const numeric = Number(amount ?? 0);
  if (!Number.isFinite(numeric)) {
    return inrFormatter.format(0);
  }
  return inrFormatter.format(numeric);
};

/**
 * Compact axis formatter for Recharts Y-axis ticks in INR.
 */
export const formatINRCompact = (amount) => {
  const numeric = Number(amount ?? 0);
  if (!Number.isFinite(numeric)) {
    return '₹0';
  }
  if (Math.abs(numeric) >= 10000000) {
    return `₹${(numeric / 10000000).toFixed(1)}Cr`;
  }
  if (Math.abs(numeric) >= 100000) {
    return `₹${(numeric / 100000).toFixed(1)}L`;
  }
  if (Math.abs(numeric) >= 1000) {
    return `₹${(numeric / 1000).toFixed(0)}k`;
  }
  return `₹${numeric.toFixed(0)}`;
};
