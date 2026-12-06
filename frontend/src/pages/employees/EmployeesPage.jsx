import React, { useState, useEffect } from 'react';
import { employeesApi } from '../../services/api';
import { useAuth } from '../../context/AuthContext';
import { useToast } from '../../context/ToastContext';
import { Modal } from '../../components/common/Modal';
import { ConfirmDialog } from '../../components/common/ConfirmDialog';
import { LoadingSpinner } from '../../components/common/LoadingSpinner';
import { EmptyState } from '../../components/common/EmptyState';
import { StatusBadge } from '../../components/common/StatusBadge';
import { FiUserPlus, FiShield, FiTrash2, FiLock } from 'react-icons/fi';

export const EmployeesPage = () => {
  const { user } = useAuth();
  const toast = useToast();
  const isAdmin = user?.currentRole === 'ADMIN';

  const [employees, setEmployees] = useState([]);
  const [loading, setLoading] = useState(true);

  const [modalOpen, setModalOpen] = useState(false);
  const [modalLoading, setModalLoading] = useState(false);
  const [modalError, setModalError] = useState('');
  const [confirmRemove, setConfirmRemove] = useState(null);
  const [updatingId, setUpdatingId] = useState(null);

  const [form, setForm] = useState({
    firstName: '',
    lastName: '',
    email: '',
    phone: '',
    role: 'EMPLOYEE',
  });

  const fetchEmployees = () => {
    setLoading(true);
    employeesApi.getEmployees()
      .then((res) => {
        if (res?.data) {
          setEmployees(res.data);
        }
      })
      .catch((err) => {
        toast.error(err.message || 'Failed to load team members');
      })
      .finally(() => setLoading(false));
  };

  useEffect(() => {
    fetchEmployees();
  }, []);

  const handleOpenInvite = () => {
    if (!isAdmin) return;
    setForm({ firstName: '', lastName: '', email: '', phone: '', role: 'EMPLOYEE' });
    setModalError('');
    setModalOpen(true);
  };

  const handleInviteSubmit = async (e) => {
    e.preventDefault();
    if (!isAdmin) return;
    setModalLoading(true);
    setModalError('');
    try {
      await employeesApi.addEmployee(form);
      setModalOpen(false);
      toast.success('Team member added successfully');
      fetchEmployees();
    } catch (err) {
      setModalError(err.message || 'Failed to add team member');
    } finally {
      setModalLoading(false);
    }
  };

  const handleRoleChange = async (membershipId, newRole) => {
    if (!isAdmin) return;
    setUpdatingId(membershipId);
    try {
      await employeesApi.updateRole(membershipId, newRole);
      toast.success(`Role updated to ${newRole.replace(/_/g, ' ')}`);
      fetchEmployees();
    } catch (err) {
      toast.error(err.message || 'Failed to update role');
      fetchEmployees();
    } finally {
      setUpdatingId(null);
    }
  };

  const handleRemove = async () => {
    if (!confirmRemove || !isAdmin) return;
    setModalLoading(true);
    try {
      await employeesApi.removeEmployee(confirmRemove.membershipId);
      toast.success(`${confirmRemove.fullName} removed from organization`);
      setConfirmRemove(null);
      fetchEmployees();
    } catch (err) {
      toast.error(err.message || 'Failed to remove member');
    } finally {
      setModalLoading(false);
    }
  };

  return (
    <div className="space-y-5 sm:space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 bg-white dark:bg-slate-900 p-4 sm:p-5 rounded-2xl border border-slate-200/80 dark:border-slate-800 shadow-xs">
        <div>
          <h2 className="text-lg sm:text-xl font-bold text-slate-900 dark:text-white tracking-tight">
            Team & Role-Based Access Control (RBAC)
          </h2>
          <p className="text-xs text-slate-500 dark:text-slate-400 mt-0.5">
            Manage company operators, assign access privileges, and provision warehouse staff
          </p>
        </div>

        {isAdmin && (
          <button
            onClick={handleOpenInvite}
            className="inline-flex items-center justify-center px-3.5 py-2 text-xs font-semibold rounded-xl text-white bg-brand-600 hover:bg-brand-700 transition shadow-xs self-start sm:self-auto"
          >
            <FiUserPlus className="w-3.5 h-3.5 mr-1.5" />
            Add Team Member
          </button>
        )}
      </div>

      {!isAdmin && (
        <div className="flex items-start gap-2.5 p-3.5 rounded-2xl bg-amber-50/80 dark:bg-amber-950/30 border border-amber-200/80 dark:border-amber-800/60 text-xs text-amber-900 dark:text-amber-200">
          <FiLock className="w-4 h-4 mt-0.5 shrink-0 text-amber-600 dark:text-amber-400" />
          <div>
            <span className="font-bold">Read-Only Access:</span> Only an authorized{' '}
            <span className="font-mono font-semibold">ADMIN</span> can invite members, modify role assignments, or remove access.
          </div>
        </div>
      )}

      <div className="bg-white dark:bg-slate-900 rounded-2xl border border-slate-200/80 dark:border-slate-800 shadow-xs overflow-hidden">
        {loading ? (
          <LoadingSpinner message="Loading team members..." />
        ) : employees.length === 0 ? (
          <EmptyState
            title="No Staff Members Found"
            description="Invite teammates to collaborate on order fulfillment and warehouse tasks."
            actionLabel={isAdmin ? 'Add Member' : undefined}
            onAction={isAdmin ? handleOpenInvite : undefined}
          />
        ) : (
          <div className="overflow-x-auto w-full">
            <table className="w-full text-left text-xs min-w-[650px]">
              <thead className="bg-slate-50 dark:bg-slate-800/50 text-slate-500 font-semibold uppercase tracking-wider text-[10px]">
                <tr>
                  <th className="py-3 px-4">Member Name</th>
                  <th className="py-3 px-4">Email</th>
                  <th className="py-3 px-4">Assigned Role</th>
                  <th className="py-3 px-4">Status</th>
                  {isAdmin && <th className="py-3 px-4 text-right">Actions</th>}
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
                {employees.map((e) => {
                  const isSelf = e.userId === user?.id;
                  return (
                    <tr key={e.membershipId} className="hover:bg-slate-50 dark:hover:bg-slate-800/40 transition">
                      <td className="py-3.5 px-4 font-bold text-slate-900 dark:text-white">
                        <div className="flex items-center">
                          <div className="w-7 h-7 rounded-lg bg-brand-50 text-brand-700 dark:bg-brand-950 dark:text-brand-300 font-bold flex items-center justify-center mr-2.5 text-xs shrink-0">
                            {e.firstName?.[0] || 'U'}
                          </div>
                          <span className="truncate">{e.fullName}</span>
                          {isSelf && (
                            <span className="ml-2 text-[10px] font-semibold px-1.5 py-0.5 rounded bg-slate-100 dark:bg-slate-800 text-slate-500">
                              You
                            </span>
                          )}
                        </div>
                      </td>
                      <td className="py-3.5 px-4 text-slate-600 dark:text-slate-300 font-mono text-[11px]">{e.email}</td>
                      <td className="py-3.5 px-4">
                        {isAdmin && !isSelf ? (
                          <select
                            value={e.role}
                            disabled={updatingId === e.membershipId}
                            onChange={(evt) => handleRoleChange(e.membershipId, evt.target.value)}
                            className="text-xs font-semibold px-2.5 py-1.5 rounded-lg border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-brand-700 dark:text-brand-300 disabled:opacity-50"
                          >
                            <option value="ADMIN">Admin</option>
                            <option value="EMPLOYEE">Employee</option>
                          </select>
                        ) : (
                          <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg text-[11px] font-semibold bg-brand-50 text-brand-700 dark:bg-brand-950/60 dark:text-brand-300 border border-brand-200/60 dark:border-brand-800/60">
                            <FiShield className="w-3 h-3" />
                            {e.role?.replace(/_/g, ' ')}
                          </span>
                        )}
                      </td>
                      <td className="py-3.5 px-4">
                        <StatusBadge status={e.active !== false ? 'ACTIVE' : 'INACTIVE'} />
                      </td>
                      {isAdmin && (
                        <td className="py-3.5 px-4 text-right">
                          {!isSelf ? (
                            <button
                              onClick={() => setConfirmRemove(e)}
                              className="p-1.5 rounded-lg text-slate-400 hover:text-rose-600 hover:bg-rose-50 dark:hover:bg-rose-950/40 transition"
                              title="Remove Access"
                            >
                              <FiTrash2 className="w-4 h-4" />
                            </button>
                          ) : (
                            <span className="text-[11px] text-slate-400 italic">Protected</span>
                          )}
                        </td>
                      )}
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </div>

      <Modal
        isOpen={modalOpen}
        onClose={() => setModalOpen(false)}
        title="Add Team Member to Organization"
      >
        {modalError && (
          <div className="mb-4 p-3 rounded-xl bg-rose-50 text-xs text-rose-600 dark:bg-rose-950/40 dark:text-rose-300">
            {modalError}
          </div>
        )}
        <form onSubmit={handleInviteSubmit} className="space-y-4">
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">
                First Name *
              </label>
              <input
                type="text"
                required
                value={form.firstName}
                onChange={(e) => setForm({ ...form, firstName: e.target.value })}
                placeholder="David"
                className="w-full text-xs px-3 py-2 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-900 dark:text-white"
              />
            </div>

            <div>
              <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">
                Last Name *
              </label>
              <input
                type="text"
                required
                value={form.lastName}
                onChange={(e) => setForm({ ...form, lastName: e.target.value })}
                placeholder="Miller"
                className="w-full text-xs px-3 py-2 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-900 dark:text-white"
              />
            </div>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">
                Email Address *
              </label>
              <input
                type="email"
                required
                value={form.email}
                onChange={(e) => setForm({ ...form, email: e.target.value })}
                placeholder="david.miller@company.com"
                className="w-full text-xs px-3 py-2 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-900 dark:text-white"
              />
            </div>

            <div>
              <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">
                Phone (Optional)
              </label>
              <input
                type="text"
                value={form.phone}
                onChange={(e) => setForm({ ...form, phone: e.target.value })}
                placeholder="+91 9876543210"
                className="w-full text-xs px-3 py-2 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-900 dark:text-white"
              />
            </div>
          </div>

          <div>
            <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">
              Assign Role *
            </label>
            <select
              value={form.role}
              onChange={(e) => setForm({ ...form, role: e.target.value })}
              className="w-full text-xs px-3 py-2 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-900 dark:text-white"
            >
              <option value="ADMIN">Admin (Full workspace access)</option>
              <option value="EMPLOYEE">Employee (Operational access)</option>
            </select>
          </div>

          <div className="flex flex-col-reverse sm:flex-row sm:justify-end gap-2 pt-2">
            <button
              type="button"
              onClick={() => setModalOpen(false)}
              className="w-full sm:w-auto px-4 py-2 text-xs font-medium rounded-xl bg-slate-100 dark:bg-slate-800 text-slate-700 dark:text-slate-300"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={modalLoading}
              className="w-full sm:w-auto px-4 py-2 text-xs font-medium rounded-xl bg-brand-600 text-white hover:bg-brand-700 transition"
            >
              {modalLoading ? 'Adding...' : 'Add Team Member'}
            </button>
          </div>
        </form>
      </Modal>

      <ConfirmDialog
        isOpen={!!confirmRemove}
        onClose={() => setConfirmRemove(null)}
        onConfirm={handleRemove}
        isLoading={modalLoading}
        title="Remove Team Member"
        confirmLabel="Remove Access"
        message={
          confirmRemove
            ? `Are you sure you want to remove ${confirmRemove.fullName} (${confirmRemove.email}) from your organization? Their active sessions will be invalidated.`
            : ''
        }
      />
    </div>
  );
};
