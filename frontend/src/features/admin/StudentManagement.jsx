import React, { useEffect, useState, useMemo, useRef } from 'react';
import {
  Users,
  UserCheck,
  UserPlus,
  KeyRound,
  Search,
  Pencil,
  Archive,
  RotateCcw,
  Trash2,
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

const emptyStudentForm = () => ({
  studentNumber: '',
  firstName: '',
  lastName: '',
  department: '',
  year: '',
  className: '',
  username: '',
  password: '',
  email: '',
});

export default function StudentManagement({ apiClient: propClient }) {
  const { apiClient: authClient } = useAuth();
  const apiClient = propClient || authClient;
  const { showToast } = useToast();

  const [students, setStudents] = useState([]);
  const [isLoading, setIsLoading] = useState(true);
  const [filter, setFilter] = useState('');
  const [statusFilter, setStatusFilter] = useState('ACTIVE');
  const [formOpen, setFormOpen] = useState(false);
  const [editingStudent, setEditingStudent] = useState(null);
  const [isSaving, setIsSaving] = useState(false);
  const [formError, setFormError] = useState('');
  const [form, setForm] = useState(emptyStudentForm);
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

    apiClient.get('/admin/students')
      .then((res) => {
        if (isCurrent) {
          setStudents(res.data || []);
        }
      })
      .catch((err) => {
        if (isCurrent) {
          const msg = err.response?.data?.message || 'Could not load student records.';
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

  const activeCount = useMemo(() => students.filter((s) => s.active).length, [students]);
  const archivedCount = useMemo(() => students.filter((s) => !s.active).length, [students]);
  const accountCount = useMemo(
    () => students.filter((s) => s.active && s.accountUsername).length,
    [students]
  );

  const filteredStudents = useMemo(() => {
    const q = filter.trim().toLowerCase();
    return students.filter((s) => {
      if (statusFilter === 'ACTIVE' && !s.active) return false;
      if (statusFilter === 'ARCHIVED' && s.active) return false;
      if (!q) return true;
      return [
        s.studentNumber,
        s.firstName,
        s.lastName,
        s.department,
        s.className,
        s.accountUsername,
      ].some((val) => val?.toLowerCase().includes(q));
    });
  }, [students, filter, statusFilter]);

  const openCreateForm = () => {
    setEditingStudent(null);
    setForm(emptyStudentForm());
    setFormError('');
    setFormOpen(true);
  };

  const openEditForm = (student) => {
    setEditingStudent(student);
    setForm({
      studentNumber: student.studentNumber || '',
      firstName: student.firstName || '',
      lastName: student.lastName || '',
      department: student.department || '',
      year: student.year || '',
      className: student.className || '',
      username: student.accountUsername || '',
      password: '',
      email: student.accountEmail || '',
    });
    setFormError('');
    setFormOpen(true);
  };

  const closeForm = () => {
    setFormOpen(false);
    setEditingStudent(null);
    setFormError('');
  };

  const hasLinkedAccount = Boolean(editingStudent?.accountUsername);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setFormError('');

    const studentDetails = {
      studentNumber: form.studentNumber.trim(),
      firstName: form.firstName.trim(),
      lastName: form.lastName.trim(),
      department: form.department.trim(),
      year: form.year.trim(),
      className: form.className.trim(),
    };

    if (
      !studentDetails.studentNumber ||
      !studentDetails.firstName ||
      !studentDetails.lastName ||
      !studentDetails.department ||
      !studentDetails.year ||
      !studentDetails.className
    ) {
      setFormError('All student profile fields are required.');
      return;
    }

    const trimmedUsername = form.username.trim();
    const trimmedEmail = form.email.trim();
    const trimmedPassword = form.password.trim();

    if (editingStudent && hasLinkedAccount) {
      if (!trimmedUsername || !trimmedEmail) {
        setFormError('Username and email address are required for an existing student login.');
        return;
      }
      if (form.password && !trimmedPassword) {
        setFormError('Password cannot be whitespace only. Leave it blank to keep the current password.');
        return;
      }
      if (trimmedPassword && (trimmedPassword.length < 12 || trimmedPassword.length > 72)) {
        setFormError('Student login passwords must be between 12 and 72 characters.');
        return;
      }
    } else {
      const accountDetails = [trimmedUsername, trimmedPassword, trimmedEmail];
      const hasAccountDetails = accountDetails.some(Boolean);
      if (hasAccountDetails && accountDetails.some((val) => !val)) {
        setFormError('To create a student login, please enter username, password, and email.');
        return;
      }
      if (form.password && !trimmedPassword) {
        setFormError('Password cannot be whitespace only.');
        return;
      }
      if (trimmedPassword && (trimmedPassword.length < 12 || trimmedPassword.length > 72)) {
        setFormError('Student temporary password must be between 12 and 72 characters.');
        return;
      }
    }

    const loginPayload = {
      username: trimmedUsername || null,
      password: trimmedPassword || null,
      email: trimmedEmail || null,
    };

    setIsSaving(true);
    try {
      if (editingStudent) {
        const res = await apiClient.put(`/admin/students/${editingStudent.id}`, {
          ...studentDetails,
          ...loginPayload,
        });
        if (res?.data?.id) {
          setStudents((prev) => prev.map((s) => (s.id === res.data.id ? res.data : s)));
        }
        showToast('Student record updated successfully.', 'success');
      } else {
        const res = await apiClient.post('/admin/students', {
          ...studentDetails,
          ...loginPayload,
        });
        if (res?.data?.id) {
          setStudents((prev) => [...prev, res.data]);
        }
        showToast('Student record created successfully.', 'success');
      }
      closeForm();
      setRefreshKey((k) => k + 1);
    } catch (err) {
      const msg = err.response?.data?.message || 'Could not save student record.';
      setFormError(msg);
      showToast(msg, 'error');
    } finally {
      setIsSaving(false);
    }
  };

  const handleConfirmArchive = async (student) => {
    setLifecycleBusy(true);
    try {
      const res = await apiClient.put(`/admin/students/${student.id}/status`, {
        active: false,
        enableLogin: false,
      });
      if (res?.data?.id) {
        setStudents((prev) => prev.map((s) => (s.id === res.data.id ? res.data : s)));
      }
      showToast(
        `Student ${student.firstName} ${student.lastName} archived and portal login disabled while preserving records.`,
        'success'
      );
      setArchiveTarget(null);
      setRefreshKey((k) => k + 1);
    } catch (err) {
      const msg = err.response?.data?.message || 'Could not archive student record.';
      showToast(msg, 'error');
    } finally {
      setLifecycleBusy(false);
    }
  };

  const handleConfirmRestore = async (student, enableLogin) => {
    setLifecycleBusy(true);
    try {
      const res = await apiClient.put(`/admin/students/${student.id}/status`, {
        active: true,
        enableLogin,
      });
      if (res?.data?.id) {
        setStudents((prev) => prev.map((s) => (s.id === res.data.id ? res.data : s)));
      }
      showToast(
        `Student ${student.firstName} ${student.lastName} restored${enableLogin && student.accountUsername ? ' with portal login enabled' : ''}.`,
        'success'
      );
      setRestoreTarget(null);
      setRefreshKey((k) => k + 1);
    } catch (err) {
      const msg = err.response?.data?.message || 'Could not restore student record.';
      showToast(msg, 'error');
    } finally {
      setLifecycleBusy(false);
    }
  };

  const openDeleteModal = async (student) => {
    setDeleteTarget(student);
    setDeleteCheck(null);
    setDeleteCheckLoading(true);
    try {
      const res = await apiClient.get(`/admin/students/${student.id}/deletion-check`);
      setDeleteCheck(res.data);
    } catch (err) {
      const msg = err.response?.data?.message || 'Could not verify student dependencies.';
      showToast(msg, 'error');
      setDeleteTarget(null);
    } finally {
      setDeleteCheckLoading(false);
    }
  };

  const handleConfirmDelete = async (student) => {
    setLifecycleBusy(true);
    try {
      await apiClient.delete(`/admin/students/${student.id}`);
      setStudents((prev) => prev.filter((s) => s.id !== student.id));
      showToast(`Student ${student.firstName} ${student.lastName} permanently deleted.`, 'success');
      setDeleteTarget(null);
      setDeleteCheck(null);
      setRefreshKey((k) => k + 1);
    } catch (err) {
      const msg = err.response?.data?.message || 'Could not permanently delete student record.';
      showToast(msg, 'error');
      try {
        const res = await apiClient.get(`/admin/students/${student.id}/deletion-check`);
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
        title="Student Management"
        description="Maintain institutional student profiles, linked portal logins, enrollments, and archived records."
      >
        <button type="button" className="btn btn-primary" onClick={openCreateForm}>
          <UserPlus size={18} />
          <span>Add Student</span>
        </button>
      </PageHeader>

      <div className="statGrid" style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(210px, 1fr))', gap: '18px', marginBottom: '24px' }}>
        <StatCard
          label="Active Students"
          value={activeCount}
          icon={UserCheck}
          color="success"
          subtext={`${activeCount} in active standing`}
        />
        <StatCard
          label="Archived Students"
          value={archivedCount}
          icon={Archive}
          color="warning"
          subtext="Preserved historical records"
        />
        <StatCard
          label="Total Registered"
          value={students.length}
          icon={Users}
          color="primary"
          subtext="Active & archived combined"
        />
        <StatCard
          label="Active Portal Logins"
          value={accountCount}
          icon={KeyRound}
          color="info"
          subtext="Active linked credentials"
        />
      </div>

      <div className={tableStyles.container}>
        <div className={tableStyles.toolbar}>
          <div className={tableStyles.summary}>
            <span className={tableStyles.summaryTitle}>Student Directory</span>
            <span className={tableStyles.summaryCount}>
              Showing {filteredStudents.length} {statusFilter === 'ALL' ? '' : statusFilter.toLowerCase() + ' '}student{filteredStudents.length === 1 ? '' : 's'}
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
            counts={{ active: activeCount, archived: archivedCount, all: students.length }}
          />

          <div className={tableStyles.searchWrapper}>
            <Search size={16} className={tableStyles.searchIcon} />
            <input
              type="text"
              className={tableStyles.searchInput}
              placeholder="Search by name, roll no, department..."
              value={filter}
              onChange={(e) => setFilter(e.target.value)}
            />
          </div>
        </div>

        <div className={tableStyles.tableWrap}>
          <table className={tableStyles.table}>
            <thead>
              <tr>
                <th>Student</th>
                <th>Department</th>
                <th>Year & Class</th>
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
                      <span>Loading student records...</span>
                    </div>
                  </td>
                </tr>
              ) : filteredStudents.length === 0 ? (
                <tr>
                  <td colSpan={6}>
                    <div className={tableStyles.emptyState}>
                      <Users size={36} />
                      <span>
                        {statusFilter === 'ARCHIVED'
                          ? 'No archived student records.'
                          : students.length
                            ? 'No student records match your current filters.'
                            : 'No students registered yet. Click "Add Student" above.'}
                      </span>
                    </div>
                  </td>
                </tr>
              ) : (
                filteredStudents.map((student) => (
                  <tr key={student.id} style={!student.active ? { opacity: 0.82 } : undefined}>
                    <td>
                      <span className={tableStyles.cellPrimary}>
                        {student.firstName} {student.lastName}
                      </span>
                      <span className={tableStyles.cellSecondary}>
                        #{student.studentNumber}
                      </span>
                    </td>
                    <td>{student.department}</td>
                    <td>
                      <span className={tableStyles.cellPrimary}>{student.year}</span>
                      <span className={tableStyles.cellSecondary}>{student.className}</span>
                    </td>
                    <td>
                      <div style={{ display: 'flex', alignItems: 'center', gap: '6px', flexWrap: 'wrap' }}>
                        {student.accountUsername ? (
                          <span className="badge badge-primary">{student.accountUsername}</span>
                        ) : (
                          <span style={{ color: 'var(--text-muted)', fontSize: '0.82rem' }}>No Account</span>
                        )}
                        {student.accountUsername && !student.accountEnabled && (
                          <span className="badge badge-danger">Login Disabled</span>
                        )}
                      </div>
                    </td>
                    <td>
                      <StatusBadge status={student.active ? 'ACTIVE' : 'ARCHIVED'} />
                    </td>
                    <td>
                      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'flex-end', gap: '8px', flexWrap: 'wrap' }}>
                        <button
                          type="button"
                          className="btn btn-secondary"
                          style={{ padding: '6px 10px', fontSize: '0.82rem' }}
                          onClick={() => openEditForm(student)}
                          title="Edit student details"
                        >
                          <Pencil size={14} />
                          <span>Edit</span>
                        </button>
                        {student.active ? (
                          <button
                            type="button"
                            className="btn btn-secondary"
                            style={{ padding: '6px 10px', fontSize: '0.82rem' }}
                            onClick={() => setArchiveTarget(student)}
                            title="Deactivate and archive student"
                          >
                            <Archive size={14} />
                            <span>Archive</span>
                          </button>
                        ) : (
                          <button
                            type="button"
                            className="btn btn-primary"
                            style={{ padding: '6px 10px', fontSize: '0.82rem' }}
                            onClick={() => setRestoreTarget(student)}
                            title="Reactivate and restore student"
                          >
                            <RotateCcw size={14} />
                            <span>Restore</span>
                          </button>
                        )}
                        {student.canDelete && (
                          <button
                            type="button"
                            className="btn btn-danger"
                            style={{ padding: '6px 10px', fontSize: '0.82rem' }}
                            onClick={() => openDeleteModal(student)}
                            title="Permanently delete unused student record"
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
        title={editingStudent ? 'Update Student Details' : 'Add New Student'}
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

          {editingStudent && !editingStudent.active && (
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
              <span>This student record is currently archived. Saving changes preserves its archived status and linked history.</span>
            </div>
          )}

          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '14px' }}>
            <div style={{ display: 'flex', flexDirection: 'column', gap: '6px' }}>
              <label style={{ fontSize: '0.86rem', fontWeight: 600 }}>Student Roll / Number *</label>
              <input
                type="text"
                value={form.studentNumber}
                onChange={(e) => setForm((p) => ({ ...p, studentNumber: e.target.value }))}
                placeholder="e.g. CS2026001"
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

            <div style={{ display: 'flex', flexDirection: 'column', gap: '6px' }}>
              <label style={{ fontSize: '0.86rem', fontWeight: 600 }}>Year *</label>
              <input
                type="text"
                value={form.year}
                onChange={(e) => setForm((p) => ({ ...p, year: e.target.value }))}
                placeholder="e.g. 1st Year, 2nd Year"
                required
              />
            </div>

            <div style={{ display: 'flex', flexDirection: 'column', gap: '6px' }}>
              <label style={{ fontSize: '0.86rem', fontWeight: 600 }}>Class / Section *</label>
              <input
                type="text"
                value={form.className}
                onChange={(e) => setForm((p) => ({ ...p, className: e.target.value }))}
                placeholder="e.g. CSE-A"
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
                Student Login Account (Optional)
              </h4>
              <p style={{ margin: '2px 0 0', fontSize: '0.8rem', color: 'var(--text-muted)' }}>
                {editingStudent && hasLinkedAccount
                  ? 'Update linked student portal login credentials or password.'
                  : 'Provide credentials to automatically create a student portal account.'}
              </p>
            </div>

            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '14px' }}>
              <div style={{ display: 'flex', flexDirection: 'column', gap: '6px' }}>
                <label style={{ fontSize: '0.86rem', fontWeight: 600 }}>
                  Username{editingStudent && hasLinkedAccount ? ' *' : ''}
                </label>
                <input
                  type="text"
                  value={form.username}
                  onChange={(e) => setForm((p) => ({ ...p, username: e.target.value }))}
                  placeholder="e.g. student_john"
                  autoComplete="off"
                  required={Boolean(editingStudent && hasLinkedAccount)}
                />
              </div>

              <div style={{ display: 'flex', flexDirection: 'column', gap: '6px' }}>
                <label style={{ fontSize: '0.86rem', fontWeight: 600 }}>
                  Email Address{editingStudent && hasLinkedAccount ? ' *' : ''}
                </label>
                <input
                  type="email"
                  value={form.email}
                  onChange={(e) => setForm((p) => ({ ...p, email: e.target.value }))}
                  placeholder="student@college.edu"
                  autoComplete="email"
                  required={Boolean(editingStudent && hasLinkedAccount)}
                />
              </div>

              <div style={{ display: 'flex', flexDirection: 'column', gap: '6px', gridColumn: 'span 2' }}>
                <label style={{ fontSize: '0.86rem', fontWeight: 600 }}>
                  {editingStudent && hasLinkedAccount
                    ? 'New Password (Optional, leave blank to keep current — 12–72 chars)'
                    : 'Temporary Password (12–72 chars)'}
                </label>
                <input
                  type="password"
                  value={form.password}
                  onChange={(e) => setForm((p) => ({ ...p, password: e.target.value }))}
                  placeholder={
                    editingStudent && hasLinkedAccount
                      ? 'Leave blank to keep current password'
                      : '••••••••••••'
                  }
                  autoComplete="new-password"
                  minLength={12}
                  maxLength={72}
                />
              </div>
            </div>
          </div>

          {editingStudent && editingStudent.deletionBlockers?.length > 0 && (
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
                <strong>Linked records preserved:</strong> {editingStudent.deletionBlockers.join(', ')}.
                Permanent deletion is disabled; use Edit or Archive instead.
              </span>
            </div>
          )}

          <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '12px', marginTop: '10px' }}>
            <button type="button" className="btn btn-secondary" onClick={closeForm} disabled={isSaving}>
              Cancel
            </button>
            <button type="submit" className="btn btn-primary" disabled={isSaving}>
              {isSaving ? 'Saving...' : editingStudent ? 'Save Changes' : 'Create Student'}
            </button>
          </div>
        </form>
      </Modal>

      <RecordLifecycleModals
        entityLabel="Student"
        identifierLabel="Roll / Student ID"
        getIdentifier={(s) => s.studentNumber}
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
        onSwitchToEdit={openEditForm}
        onSwitchToArchive={(s) => setArchiveTarget(s)}
      />
    </div>
  );
}
