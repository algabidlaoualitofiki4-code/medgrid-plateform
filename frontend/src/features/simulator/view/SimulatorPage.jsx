import { useCallback, useEffect, useState } from 'react';
import { ApiError } from '../../../controllers/httpClient';
import {
  configureSimulationRate,
  getSimulationStatus,
  listDevices,
  sendBurst,
  setDeviceConnection,
  startSimulation,
  stopSimulation,
} from '../controller/simulatorController';
import {
  MAX_MEASUREMENTS_PER_SECOND,
  SIMULATOR_PROFILES,
  SIMULATOR_UNITS,
  simulatorIsRunning,
  simulatorMetrics,
} from '../model/simulatorModel';
import { ConfirmAction } from '../../../shared/ui/ConfirmAction';
import { EmptyState, LoadingState, SuccessMessage } from '../../../shared/ui/AsyncState';
import { ProblemAlert } from '../../../views/ProblemAlert';
import { useSelectedUnit } from '../../../shared/config/unitScope';

const initialError = null;

export function SimulatorPage() {
  const [status, setStatus] = useState(null);
  const [devices, setDevices] = useState([]);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(initialError);
  const [success, setSuccess] = useState('');
  const [unitId, setUnitId] = useSelectedUnit();
  const [profile, setProfile] = useState('NORMAL');
  const [ratePerSecond, setRatePerSecond] = useState(MAX_MEASUREMENTS_PER_SECOND);
  const [durationSeconds, setDurationSeconds] = useState(60);
  const [burstCount, setBurstCount] = useState(200);
  const [burstReport, setBurstReport] = useState(null);

  const refresh = useCallback(async (signal) => {
    try {
      const [nextStatus, nextDevices] = await Promise.all([
        getSimulationStatus({ signal }),
        listDevices(unitId ? { unitId } : {}, { signal }),
      ]);
      setStatus(nextStatus);
      setDevices(Array.isArray(nextDevices) ? nextDevices : []);
      setError(null);
    } catch (requestError) {
      if (requestError?.name !== 'AbortError') setError(requestError);
    } finally {
      setLoading(false);
    }
  }, [unitId]);

  useEffect(() => {
    const controller = new AbortController();
    void refresh(controller.signal);
    return () => controller.abort();
  }, [refresh]);

  useEffect(() => {
    if (!simulatorIsRunning(status)) return undefined;
    const timer = window.setInterval(() => void refresh(), 2000);
    return () => window.clearInterval(timer);
  }, [refresh, status]);

  const perform = async (action, successMessage) => {
    setBusy(true);
    setError(null);
    setSuccess('');
    try {
      await action();
      await refresh();
      setSuccess(successMessage);
    } catch (requestError) {
      setError(requestError);
    } finally {
      setBusy(false);
    }
  };

  const start = () => perform(
    () => startSimulation({
      unitIds: unitId ? [unitId] : SIMULATOR_UNITS,
      profile,
      ratePerSecond: Number(ratePerSecond),
      durationSeconds: Number(durationSeconds),
    }),
    'Simulation démarrée.',
  );
  const configureRate = () => perform(
    () => configureSimulationRate({
      ratePerSecond: Number(ratePerSecond),
      durationSeconds: Number(durationSeconds),
    }),
    'Configuration du débit mise à jour.',
  );
  const runBurst = () => perform(async () => {
    const report = await sendBurst({
      count: Number(burstCount),
      unitIds: unitId ? [unitId] : SIMULATOR_UNITS,
      profile,
    });
    setBurstReport(report);
  }, 'Rafale envoyée.');

  const toggleDevice = (device) => perform(
    () => setDeviceConnection(device.deviceId, !device.connected),
    device.connected ? 'Appareil déconnecté.' : 'Appareil reconnecté.',
  );

  if (loading) return <LoadingState label="Connexion au simulateur" />;

  return (
    <section className="clinical-page" aria-labelledby="simulator-title">
      <header className="clinical-heading">
        <div>
          <p className="clinical-eyebrow">Équipements connectés</p>
          <h1 id="simulator-title">Simulateur de dispositifs</h1>
          <p>Pilotage des moniteurs de lit et vérification de l’ingestion gRPC vers la télémétrie.</p>
        </div>
        <span className={`network-indicator ${status?.state === 'RUNNING' ? '' : 'is-offline'}`}>
          {status?.state === 'RUNNING' ? 'Simulation active' : 'Simulation arrêtée'}
        </span>
      </header>

      <ProblemAlert error={error} onRetry={() => void refresh()} />
      <SuccessMessage onDismiss={() => setSuccess('')}>{success}</SuccessMessage>

      <div className="ui-metric-grid" aria-label="Métriques du simulateur">
        {simulatorMetrics(status || {}).map(([label, value]) => (
          <div className="ui-metric" key={label}>
            <span>{label}</span>
            <strong>{Number(value || 0).toLocaleString('fr-FR')}</strong>
          </div>
        ))}
        <div className="ui-metric">
          <span>Débit configuré</span>
          <strong>{status?.ratePerSecond || 0} <small>msg/s</small></strong>
        </div>
        <div className="ui-metric">
          <span>Appareils connectés</span>
          <strong>{status?.connectedDeviceCount || 0}/{status?.selectedDeviceCount || 0}</strong>
        </div>
      </div>

      <div className="clinical-grid">
        <section className="clinical-card grid-span-7">
          <div className="clinical-card-heading">
            <div>
              <h2>Cycle de simulation</h2>
              <p>Débit plafonné à {MAX_MEASUREMENTS_PER_SECOND} mesures par seconde.</p>
            </div>
            <span className={`ui-badge ${simulatorIsRunning(status) ? 'ui-badge-success' : ''}`}>
              {status?.state || 'Inconnu'}
            </span>
          </div>
          <div className="clinical-form-row">
            <div className="clinical-field">
              <label htmlFor="simulator-unit">Unité</label>
              <select id="simulator-unit" value={unitId} onChange={(event) => setUnitId(event.target.value)}>
                <option value="">Toutes les unités</option>
                {SIMULATOR_UNITS.map((unit) => <option key={unit} value={unit}>{unit}</option>)}
              </select>
            </div>
            <div className="clinical-field">
              <label htmlFor="simulator-profile">Profil clinique</label>
              <select id="simulator-profile" value={profile} onChange={(event) => setProfile(event.target.value)}>
                {SIMULATOR_PROFILES.map((item) => <option key={item} value={item}>{item}</option>)}
              </select>
            </div>
            <div className="clinical-field">
              <label htmlFor="simulator-rate">Débit (mesures/s)</label>
              <input
                id="simulator-rate"
                type="number"
                min="1"
                max={MAX_MEASUREMENTS_PER_SECOND}
                value={ratePerSecond}
                onChange={(event) => setRatePerSecond(event.target.value)}
              />
            </div>
            <div className="clinical-field">
              <label htmlFor="simulator-duration">Durée (secondes)</label>
              <input
                id="simulator-duration"
                type="number"
                min="1"
                value={durationSeconds}
                onChange={(event) => setDurationSeconds(event.target.value)}
              />
            </div>
          </div>
          <div className="clinical-actions simulator-spaced-actions">
            {!simulatorIsRunning(status) ? (
              <button
                className="ui-button ui-button-primary"
                type="button"
                disabled={busy || Number(ratePerSecond) < 1 || Number(ratePerSecond) > MAX_MEASUREMENTS_PER_SECOND || Number(durationSeconds) < 1}
                onClick={() => void start()}
              >
                Démarrer
              </button>
            ) : (
              <ConfirmAction
                busy={busy}
                title="Arrêter la simulation ?"
                detail="Les envois gRPC en cours seront arrêtés proprement."
                confirmLabel="Arrêter"
                buttonClassName="ui-button ui-button-danger"
                onConfirm={() => perform(stopSimulation, 'Simulation arrêtée.')}
              >
                Arrêter
              </ConfirmAction>
            )}
            <button className="ui-button ui-button-secondary" type="button" disabled={busy || Number(ratePerSecond) < 1 || Number(ratePerSecond) > MAX_MEASUREMENTS_PER_SECOND || Number(durationSeconds) < 1} onClick={() => void configureRate()}>
              Appliquer le débit
            </button>
            <button className="ui-button ui-button-secondary" type="button" disabled={busy} onClick={() => void refresh()}>
              Actualiser
            </button>
          </div>
          {status?.lastError && <p className="clinical-inline-error">{status.lastError}</p>}
        </section>

        <section className="clinical-card grid-span-5">
          <div className="clinical-card-heading">
            <div>
              <h2>Rafale de vérification</h2>
              <p>Envoi ponctuel pour contrôler les compteurs d’ingestion.</p>
            </div>
          </div>
          <div className="clinical-form-row">
            <div className="clinical-field">
              <label htmlFor="burst-count">Mesures à envoyer</label>
              <input
                id="burst-count"
                type="number"
                min="1"
                max="2000"
                value={burstCount}
                onChange={(event) => setBurstCount(event.target.value)}
              />
            </div>
          </div>
          <button
            className="ui-button ui-button-primary simulator-spaced-button"
            type="button"
            disabled={busy || Number(burstCount) < 1 || Number(burstCount) > 2000}
            onClick={() => void runBurst()}
          >
            Envoyer la rafale
          </button>
          {burstReport && (
            <dl className="simulator-report">
              <div><dt>Envoyées / reçues</dt><dd>{burstReport.sentCount} / {burstReport.receivedCount}</dd></div>
              <div><dt>Persistées</dt><dd>{burstReport.persistedCount}</dd></div>
              <div><dt>Rejetées</dt><dd>{burstReport.rejectedCount}</dd></div>
            </dl>
          )}
        </section>

        <section className="clinical-card grid-span-full">
          <div className="clinical-card-heading">
            <div>
              <h2>Appareils simulés</h2>
              <p>{devices.length} appareils affichés pour le filtre courant.</p>
            </div>
            <select
              className="unit-selector"
              aria-label="Filtrer les appareils par unité"
              value={unitId}
              onChange={(event) => setUnitId(event.target.value)}
            >
              <option value="">Toutes les unités</option>
              {SIMULATOR_UNITS.map((unit) => <option key={unit} value={unit}>{unit}</option>)}
            </select>
          </div>
          {devices.length ? (
            <div className="ui-table-wrap">
              <table className="ui-table">
                <thead><tr><th>Appareil</th><th>Lit</th><th>Unité</th><th>Profil</th><th>État</th><th>Mesures envoyées</th><th>Action</th></tr></thead>
                <tbody>
                  {devices.map((device) => (
                    <tr key={device.deviceId}>
                      <td><strong className="ui-mono">{device.deviceId}</strong></td>
                      <td>{device.bedId}</td>
                      <td>{device.unitId}</td>
                      <td>{device.profile}</td>
                      <td><span className={`ui-badge ${device.connected ? 'ui-badge-success' : 'ui-badge-warning'}`}>{device.connected ? 'Connecté' : 'Déconnecté'}</span></td>
                      <td className="clinical-number">{device.sentCount || 0}</td>
                      <td>
                        <button className="ui-button ui-button-secondary" type="button" disabled={busy} onClick={() => void toggleDevice(device)}>
                          {device.connected ? 'Déconnecter' : 'Reconnecter'}
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ) : <EmptyState title="Aucun appareil" detail="Aucun appareil ne correspond à cette unité." />}
        </section>
      </div>
    </section>
  );
}
