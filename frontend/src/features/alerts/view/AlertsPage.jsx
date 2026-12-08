import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { useAuth } from '../../../controllers/AuthContext';
import { acknowledgeAlert, consumeAlertStream, getAlerts } from '../controller/alertController';
import { alertTone, ALERT_SEVERITIES, ALERT_STATUSES, isOpenAlert } from '../model/alertModel';
import { ConfirmAction } from '../../../shared/ui/ConfirmAction';
import { EmptyState, LoadingState } from '../../../shared/ui/AsyncState';
import { ProblemAlert } from '../../../views/ProblemAlert';
import { USE_MOCKS } from '../../../shared/config/env';
import { useSelectedUnit } from '../../../shared/config/unitScope';

function alertTimestamp(alert) {
  const date = new Date(alert.createdAt);
  return Number.isNaN(date.getTime()) ? '—' : new Intl.DateTimeFormat('fr-FR', {
    dateStyle: 'medium',
    timeStyle: 'short',
  }).format(date);
}

export function AlertsPage() {
  const { user } = useAuth();
  const [selectedUnit] = useSelectedUnit();
  const [alerts, setAlerts] = useState([]);
  const [statusFilter, setStatusFilter] = useState('');
  const [severityFilter, setSeverityFilter] = useState('');
  const [search, setSearch] = useState('');
  const [streamState, setStreamState] = useState('connecting');
  const [loading, setLoading] = useState(true);
  const [busyId, setBusyId] = useState(null);
  const [error, setError] = useState(null);
  const lastEventId = useRef('');

  const upsertAlert = useCallback((alert, eventId = '') => {
    if (!alert?.id) return;
    const id = String(alert.id);
    if (eventId) lastEventId.current = eventId;
    setAlerts((current) => {
      const without = current.filter((item) => String(item.id) !== id);
      return [alert, ...without].sort((a, b) => new Date(b.createdAt) - new Date(a.createdAt));
    });
  }, []);

  const refresh = useCallback(async (signal) => {
    try {
      const result = await getAlerts('', { signal });
      if (!Array.isArray(result)) throw new Error('Le service alertes n’a pas retourné une liste.');
      const sorted = [...result].sort((a, b) => new Date(b.createdAt) - new Date(a.createdAt));
      setAlerts(sorted);
      if (!lastEventId.current && sorted[0]?.id) lastEventId.current = String(sorted[0].id);
      setError(null);
    } catch (requestError) {
      if (requestError?.name !== 'AbortError') setError(requestError);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    const controller = new AbortController();
    void refresh(controller.signal);
    return () => controller.abort();
  }, [refresh]);

  useEffect(() => {
    let active = true;
    let reconnectTimer;
    let pollTimer;
    let streamController;
    let attempt = 0;

    const pollWhenDisconnected = () => {
      if (!active || streamState === 'connected' || pollTimer) return;
      pollTimer = window.setInterval(() => void refresh(), 15000);
    };

    if (USE_MOCKS) {
      setStreamState('reconnecting');
      pollTimer = window.setInterval(() => void refresh(), 15000);
      return () => {
        active = false;
        if (pollTimer) window.clearInterval(pollTimer);
      };
    }

    const scheduleReconnect = () => {
      if (!active) return;
      pollWhenDisconnected();
      const delay = Math.min(30000, 500 * (2 ** Math.min(attempt, 6)));
      attempt += 1;
      reconnectTimer = window.setTimeout(connect, delay);
    };

    const connect = async () => {
      if (!active) return;
      streamController = new AbortController();
      setStreamState('connecting');
      try {
        await consumeAlertStream({
          signal: streamController.signal,
          lastEventId: lastEventId.current,
          onConnected: () => {
            if (!active) return;
            attempt = 0;
            setStreamState('connected');
            if (pollTimer) window.clearInterval(pollTimer);
            pollTimer = null;
          },
          onAlert: upsertAlert,
        });
        if (active && !streamController.signal.aborted) {
          setStreamState('reconnecting');
          scheduleReconnect();
        }
      } catch (streamError) {
        if (!active || streamController.signal.aborted) return;
        setStreamState('reconnecting');
        setError(streamError);
        scheduleReconnect();
      }
    };

    void connect();
    return () => {
      active = false;
      streamController?.abort();
      window.clearTimeout(reconnectTimer);
      if (pollTimer) window.clearInterval(pollTimer);
    };
  }, [refresh, upsertAlert]);

  const visibleAlerts = useMemo(() => alerts.filter((alert) => {
    const query = search.trim().toLowerCase();
    const matchesText = !query || [alert.bedId, alert.patientId, alert.type, alert.regle]
      .some((value) => String(value || '').toLowerCase().includes(query));
    return matchesText
      && (!selectedUnit || String(alert.bedId || '').startsWith(`${selectedUnit}-`))
      && (!statusFilter || alert.statut === statusFilter)
      && (!severityFilter || alert.gravite === severityFilter);
  }), [alerts, search, selectedUnit, severityFilter, statusFilter]);

  const acknowledge = async (alert) => {
    setBusyId(alert.id);
    setError(null);
    try {
      const updated = await acknowledgeAlert(alert.id);
      upsertAlert(updated);
    } catch (requestError) {
      setError(requestError);
    } finally {
      setBusyId(null);
    }
  };

  const openCount = alerts.filter(isOpenAlert).length;
  const streamLabel = streamState === 'connected'
    ? 'Flux SSE connecté'
    : streamState === 'connecting'
      ? 'Connexion au flux…'
      : 'Reconnexion · interrogation de secours active';

  return (
    <section className="clinical-page" aria-labelledby="alerts-title">
      <header className="clinical-heading">
        <div>
          <p className="clinical-eyebrow">Surveillance des événements</p>
          <h1 id="alerts-title">Alertes cliniques</h1>
          <p>Flux SSE avec reprise par Last-Event-ID, déduplication et interrogation de secours.</p>
        </div>
        <span className={`network-indicator ${streamState === 'connected' ? '' : 'is-offline'}`} aria-live="polite">{streamLabel}</span>
      </header>
      <ProblemAlert error={error} onRetry={() => void refresh()} />

      <div className="ui-metric-grid">
        <div className="ui-metric"><span>Alertes reçues</span><strong>{alerts.length}</strong></div>
        <div className="ui-metric"><span>À acquitter</span><strong>{openCount}</strong></div>
        <div className="ui-metric"><span>Flux</span><strong>{streamState === 'connected' ? 'Actif' : 'Secours'}</strong></div>
      </div>

      <section className="clinical-card">
        <div className="clinical-toolbar">
          <div className="clinical-field"><label htmlFor="alert-search">Recherche lit, patient ou mesure</label><input id="alert-search" value={search} onChange={(event) => setSearch(event.target.value)} /></div>
          <div className="clinical-field"><label htmlFor="alert-status">Statut</label><select id="alert-status" value={statusFilter} onChange={(event) => setStatusFilter(event.target.value)}><option value="">Tous</option>{ALERT_STATUSES.map((status) => <option key={status} value={status}>{status}</option>)}</select></div>
          <div className="clinical-field"><label htmlFor="alert-severity">Gravité</label><select id="alert-severity" value={severityFilter} onChange={(event) => setSeverityFilter(event.target.value)}><option value="">Toutes</option>{ALERT_SEVERITIES.map((severity) => <option key={severity} value={severity}>{severity}</option>)}</select></div>
          <button className="ui-button ui-button-secondary" type="button" disabled={loading} onClick={() => void refresh()}>Actualiser</button>
        </div>
      </section>

      <section className="clinical-card">
        <div className="clinical-card-heading"><div><h2>Événements</h2><p>{visibleAlerts.length} alerte(s) affichée(s).</p></div></div>
        {loading ? <LoadingState label="Chargement des alertes" /> : visibleAlerts.length ? (
          <div className="ui-table-wrap">
            <table className="ui-table">
              <thead><tr><th>Heure</th><th>Lit / patient</th><th>Constante</th><th>Valeur</th><th>Gravité</th><th>Statut</th><th>Action</th></tr></thead>
              <tbody>{visibleAlerts.map((alert) => (
                <tr key={alert.id}>
                  <td>{alertTimestamp(alert)}</td>
                  <td><strong>{alert.bedId}</strong><small className="alert-patient">{alert.patientId || 'Patient non associé'}</small></td>
                  <td>{alert.type}<small className="alert-patient">{alert.regle}</small></td>
                  <td className="clinical-number">{alert.valeur}</td>
                  <td><span className={`ui-badge ui-badge-${alertTone(alert.gravite)}`}>{alert.gravite}</span></td>
                  <td><span className={`ui-badge ${alert.statut === 'OUVERTE' ? 'ui-badge-danger' : 'ui-badge-success'}`}>{alert.statut}</span></td>
                  <td>{isOpenAlert(alert) ? (
                    <ConfirmAction
                      busy={busyId === alert.id}
                      title="Acquitter cette alerte ?"
                      detail={`L’acquittement sera attribué au compte ${user?.username || 'connecté'}.`}
                      confirmLabel="Acquitter"
                      onConfirm={() => acknowledge(alert)}
                    >Acquitter</ConfirmAction>
                  ) : <span className="ui-badge">Aucune action</span>}</td>
                </tr>
              ))}</tbody>
            </table>
          </div>
        ) : <EmptyState title="Aucune alerte à afficher" detail="Aucun événement ne correspond à ces filtres." />}
      </section>
    </section>
  );
}
