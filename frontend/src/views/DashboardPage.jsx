import { useMemo, useState } from 'react';
import { NavLink } from 'react-router-dom';
import { useAuth } from '../controllers/AuthContext';
import { Icon } from './Icon';

const modules = [
  { label: 'Admissions', path: '/admissions', icon: 'clipboard', group: 'soins', description: 'Parcours patient et accueil', roles: ['ACCUEIL', 'MEDECIN', 'ADMIN'] },
  { label: 'Planning', path: '/planning', icon: 'calendar', group: 'soins', description: 'Organisation des rendez-vous', roles: ['ACCUEIL', 'MEDECIN', 'INFIRMIER', 'ADMIN'] },
  { label: 'Télémétrie', path: '/telemetry', icon: 'activity', group: 'soins', description: 'Surveillance des constantes', roles: ['MEDECIN', 'INFIRMIER', 'ADMIN'] },
  { label: 'Alertes', path: '/alerts', icon: 'activity', group: 'soins', description: 'Événements cliniques et acquittement', roles: ['MEDECIN', 'INFIRMIER', 'ADMIN'] },
  { label: 'Simulateur', path: '/simulator', icon: 'settings', group: 'gestion', description: 'Pilotage des dispositifs de test', roles: ['ADMIN'] },
  { label: 'Couverture', path: '/insurance', icon: 'shield', group: 'gestion', description: 'Vérification de couverture mutuelle', roles: ['FACTURATION', 'ADMIN'] },
  { label: 'Facturation', path: '/billing', icon: 'receipt', group: 'gestion', description: 'Suivi administratif', roles: ['FACTURATION', 'ADMIN'] },
  { label: 'Audit', path: '/audit', icon: 'clipboard', group: 'gestion', description: 'Traçabilité des accès', roles: ['ADMIN'] },
  { label: 'Système', path: '/system', icon: 'settings', group: 'gestion', description: 'Gestion des comptes MedGrid', roles: ['ADMIN'] },
];

const roleLabels = {
  ACCUEIL: 'Accueil',
  MEDECIN: 'Médecin',
  INFIRMIER: 'Infirmier',
  FACTURATION: 'Facturation',
  ADMIN: 'Administrateur',
};

const filters = [
  { label: 'Tous les espaces', value: 'all' },
  { label: 'Soins', value: 'soins' },
  { label: 'Gestion', value: 'gestion' },
];

export function DashboardPage() {
  const { user, hasRole } = useAuth();
  const [filter, setFilter] = useState('all');
  const isAdmin = hasRole('ADMIN');
  const currentDate = new Date();
  const today = new Intl.DateTimeFormat('fr-FR', {
    weekday: 'long',
    day: 'numeric',
    month: 'long',
  }).format(currentDate);
  const availableModules = useMemo(
    () => modules.filter((item) => hasRole(...item.roles)),
    [hasRole],
  );
  const visibleModules = filter === 'all'
    ? availableModules
    : availableModules.filter((item) => item.group === filter);
  const roles = Array.isArray(user?.roles) ? user.roles : [];

  return (
    <section className="dashboard-page">
      <header className="page-heading dashboard-heading">
        <div>
          <p className="eyebrow">VOTRE ESPACE DE TRAVAIL</p>
          <h1>Bonjour{user?.fullName ? `, ${user.fullName.split(' ')[0]}` : ''}</h1>
          <p>Retrouvez les espaces MedGrid accessibles selon vos habilitations.</p>
        </div>
        {isAdmin ? (
          <NavLink className="dashboard-quick-action" to="/system">
            <span className="dashboard-quick-icon"><Icon name="settings" size={17} /></span>
            <span><small>Accès rapide</small><strong>Gestion des comptes</strong></span>
            <Icon name="arrowRight" size={16} />
          </NavLink>
        ) : (
          <time className="dashboard-date" dateTime={currentDate.toISOString().slice(0, 10)}>
            {today}
          </time>
        )}
      </header>

      <div className="kpi-grid" aria-label="Résumé de votre espace">
        <article className="kpi-card">
          <span className="kpi-icon"><Icon name="grid" size={19} /></span>
          <div><span className="kpi-label">Espaces disponibles</span><strong className="kpi-value">{availableModules.length}</strong></div>
          <span className="kpi-note">Selon vos accès</span>
        </article>
        <article className="kpi-card">
          <span className="kpi-icon"><Icon name="shield" size={19} /></span>
          <div><span className="kpi-label">Rôles attribués</span><strong className="kpi-value">{roles.length}</strong></div>
          <span className="kpi-note">{roles.map((role) => roleLabels[role] || role).join(' · ') || 'Aucun rôle'}</span>
        </article>
        <article className="kpi-card">
          <span className="kpi-icon kpi-icon-success"><Icon name="check" size={19} /></span>
          <div><span className="kpi-label">État de session</span><strong className="kpi-value kpi-state">Connecté</strong></div>
          <span className="status-badge status-active">Session active</span>
        </article>
      </div>

      <div className="dashboard-grid">
        <section className="surface-card dashboard-modules" aria-labelledby="modules-heading">
          <div className="dashboard-section-heading">
            <div>
              <h2 id="modules-heading">Espaces MedGrid</h2>
              <p>Ouvrez un module disponible pour votre profil.</p>
            </div>
            <div className="filter-pills" role="group" aria-label="Filtrer les espaces">
              {filters.map((item) => (
                <button
                  type="button"
                  key={item.value}
                  className={filter === item.value ? 'filter-pill active' : 'filter-pill'}
                  aria-pressed={filter === item.value}
                  onClick={() => setFilter(item.value)}
                >
                  {item.label}
                </button>
              ))}
            </div>
          </div>
          {visibleModules.length ? (
            <div className="dashboard-table-wrap">
              <table className="dashboard-table">
                <thead>
                  <tr><th scope="col">Espace</th><th scope="col">Pôle</th><th scope="col">Accès</th><th scope="col"><span className="visually-hidden">Action</span></th></tr>
                </thead>
                <tbody>
                  {visibleModules.map((item) => (
                    <tr key={item.path}>
                      <td>
                        <span className="table-module">
                          <span className="module-icon"><Icon name={item.icon} size={18} /></span>
                          <span className="module-copy"><strong>{item.label}</strong><small>{item.description}</small></span>
                        </span>
                      </td>
                      <td><span className="module-group">{item.group === 'soins' ? 'Soins' : 'Gestion'}</span></td>
                      <td><span className="status-badge status-available">Disponible</span></td>
                      <td><NavLink className="table-action" to={item.path}>Ouvrir <Icon name="arrowRight" size={15} /></NavLink></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ) : (
            <div className="empty-state">Aucun espace dans cette catégorie pour votre profil.</div>
          )}
        </section>

        <aside className="surface-card dashboard-activity" aria-labelledby="activity-heading">
          <div className="dashboard-section-heading">
            <div>
              <h2 id="activity-heading">À suivre</h2>
              <p>Activité et éléments nécessitant votre attention.</p>
            </div>
            <span className="section-icon"><Icon name="activity" size={18} /></span>
          </div>
          <div className="activity-empty">
            <span className="activity-empty-icon"><Icon name="check" size={20} /></span>
            <strong>Tout est prêt</strong>
            <p>Aucune activité récente n’est encore disponible dans ce tableau de bord.</p>
          </div>
          <div className="dashboard-access">
            <span className="user-avatar"><Icon name="user" size={18} /></span>
            <span><small>Connecté en tant que</small><strong>{user?.fullName || user?.username}</strong></span>
          </div>
        </aside>
      </div>
    </section>
  );
}
