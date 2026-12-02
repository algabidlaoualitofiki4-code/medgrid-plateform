import { NavLink } from 'react-router-dom';
import { Icon } from './Icon';

const moduleDetails = {
  Admissions: {
    icon: 'clipboard',
    description: 'Suivi des admissions et coordination de l’accueil des patients.',
  },
  Planning: {
    icon: 'calendar',
    description: 'Organisation des rendez-vous et des ressources de soins.',
  },
  Télémétrie: {
    icon: 'activity',
    description: 'Vue de surveillance des constantes et des alertes.',
  },
  Facturation: {
    icon: 'receipt',
    description: 'Suivi administratif des dossiers de facturation.',
  },
};

export function ModulePlaceholder({ title }) {
  const details = moduleDetails[title] || {
    icon: 'grid',
    description: 'Espace de travail MedGrid.',
  };

  return (
    <section className="module-page">
      <header className="page-heading">
        <div>
          <p className="eyebrow">ESPACE MEDGRID</p>
          <h1>{title}</h1>
          <p>{details.description}</p>
        </div>
        <span className="heading-mark"><Icon name={details.icon} size={23} /></span>
      </header>
      <div className="kpi-grid module-kpi-grid">
        {['Indicateur principal', 'Éléments en attente', 'Dernière mise à jour'].map((label, index) => (
          <article className="kpi-card" key={label}>
            <span className="kpi-icon"><Icon name={index === 0 ? details.icon : index === 1 ? 'activity' : 'check'} size={19} /></span>
            <div><span className="kpi-label">{label}</span><strong className="kpi-value">—</strong></div>
            <span className="kpi-note">Données indisponibles</span>
          </article>
        ))}
      </div>
      <section className="surface-card module-empty-card">
        <div className="dashboard-section-heading">
          <div>
            <h2>Vue opérationnelle</h2>
            <p>Les données de ce module ne sont pas encore reliées à l’interface.</p>
          </div>
          <span className="status-badge status-pending">En préparation</span>
        </div>
        <div className="module-empty-state">
          <span className="activity-empty-icon"><Icon name={details.icon} size={21} /></span>
          <strong>Aucune donnée à afficher</strong>
          <p>Les indicateurs et les listes apparaîtront ici lorsque le service sera connecté.</p>
          <NavLink className="button button-secondary" to="/dashboard">
            <Icon name="arrowRight" size={16} />
            Retour au tableau de bord
          </NavLink>
        </div>
      </section>
    </section>
  );
}
