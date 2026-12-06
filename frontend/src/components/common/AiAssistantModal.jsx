import React, { useState, useEffect } from 'react';
import { aiApi } from '../../services/api';
import { AiThinkingLoader } from './AiThinkingLoader';
import { FiCpu, FiSend, FiX, FiAlertTriangle, FiArrowRight } from 'react-icons/fi';

export const AiAssistantModal = ({ isOpen, onClose }) => {
  const [prompt, setPrompt] = useState('');
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    if (!isOpen) return;
    const handleKeyDown = (e) => {
      if (e.key === 'Escape') onClose();
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [isOpen, onClose]);
  const [messages, setMessages] = useState([
    {
      role: 'assistant',
      content: 'Hello! I am your **Grounded Inventory AI Assistant**. I analyze your current tenant stock, movement history, and order fulfillment in real-time. How can I help you?',
      suggestions: [
        'Which items need urgent restocking?',
        'Summarize today\'s fulfillment health',
        'What are our top revenue generators?',
      ],
    },
  ]);

  if (!isOpen) return null;

  const handleSend = async (queryText) => {
    const textToSend = queryText || prompt;
    if (!textToSend.trim() || loading) return;

    const userMessage = { role: 'user', content: textToSend };
    setMessages((prev) => [...prev, userMessage]);
    setPrompt('');
    setLoading(true);

    try {
      const res = await aiApi.query(textToSend);
      const data = res?.data;

      const aiMessage = {
        role: 'assistant',
        content: data?.answer || 'I could not retrieve insights at this moment.',
        recommendations: data?.recommendations || [],
        suggestions: data?.suggestions || [],
      };
      setMessages((prev) => [...prev, aiMessage]);
    } catch (err) {
      setMessages((prev) => [
        ...prev,
        {
          role: 'assistant',
          content: 'Sorry, I encountered an issue querying the inventory database. Please try again.',
        },
      ]);
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 overflow-hidden">
      <div className="fixed inset-0 bg-slate-900/60 backdrop-blur-xs transition-opacity" onClick={onClose} />

      <div className="fixed inset-y-0 right-0 max-w-full flex">
        <div className="w-screen max-w-full sm:max-w-md lg:max-w-lg bg-white dark:bg-slate-900 shadow-2xl flex flex-col border-l border-slate-200/80 dark:border-slate-800">
          {/* Header */}
          <div className="px-4 sm:px-5 py-4 border-b border-slate-200/80 dark:border-slate-800 flex items-center justify-between bg-white dark:bg-slate-900">
            <div className="flex items-center space-x-2.5">
              <div className="w-8 h-8 rounded-xl bg-gradient-to-tr from-brand-600 to-indigo-500 text-white flex items-center justify-center shadow-xs">
                <FiCpu className="w-4 h-4" />
              </div>
              <div>
                <h3 className="text-sm font-bold text-slate-900 dark:text-white flex items-center">
                  Grounded AI Copilot
                  <span className="ml-2 text-[10px] uppercase font-bold tracking-wider px-1.5 py-0.5 rounded bg-brand-50 text-brand-700 dark:bg-brand-950 dark:text-brand-300">
                    Live Data
                  </span>
                </h3>
                <p className="text-[11px] text-slate-400 dark:text-slate-500">
                  Real-time stock analytics, replenishment & insights
                </p>
              </div>
            </div>
            <button
              onClick={onClose}
              className="p-1.5 rounded-xl text-slate-400 hover:text-slate-600 dark:hover:text-slate-200 hover:bg-slate-100 dark:hover:bg-slate-800 transition"
              aria-label="Close assistant"
            >
              <FiX className="w-5 h-5" />
            </button>
          </div>

          {/* Chat Messages */}
          <div className="flex-1 overflow-y-auto p-5 space-y-4">
            {messages.map((m, idx) => (
              <div
                key={idx}
                className={`flex flex-col ${m.role === 'user' ? 'items-end' : 'items-start'}`}
              >
                <div
                  className={`max-w-[90%] rounded-2xl px-4 py-3 text-xs leading-relaxed ${
                    m.role === 'user'
                      ? 'bg-brand-600 text-white rounded-br-xs'
                      : 'bg-slate-100 dark:bg-slate-800/80 text-slate-800 dark:text-slate-200 rounded-bl-xs border border-slate-200/50 dark:border-slate-700/50'
                  }`}
                >
                  <div className="whitespace-pre-line">{m.content}</div>

                  {/* Reorder Recommendations Card */}
                  {m.recommendations && m.recommendations.length > 0 && (
                    <div className="mt-3 pt-3 border-t border-slate-200 dark:border-slate-700 space-y-2">
                      <p className="font-bold text-[11px] uppercase tracking-wider text-rose-600 dark:text-rose-400 flex items-center">
                        <FiAlertTriangle className="w-3.5 h-3.5 mr-1" />
                        Urgent Replenishment Needed
                      </p>
                      {m.recommendations.map((rec, rIdx) => (
                        <div
                          key={rIdx}
                          className="p-2.5 rounded-xl bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-700 text-slate-800 dark:text-slate-200"
                        >
                          <div className="flex justify-between items-baseline">
                            <span className="font-bold">{rec.productName}</span>
                            <span className="text-[10px] text-slate-400 font-mono">{rec.productSku}</span>
                          </div>
                          <div className="mt-1 flex items-center justify-between text-[11px] text-slate-500 dark:text-slate-400">
                            <span>Current: <strong className="text-rose-600">{rec.currentStock}</strong></span>
                            <span>Min Buffer: {rec.minStockLevel}</span>
                            <span className="text-brand-600 dark:text-brand-400 font-semibold">
                              PO: +{rec.suggestedReorderQuantity} units
                            </span>
                          </div>
                        </div>
                      ))}
                    </div>
                  )}
                </div>

                  {/* Suggestions Chips */}
                  {m.suggestions && m.suggestions.length > 0 && (
                    <div className="mt-2 flex flex-wrap gap-1.5 max-w-[90%]">
                      {m.suggestions.map((s, sIdx) => (
                        <button
                          key={sIdx}
                          type="button"
                          disabled={loading}
                          onClick={() => handleSend(s)}
                          className="text-[11px] px-2.5 py-1 rounded-full bg-slate-50 dark:bg-slate-800 text-brand-600 dark:text-brand-400 hover:bg-brand-50 dark:hover:bg-brand-950/40 border border-slate-200 dark:border-slate-700 disabled:opacity-50 disabled:cursor-not-allowed transition flex items-center"
                        >
                          <span>{s}</span>
                          <FiArrowRight className="w-3 h-3 ml-1" />
                        </button>
                      ))}
                    </div>
                  )}
              </div>
            ))}

            {loading && <AiThinkingLoader label="Analyzing your inventory..." />}
          </div>

          {/* Input Box */}
          <div className="p-4 border-t border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900">
            <form
              onSubmit={(e) => {
                e.preventDefault();
                handleSend();
              }}
              className="flex items-center space-x-2"
            >
              <input
                type="text"
                disabled={loading}
                value={prompt}
                onChange={(e) => setPrompt(e.target.value)}
                placeholder={loading ? 'Analyzing your inventory...' : 'Ask about inventory, restock, sales...'}
                className="flex-1 text-xs px-3.5 py-2.5 rounded-xl border border-slate-200 dark:border-slate-700 bg-slate-50 dark:bg-slate-800 text-slate-900 dark:text-white placeholder-slate-400 focus:outline-hidden focus:ring-2 focus:ring-brand-500 disabled:opacity-60"
              />
              <button
                type="submit"
                disabled={!prompt.trim() || loading}
                className="p-2.5 rounded-xl bg-brand-600 text-white hover:bg-brand-700 disabled:opacity-40 transition shadow-xs"
              >
                <FiSend className="w-4 h-4" />
              </button>
            </form>
          </div>
        </div>
      </div>
    </div>
  );
};

