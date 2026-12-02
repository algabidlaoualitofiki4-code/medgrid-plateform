import { useEffect, useMemo, useState } from 'react';
import { NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom';
import { httpClientEvents } from '../controllers/httpClient';
import { useAuth } from '../controllers/AuthContext';
import { Icon } from './Icon';
import MedGridSerpentLogo from './MedGridSerpentLogo';
import { ProblemAlert } from './ProblemAlert';

const navigation = [
  {
    label: 'Tableau de bord',
    path: '/dashboard',
    roles: ['ACCUEIL', 'MEDECIN', 'INFIRMIER', 'FACTURATION', 'ADMIN'],
    icon: 'grid',
  },
  { label: 'Admissions', path: '/admissions', roles: ['ACCUEIL', 'MEDECIN', 'ADMIN'], icon: 'clipboard' },
  {
    label: 'Planning',
    path: '/planning',
    roles: ['ACCUEIL', 'MEDECIN', 'INFIRMIER', 'ADMIN'],
    icon: 'calendar',
  },
  { label: 'Télémétrie', path: '/telemetry', roles: ['MEDECIN', 'INFIRMIER', 'ADMIN'], icon: 'activity' },
  { label: 'Facturation', path: '/billing', roles: ['FACTURATION', 'ADMIN'], icon: 'receipt' },
  { label: 'Système', path: '/system', roles: ['ADMIN'], icon: 'settings' },
];

const roleLabels = {
  ACCUEIL: 'Accueil',
  MEDECIN: 'Médecin',
  INFIRMIER: 'Infirmier',
  FACTURATION: 'Facturation',
  ADMIN: 'Administrateur',
};

export function AppShell() {
  const { user, hasRole, logout } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [correlationId, setCorrelationId] = useState('—');
  const [problem, setProblem] = useState(null);
  const [isDark, setIsDark] = useState(() => window.localStorage.getItem('medgrid.theme') === 'dark');
  const [search, setSearch] = useState('');
  const availableNavigation = useMemo(
    () => navigation.filter((item) => hasRole(...item.roles)),
    [hasRole],
  );
  const searchResults = search.trim()
    ? availableNavigation.filter((item) =>
        item.label.toLowerCase().includes(search.trim().toLowerCase()),
      )
    : [];
  const currentPage = availableNavigation.find((item) => item.path === location.pathname);

  useEffect(() => {
    document.documentElement.dataset.theme = isDark ? 'dark' : 'light';
    window.localStorage.setItem('medgrid.theme', isDark ? 'dark' : 'light');
  }, [isDark]);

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
          <MedGridSerpentLogo className="brand-logo" />
          <span>MedGrid</span>
        </div>
        <p className="sidebar-label">ESPACE CLINIQUE</p>
        <nav aria-label="Navigation principale">
          {availableNavigation.map((item) => (
            <NavLink
              key={item.path}
              to={item.path}
              aria-label={item.label}
              className={({ isActive }) => (isActive ? 'nav-link active' : 'nav-link')}
            >
              <Icon name={item.icon} size={18} />
              <span>{item.label}</span>
            </NavLink>
          ))}
        </nav>
        <div className="sidebar-footer">
          <span className="status-dot" />
          Environnement sécurisé
        </div>
      </aside>

      <div className="main-column">
        <header className="topbar">
          <div className="topbar-context">
            <p className="topbar-kicker">ESPACE CLINIQUE</p>
            <strong>{currentPage?.label || 'MedGrid'}</strong>
          </div>
          <div className="topbar-search">
            <Icon name="search" size={17} />
            <input
              type="search"
              aria-label="Rechercher un espace"
              placeholder="Rechercher un espace…"
              value={search}
              onChange={(event) => setSearch(event.target.value)}
              onKeyDown={(event) => {
                if (event.key === 'Enter' && searchResults[0]) {
                  navigate(searchResults[0].path);
                  setSearch('');
                }
                if (event.key === 'Escape') setSearch('');
              }}
            />
            {searchResults.length > 0 && (
              <div className="search-results" role="listbox" aria-label="Espaces disponibles">
                {searchResults.map((item) => (
                  <button
                    type="button"
                    role="option"
                    aria-selected="false"
                    key={item.path}
                    onClick={() => {
                      navigate(item.path);
                      setSearch('');
                    }}
                  >
                    <Icon name={item.icon} size={16} />
                    {item.label}
                    <Icon name="arrowRight" size={15} />
                  </button>
                ))}
              </div>
            )}
          </div>
          <div className="user-summary">
            <span className="user-avatar">{user?.fullName?.trim().charAt(0).toUpperCase() || <Icon name="user" />}</span>
            <span>
              <strong>{user?.fullName || user?.username}</strong>
              <small>{(user?.roles || []).map((role) => roleLabels[role] || role).join(' · ')}</small>
            </span>
            <span className="role-pill">{user?.roles?.[0] ? roleLabels[user.roles[0]] || user.roles[0] : 'Utilisateur'}</span>
          </div>
          <div className="topbar-actions">
            <span className="correlation-label" title={`Identifiant de corrélation : ${correlationId}`}>
              ID <code>{correlationId}</code>
            </span>
            <button
              className="icon-button theme-toggle"
              type="button"
              onClick={() => setIsDark((dark) => !dark)}
              aria-label={isDark ? 'Activer le thème clair' : 'Activer le thème sombre'}
              title={isDark ? 'Thème clair' : 'Thème sombre'}
            >
              <Icon name={isDark ? 'sun' : 'moon'} size={18} />
            </button>
            <button
              className="button button-quiet signout-button"
              type="button"
              aria-label="Se déconnecter"
              title="Se déconnecter"
              onClick={() => void signOut()}
            >
              <Icon name="logout" size={16} />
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
