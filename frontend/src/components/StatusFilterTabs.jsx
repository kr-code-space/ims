import React from 'react';

export function StatusFilterTabs({ value, onChange, counts }) {
  const options = [
    { key: 'ACTIVE', label: 'Active', count: counts.active },
    { key: 'ARCHIVED', label: 'Archived', count: counts.archived },
    { key: 'ALL', label: 'All Records', count: counts.all },
  ];

  return (
    <div style={{ display: 'inline-flex', alignItems: 'center', gap: '6px', flexWrap: 'wrap' }}>
      {options.map((opt) => {
        const selected = value === opt.key;
        return (
          <button
            key={opt.key}
            type="button"
            onClick={() => onChange(opt.key)}
            style={{
              padding: '6px 12px',
              borderRadius: 'var(--radius-md)',
              fontSize: '0.82rem',
              fontWeight: selected ? 600 : 500,
              backgroundColor: selected ? 'var(--primary-light)' : 'var(--bg-hover)',
              color: selected ? 'var(--primary)' : 'var(--text-secondary)',
              border: '1px solid',
              borderColor: selected ? 'var(--primary)' : 'var(--border-color)',
            }}
          >
            {opt.label} ({opt.count})
          </button>
        );
      })}
    </div>
  );
}
