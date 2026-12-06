import React from 'react';

export const StatCard = ({ title, value, change, changeType, icon: Icon, color = 'brand' }) => {
  const colorMap = {
    brand: 'bg-brand-50 text-brand-600 dark:bg-brand-950/50 dark:text-brand-400',
    emerald: 'bg-emerald-50 text-emerald-600 dark:bg-emerald-950/50 dark:text-emerald-400',
    amber: 'bg-amber-50 text-amber-600 dark:bg-amber-950/50 dark:text-amber-400',
    rose: 'bg-rose-50 text-rose-600 dark:bg-rose-950/50 dark:text-rose-400',
    sky: 'bg-sky-50 text-sky-600 dark:bg-sky-950/50 dark:text-sky-400',
    purple: 'bg-purple-50 text-purple-600 dark:bg-purple-950/50 dark:text-purple-400',
  };

  const badgeColor =
    changeType === 'positive'
      ? 'text-emerald-700 bg-emerald-50 dark:bg-emerald-950/50 dark:text-emerald-400'
      : changeType === 'negative'
      ? 'text-rose-700 bg-rose-50 dark:bg-rose-950/50 dark:text-rose-400'
      : 'text-slate-600 bg-slate-100 dark:bg-slate-800 dark:text-slate-400';

  return (
    <div className="h-full min-w-0 flex flex-col justify-between bg-white dark:bg-slate-900 border border-slate-200/80 dark:border-slate-800 rounded-2xl p-4 sm:p-5 shadow-xs hover:shadow-sm transition-all duration-200 overflow-hidden">
      <div className="flex items-start justify-between gap-2 min-w-0">
        <p
          className="text-xs sm:text-sm font-medium text-slate-500 dark:text-slate-400 line-clamp-2 min-w-0 flex-1 leading-snug"
          title={title}
        >
          {title}
        </p>
        {Icon && (
          <div className={`p-2 sm:p-2.5 rounded-xl shrink-0 ${colorMap[color] || colorMap.brand}`}>
            <Icon className="w-4 h-4 sm:w-5 sm:h-5" />
          </div>
        )}
      </div>

      <div className="mt-3 pt-1 flex flex-col gap-1.5 min-w-0">
        <h3
          className="text-lg sm:text-xl xl:text-2xl font-extrabold tracking-tight text-slate-900 dark:text-white truncate tabular-nums"
          title={String(value)}
        >
          {value}
        </h3>
        {change && (
          <div className="flex items-center min-w-0">
            <span
              className={`inline-flex items-center text-[11px] font-semibold px-2 py-0.5 rounded-lg truncate max-w-full ${badgeColor}`}
              title={change}
            >
              {change}
            </span>
          </div>
        )}
      </div>
    </div>
  );
};
