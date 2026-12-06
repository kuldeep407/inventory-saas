import React from 'react';

export const LoadingSpinner = ({ size = 'md', message }) => {
  const sizeMap = {
    sm: 'w-4 h-4 border-2',
    md: 'w-8 h-8 border-3',
    lg: 'w-12 h-12 border-4',
  };

  return (
    <div className="flex flex-col items-center justify-center p-8">
      <div className={`${sizeMap[size]} border-brand-500 border-t-transparent rounded-full animate-spin`}></div>
      {message && <p className="mt-3 text-sm font-medium text-slate-500 dark:text-slate-400">{message}</p>}
    </div>
  );
};

