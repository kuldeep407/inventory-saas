import React from 'react';

export const AiThinkingLoader = ({ label = 'Analyzing your inventory...' }) => {
  return (
    <div
      className="flex flex-col items-start"
      role="status"
      aria-live="polite"
      aria-label={label}
    >
      <div className="inline-flex items-center gap-3 rounded-2xl rounded-bl-xs px-4 py-3 bg-slate-100 dark:bg-slate-800/80 border border-slate-200/60 dark:border-slate-700/60 shadow-2xs">
        <div className="flex items-center space-x-1.5" aria-hidden="true">
          <span
            className="w-2 h-2 rounded-full bg-brand-600 dark:bg-brand-400 animate-bounce"
            style={{ animationDelay: '0ms', animationDuration: '900ms' }}
          />
          <span
            className="w-2 h-2 rounded-full bg-brand-600 dark:bg-brand-400 animate-bounce"
            style={{ animationDelay: '180ms', animationDuration: '900ms' }}
          />
          <span
            className="w-2 h-2 rounded-full bg-brand-600 dark:bg-brand-400 animate-bounce"
            style={{ animationDelay: '360ms', animationDuration: '900ms' }}
          />
        </div>
        <span className="text-xs font-medium text-slate-600 dark:text-slate-300">
          {label}
        </span>
      </div>
    </div>
  );
};
