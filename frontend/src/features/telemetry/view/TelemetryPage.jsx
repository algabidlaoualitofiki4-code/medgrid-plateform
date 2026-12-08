import { useMemo, useState } from 'react';
import { useAuth } from '../../../controllers/AuthContext';
import { ApiError } from '../../../controllers/httpClient';
import { Icon } from '../../../views/Icon';
import {
  BED_STATUSES,
  BED_STATUS_LABELS,
  CLINICAL_SEVERITIES,
  SEVERITY_LABELS,
  VITAL_DEFINITIONS,
} from '../model/telemetryModel';
import { useTelemetryDashboard } from '../controller/useTelemetryDashboard';
import { VitalChart } from './VitalChart';
import './telemetry.css';

const ROLE_LABELS = {
  MEDECIN: 'Médecin',
  INFIRMIER: 'Infirmier',
  ADMIN: 'Administrateur',
};

function errorProblem(error) {
  if (error instanceof ApiError) return error.problem;
  return {
    detail: error instanceof Error ? error.message : 'La télémétrie est temporairement indisponible.',
    traceId: 'indisponible',
  };
}

function StatusBadge({ status }) {
  return (
    <span className={`telemetry-status-badge telemetry-status-${status?.toLowerCase()}`}>
      {BED_STATUS_LABELS[status] || status}
    </span>
  );
}

function SeverityBadge({ severity }) {
  return (
    <span className={`telemetry-severity telemetry-severity-${severity?.toLowerCase()}`}>
      <span className="telemetry-severity-dot" />
      {SEVERITY_LABELS[severity] || SEVERITY_LABELS[CLINICAL_SEVERITIES.INDETERMINE]}
    </span>
  );
}

function BedTile({ bed, selected, onSelect }) {
  return (
    <button
      className={`telemetry-bed-tile telemetry-bed-${bed.status.toLowerCase()} telemetry-sev-${bed.severity.toLowerCase()}${selected ? ' is-selected' : ''}`}
      type="button"
      aria-pressed={selected}
      aria-label={`${bed.bedId}, ${BED_STATUS_LABELS[bed.status]}, ${SEVERITY_LABELS[bed.severity]}`}
      onClick={() => onSelect(bed.bedId)}
    >
      <span className="telemetry-bed-tile-top">
        <strong>{bed.bedId.split('-').at(-1)}</strong>
        <span className="telemetry-bed-severity-mark" />
      </span>
      <span className="telemetry-bed-tile-status">{BED_STATUS_LABELS[bed.status]}</span>
      <small>{bed.patientId || bed.unitId}</small>
    </button>
  );
}

function Metric({ label, value, note, accent }) {
  return (
    <article className={`telemetry-metric telemetry-metric-${accent}`}>
      <span>{label}</span>
      <strong>{value}</strong>
      <small>{note}</small>
    </article>
  );
}

export function TelemetryPage() {
  const { user, hasRole } = useAuth();
  const dashboard = useTelemetryDashboard();
  const [admissionId, setAdmissionId] = useState('');
  const [patientId, setPatientId] = useState('');
  const [actionMessage, setActionMessage] = useState('');
  const problem = dashboard.error ? errorProblem(dashboard.error) : null;
  const counts = dashboard.summary?.counts || {};
  const criticalCount = dashboard.beds.filter(
    (bed) => bed.severity === CLINICAL_SEVERITIES.CRITIQUE,
  ).length;
  const canReserve = hasRole('MEDECIN', 'INFIRMIER', 'ADMIN');
  const canMaintain = hasRole('INFIRMIER', 'ADMIN');
  const canSetOutOfService = hasRole('MEDECIN', 'ADMIN');

  const selectedMeasurementByType = useMemo(() => {
    const map = new Map();
    for (const measurement of dashboard.measurements) map.set(measurement.type, measurement);
    return map;
  }, [dashboard.measurements]);

  const runStatusAction = async (status) => {
    setActionMessage('');
    const updated = await dashboard.applyStatus(status, {
      admissionId: admissionId.trim(),
      patientId: patientId.trim(),
    });
    if (updated) {
      setActionMessage(`État du lit mis à jour : ${BED_STATUS_LABELS[status]}.`);
      setAdmissionId('');
      setPatientId('');
    }
  };

  const bed = dashboard.selectedBed;
  const roleNames = (user?.roles || []).map((role) => ROLE_LABELS[role] || role).join(' · ');

  return (
    <section className="telemetry-page">
      <header className="telemetry-heading">
        <div>
          <p className="telemetry-eyebrow">MEDGRID / MONITORAGE CLINIQUE</p>
          <h1>Supervision clinique</h1>
          <p className="telemetry-heading-copy">
            Occupation des lits et constantes vitales · {roleNames || 'Accès clinique'}
          </p>
        </div>
        <div className="telemetry-heading-actions">
          <span className={`telemetry-live-indicator${dashboard.loading ? ' is-loading' : ''}`}>
            <span />
            {dashboard.loading ? 'Connexion…' : 'En direct'}
          </span>
          <button
            className="telemetry-refresh-button"
            type="button"
            onClick={() => void dashboard.refresh()}
            disabled={dashboard.loading}
          >
            <Icon name="activity" size={16} />
            Actualiser
          </button>
        </div>
      </header>

      {problem && (
        <div className="telemetry-error" role="alert">
          <strong>Lecture télémétrique interrompue</strong>
          <p>{problem.detail}</p>
          <small>Trace ID : {problem.traceId || 'indisponible'}</small>
        </div>
      )}

      <div className="telemetry-metrics">
        <Metric
          label="Lits supervisés"
          value={dashboard.summary?.total ?? dashboard.beds.length}
          note="Catalogue hospitalier"
          accent="cyan"
        />
        <Metric
          label="Disponibles"
          value={counts.LIBRE ?? 0}
          note="Prêts à accueillir"
          accent="green"
        />
        <Metric
          label="Occupés"
          value={counts.OCCUPE ?? 0}
          note="Patients admis"
          accent="blue"
        />
        <Metric
          label="Surveillance critique"
          value={criticalCount}
          note="Gravité remontée par le service"
          accent="coral"
        />
      </div>

      <section className="telemetry-workspace">
        <div className="telemetry-ward-panel">
          <div className="telemetry-section-heading">
            <div>
              <p className="telemetry-eyebrow">CAPACITÉ HOSPITALIÈRE</p>
              <h2>Plan des lits</h2>
            </div>
            <span className="telemetry-bed-total">
              {dashboard.visibleBeds.length} / {dashboard.beds.length} lits
            </span>
          </div>

          <div className="telemetry-filters">
            <label className="telemetry-search">
              <Icon name="search" size={16} />
              <input
                type="search"
                aria-label="Rechercher un lit ou un patient"
                placeholder="Lit, unité ou patient"
                value={dashboard.search}
                onChange={(event) => dashboard.setSearch(event.target.value)}
              />
            </label>
            <select
              aria-label="Filtrer par unité"
              value={dashboard.unitFilter}
              onChange={(event) => dashboard.setUnitFilter(event.target.value)}
            >
              <option value="TOUTES">Toutes les unités</option>
              {dashboard.units.map((unit) => (
                <option key={unit} value={unit}>
                  {unit}
                </option>
              ))}
            </select>
            <select
              aria-label="Filtrer par état"
              value={dashboard.statusFilter}
              onChange={(event) => dashboard.setStatusFilter(event.target.value)}
            >
              <option value="TOUS">Tous les états</option>
              {Object.entries(BED_STATUS_LABELS).map(([status, label]) => (
                <option key={status} value={status}>
                  {label}
                </option>
              ))}
            </select>
            <select
              aria-label="Filtrer par gravité"
              value={dashboard.severityFilter}
              onChange={(event) => dashboard.setSeverityFilter(event.target.value)}
            >
              <option value="TOUS">Toutes gravités</option>
              {Object.entries(SEVERITY_LABELS)
                .filter(([severity]) => severity !== CLINICAL_SEVERITIES.INDETERMINE)
                .map(([severity, label]) => (
                  <option key={severity} value={severity}>
                    {label}
                  </option>
                ))}
            </select>
          </div>

          <div className="telemetry-status-legend" aria-label="Légende des états">
            {Object.entries(BED_STATUS_LABELS).map(([status, label]) => (
              <span key={status}>
                <i className={`legend-dot legend-${status.toLowerCase()}`} />
                {label}
              </span>
            ))}
          </div>

          {dashboard.loading && dashboard.beds.length === 0 ? (
            <div className="telemetry-empty-state" aria-live="polite">
              Chargement du catalogue de lits…
            </div>
          ) : dashboard.visibleBeds.length ? (
            <div className="telemetry-bed-grid">
              {dashboard.visibleBeds.map((item) => (
                <BedTile
                  key={item.bedId}
                  bed={item}
                  selected={item.bedId === dashboard.selectedBedId}
                  onSelect={dashboard.selectBed}
                />
              ))}
            </div>
          ) : (
            <div className="telemetry-empty-state">
              Aucun lit ne correspond à ces filtres.
            </div>
          )}
          <footer className="telemetry-refresh-foot">
            Actualisé{' '}
            {dashboard.lastUpdatedAt
              ? dashboard.lastUpdatedAt.toLocaleTimeString()
              : '—'}
            <span> · actualisation automatique toutes les 4 s</span>
          </footer>
        </div>

        <aside className="telemetry-detail-panel" aria-label="Détail du lit sélectionné">
          {bed ? (
            <>
              <div className="telemetry-detail-topline">
                <p className="telemetry-eyebrow">LIT SÉLECTIONNÉ</p>
                <span className="telemetry-unit-label">{bed.unitId}</span>
              </div>
              <h2>{bed.bedId}</h2>
              <div className="telemetry-badge-row">
                <StatusBadge status={bed.status} />
                <SeverityBadge severity={bed.severity} />
              </div>
              <dl className="telemetry-detail-list">
                <div>
                  <dt>Patient</dt>
                  <dd>{bed.patientId || 'Non renseigné'}</dd>
                </div>
                <div>
                  <dt>Admission</dt>
                  <dd>{bed.admissionId || 'Aucune admission associée'}</dd>
                </div>
                <div>
                  <dt>Dernière mesure</dt>
                  <dd>
                    {dashboard.measurements.length
                      ? new Date(
                          dashboard.measurements.at(-1).measuredAt,
                        ).toLocaleTimeString()
                      : 'Aucune mesure reçue'}
                  </dd>
                </div>
              </dl>

              <div className="telemetry-current-vitals">
                {VITAL_DEFINITIONS.map((definition) => {
                  const measurement = selectedMeasurementByType.get(definition.type);
                  return (
                    <div className="telemetry-current-vital" key={definition.type}>
                      <span>{definition.shortLabel}</span>
                      <strong>
                        {measurement
                          ? `${measurement.value} ${measurement.unit || definition.unit}`
                          : '—'}
                      </strong>
                    </div>
                  );
                })}
              </div>

              {(canReserve || canMaintain || canSetOutOfService) && (
                <div className="telemetry-bed-actions">
                  <p className="telemetry-eyebrow">ACTIONS AUTORISÉES</p>
                  {bed.status === BED_STATUSES.LIBRE && canReserve && (
                    <div className="telemetry-reservation-fields">
                      <input
                        aria-label="Identifiant d’admission"
                        placeholder="ID admission requis pour réserver"
                        value={admissionId}
                        onChange={(event) => setAdmissionId(event.target.value)}
                      />
                      <input
                        aria-label="Identifiant patient"
                        placeholder="ID patient (facultatif)"
                        value={patientId}
                        onChange={(event) => setPatientId(event.target.value)}
                      />
                      <button
                        className="telemetry-action-primary"
                        type="button"
                        disabled={!admissionId.trim() || dashboard.actionPending}
                        onClick={() => void runStatusAction(BED_STATUSES.OCCUPE)}
                      >
                        Réserver ce lit
                      </button>
                    </div>
                  )}
                  {bed.status === BED_STATUSES.OCCUPE && canMaintain && (
                    <button
                      className="telemetry-action-secondary"
                      type="button"
                      disabled={!bed.admissionId || dashboard.actionPending}
                      title={
                        bed.admissionId
                          ? 'Libérer le lit vers le nettoyage'
                          : 'Aucune admission associée : libération indisponible'
                      }
                      onClick={() => void runStatusAction(BED_STATUSES.NETTOYAGE)}
                    >
                      Passer en nettoyage
                    </button>
                  )}
                  {bed.status === BED_STATUSES.NETTOYAGE && canMaintain && (
                    <button
                      className="telemetry-action-primary"
                      type="button"
                      disabled={dashboard.actionPending}
                      onClick={() => void runStatusAction(BED_STATUSES.LIBRE)}
                    >
                      Remettre disponible
                    </button>
                  )}
                  {bed.status === BED_STATUSES.HORS_SERVICE && canMaintain && (
                    <button
                      className="telemetry-action-primary"
                      type="button"
                      disabled={dashboard.actionPending}
                      onClick={() => void runStatusAction(BED_STATUSES.LIBRE)}
                    >
                      Remettre en service
                    </button>
                  )}
                  {[BED_STATUSES.LIBRE, BED_STATUSES.NETTOYAGE].includes(bed.status) &&
                    canSetOutOfService && (
                      <button
                        className="telemetry-action-warning"
                        type="button"
                        disabled={dashboard.actionPending}
                        onClick={() => void runStatusAction(BED_STATUSES.HORS_SERVICE)}
                      >
                        Mettre hors service
                      </button>
                    )}
                  {actionMessage && <small className="telemetry-action-message">{actionMessage}</small>}
                  {!canReserve && !canMaintain && !canSetOutOfService && (
                    <small>Votre rôle ne permet pas de modifier l’état du lit.</small>
                  )}
                </div>
              )}
            </>
          ) : (
            <div className="telemetry-empty-state">Sélectionnez un lit pour consulter son état.</div>
          )}
        </aside>
      </section>

      <section className="telemetry-vitals-section">
        <div className="telemetry-section-heading">
          <div>
            <p className="telemetry-eyebrow">COURBES VITALES</p>
            <h2>{bed ? `Surveillance · ${bed.bedId}` : 'Surveillance du patient'}</h2>
          </div>
          <span className="telemetry-stream-label">
            <span />
            Flux actualisé
          </span>
        </div>
        <div className="telemetry-chart-grid">
          {VITAL_DEFINITIONS.map((definition) => (
            <VitalChart
              key={definition.type}
              definition={definition}
              measurements={dashboard.measurements}
            />
          ))}
        </div>
      </section>
    </section>
  );
}
