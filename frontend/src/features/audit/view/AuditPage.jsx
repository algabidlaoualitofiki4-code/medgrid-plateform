import { useState } from 'react';
import { searchAudit } from '../controller/auditController';
import { auditResourceLabel, AUDIT_TRACE_CONTRACT_NOTE, formatAuditDate } from '../model/auditModel';
import { pagedContent } from '../../../shared/api/query';
import { EmptyState, LoadingState } from '../../../shared/ui/AsyncState';
import { ProblemAlert } from '../../../views/ProblemAlert';

const asInstant = (value) => value ? new Date(value).toISOString() : '';

export function AuditPage() {
  const [criteria, setCriteria] = useState({ patient: '', from: '', to: '' });
  const [entries, setEntries] = useState([]);
  const [page, setPage] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);
  const [searched, setSearched] = useState(false);
  const [pageNumber, setPageNumber] = useState(0);

  const search = async (event, nextPage = pageNumber) => {
    event?.preventDefault();
    setLoading(true);
    setError(null);
    try {
      const result = await searchAudit({
        patient: criteria.patient,
        from: asInstant(criteria.from),
        to: asInstant(criteria.to),
        page: nextPage,
        size: 20,
      });
      setEntries(pagedContent(result));
      setPage(result?.page || null);
      setPageNumber(nextPage);
      setSearched(true);
    } catch (requestError) {
      setError(requestError);
    } finally {
      setLoading(false);
    }
  };

  return (
    <section className="clinical-page" aria-labelledby="audit-title">
      <header className="clinical-heading">
        <div>
          <p className="clinical-eyebrow">Traçabilité des accès</p>
          <h1 id="audit-title">Journal d’audit</h1>
          <p>Consultation des événements pseudonymisés par patient et plage horaire.</p>
        </div>
        <span className="ui-badge ui-badge-info">Consultation seule</span>
      </header>
      <ProblemAlert error={error} onRetry={() => void search(null)} />

      <section className="clinical-card">
        <form className="clinical-form-row" onSubmit={(event) => void search(event, 0)}>
          <div className="clinical-field"><label htmlFor="audit-patient">Identifiant patient / pseudonyme</label><input id="audit-patient" value={criteria.patient} onChange={(event) => setCriteria({ ...criteria, patient: event.target.value })} /></div>
          <div className="clinical-field"><label htmlFor="audit-from">À partir du</label><input id="audit-from" type="datetime-local" value={criteria.from} onChange={(event) => setCriteria({ ...criteria, from: event.target.value })} /></div>
          <div className="clinical-field"><label htmlFor="audit-to">Jusqu’au</label><input id="audit-to" type="datetime-local" value={criteria.to} onChange={(event) => setCriteria({ ...criteria, to: event.target.value })} /></div>
          <button className="ui-button ui-button-primary" type="submit" disabled={loading}>{loading ? 'Recherche…' : 'Rechercher'}</button>
        </form>
      </section>

      <section className="clinical-card">
        <div className="clinical-card-heading">
          <div><h2>Événements</h2><p>{page?.totalElements ?? entries.length} événement(s) correspondants.</p></div>
        </div>
        {loading ? <LoadingState label="Recherche des événements d’audit" /> : entries.length ? (
          <div className="ui-table-wrap">
            <table className="ui-table">
              <thead><tr><th>Horodatage</th><th>Patient pseudonymisé</th><th>Événement / ressource</th><th>Action</th><th>Utilisateur</th><th>Event ID</th></tr></thead>
              <tbody>{entries.map((entry) => (
                <tr key={entry.id || entry.eventId}>
                  <td>{formatAuditDate(entry.horodatage)}</td>
                  <td><code className="ui-mono">{entry.patientId || '—'}</code></td>
                  <td>{auditResourceLabel(entry)}</td>
                  <td><span className="ui-badge">{entry.action || '—'}</span></td>
                  <td>{entry.utilisateur || '—'}</td>
                  <td><code className="ui-mono">{entry.eventId || '—'}</code></td>
                </tr>
              ))}</tbody>
            </table>
          </div>
        ) : searched ? (
          <EmptyState title="Aucun événement trouvé" detail="Modifiez les filtres ou vérifiez l’identifiant patient." />
        ) : (
          <EmptyState title="Lancez une recherche" detail="Les filtres sont transmis au contrat de recherche du service d’audit." />
        )}
        {page && page.totalPages > 1 && (
          <div className="clinical-actions audit-pagination">
            <button className="ui-button ui-button-secondary" type="button" disabled={loading || page.number <= 0} onClick={() => void search(null, pageNumber - 1)}>Précédent</button>
            <span>Page {page.number + 1} / {page.totalPages}</span>
            <button className="ui-button ui-button-secondary" type="button" disabled={loading || page.number + 1 >= page.totalPages} onClick={() => void search(null, pageNumber + 1)}>Suivant</button>
          </div>
        )}
      </section>
      <p className="contract-note">{AUDIT_TRACE_CONTRACT_NOTE} Le journal expose `eventId`, pas `traceId` ; aucune valeur n’est inventée côté client.</p>
    </section>
  );
}
