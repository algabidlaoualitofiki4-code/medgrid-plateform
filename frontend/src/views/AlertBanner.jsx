import { useEffect, useState } from 'react';
import { acknowledgeAlert, listAlerts, openAlertStream } from '../controllers/alertsController';
import { useAuth } from '../controllers/AuthContext';

const labels = {
  CRITIQUE: 'Critique',
  ALERTE: 'Alerte',
  INFO: 'Info',
};

export function AlertBanner() {
  const { hasRole } = useAuth();
  const canSee = hasRole('MEDECIN', 'INFIRMIER', 'ADMIN');
  const canAck = hasRole('INFIRMIER');
  const [alerts, setAlerts] = useState([]);
  const [status, setStatus] = useState('connecting');

  useEffect(() => {
    if (!canSee) return undefined;
    let active = true;
    listAlerts()
      .then((list) => {
        if (active) setAlerts(list.filter((a) => a.statut !== 'RESOLUE'));
      })
      .catch(() => {});
    const stop = openAlertStream({
      onStatus: (s) => active && setStatus(s),
      onAlert: (a) =>
        setAlerts((current) => {
          const rest = current.filter((x) => x.id !== a.id);
          return a.statut === 'RESOLUE' ? rest : [a, ...rest];
        }),
    });
    return () => {
      active = false;
      stop();
    };
  }, [canSee]);

  if (!canSee) return null;

  const acknowledge = async (id) => {
    try {
      const updated = await acknowledgeAlert(id);
      setAlerts((current) => current.map((a) => (a.id === id ? updated : a)));
    } catch { /* l'erreur est affichée par ProblemAlert */ }
  };

  return (
    <section className="surface-card" aria-label="Alertes cliniques">
      {status === 'disconnected' && (
        <p role="alert" style={{ color: '#b45309', fontWeight: 600 }}>
          Flux d'alertes interrompu, reconnexion en cours…
        </p>
      )}
      <h2>Alertes en direct ({alerts.length})</h2>
      {alerts.length === 0 && <p>Aucune alerte active.</p>}
      <ul style={{ listStyle: 'none', padding: 0, margin: 0, display: 'grid', gap: 8 }}>
        {alerts.map((a) => (
          <li
            key={a.id}
            style={{
              display: 'flex',
              justifyContent: 'space-between',
              alignItems: 'center',
              padding: '8px 12px',
              borderRadius: 8,
              border: `1px solid ${a.gravite === 'CRITIQUE' ? '#dc2626' : '#d97706'}`,
            }}
          >
            <span>
              <strong>{labels[a.gravite] || a.gravite}</strong> · Lit {a.bedId} · {a.regle} ({a.valeur})
              {' · '}
              {a.statut === 'ACQUITTEE' ? `acquittée par ${a.acquitteePar}` : 'ouverte'}
            </span>
            {canAck && a.statut === 'OUVERTE' && (
              <button className="button button-secondary" type="button" onClick={() => acknowledge(a.id)}>
                Acquitter
              </button>
            )}
          </li>
        ))}
      </ul>
    </section>
  );
}