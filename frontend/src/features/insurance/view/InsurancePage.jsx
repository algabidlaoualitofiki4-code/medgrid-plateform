import { useState } from 'react';
import { getCoverage } from '../controller/insuranceController';
import { coverageDecision, formatPercent } from '../model/coverageModel';
import { EmptyState, LoadingState, SuccessMessage } from '../../../shared/ui/AsyncState';
import { ProblemAlert } from '../../../views/ProblemAlert';

export function InsurancePage() {
  const [form, setForm] = useState({ numeroAssure: '', acte: '', date: '' });
  const [coverage, setCoverage] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);
  const [success, setSuccess] = useState('');

  const verify = async (event) => {
    event.preventDefault();
    setLoading(true);
    setError(null);
    setSuccess('');
    setCoverage(null);
    try {
      setCoverage(await getCoverage(form));
      setSuccess('Réponse de couverture reçue.');
    } catch (requestError) {
      setError(requestError);
    } finally {
      setLoading(false);
    }
  };

  const decision = coverageDecision(coverage);

  return (
    <section className="clinical-page" aria-labelledby="insurance-title">
      <header className="clinical-heading">
        <div>
          <p className="clinical-eyebrow">Vérification administrative</p>
          <h1 id="insurance-title">Couverture mutuelle</h1>
          <p>Interrogation de l’éligibilité et des plafonds pour un acte et une date donnés.</p>
        </div>
      </header>
      <ProblemAlert error={error} />
      <SuccessMessage onDismiss={() => setSuccess('')}>{success}</SuccessMessage>

      <div className="clinical-grid">
        <section className="clinical-card grid-span-5">
          <div className="clinical-card-heading"><div><h2>Vérifier une couverture</h2><p>Le numéro d’assuré n’est pas mémorisé par cette interface.</p></div></div>
          <form className="clinical-form" onSubmit={(event) => void verify(event)}>
            <div className="clinical-field"><label htmlFor="insured-number">Numéro d’assuré</label><input id="insured-number" required autoComplete="off" value={form.numeroAssure} onChange={(event) => setForm({ ...form, numeroAssure: event.target.value })} /></div>
            <div className="clinical-field"><label htmlFor="care-act">Code acte</label><input id="care-act" required value={form.acte} onChange={(event) => setForm({ ...form, acte: event.target.value })} /></div>
            <div className="clinical-field"><label htmlFor="care-date">Date de soin (facultative)</label><input id="care-date" type="date" value={form.date} onChange={(event) => setForm({ ...form, date: event.target.value })} /></div>
            <button className="ui-button ui-button-primary" type="submit" disabled={loading || !form.numeroAssure.trim() || !form.acte.trim()}>
              {loading ? 'Vérification…' : 'Vérifier'}
            </button>
          </form>
        </section>

        <section className="clinical-card grid-span-7">
          <div className="clinical-card-heading"><div><h2>Résultat</h2><p>Informations retournées par le contrat CoverageDto.</p></div></div>
          {loading ? <LoadingState label="Vérification de la couverture" /> : !coverage ? (
            <EmptyState title="Aucun résultat" detail="La réponse de couverture apparaîtra après une vérification." />
          ) : (
            <>
              <span className={`ui-badge ui-badge-${decision.tone}`}>{decision.label}</span>
              <dl className="coverage-result">
                <div><dt>Code mutuelle</dt><dd>{coverage.mutuelleCode || '—'}</dd></div>
                <div><dt>Taux de couverture</dt><dd className="clinical-number">{formatPercent(coverage.coverageRate)}</dd></div>
                <div><dt>Plafond restant</dt><dd className="clinical-number">{coverage.remainingCeiling ?? '—'}</dd></div>
              </dl>
            </>
          )}
        </section>
      </div>
    </section>
  );
}
