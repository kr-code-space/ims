import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import {
  GraduationCap,
  ArrowRight,
  BookOpenCheck,
  Users,
  CalendarCheck,
  FileText,
  CircleDollarSign,
  LibraryBig,
  ShieldCheck,
  Building2,
  MessageSquare,
  CheckCircle2,
  Lock,
  Layers,
  Sun,
  Moon,
  LayoutDashboard,
  LogOut,
  UserCog,
} from 'lucide-react';
import { useAuth } from '../../auth/useAuth';
import { ROLE_DASHBOARDS } from '../../auth/navigation';
import { useTheme } from '../../hooks/useTheme';
import styles from '../../styles/Home.module.css';

const ROLE_PREVIEWS = {
  ADMIN: {
    badge: 'ADMIN PORTAL',
    headline: 'Institutional Governance & Structure',
    description:
      'Configure academic terms, departments, classes, student & faculty directories, fees, campus facilities, and user permissions.',
    tiles: [
      { title: 'Academic Setup', sub: 'Departments, terms, offerings & enrolments', icon: BookOpenCheck },
      { title: 'People Lifecycle', sub: 'Edit, archive, restore & dependency-safe delete', icon: Users },
      { title: 'Fee Ledger (₹)', sub: 'Invoice billing, partial & full payment tracking', icon: CircleDollarSign },
      { title: 'User & Access Control', sub: 'Role provisioning, resets & LAB_ACCESS grants', icon: UserCog },
    ],
  },
  FACULTY: {
    badge: 'FACULTY PORTAL',
    headline: 'Teaching, Attendance & Assessments',
    description:
      'Manage assigned subject offerings, daily student attendance registers, coursework evaluation, and authorized lab inventory.',
    tiles: [
      { title: 'Class Attendance', sub: 'Rosters filtered to active enrolled students', icon: CalendarCheck },
      { title: 'Assignments & Grading', sub: 'Publish tasks, review submissions & assign marks', icon: FileText },
      { title: 'Laboratory Inventory', sub: 'Scoped via explicit LAB_ACCESS authority', icon: ShieldCheck },
      { title: 'Subject Offerings', sub: 'Direct view of assigned classes and subjects', icon: Layers },
    ],
  },
  STUDENT: {
    badge: 'STUDENT PORTAL',
    headline: 'Academics, Fees & Peer Forum',
    description:
      'Track personal attendance records, submit class assignments, inspect ₹ fee invoices, and participate in class doubt forums.',
    tiles: [
      { title: 'My Attendance', sub: 'Course-wise presence & date history', icon: CalendarCheck },
      { title: 'Course Submissions', sub: 'Submit work & view evaluated feedback/marks', icon: FileText },
      { title: 'Fees & Invoices', sub: 'Track paid amounts, dues & payment status', icon: CircleDollarSign },
      { title: 'Class Doubt Forum', sub: 'Ask questions & collaborate with CR moderation', icon: MessageSquare },
    ],
  },
  LIBRARIAN: {
    badge: 'LIBRARIAN PORTAL',
    headline: 'Library Catalogue & Circulation',
    description:
      'Register institutional book titles, monitor available copy inventory, and oversee active student book issue records.',
    tiles: [
      { title: 'Book Catalogue', sub: 'Register titles, authors, ISBN & copy counts', icon: LibraryBig },
      { title: 'Copy Availability', sub: 'Track total vs. available institutional stock', icon: CheckCircle2 },
      { title: 'Circulation Records', sub: 'Inspect issued, due & returned student loans', icon: CalendarCheck },
      { title: 'Catalogue Filtering', sub: 'Fast lookup across titles and ISBN records', icon: BookOpenCheck },
    ],
  },
};

const PLATFORM_MODULES = [
  {
    title: 'Academic Structure & Offerings',
    role: 'Admin',
    icon: BookOpenCheck,
    bg: 'var(--primary-light)',
    color: 'var(--primary)',
    description:
      'Model the institution from departments and terms down to class cohorts, subjects, student enrolments, and faculty allocations.',
    bullets: ['Department & term schedules', 'Class sections & CR assignments', 'Faculty subject offerings'],
  },
  {
    title: 'Faculty & Student Directories',
    role: 'Admin',
    icon: Users,
    bg: 'var(--info-bg)',
    color: 'var(--info)',
    description:
      'Maintain verified student and faculty records with optional linked logins, archival status controls, and safe deletion checks.',
    bullets: ['Archive/restore with login sync', 'Password preservation on edits', 'Foreign-key dependency protection'],
  },
  {
    title: 'Attendance & Assignments',
    role: 'Faculty • Student',
    icon: CalendarCheck,
    bg: 'var(--success-bg)',
    color: 'var(--success)',
    description:
      'Conduct class-specific attendance recording and manage assignment lifecycles from publication to student submission and grading.',
    bullets: ['Offering-scoped class rosters', 'Date-indexed attendance logs', 'Evaluated marks & feedback'],
  },
  {
    title: 'Fee Management & Invoices',
    role: 'Admin • Student',
    icon: CircleDollarSign,
    bg: 'var(--warning-bg)',
    color: 'var(--warning)',
    description:
      'Generate categorized student fee invoices in ₹, record installment payments, and give students transparent balance visibility.',
    bullets: ['Active-student invoicing', 'Partial & full payment tracking', 'Real-time due calculations'],
  },
  {
    title: 'Library Catalogue & Issues',
    role: 'Librarian',
    icon: LibraryBig,
    bg: 'var(--primary-light)',
    color: 'var(--primary)',
    description:
      'Operate institutional book inventory with ISBN indexing, copy availability counts, and student circulation monitoring.',
    bullets: ['ISBN & title catalogue search', 'Total vs. available stock counts', 'Issue & return date records'],
  },
  {
    title: 'Labs, Facilities & Doubt Forum',
    role: 'Scoped • Campus',
    icon: Building2,
    bg: 'var(--info-bg)',
    color: 'var(--info)',
    description:
      'Track campus staff and facilities alongside scoped LAB_ACCESS equipment registers and CR-moderated student forums.',
    bullets: ['LAB_ACCESS gated lab hardware', 'Campus facilities & staff logs', 'Class-scoped Q&A forum'],
  },
];

const PORTAL_CARDS = [
  {
    role: 'ADMIN',
    title: 'Administration Portal',
    description:
      'Oversee institutional structure, manage faculty and student lifecycles, handle fees, configure accounts, and inspect audit history.',
  },
  {
    role: 'FACULTY',
    title: 'Faculty Portal',
    description:
      'Record attendance for assigned courses, publish and evaluate student assignments, and manage laboratory equipment when authorized.',
  },
  {
    role: 'STUDENT',
    title: 'Student Portal',
    description:
      'View attendance records, submit assignments, monitor fee invoices in ₹, inspect your institutional profile, and join class forums.',
  },
  {
    role: 'LIBRARIAN',
    title: 'Librarian Portal',
    description:
      'Maintain the college book catalogue, register new copies with ISBN verification, and monitor student issue circulation.',
  },
];

export function HomePage() {
  const { isAuthenticated, user, logout } = useAuth();
  const { isDark, toggleTheme } = useTheme();
  const navigate = useNavigate();
  const [selectedRole, setSelectedRole] = useState('ADMIN');

  const activePreview = ROLE_PREVIEWS[selectedRole];
  const dashboardPath = user?.role ? ROLE_DASHBOARDS[user.role] || '/dashboard' : '/login';

  const handleLogout = () => {
    logout();
    navigate('/', { replace: true });
  };

  return (
    <div className={styles.page}>
      {/* Navigation Bar */}
      <header className={styles.navbar}>
        <div className={styles.navInner}>
          <Link to="/" className={styles.brand}>
            <div className={styles.brandIcon}>
              <GraduationCap size={21} />
            </div>
            <div className={styles.brandText}>
              <span className={styles.brandTitle}>College IMS</span>
              <span className={styles.brandSubtitle}>Institute Management System</span>
            </div>
          </Link>

          <nav className={styles.navLinks} aria-label="Homepage sections">
            <a href="#modules" className={styles.navLink}>Modules</a>
            <a href="#portals" className={styles.navLink}>Role Portals</a>
            <a href="#security" className={styles.navLink}>Access &amp; Safety</a>
          </nav>

          <div className={styles.navActions}>
            <button
              type="button"
              className={styles.iconBtn}
              onClick={toggleTheme}
              aria-label={isDark ? 'Switch to light mode' : 'Switch to dark mode'}
              title={isDark ? 'Switch to light mode' : 'Switch to dark mode'}
            >
              {isDark ? <Sun size={18} /> : <Moon size={18} />}
            </button>

            {isAuthenticated && user ? (
              <>
                <Link to={dashboardPath} className="btn btn-primary" style={{ padding: '8px 16px', fontSize: '0.88rem' }}>
                  <LayoutDashboard size={16} />
                  <span>Dashboard</span>
                </Link>
                <button
                  type="button"
                  onClick={handleLogout}
                  className="btn btn-secondary"
                  style={{ padding: '8px 14px', fontSize: '0.88rem' }}
                >
                  <LogOut size={15} />
                  <span>Sign Out</span>
                </button>
              </>
            ) : (
              <Link to="/login" className="btn btn-primary" style={{ padding: '9px 18px', fontSize: '0.9rem' }}>
                <span>Login</span>
                <ArrowRight size={16} />
              </Link>
            )}
          </div>
        </div>
      </header>

      <main>
        {/* Hero Section */}
        <section className={styles.hero}>
          <div className={styles.heroGridBg} aria-hidden="true" />
          <div className={styles.shapePlaneOne} aria-hidden="true" />
          <div className={styles.shapePlaneTwo} aria-hidden="true" />

          <div className={styles.heroInner}>
            <div>
              <div className={styles.eyebrow}>
                <ShieldCheck size={15} />
                <span>Role-Based Academic &amp; Operations Platform</span>
              </div>

              <h1 className={styles.heroTitle}>
                Structured campus management for{' '}
                <span className={styles.heroHighlight}>every academic role.</span>
              </h1>

              <p className={styles.heroLead}>
                College IMS connects institutional administration, classroom teaching, student records,
                fee billing, and library circulation in one cohesive system backed by role-scoped authorization.
              </p>

              <div className={styles.heroCtas}>
                {isAuthenticated && user ? (
                  <Link to={dashboardPath} className={`btn btn-primary ${styles.heroCtaPrimary}`}>
                    <LayoutDashboard size={18} />
                    <span>Open {user.role} Dashboard</span>
                  </Link>
                ) : (
                  <Link to="/login" className={`btn btn-primary ${styles.heroCtaPrimary}`}>
                    <span>Portal Login</span>
                    <ArrowRight size={18} />
                  </Link>
                )}

                <a href="#modules" className={`btn btn-secondary ${styles.heroCtaSecondary}`}>
                  Explore Features
                </a>
              </div>

              <div className={styles.trustStrip}>
                <span className={styles.trustItem}>
                  <CheckCircle2 size={15} style={{ color: 'var(--success)' }} />
                  <span>4 Dedicated Role Portals</span>
                </span>
                <span className={styles.trustItem}>
                  <CheckCircle2 size={15} style={{ color: 'var(--success)' }} />
                  <span>PostgreSQL + Flyway Schema Integrity</span>
                </span>
                <span className={styles.trustItem}>
                  <CheckCircle2 size={15} style={{ color: 'var(--success)' }} />
                  <span>BCrypt &amp; Permission Enforcement</span>
                </span>
              </div>
            </div>

            {/* Interactive 3D-depth Role Preview Showcase */}
            <div className={styles.stage}>
              <div className={styles.stageCard} aria-label="Interactive role portal preview">
                <div className={styles.stageHeader}>
                  <div className={styles.windowDots} aria-hidden="true">
                    <span />
                    <span />
                    <span />
                  </div>
                  <span className="badge badge-primary">{activePreview.badge}</span>
                </div>

                <div className={styles.roleTabs} role="tablist" aria-label="Select portal role preview">
                  {Object.keys(ROLE_PREVIEWS).map((roleKey) => (
                    <button
                      key={roleKey}
                      type="button"
                      role="tab"
                      aria-selected={selectedRole === roleKey}
                      className={`${styles.roleTab} ${selectedRole === roleKey ? styles.roleTabActive : ''}`}
                      onClick={() => setSelectedRole(roleKey)}
                    >
                      {roleKey.charAt(0) + roleKey.slice(1).toLowerCase()}
                    </button>
                  ))}
                </div>

                <h2 className={styles.previewHeadline}>{activePreview.headline}</h2>
                <p className={styles.previewDesc}>{activePreview.description}</p>

                <div className={styles.previewCapabilities}>
                  {activePreview.tiles.map((tile) => {
                    const TileIcon = tile.icon;
                    return (
                      <div key={tile.title} className={styles.previewTile}>
                        <div className={styles.previewTileIcon}>
                          <TileIcon size={16} />
                        </div>
                        <div>
                          <div className={styles.previewTileTitle}>{tile.title}</div>
                          <div className={styles.previewTileSub}>{tile.sub}</div>
                        </div>
                      </div>
                    );
                  })}
                </div>
              </div>

              <div className={styles.floatingBadge}>
                <Lock size={15} style={{ color: 'var(--primary)' }} />
                <span>Backend-enforced access control</span>
              </div>
            </div>
          </div>
        </section>

        {/* Functional Modules Section */}
        <section id="modules" className={styles.section}>
          <div className={styles.sectionHeader}>
            <div className={styles.sectionEyebrow}>Supported Modules</div>
            <h2 className={styles.sectionTitle}>Built around real institutional workflows</h2>
            <p className={styles.sectionSubtitle}>
              Every capability listed below runs directly on the IMS REST API and relational PostgreSQL database.
            </p>
          </div>

          <div className={styles.moduleGrid}>
            {PLATFORM_MODULES.map((mod) => {
              const ModIcon = mod.icon;
              return (
                <article key={mod.title} className={styles.moduleCard}>
                  <div className={styles.moduleTop}>
                    <div
                      className={styles.moduleIcon}
                      style={{ backgroundColor: mod.bg, color: mod.color }}
                    >
                      <ModIcon size={21} />
                    </div>
                    <span className="badge badge-primary">{mod.role}</span>
                  </div>

                  <h3 className={styles.moduleTitle}>{mod.title}</h3>
                  <p className={styles.moduleDesc}>{mod.description}</p>

                  <ul className={styles.moduleList}>
                    {mod.bullets.map((bullet) => (
                      <li key={bullet}>
                        <CheckCircle2 size={14} style={{ color: 'var(--success)', flexShrink: 0 }} />
                        <span>{bullet}</span>
                      </li>
                    ))}
                  </ul>
                </article>
              );
            })}
          </div>
        </section>

        {/* Role-Based Portals Band */}
        <section id="portals" className={styles.portalsBand}>
          <div className={styles.section}>
            <div className={styles.sectionHeader}>
              <div className={styles.sectionEyebrow}>Role Portals</div>
              <h2 className={styles.sectionTitle}>Focused workspaces with strict role boundaries</h2>
              <p className={styles.sectionSubtitle}>
                Users sign in through one unified login flow and are routed directly to the portal matching their institutional credentials.
              </p>
            </div>

            <div className={styles.portalGrid}>
              {PORTAL_CARDS.map((card) => (
                <div key={card.role} className={styles.portalCard}>
                  <div>
                    <span className="badge badge-primary">{card.role}</span>
                  </div>
                  <h3 className={styles.portalRole}>{card.title}</h3>
                  <p className={styles.portalDesc}>{card.description}</p>
                  <Link
                    to={isAuthenticated && user?.role === card.role ? ROLE_DASHBOARDS[card.role] : '/login'}
                    className={styles.navLink}
                    style={{ display: 'inline-flex', alignItems: 'center', gap: '6px', padding: 0, color: 'var(--primary)', fontWeight: 600 }}
                  >
                    <span>
                      {isAuthenticated && user?.role === card.role ? 'Go to Portal' : 'Sign in to Portal'}
                    </span>
                    <ArrowRight size={15} />
                  </Link>
                </div>
              ))}
            </div>
          </div>
        </section>

        {/* Access & Data Safety Section */}
        <section id="security" className={styles.section}>
          <div className={styles.securityCard}>
            <div>
              <div className={styles.sectionEyebrow}>Security &amp; Data Integrity</div>
              <h2 className={styles.sectionTitle}>Designed to protect academic history and portal credentials</h2>
              <p className={styles.sectionSubtitle} style={{ marginBottom: '22px' }}>
                Protected routes and institutional records are verified on both the client router and Spring Security API endpoints.
              </p>

              <div className={styles.securityPoints}>
                <div className={styles.securityPoint}>
                  <Lock size={18} style={{ color: 'var(--primary)', flexShrink: 0, marginTop: '2px' }} />
                  <span>
                    <strong>Backend Authorization:</strong> Every `/api/admin/**`, `/api/faculty/**`, `/api/student/**`,
                    and `/api/librarian/**` route enforces role &amp; `LAB_ACCESS` checks via `@PreAuthorize`.
                  </span>
                </div>
                <div className={styles.securityPoint}>
                  <ShieldCheck size={18} style={{ color: 'var(--success)', flexShrink: 0, marginTop: '2px' }} />
                  <span>
                    <strong>Safe Record Archival:</strong> Deactivating a student or faculty record disables sign-in while
                    preserving historical attendance, marks, fees, and library records.
                  </span>
                </div>
              </div>
            </div>

            <div className={styles.securityBox}>
              <h3 style={{ margin: 0, fontSize: '1.1rem', color: 'var(--text-primary)' }}>
                Ready to access your campus workspace?
              </h3>
              <p style={{ margin: 0, fontSize: '0.88rem', color: 'var(--text-secondary)', lineHeight: 1.55 }}>
                Proceed to the institutional login page with your Admin, Faculty, Student, or Librarian credentials.
              </p>
              <div>
                <Link to={isAuthenticated && user ? dashboardPath : '/login'} className="btn btn-primary">
                  <span>{isAuthenticated && user ? `Continue as ${user.username}` : 'Proceed to Login'}</span>
                  <ArrowRight size={16} />
                </Link>
              </div>
            </div>
          </div>
        </section>
      </main>

      {/* Footer */}
      <footer className={styles.footer}>
        <div className={styles.footerInner}>
          <div className={styles.brand}>
            <div className={styles.brandIcon} style={{ width: '32px', height: '32px' }}>
              <GraduationCap size={17} />
            </div>
            <div>
              <div className={styles.brandTitle} style={{ fontSize: '0.95rem' }}>College IMS</div>
              <div className={styles.footerMeta}>Institute Management System</div>
            </div>
          </div>

          <div className={styles.footerLinks}>
            <a href="#modules" className={styles.footerLink}>Modules</a>
            <a href="#portals" className={styles.footerLink}>Role Portals</a>
            <a href="#security" className={styles.footerLink}>Security</a>
            <Link to="/login" className={styles.footerLink}>Portal Login</Link>
          </div>

          <div className={styles.footerMeta}>
            Role-based academic &amp; operational portal
          </div>
        </div>
      </footer>
    </div>
  );
}
