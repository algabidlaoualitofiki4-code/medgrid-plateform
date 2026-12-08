import { useCallback, useEffect, useState } from 'react';
import {
  checkCoverage,
  downloadInvoicePdf,
  fetchBillingSummary,
  fetchInvoices,
  payInvoice,
  regulariseInvoice,
} from '../controllers/billingController';
import {
  INVOICE_STATUS,
  coverageRefusalMessage,
  formatAmount,
  formatDateTime,
  formatPercent,
  parseAmount,
  statusClasses,
  statusLabels,
} from '../models/billing';
import { Icon } from './Icon';
import { ProblemAlert } from './ProblemAlert';
import '../billing.css';

const PAGE_SIZE = 8;
const PAYABLE_STATUSES = [INVOICE_STATUS.EMISE, INVOICE_STATUS.PAYEE_PARTIELLEMENT];

function StatusBadge({ status }) {
  return (
    <span className={`status-badge ${statusClasses[status] || 'status-neutral'}`}>
      {statusLabels[status] || status}
    </span>
  );
}

function fallbackProblem(error, title, detail) {
  return error?.problem || { title, detail };
}

function InvoiceDetail({ invoice, onUpdated, onProblem }) {
  const [amount, setAmount] = useState('');
  const [isBusy, setIsBusy] = useState(false);

  useEffect(() => {
    setAmount('');
  }, [invoice.id]);

  const run = async (action, successMessage) => {
    setIsBusy(true);
    onProblem(null);
    try {
      const updated = await action();
      await onUpdated(updated, successMessage(updated));
      return true;
    } catch (error) {
      onProblem(
        fallbackProblem(error, 'Action impossible', 'L’opération n’a pas pu être effectuée. Réessayez.'),
      );
      return false;
    } finally {
      setIsBusy(false);
    }
  };

  const regularise = () =>
    run(
      () => regulariseInvoice(invoice.id),
      (updated) => {
        if (updated.statut === INVOICE_STATUS.EMISE) {
          return 'Facture émise : la part mutuelle a été appliquée.';
        }
        if (updated.statut === INVOICE_STATUS.REJETEE) {
          return 'La mutuelle a refusé le dossier : la facture est rejetée.';
        }
        return 'La mutuelle est indisponible pour le moment : la facture reste en brouillon, réessayez plus tard.';
      },
    );

  const pay = async (event) => {
    event.preventDefault();
    const value = parseAmount(amount);
    if (value === null) {
      onProblem({
        title: 'Montant invalide',
        detail: 'Saisissez un montant positif avec 2 décimales au maximum.',
      });
      return;
    }
    if (value > Number(invoice.soldeRestant)) {
      onProblem({ title: 'Montant trop élevé', detail: 'Le montant dépasse le solde restant.' });
      return;
    }
    const done = await run(
      () => payInvoice(invoice.id, value),
      (updated) =>
        updated.statut === INVOICE_STATUS.PAYEE
          ? 'Facture entièrement payée.'
          : 'Paiement enregistré.',
    );
    if (done) {
      setAmount('');
    }
  };

  const download = async () => {
    setIsBusy(true);
    onProblem(null);
    try {
      await downloadInvoicePdf(invoice);
    } catch (error) {
      onProblem(fallbackProblem(error, 'Export impossible', 'Le PDF n’a pas pu être généré. Réessayez.'));
    } finally {
      setIsBusy(false);
    }
  };

  const canPay = PAYABLE_STATUSES.includes(invoice.statut);

  return (
    <div className="billing-detail">
      <div className="billing-detail-head">
        <div>
          <strong>{invoice.numero}</strong>
          <small>Créée le {formatDateTime(invoice.creeLe)}</small>
        </div>
        <StatusBadge status={invoice.statut} />
      </div>

      <div className="dashboard-table-wrap">
        <table className="dashboard-table">
          <thead>
            <tr>
              <th>Acte</th>
              <th className="billing-amount">Qté</th>
              <th className="billing-amount">Prix unitaire</th>
              <th className="billing-amount">Total</th>
            </tr>
          </thead>
          <tbody>
            {invoice.lignes.map((line) => (
              <tr key={`${line.codeActe}-${line.quantite}-${line.prixUnitaire}`}>
                <td>{line.libelle || line.codeActe}</td>
                <td className="billing-amount">{line.quantite}</td>
                <td className="billing-amount">{formatAmount(line.prixUnitaire)}</td>
                <td className="billing-amount">{formatAmount(line.total)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <dl className="billing-summary">
        <dt>Total</dt>
        <dd>{formatAmount(invoice.total)}</dd>
        <dt>Part mutuelle</dt>
        <dd>{formatAmount(invoice.partMutuelle)}</dd>
        <dt>Reste à charge</dt>
        <dd>{formatAmount(invoice.resteACharge)}</dd>
        <dt>Déjà payé</dt>
        <dd>{formatAmount(invoice.paye)}</dd>
        <dt className="is-total">Solde restant</dt>
        <dd className="is-total">{formatAmount(invoice.soldeRestant)}</dd>
      </dl>

      <div className="billing-actions">
        {invoice.statut === INVOICE_STATUS.BROUILLON && (
          <button className="button button-primary" type="button" onClick={regularise} disabled={isBusy}>
            <Icon name="check" size={16} />
            {isBusy ? 'Traitement…' : 'Appliquer la mutuelle et émettre'}
          </button>
        )}

        {canPay && (
          <form className="account-form billing-pay-form" onSubmit={pay}>
            <label htmlFor="payment-amount">Enregistrer un paiement ({formatAmount(invoice.soldeRestant)} restant)</label>
            <div className="billing-pay-row">
              <input
                id="payment-amount"
                value={amount}
                onChange={(event) => setAmount(event.target.value)}
                inputMode="decimal"
                placeholder="Montant"
                autoComplete="off"
                required
              />
              <button
                className="button button-secondary"
                type="button"
                onClick={() => setAmount(String(invoice.soldeRestant))}
                disabled={isBusy}
              >
                Solde complet
              </button>
            </div>
            <button className="button button-primary" type="submit" disabled={isBusy}>
              <Icon name="plus" size={16} />
              {isBusy ? 'Enregistrement…' : 'Enregistrer le paiement'}
            </button>
          </form>
        )}

        <button className="button button-secondary" type="button" onClick={download} disabled={isBusy}>
          <Icon name="receipt" size={16} />
          Télécharger le PDF
        </button>
      </div>
    </div>
  );
}

function CoverageCheck() {
  const [form, setForm] = useState({ insuredNumber: '', act: '', date: '' });
  const [result, setResult] = useState(null);
  const [problem, setProblem] = useState(null);
  const [isChecking, setIsChecking] = useState(false);

  const updateField = (event) => {
    const { name, value } = event.target;
    setForm((current) => ({ ...current, [name]: value }));
  };

  const submit = async (event) => {
    event.preventDefault();
    setResult(null);
    setProblem(null);
    setIsChecking(true);
    try {
      const data = await checkCoverage({
        insuredNumber: form.insuredNumber.trim(),
        act: form.act.trim(),
        date: form.date,
      });
      setResult({ kind: 'ok', data });
    } catch (error) {
      const message = [404, 422].includes(error.status) ? coverageRefusalMessage(error.problem) : null;
      if (message) {
        setResult({ kind: 'refused', message });
      } else {
        setProblem(
          fallbackProblem(error, 'Vérification impossible', 'Le service mutuelle ne répond pas. Réessayez.'),
        );
      }
    } finally {
      setIsChecking(false);
    }
  };

  return (
    <section className="surface-card" aria-labelledby="coverage-heading">
      <div className="section-heading">
        <span className="section-icon"><Icon name="shield" /></span>
        <div>
          <h2 id="coverage-heading">Droits mutuelle</h2>
          <p>Vérifiez en direct la couverture d’un assuré pour un acte.</p>
        </div>
      </div>

      <form className="account-form billing-coverage-form" onSubmit={submit}>
        <div className="billing-form-row">
          <div>
            <label htmlFor="insuredNumber">Numéro d’assuré</label>
            <input id="insuredNumber" name="insuredNumber" value={form.insuredNumber} onChange={updateField} required maxLength={40} />
          </div>
          <div>
            <label htmlFor="act">Code acte</label>
            <input id="act" name="act" value={form.act} onChange={updateField} required maxLength={40} />
          </div>
          <div>
            <label htmlFor="date">Date des soins</label>
            <input id="date" name="date" type="date" value={form.date} onChange={updateField} />
          </div>
        </div>
        <p className="field-hint">Sans date, la vérification porte sur aujourd’hui.</p>
        <button className="button button-primary" type="submit" disabled={isChecking}>
          <Icon name="search" size={16} />
          {isChecking ? 'Vérification…' : 'Vérifier la couverture'}
        </button>
      </form>

      <ProblemAlert error={problem} />
      {result?.kind === 'ok' && (
        <div className="billing-result is-ok" role="status">
          <strong>Assuré éligible · {result.data.mutuelleCode}</strong>
          <span>Taux de prise en charge : {formatPercent(result.data.coverageRate)}</span>
          <span>Plafond restant : {formatAmount(result.data.remainingCeiling)}</span>
        </div>
      )}
      {result?.kind === 'refused' && (
        <div className="billing-result is-refused" role="status">
          <strong>Non couvert</strong>
          <span>{result.message}</span>
        </div>
      )}
    </section>
  );
}

export function BillingPage() {
  const [summary, setSummary] = useState(null);
  const [invoices, setInvoices] = useState({ contenu: [], totalElements: 0, totalPages: 0 });
  const [statusFilter, setStatusFilter] = useState('');
  const [page, setPage] = useState(0);
  const [isLoading, setIsLoading] = useState(true);
  const [selected, setSelected] = useState(null);
  const [problem, setProblem] = useState(null);
  const [notice, setNotice] = useState('');

  const loadSummary = useCallback(async () => {
    try {
      setSummary(await fetchBillingSummary());
    } catch (error) {
      setProblem(fallbackProblem(error, 'Synthèse indisponible', 'Impossible de charger la synthèse financière.'));
    }
  }, []);

  const loadInvoices = useCallback(async () => {
    setIsLoading(true);
    try {
      setInvoices(await fetchInvoices({ status: statusFilter, page, size: PAGE_SIZE }));
    } catch (error) {
      setProblem(fallbackProblem(error, 'Liste indisponible', 'Impossible de charger les factures. Réessayez.'));
    } finally {
      setIsLoading(false);
    }
  }, [statusFilter, page]);

  useEffect(() => {
    void loadSummary();
  }, [loadSummary]);

  useEffect(() => {
    void loadInvoices();
  }, [loadInvoices]);

  const refreshAll = () => Promise.all([loadSummary(), loadInvoices()]);

  const handleUpdated = async (updated, message) => {
    setSelected(updated);
    setNotice(message);
    await refreshAll();
  };

  const changeFilter = (event) => {
    setStatusFilter(event.target.value);
    setPage(0);
    setSelected(null);
  };

  const selectInvoice = (invoice) => {
    setProblem(null);
    setNotice('');
    setSelected(invoice);
  };

  const kpis = [
    { label: 'Total facturé', value: summary?.totalFacture, icon: 'receipt', note: 'Factures émises et payées' },
    { label: 'Part mutuelle', value: summary?.totalMutuelle, icon: 'shield', note: 'Prise en charge' },
    { label: 'Encaissé', value: summary?.totalPaye, icon: 'check', note: 'Paiements reçus', success: true },
    { label: 'En attente', value: summary?.totalEnAttente, icon: 'activity', note: 'Reste dû sur factures ouvertes' },
  ];

  return (
    <section className="billing-page">
      <header className="page-heading">
        <div>
          <p className="eyebrow">FACTURATION</p>
          <h1>Facturation</h1>
          <p>Suivez les factures, les paiements et la couverture mutuelle.</p>
        </div>
        <span className="heading-mark"><Icon name="receipt" size={23} /></span>
      </header>

      <div className="kpi-grid billing-kpi-grid" aria-label="Synthèse financière">
        {kpis.map((kpi) => (
          <article className="kpi-card" key={kpi.label}>
            <span className={`kpi-icon${kpi.success ? ' kpi-icon-success' : ''}`}><Icon name={kpi.icon} size={19} /></span>
            <div>
              <span className="kpi-label">{kpi.label}</span>
              <strong className="kpi-value billing-kpi-value">{summary ? formatAmount(kpi.value) : '—'}</strong>
            </div>
            <span className="kpi-note">{kpi.note}</span>
          </article>
        ))}
      </div>

      <ProblemAlert error={problem} />
      {notice && <p className="billing-notice" role="status">{notice}</p>}

      <div className="billing-grid">
        <section className="surface-card" aria-labelledby="invoices-heading">
          <div className="section-heading">
            <span className="section-icon"><Icon name="receipt" /></span>
            <div>
              <h2 id="invoices-heading">Factures</h2>
              <p>
                {isLoading
                  ? 'Chargement des factures…'
                  : `${invoices.totalElements} facture${invoices.totalElements === 1 ? '' : 's'}`}
              </p>
            </div>
          </div>

          <div className="billing-toolbar">
            <label htmlFor="status-filter">Statut</label>
            <select id="status-filter" className="billing-select" value={statusFilter} onChange={changeFilter}>
              <option value="">Tous</option>
              {Object.values(INVOICE_STATUS).map((status) => (
                <option key={status} value={status}>{statusLabels[status]}</option>
              ))}
            </select>
            <button className="icon-button" type="button" onClick={() => void refreshAll()} aria-label="Actualiser" disabled={isLoading}>
              <Icon name="activity" size={17} />
            </button>
          </div>

          {isLoading ? (
            <div className="billing-state" role="status">Chargement des factures…</div>
          ) : invoices.contenu.length === 0 ? (
            <div className="billing-state">Aucune facture à afficher.</div>
          ) : (
            <div className="dashboard-table-wrap">
              <table className="dashboard-table">
                <thead>
                  <tr>
                    <th>Numéro</th>
                    <th>Statut</th>
                    <th className="billing-amount">Total</th>
                    <th className="billing-amount">Solde</th>
                    <th>Créée le</th>
                  </tr>
                </thead>
                <tbody>
                  {invoices.contenu.map((invoice) => (
                    <tr
                      key={invoice.id}
                      className={`billing-row${selected?.id === invoice.id ? ' is-selected' : ''}`}
                      onClick={() => selectInvoice(invoice)}
                    >
                      <td>
                        <button className="billing-link" type="button" onClick={() => selectInvoice(invoice)}>
                          {invoice.numero}
                        </button>
                      </td>
                      <td><StatusBadge status={invoice.statut} /></td>
                      <td className="billing-amount">{formatAmount(invoice.total)}</td>
                      <td className="billing-amount">{formatAmount(invoice.soldeRestant)}</td>
                      <td>{formatDateTime(invoice.creeLe)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}

          {invoices.totalPages > 1 && (
            <div className="billing-pagination">
              <button className="button button-secondary" type="button" onClick={() => setPage((p) => p - 1)} disabled={page === 0 || isLoading}>
                Précédent
              </button>
              <span>Page {page + 1} / {invoices.totalPages}</span>
              <button className="button button-secondary" type="button" onClick={() => setPage((p) => p + 1)} disabled={page + 1 >= invoices.totalPages || isLoading}>
                Suivant
              </button>
            </div>
          )}
        </section>

        <section className="surface-card" aria-labelledby="detail-heading">
          <div className="section-heading">
            <span className="section-icon"><Icon name="clipboard" /></span>
            <div>
              <h2 id="detail-heading">Détail de la facture</h2>
              <p>{selected ? selected.numero : 'Sélectionnez une facture dans la liste.'}</p>
            </div>
          </div>
          {selected ? (
            <InvoiceDetail invoice={selected} onUpdated={handleUpdated} onProblem={setProblem} />
          ) : (
            <div className="billing-state">Aucune facture sélectionnée.</div>
          )}
        </section>
      </div>

      <CoverageCheck />
    </section>
  );
}
