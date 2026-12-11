import React, { useEffect, useState, useMemo, useRef } from 'react';
import {
  GraduationCap,
  UserCheck,
  UserPlus,
  Search,
  Pencil,
  Archive,
  RotateCcw,
  Trash2,
  ShieldCheck,
  Info,
} from 'lucide-react';
import { useAuth } from '../../auth/useAuth';
import { useToast } from '../../components/useToast';
import { PageHeader } from '../../components/PageHeader';
import { StatCard } from '../../components/StatCard';
import { Modal } from '../../components/Modal';
import { StatusBadge } from '../../components/StatusBadge';
import { StatusFilterTabs } from '../../components/StatusFilterTabs';
import { RecordLifecycleModals } from '../../components/RecordLifecycleModals';
import tableStyles from '../../styles/DataTable.module.css';

const emptyFacultyForm = () => ({
  employeeNumber: '',
  firstName: '',
  lastName: '',
  department: '',
  designation: '',
  username: '',
  password: '',
  email: '',
  labAccess: false,
});

export default function FacultyManagement({ apiClient: propClient }) {
  const { apiClient: authClient } = useAuth();
  const apiClient = propClient || authClient;
  const { showToast } = useToast();

  const [faculty, setFaculty] = useState([]);
  const [isLoading, setIsLoading] = useState(true);
  const [filter, setFilter] = useState('');
  const [statusFilter, setStatusFilter] = useState('ACTIVE');
  const [formOpen, setFormOpen] = useState(false);
  const [editingFaculty, setEditingFaculty] = useState(null);
  const [isSaving, setIsSaving] = useState(false);
  const [formError, setFormError] = useState('');
  const [form, setForm] = useState(emptyFacultyForm);
  const [refreshKey, setRefreshKey] = useState(0);
  const formErrorRef = useRef(null);

  useEffect(() => {
    if (formError && formErrorRef.current) {
      formErrorRef.current.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
    }
  }, [formError]);

  const [archiveTarget, setArchiveTarget] = useState(null);
  const [restoreTarget, setRestoreTarget] = useState(null);
  const [deleteTarget, setDeleteTarget] = useState(null);
  const [deleteCheck, setDeleteCheck] = useState(null);
  const [deleteCheckLoading, setDeleteCheckLoading] = useState(false);
  const [lifecycleBusy, setLifecycleBusy] = useState(false);

  useEffect(() => {
    let isCurrent = true;
    setIsLoading(true);

    apiClient.get('/admin/faculty')
      .then((res) => {
        if (isCurrent) {
          setFaculty(res.data || []);
        }
      })
      .catch((err) => {
        if (isCurrent) {
          const msg = err.response?.data?.message || 'Could not load faculty records.';
          showToast(msg, 'error');
        }
      })
      .finally(() => {
        if (isCurrent) setIsLoading(false);
      });

    return () => {
      isCurrent = false;
    };
  }, [apiClient, refreshKey]);

  const activeCount = useMemo(() => faculty.filter((f) => f.active).length, [faculty]);
  const archivedCount = useMemo(() => faculty.filter((f) => !f.active).length, [faculty]);
  const labAccessCount = useMemo(
    () => faculty.filter((f) => f.active && f.labAccess).length,
    [faculty]
  );

  const filteredFaculty = useMemo(() => {
    const q = filter.trim().toLowerCase();
    return faculty.filter((f) => {
      if (statusFilter === 'ACTIVE' && !f.active) return false;
      if (statusFilter === 'ARCHIVED' && f.active) return false;
      if (!q) return true;
      return [
        f.employeeNumber,
        f.firstName,
        f.lastName,
        f.department,
        f.designation,
        f.accountUsername,
      ].some((val) => val?.toLowerCase().includes(q));
    });
  }, [faculty, filter, statusFilter]);

  const openCreate = () => {
    setEditingFaculty(null);
    setForm(emptyFacultyForm());
    setFormError('');
    setFormOpen(true);
  };

  const openEdit = (member) => {
    setEditingFaculty(member);
    setForm({
      employeeNumber: member.employeeNumber || '',
      firstName: member.firstName || '',
      lastName: member.lastName || '',
      department: member.department || '',
      designation: member.designation || '',
      username: member.accountUsername || '',
      password: '',
      email: member.accountEmail || '',
      labAccess: Boolean(member.labAccess),
    });
    setFormError('');
    setFormOpen(true);
  };

  const closeForm = () => {
    setFormOpen(false);
    setEditingFaculty(null);
    setFormError('');
  };

  const hasLinkedAccount = Boolean(editingFaculty?.accountUsername);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setFormError('');

    const trimmedEmployee = form.employeeNumber.trim();
    const trimmedFirst = form.firstName.trim();
    const trimmedLast = form.lastName.trim();
    const trimmedDept = form.department.trim();
    const trimmedDesignation = form.designation.trim();

    if (!trimmedEmployee || !trimmedFirst || !trimmedLast || !trimmedDept || !trimmedDesignation) {
      setFormError('Employee ID, First Name, Last Name, Department, and Designation are required.');
      return;
    }

    const trimmedUsername = form.username.trim();
    const trimmedEmail = form.email.trim();
    const trimmedPassword = form.password.trim();

    if (editingFaculty && hasLinkedAccount) {
      if (!trimmedUsername || !trimmedEmail) {
        setFormError('Username and email address are required for an existing faculty login.');
        return;
      }
      if (form.password && !trimmedPassword) {
        setFormError('Password cannot be whitespace only. Leave it blank to keep the current password.');
        return;
      }
      if (trimmedPassword && (trimmedPassword.length < 12 || trimmedPassword.length > 72)) {
        setFormError('Faculty login passwords must be between 12 and 72 characters.');
        return;
      }
    } else {
      const accountDetails = [trimmedUsername, trimmedPassword, trimmedEmail];
      if (accountDetails.some(Boolean) && accountDetails.some((val) => !val)) {
        setFormError('Please enter username, password, and email to create a faculty login account.');
        return;
      }
      if (editingFaculty && form.labAccess && !accountDetails.some(Boolean)) {
        setFormError('Please enter username, password, and email to create a faculty login account before granting LAB_ACCESS.');
        return;
      }
      if (form.password && !trimmedPassword) {
        setFormError('Password cannot be whitespace only.');
        return;
      }
      if (trimmedPassword && (trimmedPassword.length < 12 || trimmedPassword.length > 72)) {
        setFormError('Faculty login passwords must be between 12 and 72 characters.');
        return;
      }
    }

    try {
      setIsSaving(true);
      const common = {
        employeeNumber: trimmedEmployee,
        firstName: trimmedFirst,
        lastName: trimmedLast,
        department: trimmedDept,
        designation: trimmedDesignation,
      };

      const loginPayload = {
        username: trimmedUsername || null,
        password: trimmedPassword || null,
        email: trimmedEmail || null,
        labAccess: form.labAccess,
      };

      if (editingFaculty) {
        const res = await apiClient.put(`/admin/faculty/${editingFaculty.id}`, {
          ...common,
          ...loginPayload,
        });
        if (res?.data?.id) {
          setFaculty((prev) => prev.map((f) => (f.id === res.data.id ? res.data : f)));
        }
        showToast('Faculty record updated.', 'success');
      } else {
        const res = await apiClient.post('/admin/faculty', {
          ...common,
          ...loginPayload,
        });
        if (res?.data?.id) {
          setFaculty((prev) => [...prev, res.data]);
        }
        showToast('Faculty record created.', 'success');
      }
      closeForm();
      setRefreshKey((k) => k + 1);
    } catch (err) {
      const msg = err.response?.data?.message || 'Could not save faculty record.';
      setFormError(msg);
      showToast(msg, 'error');
    } finally {
      setIsSaving(false);
    }
  };

  const handleConfirmArchive = async (member) => {
    setLifecycleBusy(true);
    try {
      const res = await apiClient.put(`/admin/faculty/${member.id}/status`, {
        active: false,
        enableLogin: false,
      });
      if (res?.data?.id) {
        setFaculty((prev) => prev.map((f) => (f.id === res.data.id ? res.data : f)));
      }
      showToast(`Faculty ${member.firstName} ${member.lastName} archived and portal login disabled.`, 'success');
      setArchiveTarget(null);
      setRefreshKey((k) => k + 1);
    } catch (err) {
      const msg = err.response?.data?.message || 'Could not archive faculty record.';
      showToast(msg, 'error');
    } finally {
      setLifecycleBusy(false);
    }
  };

  const handleConfirmRestore = async (member, enableLogin) => {
    setLifecycleBusy(true);
    try {
      const res = await apiClient.put(`/admin/faculty/${member.id}/status`, {
        active: true,
        enableLogin,
      });
      if (res?.data?.id) {
        setFaculty((prev) => prev.map((f) => (f.id === res.data.id ? res.data : f)));
      }
      showToast(
        `Faculty ${member.firstName} ${member.lastName} restored${enableLogin && member.accountUsername ? ' with portal login enabled' : ''}.`,
        'success'
      );
      setRestoreTarget(null);
      setRefreshKey((k) => k + 1);
    } catch (err) {
      const msg = err.response?.data?.message || 'Could not restore faculty record.';
      showToast(msg, 'error');
    } finally {
      setLifecycleBusy(false);
    }
  };

  const openDeleteModal = async (member) => {
    setDeleteTarget(member);
    setDeleteCheck(null);
    setDeleteCheckLoading(true);
    try {
      const res = await apiClient.get(`/admin/faculty/${member.id}/deletion-check`);
      setDeleteCheck(res.data);
    } catch (err) {
      const msg = err.response?.data?.message || 'Could not verify faculty dependencies.';
      showToast(msg, 'error');
      setDeleteTarget(null);
    } finally {
      setDeleteCheckLoading(false);
    }
  };

  const handleConfirmDelete = async (member) => {
    setLifecycleBusy(true);
    try {
      await apiClient.delete(`/admin/faculty/${member.id}`);
      setFaculty((prev) => prev.filter((f) => f.id !== member.id));
      showToast(`Faculty ${member.firstName} ${member.lastName} permanently deleted.`, 'success');
      setDeleteTarget(null);
      setDeleteCheck(null);
      setRefreshKey((k) => k + 1);
    } catch (err) {
      const msg = err.response?.data?.message || 'Could not permanently delete faculty record.';
      showToast(msg, 'error');
      try {
        const res = await apiClient.get(`/admin/faculty/${member.id}/deletion-check`);
        setDeleteCheck(res.data);
      } catch {
        setDeleteTarget(null);
      }
      setRefreshKey((k) => k + 1);
    } finally {
      setLifecycleBusy(false);
    }
  };

  return (
    <div>
      <PageHeader
        eyebrow="Administration"
        title="Faculty Management"
        description="Maintain teaching staff profiles, departmental designations, portal logins, and archived records."
      >
        <button type="button" className="btn btn-primary" onClick={openCreate}>
          <UserPlus size={18} />
          <span>Add Faculty</span>
        </button>
      </PageHeader>

      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(210px, 1fr))', gap: '18px', marginBottom: '24px' }}>
        <StatCard
          label="Active Faculty"
          value={activeCount}
          icon={UserCheck}
          color="success"
          subtext={`${activeCount} active teaching staff`}
        />
        <StatCard
          label="Archived Faculty"
          value={archivedCount}
          icon={Archive}
          color="warning"
          subtext="Preserved historical records"
        />
        <StatCard
          label="Total Registered"
          value={faculty.length}
          icon={GraduationCap}
          color="primary"
          subtext="Active & archived combined"
        />
        <StatCard
          label="Active Lab Grants"
          value={labAccessCount}
          icon={ShieldCheck}
          color="info"
          subtext="Authorized active faculty"
        />
      </div>

      <div className={tableStyles.container}>
        <div className={tableStyles.toolbar}>
          <div className={tableStyles.summary}>
            <span className={tableStyles.summaryTitle}>Faculty Staff Directory</span>
            <span className={tableStyles.summaryCount}>
              Showing {filteredFaculty.length} {statusFilter === 'ALL' ? '' : statusFilter.toLowerCase() + ' '}faculty record{filteredFaculty.length === 1 ? '' : 's'}
              {statusFilter === 'ACTIVE' && archivedCount > 0 && (
                <>
                  {' • '}
                  <button
                    type="button"
                    onClick={() => setStatusFilter('ARCHIVED')}
                    style={{ color: 'var(--primary)', fontWeight: 600, textDecoration: 'underline' }}
                  >
                    {archivedCount} archived
                  </button>
                </>
              )}
            </span>
          </div>

          <StatusFilterTabs
            value={statusFilter}
            onChange={setStatusFilter}
            counts={{ active: activeCount, archived: archivedCount, all: faculty.length }}
          />

          <div className={tableStyles.searchWrapper}>
            <Search size={16} className={tableStyles.searchIcon} />
            <input
              type="text"
              className={tableStyles.searchInput}
              placeholder="Search faculty by name, ID, designation..."
              value={filter}
              onChange={(e) => setFilter(e.target.value)}
            />
          </div>
        </div>

        <div className={tableStyles.tableWrap}>
          <table className={tableStyles.table}>
            <thead>
              <tr>
                <th>Faculty Member</th>
                <th>Department</th>
                <th>Designation</th>
                <th>Portal Login</th>
                <th>Status</th>
                <th style={{ textAlign: 'right' }}>Actions</th>
              </tr>
            </thead>
            <tbody>
              {isLoading ? (
                <tr>
                  <td colSpan={6} style={{ textAlign: 'center', padding: '40px' }}>
                    <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'center', gap: '8px' }}>
                      <div style={{ width: '20px', height: '20px', border: '2px solid var(--border-color)', borderTop: '2px solid var(--primary)', borderRadius: '50%', animation: 'spin 0.8s linear infinite' }} />
                      <span>Loading faculty records...</span>
                    </div>
                  </td>
                </tr>
              ) : filteredFaculty.length === 0 ? (
                <tr>
                  <td colSpan={6}>
                    <div className={tableStyles.emptyState}>
                      <GraduationCap size={36} />
                      <span>
                        {statusFilter === 'ARCHIVED'
                          ? 'No archived faculty records.'
                          : faculty.length
                            ? 'No faculty records match your current filters.'
                            : 'No faculty records added yet.'}
                      </span>
                    </div>
                  </td>
                </tr>
              ) : (
                filteredFaculty.map((member) => (
                  <tr key={member.id} style={!member.active ? { opacity: 0.82 } : undefined}>
                    <td>
                      <span className={tableStyles.cellPrimary}>
                        {member.firstName} {member.lastName}
                      </span>
                      <span className={tableStyles.cellSecondary}>
                        #{member.employeeNumber}
                      </span>
                    </td>
                    <td>{member.department}</td>
                    <td>
                      <span className={tableStyles.cellPrimary}>{member.designation}</span>
                    </td>
                    <td>
                      <div style={{ display: 'flex', alignItems: 'center', gap: '6px', flexWrap: 'wrap' }}>
                        {member.accountUsername ? (
                          <span className="badge badge-primary">{member.accountUsername}</span>
                        ) : (
                          <span style={{ color: 'var(--text-muted)', fontSize: '0.82rem' }}>No Account</span>
                        )}
                        {member.accountUsername && !member.accountEnabled && (
                          <span className="badge badge-danger">Login Disabled</span>
                        )}
                        {member.labAccess && (
                          <span className="badge badge-warning">LAB_ACCESS</span>
                        )}
                      </div>
                    </td>
                    <td>
                      <StatusBadge status={member.active ? 'ACTIVE' : 'ARCHIVED'} />
                    </td>
                    <td>
                      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'flex-end', gap: '8px', flexWrap: 'wrap' }}>
                        <button
                          type="button"
                          className="btn btn-secondary"
                          style={{ padding: '6px 10px', fontSize: '0.82rem' }}
                          onClick={() => openEdit(member)}
                          title="Edit faculty record"
                        >
                          <Pencil size={14} />
                          <span>Edit</span>
                        </button>
                        {member.active ? (
                          <button
                            type="button"
                            className="btn btn-secondary"
                            style={{ padding: '6px 10px', fontSize: '0.82rem' }}
                            onClick={() => setArchiveTarget(member)}
                            title="Deactivate and archive faculty"
                          >
                            <Archive size={14} />
                            <span>Archive</span>
                          </button>
                        ) : (
                          <button
                            type="button"
                            className="btn btn-primary"
                            style={{ padding: '6px 10px', fontSize: '0.82rem' }}
                            onClick={() => setRestoreTarget(member)}
                            title="Reactivate and restore faculty"
                          >
                            <RotateCcw size={14} />
                            <span>Restore</span>
                          </button>
                        )}
                        {member.canDelete && (
                          <button
                            type="button"
                            className="btn btn-danger"
                            style={{ padding: '6px 10px', fontSize: '0.82rem' }}
                            onClick={() => openDeleteModal(member)}
                            title="Permanently delete unused faculty record"
                          >
                            <Trash2 size={14} />
                            <span>Delete</span>
                          </button>
                        )}
                      </div>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>

      <Modal
        isOpen={formOpen}
        onClose={closeForm}
        title={editingFaculty ? 'Update Faculty Details' : 'Add New Faculty Member'}
        maxWidth={620}
      >
        <form onSubmit={handleSubmit} style={{ display: 'flex', flexDirection: 'column', gap: '18px' }}>
          {formError && (
            <div
              ref={formErrorRef}
              style={{
                backgroundColor: 'var(--danger-bg)',
                color: 'var(--danger)',
                border: '1px solid var(--danger)',
                borderRadius: 'var(--radius-md)',
                padding: '10px 14px',
                fontSize: '0.88rem',
              }}
            >
              {formError}
            </div>
          )}

          {editingFaculty && !editingFaculty.active && (
            <div
              style={{
                backgroundColor: 'var(--warning-bg)',
                border: '1px solid var(--warning)',
                borderRadius: 'var(--radius-md)',
                padding: '10px 14px',
                fontSize: '0.84rem',
                color: 'var(--text-primary)',
                display: 'flex',
                alignItems: 'center',
                gap: '8px',
              }}
            >
              <Archive size={16} style={{ color: 'var(--warning)', flexShrink: 0 }} />
              <span>This faculty record is currently archived. Saving changes preserves its archived status and linked history.</span>
            </div>
          )}

          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '14px' }}>
            <div style={{ display: 'flex', flexDirection: 'column', gap: '6px' }}>
              <label style={{ fontSize: '0.86rem', fontWeight: 600 }}>Employee ID *</label>
              <input
                type="text"
                value={form.employeeNumber}
                onChange={(e) => setForm((p) => ({ ...p, employeeNumber: e.target.value }))}
                placeholder="e.g. EMP-1042"
                required
              />
            </div>

            <div style={{ display: 'flex', flexDirection: 'column', gap: '6px' }}>
              <label style={{ fontSize: '0.86rem', fontWeight: 600 }}>Department *</label>
              <input
                type="text"
                value={form.department}
                onChange={(e) => setForm((p) => ({ ...p, department: e.target.value }))}
                placeholder="e.g. Computer Science"
                required
              />
            </div>

            <div style={{ display: 'flex', flexDirection: 'column', gap: '6px' }}>
              <label style={{ fontSize: '0.86rem', fontWeight: 600 }}>First Name *</label>
              <input
                type="text"
                value={form.firstName}
                onChange={(e) => setForm((p) => ({ ...p, firstName: e.target.value }))}
                placeholder="First name"
                required
              />
            </div>

            <div style={{ display: 'flex', flexDirection: 'column', gap: '6px' }}>
              <label style={{ fontSize: '0.86rem', fontWeight: 600 }}>Last Name *</label>
              <input
                type="text"
                value={form.lastName}
                onChange={(e) => setForm((p) => ({ ...p, lastName: e.target.value }))}
                placeholder="Last name"
                required
              />
            </div>

            <div style={{ display: 'flex', flexDirection: 'column', gap: '6px', gridColumn: 'span 2' }}>
              <label style={{ fontSize: '0.86rem', fontWeight: 600 }}>Designation *</label>
              <input
                type="text"
                value={form.designation}
                onChange={(e) => setForm((p) => ({ ...p, designation: e.target.value }))}
                placeholder="e.g. Associate Professor, Lecturer"
                required
              />
            </div>
          </div>

          <div
            style={{
              borderTop: '1px solid var(--border-color)',
              paddingTop: '16px',
              marginTop: '6px',
              display: 'flex',
              flexDirection: 'column',
              gap: '12px',
            }}
          >
            <div>
              <h4 style={{ margin: 0, fontSize: '0.95rem', color: 'var(--text-primary)' }}>
                Faculty Portal Login (Optional)
              </h4>
              <p style={{ margin: '2px 0 0', fontSize: '0.8rem', color: 'var(--text-muted)' }}>
                {editingFaculty && hasLinkedAccount
                  ? 'Update linked portal login credentials, password, or lab permissions.'
                  : 'Create linked login credentials for teaching portal access.'}
              </p>
            </div>

            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '14px' }}>
              <div style={{ display: 'flex', flexDirection: 'column', gap: '6px' }}>
                <label style={{ fontSize: '0.86rem', fontWeight: 600 }}>
                  Username{editingFaculty && hasLinkedAccount ? ' *' : ''}
                </label>
                <input
                  type="text"
                  value={form.username}
                  onChange={(e) => setForm((p) => ({ ...p, username: e.target.value }))}
                  placeholder="e.g. prof_smith"
                  autoComplete="off"
                  required={Boolean(editingFaculty && hasLinkedAccount)}
                />
              </div>

              <div style={{ display: 'flex', flexDirection: 'column', gap: '6px' }}>
                <label style={{ fontSize: '0.86rem', fontWeight: 600 }}>
                  Email Address{editingFaculty && hasLinkedAccount ? ' *' : ''}
                </label>
                <input
                  type="email"
                  value={form.email}
                  onChange={(e) => setForm((p) => ({ ...p, email: e.target.value }))}
                  placeholder="smith@college.edu"
                  autoComplete="email"
                  required={Boolean(editingFaculty && hasLinkedAccount)}
                />
              </div>

              <div style={{ display: 'flex', flexDirection: 'column', gap: '6px', gridColumn: 'span 2' }}>
                <label style={{ fontSize: '0.86rem', fontWeight: 600 }}>
                  {editingFaculty && hasLinkedAccount
                    ? 'New Password (Optional, leave blank to keep current — 12–72 chars)'
                    : 'Temporary Password (12–72 chars)'}
                </label>
                <input
                  type="password"
                  value={form.password}
                  onChange={(e) => setForm((p) => ({ ...p, password: e.target.value }))}
                  placeholder={
                    editingFaculty && hasLinkedAccount
                      ? 'Leave blank to keep current password'
                      : '••••••••••••'
                  }
                  autoComplete="new-password"
                  minLength={12}
                  maxLength={72}
                />
              </div>

              <div style={{ gridColumn: 'span 2' }}>
                <label style={{ display: 'flex', alignItems: 'center', gap: '8px', cursor: 'pointer', fontSize: '0.88rem' }}>
                  <input
                    type="checkbox"
                    checked={form.labAccess}
                    onChange={(e) => setForm((p) => ({ ...p, labAccess: e.target.checked }))}
                  />
                  <span>Grant <strong>LAB_ACCESS</strong> authority (Laboratory equipment management)</span>
                </label>
              </div>
            </div>
          </div>

          {editingFaculty && editingFaculty.deletionBlockers?.length > 0 && (
            <div
              style={{
                backgroundColor: 'var(--bg-hover)',
                border: '1px solid var(--border-color)',
                borderRadius: 'var(--radius-md)',
                padding: '10px 14px',
                fontSize: '0.82rem',
                color: 'var(--text-secondary)',
                display: 'flex',
                alignItems: 'flex-start',
                gap: '8px',
              }}
            >
              <Info size={15} style={{ marginTop: '2px', flexShrink: 0, color: 'var(--info)' }} />
              <span>
                <strong>Linked records preserved:</strong> {editingFaculty.deletionBlockers.join(', ')}.
                Permanent deletion is disabled; use Edit or Archive instead.
              </span>
            </div>
          )}

          <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '12px', marginTop: '10px' }}>
            <button type="button" className="btn btn-secondary" onClick={closeForm} disabled={isSaving}>
              Cancel
            </button>
            <button type="submit" className="btn btn-primary" disabled={isSaving}>
              {isSaving ? 'Saving...' : editingFaculty ? 'Save Changes' : 'Create Faculty'}
            </button>
          </div>
        </form>
      </Modal>

      <RecordLifecycleModals
        entityLabel="Faculty Member"
        identifierLabel="Employee ID"
        getIdentifier={(m) => m.employeeNumber}
        archiveTarget={archiveTarget}
        restoreTarget={restoreTarget}
        deleteTarget={deleteTarget}
        deleteCheck={deleteCheck}
        deleteCheckLoading={deleteCheckLoading}
        isBusy={lifecycleBusy}
        onCloseArchive={() => setArchiveTarget(null)}
        onConfirmArchive={handleConfirmArchive}
        onCloseRestore={() => setRestoreTarget(null)}
        onConfirmRestore={handleConfirmRestore}
        onCloseDelete={() => {
          setDeleteTarget(null);
          setDeleteCheck(null);
        }}
        onConfirmDelete={handleConfirmDelete}
        onSwitchToEdit={openEdit}
        onSwitchToArchive={(m) => setArchiveTarget(m)}
      />
    </div>
  );
}
