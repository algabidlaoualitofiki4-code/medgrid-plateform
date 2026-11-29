import { useEffect, useState } from 'react';
import { NavLink, Outlet, useNavigate } from 'react-router-dom';
import { httpClientEvents } from '../controllers/httpClient';
import { useAuth } from '../controllers/AuthContext';
import { ProblemAlert } from './ProblemAlert';

const navigation = [
  { label: 'Admissions', path: '/admissions', roles: ['ACCUEIL', 'MEDECIN', 'ADMIN'] },
  { label: 'Planning', path: '/planning', roles: ['ACCUEIL', 'MEDECIN', 'INFIRMIER', 'ADMIN'] },
  { label: 'Télémétrie', path: '/telemetry', roles: ['MEDECIN', 'INFIRMIER', 'ADMIN'] },
  { label: 'Facturation', path: '/billing', roles: ['FACTURATION', 'ADMIN'] },
  { label: 'Système', path: '/system', roles: ['ADMIN'] },
];

export function AppShell() {
  const { user, hasRole, logout } = useAuth();
  const navigate = useNavigate();
  const [correlationId, setCorrelationId] = useState('—');
  const [problem, setProblem] = useState(null);

  useEffect(() => {
    const updateCorrelationId = (event) => {
      if (event instanceof CustomEvent && typeof event.detail === 'string') {
        setCorrelationId(event.detail);
      }
    };
    const updateProblem = (event) => {
      if (event instanceof CustomEvent) {
        setProblem(event.detail);
      }
    };
    window.addEventListener(httpClientEvents.correlationId, updateCorrelationId);
    window.addEventListener(httpClientEvents.apiError, updateProblem);
    return () => {
      window.removeEventListener(httpClientEvents.correlationId, updateCorrelationId);
      window.removeEventListener(httpClientEvents.apiError, updateProblem);
    };
  }, []);

  const signOut = async () => {
    await logout();
    navigate('/login', { replace: true });
  };

  return (
    <div className="app-shell">
      <aside className="sidebar">
        <div className="brand">
          <span className="brand-mark">M</span>
          <span>MedGrid</span>
        </div>
        <p className="sidebar-label">ESPACE CLINIQUE</p>
        <nav aria-label="Navigation principale">
          {navigation
            .filter((item) => hasRole(...item.roles))
            .map((item) => (
              <NavLink
                key={item.path}
                to={item.path}
                className={({ isActive }) => (isActive ? 'nav-link active' : 'nav-link')}
              >
                {item.label}
              </NavLink>
            ))}
        </nav>
        <div className="sidebar-footer">Plateforme de coordination hospitalière</div>
      </aside>

      <div className="main-column">
        <header className="topbar">
          <div className="user-summary">
            <span className="user-avatar">{user?.fullName.charAt(0).toUpperCase()}</span>
            <span>
              <strong>{user?.fullName}</strong>
              <small>{user?.roles.join(' · ')}</small>
            </span>
          </div>
          <div className="topbar-actions">
            <span className="correlation-label">
              Correlation <code>{correlationId}</code>
            </span>
            <button className="button button-quiet" onClick={() => void signOut()}>
              Déconnexion
            </button>
          </div>
        </header>
        <main className="page-content">
          <ProblemAlert error={problem} />
          <Outlet />
        </main>
      </div>
    </div>
  );
}
