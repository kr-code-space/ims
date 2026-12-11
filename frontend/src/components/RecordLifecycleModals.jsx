import React, { useState } from 'react';
import { Archive, RotateCcw, Trash2, AlertTriangle, ShieldAlert, Pencil } from 'lucide-react';
import { Modal } from './Modal';

function RestoreModalBody({
  entityLabel,
  identifierLabel,
  target,
  identifier,
  isBusy,
  onClose,
  onConfirm,
}) {
  const hasLogin = Boolean(target.accountUsername);
  const accountComplete = Boolean(target.accountUsername && target.accountEmail);
  const [enableLogin, setEnableLogin] = useState(accountComplete);

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: '16px' }}>
      <div
        style={{
          backgroundColor: 'var(--bg-hover)',
          border: '1px solid var(--border-color)',
          borderRadius: 'var(--radius-md)',
          padding: '14px',
          display: 'flex',
          flexDirection: 'column',
          gap: '4px',
        }}
      >
        <div style={{ fontWeight: 700, fontSize: '1rem', color: 'var(--text-primary)' }}>
          {target.firstName} {target.lastName}
        </div>
        <div style={{ fontSize: '0.84rem', color: 'var(--text-secondary)' }}>
          {identifierLabel}: <strong>#{identifier}</strong>
        </div>
      </div>

      <p style={{ margin: 0, fontSize: '0.9rem', color: 'var(--text-secondary)', lineHeight: 1.55 }}>
        Restoring this {entityLabel.toLowerCase()} marks the record as <strong>ACTIVE</strong> so it
        reappears in active lists and assignment selections.
      </p>

      {hasLogin ? (
        <div
          style={{
            border: '1px solid var(--border-color)',
            borderRadius: 'var(--radius-md)',
            padding: '12px 14px',
            display: 'flex',
            flexDirection: 'column',
            gap: '8px',
          }}
        >
          <label style={{ display: 'flex', alignItems: 'center', gap: '8px', cursor: 'pointer', fontSize: '0.88rem' }}>
            <input
              type="checkbox"
              checked={enableLogin}
              onChange={(e) => setEnableLogin(e.target.checked)}
              disabled={isBusy || !accountComplete}
            />
            <span>
              Re-enable linked portal login (<strong>@{target.accountUsername}</strong>)
            </span>
          </label>
          {!accountComplete && (
            <div style={{ fontSize: '0.8rem', color: 'var(--warning)' }}>
              Linked login is missing an email address and cannot be re-enabled until updated via Edit.
            </div>
          )}
        </div>
      ) : (
        <div style={{ fontSize: '0.84rem', color: 'var(--text-muted)' }}>
          No portal login account is linked to this record.
        </div>
      )}

      <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '12px', marginTop: '6px' }}>
        <button type="button" className="btn btn-secondary" onClick={onClose} disabled={isBusy}>
          Cancel
        </button>
        <button
          type="button"
          className="btn btn-primary"
          onClick={() => onConfirm(target, enableLogin)}
          disabled={isBusy}
        >
          <RotateCcw size={15} />
          <span>{isBusy ? 'Restoring...' : `Restore ${entityLabel}`}</span>
        </button>
      </div>
    </div>
  );
}

export function RecordLifecycleModals({
  entityLabel,
  identifierLabel,
  getIdentifier,
  archiveTarget,
  restoreTarget,
  deleteTarget,
  deleteCheck,
  deleteCheckLoading,
  isBusy,
  onCloseArchive,
  onConfirmArchive,
  onCloseRestore,
  onConfirmRestore,
  onCloseDelete,
  onConfirmDelete,
  onSwitchToEdit,
  onSwitchToArchive,
}) {
  const archiveIdentifier = archiveTarget ? getIdentifier(archiveTarget) : '';
  const deleteIdentifier = deleteTarget ? getIdentifier(deleteTarget) : '';

  return (
    <>
      {/* Deactivate / Archive Confirmation Modal */}
      <Modal
        isOpen={Boolean(archiveTarget)}
        onClose={onCloseArchive}
        title={`Deactivate / Archive ${entityLabel}`}
        maxWidth={500}
      >
        {archiveTarget && (
          <div style={{ display: 'flex', flexDirection: 'column', gap: '16px' }}>
            <div
              style={{
                backgroundColor: 'var(--warning-bg)',
                border: '1px solid var(--warning)',
                borderRadius: 'var(--radius-md)',
                padding: '12px 14px',
                display: 'flex',
                gap: '10px',
                alignItems: 'flex-start',
              }}
            >
              <AlertTriangle size={18} style={{ color: 'var(--warning)', flexShrink: 0, marginTop: '2px' }} />
              <div style={{ fontSize: '0.88rem', color: 'var(--text-primary)' }}>
                <strong>{archiveTarget.firstName} {archiveTarget.lastName}</strong> ({identifierLabel}:{' '}
                <strong>#{archiveIdentifier}</strong>) will be archived.
              </div>
            </div>

            <ul style={{ margin: 0, paddingLeft: '20px', fontSize: '0.88rem', color: 'var(--text-secondary)', display: 'flex', flexDirection: 'column', gap: '6px' }}>
              <li>Excludes the record from active directory views and new assignment or billing selections.</li>
              <li>
                {archiveTarget.accountUsername
                  ? <>Disables linked login account (<strong>@{archiveTarget.accountUsername}</strong>) so this user cannot sign in.</>
                  : 'No linked login account is present.'}
              </li>
              <li>Preserves all historical attendance, classes, marks, fees, library loans, and audit history.</li>
            </ul>

            <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '12px', marginTop: '6px' }}>
              <button type="button" className="btn btn-secondary" onClick={onCloseArchive} disabled={isBusy}>
                Cancel
              </button>
              <button
                type="button"
                className="btn btn-danger"
                onClick={() => onConfirmArchive(archiveTarget)}
                disabled={isBusy}
              >
                <Archive size={15} />
                <span>{isBusy ? 'Archiving...' : 'Deactivate / Archive'}</span>
              </button>
            </div>
          </div>
        )}
      </Modal>

      {/* Reactivate / Restore Confirmation Modal */}
      <Modal
        isOpen={Boolean(restoreTarget)}
        onClose={onCloseRestore}
        title={`Reactivate / Restore ${entityLabel}`}
        maxWidth={500}
      >
        {restoreTarget && (
          <RestoreModalBody
            key={restoreTarget.id}
            entityLabel={entityLabel}
            identifierLabel={identifierLabel}
            target={restoreTarget}
            identifier={getIdentifier(restoreTarget)}
            isBusy={isBusy}
            onClose={onCloseRestore}
            onConfirm={onConfirmRestore}
          />
        )}
      </Modal>

      {/* Permanent Delete Confirmation / Dependency Guard Modal */}
      <Modal
        isOpen={Boolean(deleteTarget)}
        onClose={onCloseDelete}
        title={`Permanent Delete — ${entityLabel}`}
        maxWidth={520}
      >
        {deleteTarget && (
          <div style={{ display: 'flex', flexDirection: 'column', gap: '16px' }}>
            <div
              style={{
                backgroundColor: 'var(--bg-hover)',
                border: '1px solid var(--border-color)',
                borderRadius: 'var(--radius-md)',
                padding: '14px',
              }}
            >
              <div style={{ fontWeight: 700, fontSize: '1rem', color: 'var(--text-primary)' }}>
                {deleteTarget.firstName} {deleteTarget.lastName}
              </div>
              <div style={{ fontSize: '0.84rem', color: 'var(--text-secondary)', marginTop: '2px' }}>
                {identifierLabel}: <strong>#{deleteIdentifier}</strong>
                {deleteTarget.accountUsername ? ` • @${deleteTarget.accountUsername}` : ''}
              </div>
            </div>

            {deleteCheckLoading ? (
              <div style={{ padding: '18px 0', textAlign: 'center', color: 'var(--text-secondary)', fontSize: '0.9rem' }}>
                Checking database dependencies...
              </div>
            ) : deleteCheck && !deleteCheck.canDelete ? (
              <>
                <div
                  style={{
                    backgroundColor: 'var(--danger-bg)',
                    border: '1px solid var(--danger)',
                    borderRadius: 'var(--radius-md)',
                    padding: '12px 14px',
                    display: 'flex',
                    flexDirection: 'column',
                    gap: '8px',
                    color: 'var(--danger)',
                    fontSize: '0.88rem',
                  }}
                >
                  <div style={{ display: 'flex', alignItems: 'center', gap: '8px', fontWeight: 700 }}>
                    <ShieldAlert size={18} />
                    <span>Permanent Delete Blocked</span>
                  </div>
                  <p style={{ margin: 0, color: 'var(--text-primary)' }}>
                    Linked records exist and will not be cascade-deleted. Use <strong>Edit</strong> or{' '}
                    <strong>Deactivate / Archive</strong> instead:
                  </p>
                  <ul style={{ margin: 0, paddingLeft: '20px', color: 'var(--text-primary)' }}>
                    {deleteCheck.blockingCategories.map((cat) => (
                      <li key={cat}>{cat}</li>
                    ))}
                  </ul>
                </div>

                <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '10px', flexWrap: 'wrap' }}>
                  <button type="button" className="btn btn-secondary" onClick={onCloseDelete}>
                    Close
                  </button>
                  <button
                    type="button"
                    className="btn btn-secondary"
                    onClick={() => {
                      const record = deleteTarget;
                      onCloseDelete();
                      onSwitchToEdit(record);
                    }}
                  >
                    <Pencil size={14} />
                    <span>Edit Record</span>
                  </button>
                  {deleteTarget.active && (
                    <button
                      type="button"
                      className="btn btn-primary"
                      onClick={() => {
                        const record = deleteTarget;
                        onCloseDelete();
                        onSwitchToArchive(record);
                      }}
                    >
                      <Archive size={14} />
                      <span>Archive Instead</span>
                    </button>
                  )}
                </div>
              </>
            ) : (
              <>
                <div
                  style={{
                    backgroundColor: 'var(--danger-bg)',
                    border: '1px solid var(--danger)',
                    borderRadius: 'var(--radius-md)',
                    padding: '12px 14px',
                    fontSize: '0.88rem',
                    color: 'var(--text-primary)',
                  }}
                >
                  <strong style={{ color: 'var(--danger)' }}>Irreversible Action:</strong> No linked academic,
                  financial, attendance, library, forum, or audit history exists for{' '}
                  <strong>{deleteTarget.firstName} {deleteTarget.lastName}</strong> (#{deleteIdentifier}). Deleting
                  this record removes the profile{deleteTarget.accountUsername ? ` and linked login (@${deleteTarget.accountUsername})` : ''} permanently.
                </div>

                <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '12px' }}>
                  <button type="button" className="btn btn-secondary" onClick={onCloseDelete} disabled={isBusy}>
                    Cancel
                  </button>
                  <button
                    type="button"
                    className="btn btn-danger"
                    onClick={() => onConfirmDelete(deleteTarget)}
                    disabled={isBusy || deleteCheckLoading || !deleteCheck?.canDelete}
                  >
                    <Trash2 size={15} />
                    <span>{isBusy ? 'Deleting...' : 'Permanently Delete'}</span>
                  </button>
                </div>
              </>
            )}
          </div>
        )}
      </Modal>
    </>
  );
}
