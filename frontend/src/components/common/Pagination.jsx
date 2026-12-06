import React from 'react';
import { FiChevronLeft, FiChevronRight } from 'react-icons/fi';

export const Pagination = ({ currentPage, totalPages, totalElements, onPageChange, pageSize = 20 }) => {
  if (totalPages <= 1) return null;

  const startIdx = currentPage * pageSize + 1;
  const endIdx = Math.min((currentPage + 1) * pageSize, totalElements);

  return (
    <div className="flex flex-col sm:flex-row items-center justify-between gap-3 py-3 sm:py-4 px-4 sm:px-6 border-t border-slate-100 dark:border-slate-800 bg-white dark:bg-slate-900 rounded-b-2xl">
      <div className="text-xs text-slate-500 dark:text-slate-400 text-center sm:text-left">
        Showing <span className="font-semibold text-slate-800 dark:text-slate-200">{startIdx}</span> to{' '}
        <span className="font-semibold text-slate-800 dark:text-slate-200">{endIdx}</span> of{' '}
        <span className="font-semibold text-slate-800 dark:text-slate-200">{totalElements}</span> results
      </div>

      <div className="flex items-center space-x-1.5 sm:space-x-2">
        <button
          onClick={() => onPageChange(currentPage - 1)}
          disabled={currentPage === 0}
          className="inline-flex items-center px-2.5 sm:px-3 py-1.5 text-xs font-medium rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-700 dark:text-slate-200 hover:bg-slate-50 dark:hover:bg-slate-700 disabled:opacity-40 disabled:cursor-not-allowed transition"
        >
          <FiChevronLeft className="w-3.5 h-3.5 mr-1" />
          Previous
        </button>

        <span className="text-xs text-slate-600 dark:text-slate-400 px-1.5 sm:px-2 font-medium whitespace-nowrap">
          {currentPage + 1} / {totalPages}
        </span>

        <button
          onClick={() => onPageChange(currentPage + 1)}
          disabled={currentPage >= totalPages - 1}
          className="inline-flex items-center px-2.5 sm:px-3 py-1.5 text-xs font-medium rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-700 dark:text-slate-200 hover:bg-slate-50 dark:hover:bg-slate-700 disabled:opacity-40 disabled:cursor-not-allowed transition"
        >
          Next
          <FiChevronRight className="w-3.5 h-3.5 ml-1" />
        </button>
      </div>
    </div>
  );
};

