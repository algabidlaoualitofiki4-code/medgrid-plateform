import { useCallback, useEffect, useState } from 'react';
import {
  createInvoice,
  getInvoicePdf,
  getInvoiceSummary,
  getInvoices,
  getTariffs,
  issueInvoice,
  regularizeInvoice,
  registerPayment,
} from '../controller/billingController';
import { formatMoney, INVOICE_STATUSES } from '../model/billingModel';
import { pagedContent } from '../../../shared/api/query';
import { ConfirmAction } from '../../../shared/ui/ConfirmAction';
import { EmptyState, LoadingState, SuccessMessage } from '../../../shared/ui/AsyncState';
import { ProblemAlert } from '../../../views/ProblemAlert';

const initialForm = {
  admissionId: '',
  patientId: '',
  numeroAssure: '',
  numeroDossier: '',
  codeActe: '',
  libelle: '',
  quantite: 1,
  prixUnitaire: '',
};

export function BillingPage() {
  const [invoices, setInvoices] = useState([]);
  const [summary, setSummary] = useState(null);
  const [tariffs, setTariffs] = useState([]);
  const [statusFilter, setStatusFilter] = useState('');
  const [invoiceSearch, setInvoiceSearch] = useState('');
  const [pageNumber, setPageNumber] = useState(0);
  const [pageInfo, setPageInfo] = useState(null);
  const [form, setForm] = useState(initialForm);
  const [payments, setPayments] = useState({});
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  const [success, setSuccess] = useState('');

  const refresh = useCallback(async () => {
    setLoading(true);
    try {
      const [invoicePage, summaryData, tariffData] = await Promise.all([
        getInvoices({ page: pageNumber, size: 20, ...(statusFilter ? { statut: statusFilter } : {}) }),
        getInvoiceSummary(),
        getTariffs(),
      ]);
      setInvoices(pagedContent(invoicePage));
      setPageInfo(invoicePage);
      setSummary(summaryData);
      setTariffs(Array.isArray(tariffData) ? tariffData : []);
      setError(null);
    } catch (requestError) {
      setError(requestError);
    } finally {
      setLoading(false);
    }
  }, [pageNumber, statusFilter]);

  useEffect(() => { void refresh(); }, [refresh]);

  const run = async (action, message) => {
    setBusy(true);
    setError(null);
    setSuccess('');
    try {
      const result = await action();
      await refresh();
      setSuccess(message);
      return result;
    } catch (requestError) {
      setError(requestError);
      return null;
    } finally {
      setBusy(false);
    }
  };

  const submitInvoice = async (event) => {
    event.preventDefault();
    const request = {
      admissionId: form.admissionId,
      patientId: form.patientId,
      numeroAssure: form.numeroAssure || null,
      numeroDossier: form.numeroDossier || null,
      lignes: [{
        codeActe: form.codeActe,
        libelle: form.libelle,
        quantite: Number(form.quantite),
        prixUnitaire: Number(form.prixUnitaire),
      }],
    };
    const created = await run(
      () => createInvoice(request, crypto.randomUUID()),
      'Facture créée.',
    );
    if (created) setForm(initialForm);
  };

  const selectTariff = (codeActe) => {
    const tariff = tariffs.find((item) => item.codeActe === codeActe);
    setForm((current) => ({
      ...current,
      codeActe,
      libelle: tariff?.libelle || current.libelle,
      prixUnitaire: tariff?.prixUnitaire ?? current.prixUnitaire,
    }));
  };

  const visibleInvoices = invoices.filter((invoice) => {
    const term = invoiceSearch.trim().toLowerCase();
    return !term || [invoice.numero, invoice.id, invoice.patientId]
      .some((value) => String(value || '').toLowerCase().includes(term));
  });

  const downloadPdf = async (invoice) => {
    setBusy(true);
    setError(null);
    try {
      const response = await getInvoicePdf(invoice.id);
      const blob = await response.blob();
      const objectUrl = URL.createObjectURL(blob);
      const anchor = document.createElement('a');
      anchor.href = objectUrl;
      anchor.download = `${invoice.numero || invoice.id}.pdf`;
      anchor.click();
      URL.revokeObjectURL(objectUrl);
      setSuccess('PDF téléchargé.');
    } catch (requestError) {
      setError(requestError);
    } finally {
      setBusy(false);
    }
  };

  return (
    <section className="clinical-page" aria-labelledby="billing-title">
      <header className="clinical-heading">
        <div>
          <p className="clinical-eyebrow">Gestion financière</p>
          <h1 id="billing-title">Facturation</h1>
          <p>Consultation, émission, régularisation et paiement des factures avec clé d’idempotence.</p>
        </div>
        <span className="ui-badge ui-badge-info">Rôle facturation</span>
      </header>
      <ProblemAlert error={error} onRetry={() => void refresh()} />
      <SuccessMessage onDismiss={() => setSuccess('')}>{success}</SuccessMessage>

      <section className="clinical-card">
        <div className="clinical-card-heading">
          <div><h2>Synthèse</h2><p>Montants affichés dans l’unité fournie par le service.</p></div>
          <button className="ui-button ui-button-secondary" type="button" disabled={loading} onClick={() => void refresh()}>Actualiser</button>
        </div>
        {loading ? <LoadingState label="Chargement de la facturation" /> : (
          <div className="ui-metric-grid">
            <div className="ui-metric"><span>Total facturé</span><strong>{formatMoney(summary?.totalFacture)}</strong></div>
            <div className="ui-metric"><span>Part mutuelle</span><strong>{formatMoney(summary?.totalMutuelle)}</strong></div>
            <div className="ui-metric"><span>Total payé</span><strong>{formatMoney(summary?.totalPaye)}</strong></div>
            <div className="ui-metric"><span>En attente</span><strong>{formatMoney(summary?.totalEnAttente)}</strong></div>
          </div>
        )}
      </section>

      <div className="clinical-grid">
        <section className="clinical-card grid-span-5">
          <div className="clinical-card-heading"><div><h2>Créer une facture</h2><p>Chaque création reçoit une nouvelle clé Idempotency-Key.</p></div></div>
          <form className="clinical-form" onSubmit={(event) => void submitInvoice(event)}>
            <div className="clinical-field"><label htmlFor="invoice-admission">Identifiant admission</label><input id="invoice-admission" required value={form.admissionId} onChange={(event) => setForm({ ...form, admissionId: event.target.value })} /></div>
            <div className="clinical-field"><label htmlFor="invoice-patient">Identifiant patient</label><input id="invoice-patient" required value={form.patientId} onChange={(event) => setForm({ ...form, patientId: event.target.value })} /></div>
            <div className="clinical-form-row">
              <div className="clinical-field"><label htmlFor="invoice-insured">Numéro assuré (facultatif)</label><input id="invoice-insured" value={form.numeroAssure} onChange={(event) => setForm({ ...form, numeroAssure: event.target.value })} /></div>
              <div className="clinical-field"><label htmlFor="invoice-record">Numéro dossier</label><input id="invoice-record" value={form.numeroDossier} onChange={(event) => setForm({ ...form, numeroDossier: event.target.value })} /></div>
            </div>
            <div className="clinical-field"><label htmlFor="invoice-act">Tarif / code acte</label>
              <select id="invoice-act" required value={form.codeActe} onChange={(event) => selectTariff(event.target.value)}>
                <option value="">Choisir un acte</option>{tariffs.map((tariff) => <option key={tariff.codeActe} value={tariff.codeActe}>{tariff.codeActe} · {tariff.libelle}</option>)}
              </select>
            </div>
            <div className="clinical-form-row">
              <div className="clinical-field"><label htmlFor="invoice-label">Libellé</label><input id="invoice-label" required value={form.libelle} onChange={(event) => setForm({ ...form, libelle: event.target.value })} /></div>
              <div className="clinical-field"><label htmlFor="invoice-quantity">Quantité</label><input id="invoice-quantity" type="number" min="1" required value={form.quantite} onChange={(event) => setForm({ ...form, quantite: event.target.value })} /></div>
              <div className="clinical-field"><label htmlFor="invoice-price">Prix unitaire</label><input id="invoice-price" type="number" min="0" step="0.01" required value={form.prixUnitaire} onChange={(event) => setForm({ ...form, prixUnitaire: event.target.value })} /></div>
            </div>
            <button className="ui-button ui-button-primary" type="submit" disabled={busy}>Créer le brouillon</button>
          </form>
        </section>

        <section className="clinical-card grid-span-7">
          <div className="clinical-card-heading">
            <div><h2>Factures</h2><p>{pageInfo?.totalElements ?? invoices.length} facture(s) · page {pageNumber + 1}.</p></div>
          </div>
          <div className="clinical-toolbar billing-filters">
            <div className="clinical-field"><label htmlFor="invoice-search">Recherche numéro / patient</label><input id="invoice-search" value={invoiceSearch} onChange={(event) => setInvoiceSearch(event.target.value)} /></div>
            <div className="clinical-field"><label htmlFor="invoice-status">Statut</label><select id="invoice-status" value={statusFilter} onChange={(event) => { setStatusFilter(event.target.value); setPageNumber(0); }}><option value="">Tous les statuts</option>{INVOICE_STATUSES.map((status) => <option key={status} value={status}>{status}</option>)}</select></div>
          </div>
          {loading ? <LoadingState /> : visibleInvoices.length === 0 ? <EmptyState title="Aucune facture" detail="Aucune facture ne correspond à ces filtres." /> : (
            <div className="ui-table-wrap">
              <table className="ui-table">
                <thead><tr><th>Numéro</th><th>Statut</th><th>Total</th><th>Solde</th><th>Actions</th></tr></thead>
                <tbody>{visibleInvoices.map((invoice) => (
                  <tr key={invoice.id}>
                    <td><strong>{invoice.numero || invoice.id}</strong><small className="invoice-patient">{invoice.patientId}</small></td>
                    <td><span className={`ui-badge ${invoice.statut === 'PAYEE' ? 'ui-badge-success' : invoice.statut === 'REJETEE' ? 'ui-badge-danger' : 'ui-badge-warning'}`}>{invoice.statut}</span></td>
                    <td className="clinical-number">{formatMoney(invoice.total)}</td>
                    <td className="clinical-number">{formatMoney(invoice.soldeRestant)}</td>
                    <td>
                      <div className="billing-actions">
                        {invoice.statut === 'BROUILLON' && (
                          <>
                            <ConfirmAction busy={busy} title="Régulariser cette facture ?" detail="Le service applique la part mutuelle puis met à jour l’état de la facture." confirmLabel="Régulariser" onConfirm={() => run(() => regularizeInvoice(invoice.id), 'Facture régularisée.')}>Régulariser</ConfirmAction>
                            <ConfirmAction busy={busy} title="Émettre cette facture ?" detail="L’émission change l’état métier de la facture." confirmLabel="Émettre" onConfirm={() => run(() => issueInvoice(invoice.id), 'Facture émise.')}>Émettre</ConfirmAction>
                          </>
                        )}
                        {['EMISE', 'PAYEE_PARTIELLEMENT'].includes(invoice.statut) && (
                          <div className="billing-payment">
                            <input
                              aria-label={`Montant à payer pour ${invoice.numero || invoice.id}`}
                              type="number"
                              min="0.01"
                              step="0.01"
                              value={payments[invoice.id] || ''}
                              onChange={(event) => setPayments({ ...payments, [invoice.id]: event.target.value })}
                            />
                            <ConfirmAction
                              busy={busy}
                              disabled={!Number(payments[invoice.id])}
                              title="Enregistrer ce paiement ?"
                              detail={`Montant saisi : ${formatMoney(payments[invoice.id])}.`}
                              confirmLabel="Confirmer le paiement"
                              onConfirm={() => run(() => registerPayment(invoice.id, Number(payments[invoice.id])), 'Paiement enregistré.')}
                            >Payer</ConfirmAction>
                          </div>
                        )}
                        {pageInfo?.totalPages > 1 && (
                          <div className="clinical-actions audit-pagination">
                            <button className="ui-button ui-button-secondary" type="button" disabled={loading || pageNumber <= 0} onClick={() => setPageNumber((current) => current - 1)}>Précédent</button>
                            <span>Page {pageNumber + 1} / {pageInfo.totalPages}</span>
                            <button className="ui-button ui-button-secondary" type="button" disabled={loading || pageNumber + 1 >= pageInfo.totalPages} onClick={() => setPageNumber((current) => current + 1)}>Suivant</button>
                          </div>
                        )}
                        <button className="ui-button ui-button-secondary" type="button" disabled={busy} onClick={() => void downloadPdf(invoice)}>PDF</button>
                      </div>
                    </td>
                  </tr>
                ))}</tbody>
              </table>
            </div>
          )}
        </section>
      </div>
      <p className="contract-note">Le contrat FactureDtos ne précise pas de devise ; les montants sont présentés sans symbole monétaire.</p>
    </section>
  );
}
